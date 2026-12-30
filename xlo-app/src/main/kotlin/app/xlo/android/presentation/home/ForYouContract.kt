package app.xlo.android.presentation.home

import app.xlo.android.presentation.common.PostUiModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface ForYouContract {
    val state: StateFlow<LoadingState<ForYouUiState>>

    fun onAtTopChanged(isAtTop: Boolean)

    fun onRefresh()
}

/** @property ranking changes when the posts are put in order again, and the list has to go back to the top. */
data class ForYouUiState(val posts: ImmutableList<PostUiModel>, val hasNewPosts: Boolean, val ranking: Int)
