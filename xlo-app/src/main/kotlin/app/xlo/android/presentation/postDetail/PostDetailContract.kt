package app.xlo.android.presentation.postDetail

import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface PostDetailContract {
    val me: StateFlow<AuthorUiModel?>

    val state: StateFlow<LoadingState<PostDetailUiState>>
}

sealed interface PostDetailUiState {
    data object Gone : PostDetailUiState

    data class Available(
        val parents: ImmutableList<PostUiModel>,
        val post: PostUiModel,
        val thread: ImmutableList<PostUiModel>,
        val replies: ImmutableList<PostUiModel>,
    ) : PostDetailUiState
}
