package app.xlo.android.presentation.bookmarks.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.bookmarks.BookmarksContract
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.PostList
import app.xlo.android.presentation.common.compose.XloTopBar
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.design.components.error.DefaultErrorState
import io.paritytech.polkadotapp.design.components.progress.LoadingScreenState
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun BookmarksScreen(contract: BookmarksContract, callbacks: PostCallbacks, onBack: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        XloTopBar(stringResource(RCommon.string.xlo_bookmarks), onBack)
        when (val current = state) {
            is LoadingState.Loading -> LoadingScreenState()
            is LoadingState.Error -> DefaultErrorState(stringResource(RCommon.string.xlo_posts_error))
            is LoadingState.Loaded -> PostList(Modifier, rememberLazyListState(), current.data, stringResource(RCommon.string.xlo_bookmarks_empty), callbacks)
        }
    }
}
