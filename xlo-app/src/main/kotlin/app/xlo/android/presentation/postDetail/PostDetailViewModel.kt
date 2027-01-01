package app.xlo.android.presentation.postDetail

import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.withRepliesOf
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiContext
import app.xlo.android.presentation.common.PostUiMapper
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.withLoading
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel(assistedFactory = PostDetailViewModel.Factory::class)
class PostDetailViewModel @AssistedInject constructor(
    @Assisted private val ref: PostRef,
    knownPostsRepository: KnownPostsRepository,
    private val postUiMapper: PostUiMapper,
) : BaseViewModel(), PostDetailContract {
    override val me: StateFlow<AuthorUiModel?> = postUiMapper.me(this)

    override val state: StateFlow<LoadingState<PostDetailUiState>> = combine(
        knownPostsRepository.feedOf(ref.author),
        knownPostsRepository.feeds(),
        postUiMapper.context(),
    ) { ownResult, knownResult, context ->
        ownResult.map { own -> toUiState(own.posts + knownResult.getOrDefault(PublicFeeds.EMPTY).posts, context) }
    }
        .withLoading("PostDetail")
        .stateIn(this, SharingStarted.Eagerly, LoadingState.Loading)

    private fun toUiState(posts: List<PublicPost>, context: PostUiContext): PostDetailUiState {
        val found = posts.distinctBy { it.ref }.withRepliesOf(ref) ?: return PostDetailUiState.Gone

        return PostDetailUiState.Available(
            thread = found.thread.map { postUiMapper.toUiModel(it, context, reason = null) }.toImmutableList(),
            parents = found.parents.map { postUiMapper.toUiModel(it, context, reason = null) }.toImmutableList(),
            post = postUiMapper.toUiModel(found.post, context, reason = null),
            replies = found.replies.map { postUiMapper.toUiModel(it, context, reason = null) }.toImmutableList(),
        )
    }

    @AssistedFactory
    interface Factory {
        fun create(ref: PostRef): PostDetailViewModel
    }
}
