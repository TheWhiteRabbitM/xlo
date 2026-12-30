package app.xlo.android.presentation.bookmarks

import app.xlo.android.domain.toEntries
import app.xlo.android.presentation.common.PostUiMapper
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.SaveFailures
import app.xlo.android.presentation.common.toPublicPost
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.common.utils.withLoading
import io.paritytech.polkadotapp.feature_posts_api.domain.BookmarkRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val bookmarkRepository: BookmarkRepository,
    override val saveFailures: SaveFailures,
    postUiMapper: PostUiMapper,
) : BaseViewModel(), BookmarksContract {
    override val state: StateFlow<LoadingState<ImmutableList<PostUiModel>>> =
        postUiMapper.toUiModels(bookmarkRepository.bookmarks().map { Result.success(it.toEntries()) })
            .withLoading("Bookmarks")
            .stateIn(this, SharingStarted.Eagerly, LoadingState.Loading)

    override fun onBookmarkToggled(post: PostUiModel) = launchUnit {
        saveFailures.report(bookmarkRepository.toggle(post.toPublicPost()), "Failed to change the bookmark")
    }
}
