package app.xlo.android.presentation.reactions

import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.SayLoPublishing
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.feature_posts_api.domain.ReactionRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class ReactionsViewModel @Inject constructor(
    private val reactionRepository: ReactionRepository,
    val publishing: SayLoPublishing,
) : BaseViewModel() {
    private val failureEvents = OneShotEventChannel<Unit>()

    val failures: Flow<Unit> = failureEvents.receiveAsFlow()

    fun onLikeToggled(post: PostUiModel) = set(PostReactionKind.Like, post.ref, isOn = !post.isLiked)

    fun onShareToggled(post: PostUiModel) = set(PostReactionKind.Share, post.ref, isOn = !post.isShared)

    private fun set(kind: PostReactionKind, post: PostRef, isOn: Boolean) = launchUnit {
        publishing.run { reactionRepository.set(kind, post, isOn) }
            .onFailure {
                Timber.e(it, "Failed to publish a reaction")
                failureEvents.send(Unit)
            }
    }
}
