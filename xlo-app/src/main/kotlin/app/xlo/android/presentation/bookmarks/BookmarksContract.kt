package app.xlo.android.presentation.bookmarks

import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.SaveFailures
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface BookmarksContract {
    val state: StateFlow<LoadingState<ImmutableList<PostUiModel>>>

    val saveFailures: SaveFailures

    fun onBookmarkToggled(post: PostUiModel)
}
