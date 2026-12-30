package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class ToggleBlockUseCase @Inject constructor(
    private val mutedRepository: MutedRepository,
    private val followRepository: FollowRepository,
) {
    suspend operator fun invoke(account: AccountId): Result<Unit> {
        val isBlocked = account in mutedRepository.muted().first().people

        return if (isBlocked) mutedRepository.unblock(account) else mutedRepository.block(account).flatMap { followRepository.unfollow(account) }
    }
}
