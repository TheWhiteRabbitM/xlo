package app.xlo.android.data.saylo

import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoAvailability
import app.xlo.android.domain.saylo.SayLoGateway
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject

class SayLoFeedOwner @Inject constructor(
    accountRepository: SayLoAccountRepository,
    private val gateway: SayLoGateway,
    private val dispatchers: CoroutineDispatchers,
) : FeedOwner {
    override val account: StateFlow<AccountId?> = accountRepository.accountId

    override suspend fun publish(feed: ByteArray, current: ByteArray?, photo: ByteArray): Result<Unit> = withContext(dispatchers.io) {
        when (val sayLo = gateway.availability()) {
            is SayLoAvailability.Ready -> gateway.publishFeed(sayLo.sayLoPackage, feed, current, photo)
            SayLoAvailability.NotInstalled, SayLoAvailability.NotGenuine, SayLoAvailability.Outdated ->
                Result.failure(FeedPublishException(FeedPublishFailure.Unsupported))
        }
    }
}
