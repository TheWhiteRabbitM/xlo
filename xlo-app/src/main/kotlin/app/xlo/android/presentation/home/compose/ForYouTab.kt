package app.xlo.android.presentation.home.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.PostList
import app.xlo.android.presentation.common.compose.RetryableError
import app.xlo.android.presentation.home.ForYouContract
import app.xlo.android.presentation.home.ForYouUiState
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.design.components.progress.LoadingScreenState
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

const val FOR_YOU_LIST_TAG = "forYouList"

@Composable
fun ForYouTab(contract: ForYouContract, callbacks: PostCallbacks) {
    val state by contract.state.collectAsStateWithLifecycle()

    when (val shown = state) {
        is LoadingState.Loading -> LoadingScreenState()
        is LoadingState.Error -> RetryableError(stringResource(RCommon.string.xlo_posts_error), contract::onRetry)
        is LoadingState.Loaded -> ForYouPosts(shown.data, callbacks, contract::onAtTopChanged, contract::onRefresh)
    }
}

@Composable
private fun ForYouPosts(state: ForYouUiState, callbacks: PostCallbacks, onAtTopChange: (Boolean) -> Unit, onRefresh: () -> Unit) {
    val list = rememberLazyListState()
    var lastRanking by rememberSaveable { mutableIntStateOf(state.ranking) }

    LaunchedEffect(state.ranking) {
        if (state.ranking != lastRanking) {
            lastRanking = state.ranking
            list.scrollToItem(0)
        }
    }
    LaunchedEffect(list) { snapshotFlow { !list.canScrollBackward }.collect(onAtTopChange) }

    Box(modifier = Modifier.fillMaxSize()) {
        PostList(Modifier.testTag(FOR_YOU_LIST_TAG), list, state.posts, stringResource(RCommon.string.xlo_for_you_empty), callbacks)
        if (state.hasNewPosts) NewPostsButton(modifier = Modifier.align(Alignment.TopCenter), onClick = onRefresh)
    }
}

@Composable
private fun NewPostsButton(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .padding(PolkadotTheme.spacings.small)
            .clip(PolkadotTheme.shapes.full)
            .background(PolkadotTheme.colors.bg.accent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.small),
    ) {
        NovaText(
            text = stringResource(RCommon.string.xlo_new_posts),
            style = PolkadotTheme.typography.body.medium.copy(fontWeight = FontWeight.Bold),
            color = PolkadotTheme.colors.fg.staticWhite,
        )
    }
}
