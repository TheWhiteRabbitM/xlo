package app.xlo.android.presentation.common

import androidx.annotation.StringRes
import app.xlo.android.data.saylo.SayLoConnectResult
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoAvailability
import app.xlo.android.domain.saylo.SayLoGateway
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

sealed interface PublishStatus {
    data object Idle : PublishStatus

    data object Publishing : PublishStatus

    data class Failed(@param:StringRes val message: Int, val detail: String?) : PublishStatus
}

/** Runs what only SayLo can sign, and has the user open SayLo when its PIN or its permission is missing. */
class SayLoPublishing @Inject constructor(
    private val accountRepository: SayLoAccountRepository,
    private val gateway: SayLoGateway,
    private val dispatchers: CoroutineDispatchers,
) {
    private val requests = OneShotEventChannel<String>()
    private val askLock = Mutex()
    private var answerCount = 0
    private var lastAnswer = Result.success(Unit)
    private var answer = CompletableDeferred<Result<Unit>>()

    /** Emits the package of the SayLo to ask. */
    val permissionRequests: Flow<String> = requests.receiveAsFlow()

    suspend fun <T> run(action: suspend () -> Result<T>): Result<T> {
        val first = action()

        return if (first.exceptionOrNull().isSolvedBySayLo()) askSayLo().flatMap { action() } else first
    }

    fun onPermissionResult(result: SayLoConnectResult) {
        val sameAccount = result is SayLoConnectResult.Connected && result.account.accountId == accountRepository.accountId.value
        if (result is SayLoConnectResult.Connected) accountRepository.save(result.account)

        answer.complete(
            when {
                sameAccount && result.canPublish -> Result.success(Unit)
                sameAccount -> failure(FeedPublishFailure.Unsupported)
                else -> failure(FeedPublishFailure.NotAllowed)
            }
        )
    }

    fun onPermissionUnavailable() {
        answer.complete(failure(FeedPublishFailure.Unsupported))
    }

    // Whoever was waiting while SayLo answered somebody else takes that answer: SayLo opens once for all.
    private suspend fun askSayLo(): Result<Unit> {
        val answersBefore = answerCount

        return askLock.withLock {
            if (answerCount == answersBefore) {
                lastAnswer = openSayLo()
                answerCount++
            }
            lastAnswer
        }
    }

    private suspend fun openSayLo(): Result<Unit> {
        return when (val sayLo = withContext(dispatchers.io) { gateway.availability() }) {
            is SayLoAvailability.Ready -> {
                answer = CompletableDeferred()
                requests.send(sayLo.sayLoPackage)
                answer.await()
            }
            SayLoAvailability.NotInstalled, SayLoAvailability.NotGenuine, SayLoAvailability.Outdated -> failure(FeedPublishFailure.Unsupported)
        }
    }

    private fun failure(reason: FeedPublishFailure) = Result.failure<Unit>(FeedPublishException(reason))

    private fun Throwable?.isSolvedBySayLo(): Boolean {
        val failure = (this as? FeedPublishException)?.failure

        return failure == FeedPublishFailure.Locked || failure == FeedPublishFailure.NotAllowed
    }
}

fun publishFailed(error: Throwable) = PublishStatus.Failed(publishErrorMessage(error), detailOf(error))

fun detailOf(error: Throwable): String? = if (error is FeedPublishException) error.detail else "${error.javaClass.simpleName}: ${error.message}"

@StringRes
private fun publishErrorMessage(error: Throwable): Int = when ((error as? FeedPublishException)?.failure) {
    FeedPublishFailure.NotAllowed -> RCommon.string.xlo_publish_not_allowed
    FeedPublishFailure.Locked -> RCommon.string.xlo_publish_locked
    FeedPublishFailure.Conflict -> RCommon.string.xlo_publish_conflict
    FeedPublishFailure.NoSpace -> RCommon.string.xlo_publish_no_space
    FeedPublishFailure.TooOften -> RCommon.string.xlo_publish_too_often
    FeedPublishFailure.Offline -> RCommon.string.xlo_publish_offline
    FeedPublishFailure.Unsupported -> RCommon.string.xlo_publish_unsupported
    FeedPublishFailure.TooLong -> RCommon.string.xlo_publish_too_long
    FeedPublishFailure.NoMediaSpace -> RCommon.string.xlo_media_no_space
    FeedPublishFailure.MediaNotStored -> RCommon.string.xlo_media_not_stored
    FeedPublishFailure.MediaUnsupported -> RCommon.string.xlo_media_update_saylo
    FeedPublishFailure.Unknown, null -> RCommon.string.xlo_write_error
}
