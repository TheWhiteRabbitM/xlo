package app.xlo.android.presentation.common

import androidx.annotation.StringRes
import app.xlo.android.data.saylo.SayLoConnectResult
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoAvailability
import app.xlo.android.domain.saylo.SayLoGateway
import app.xlo.android.domain.saylo.SignOutUseCase
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestion
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestionException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

/**
 * Runs what only SayLo can sign. It has the user open SayLo when its PIN or its permission is missing, and decide about
 * their old posts when a change touches them.
 */
class SayLoPublishing @Inject constructor(
    private val accountRepository: SayLoAccountRepository,
    private val gateway: SayLoGateway,
    private val signOut: SignOutUseCase,
    private val feedQuestions: FeedQuestions,
    private val dispatchers: CoroutineDispatchers,
) {
    private val requests = OneShotEventChannel<String>()
    private val sayLoAnswers = SharedAnswers<Unit> { openSayLo() }
    private val userAnswers = SharedAnswers(::askUser)
    private var answer = CompletableDeferred<Result<Unit>>()
    private var decision = CompletableDeferred<Boolean?>()
    private val asked = MutableStateFlow<FeedQuestion?>(null)

    /** Emits the package of the SayLo to ask. */
    val permissionRequests: Flow<String> = requests.receiveAsFlow()

    /** What the user has to decide before the change can go out. */
    val question: StateFlow<FeedQuestion?> = asked

    suspend fun <T> run(action: suspend () -> Result<T>): Result<T> = run(canOpenSayLo = true, action)

    private suspend fun <T> run(canOpenSayLo: Boolean, action: suspend () -> Result<T>): Result<T> {
        val result = action()
        val error = result.exceptionOrNull()

        return when {
            error is FeedQuestionException -> userAnswers.get(error.question).flatMap { run(canOpenSayLo, action) }
            canOpenSayLo && error.isSolvedBySayLo() -> sayLoAnswers.get(Unit).flatMap { run(canOpenSayLo = false, action) }
            else -> result
        }
    }

    /** [isYes] is null when the user closed the question without deciding. */
    fun onQuestionAnswered(isYes: Boolean?) {
        decision.complete(isYes)
    }

    fun onPermissionResult(result: SayLoConnectResult) {
        val sameAccount = result is SayLoConnectResult.Connected && result.account.accountId == accountRepository.accountId.value
        if (result is SayLoConnectResult.Connected) {
            if (!sameAccount) signOut.forgetAlerts()
            accountRepository.save(result.account)
        }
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

    private suspend fun askUser(question: FeedQuestion): Result<Unit> {
        decision = CompletableDeferred()
        asked.value = question
        val isYes = try {
            decision.await()
        } finally {
            asked.value = null
        }

        return when {
            isYes == null || (!isYes && question is FeedQuestion.Leaving) -> failure(FeedPublishFailure.NotConfirmed)
            else -> withContext(dispatchers.io) { feedQuestions.answer(question, isYes) }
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

/** Whoever was waiting while the user answered somebody else takes that answer: the user is asked once for all. */
private class SharedAnswers<Q>(private val ask: suspend (Q) -> Result<Unit>) {
    private val askLock = Mutex()
    private var count = 0
    private var last = Result.success(Unit)

    suspend fun get(question: Q): Result<Unit> {
        val countBefore = count

        return askLock.withLock {
            if (count == countBefore) {
                last = ask(question)
                count++
            }
            last
        }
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
    FeedPublishFailure.NoAllowance -> RCommon.string.xlo_publish_no_allowance
    FeedPublishFailure.TooOften -> RCommon.string.xlo_publish_too_often
    FeedPublishFailure.Offline -> RCommon.string.xlo_publish_offline
    FeedPublishFailure.Unsupported -> RCommon.string.xlo_publish_unsupported
    FeedPublishFailure.TooLong -> RCommon.string.xlo_publish_too_long
    FeedPublishFailure.NoMediaSpace -> RCommon.string.xlo_media_no_space
    FeedPublishFailure.MediaNotStored -> RCommon.string.xlo_media_not_stored
    FeedPublishFailure.MediaUnsupported -> RCommon.string.xlo_media_update_saylo
    FeedPublishFailure.NotConfirmed -> RCommon.string.xlo_publish_not_confirmed
    FeedPublishFailure.Unknown, null -> RCommon.string.xlo_write_error
}
