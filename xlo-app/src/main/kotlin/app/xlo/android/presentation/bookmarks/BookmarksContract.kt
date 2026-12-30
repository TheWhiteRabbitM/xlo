package app.xlo.android.presentation.bookmarks

import app.xlo.android.presentation.common.PostUiModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface BookmarksContract {
    val state: StateFlow<LoadingState<ImmutableList<PostUiModel>>>

    fun onBookmarkToggled(post: PostUiModel)
}
