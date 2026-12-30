package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class ToggleFollowUseCase @Inject constructor(
    private val followRepository: FollowRepository,
    private val mutedRepository: MutedRepository,
) {
    suspend operator fun invoke(account: AccountId): Result<Unit> {
        val isFollowed = account in followRepository.followed().first()

        return if (isFollowed) followRepository.unfollow(account) else mutedRepository.unblock(account).flatMap { followRepository.follow(account) }
    }
}
