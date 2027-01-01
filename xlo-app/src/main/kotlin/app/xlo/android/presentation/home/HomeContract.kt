package app.xlo.android.presentation.home

import app.xlo.android.domain.HomeTabs
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface HomeContract {
    val me: StateFlow<AuthorUiModel?>

    /** Null for the moment it takes to read them. */
    val tabs: StateFlow<HomeTabs?>

    val state: StateFlow<LoadingState<HomeUiState>>

    fun onTabSelected(isForYou: Boolean)
}

data class HomeUiState(
    val posts: ImmutableList<PostUiModel>,
    val followingCount: Int,
)
