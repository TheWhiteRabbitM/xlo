package app.xlo.android.presentation.home.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.compose.OwnAvatar
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.PostList
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.XloTabs
import app.xlo.android.presentation.common.compose.described
import app.xlo.android.presentation.home.ForYouContract
import app.xlo.android.presentation.home.HomeContract
import app.xlo.android.presentation.home.HomeUiState
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.design.components.error.DefaultErrorState
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.progress.LoadingScreenState
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import io.paritytech.polkadotapp.common.R as RCommon

const val MENU_AVATAR_TAG = "menuAvatar"
const val HOME_LIST_TAG = "homeList"

private const val FOR_YOU = 0
private const val FOLLOWING = 1

@Composable
fun HomeScreen(contract: HomeContract, forYou: ForYouContract, callbacks: PostCallbacks, onOpenMenu: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()
    val me by contract.me.collectAsStateWithLifecycle()
    val tabs by contract.tabs.collectAsStateWithLifecycle()
    val savedLists = rememberSaveableStateHolder()

    Column(modifier = Modifier.fillMaxSize()) {
        HomeTopBar(me, onOpenMenu)
        tabs?.let { shown ->
            val selected = if (shown.showsForYou) FOR_YOU else FOLLOWING
            if (shown.isForYouOn) {
                XloTabs(
                    titles = persistentListOf(stringResource(RCommon.string.xlo_tab_for_you), stringResource(RCommon.string.xlo_tab_following)),
                    selected = selected,
                    onSelect = { contract.onTabSelected(isForYou = it == FOR_YOU) },
                )
            } else {
                HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
            }
            savedLists.SaveableStateProvider(selected) {
                if (shown.showsForYou) ForYouTab(forYou, callbacks) else FollowingTab(me, state, callbacks)
            }
        }
    }
}

@Composable
private fun HomeTopBar(me: AuthorUiModel?, onOpenMenu: () -> Unit) {
    Box(modifier = Modifier.statusBarsPadding().fillMaxWidth().height(53.dp)) {
        OwnAvatar(
            me = me,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = PolkadotTheme.spacings.mediumIncreased)
                .size(32.dp)
                .testTag(MENU_AVATAR_TAG)
                .clip(PolkadotTheme.shapes.full)
                .clickable(role = Role.Button, onClick = onOpenMenu)
                .described(stringResource(RCommon.string.xlo_menu)),
        )
        NovaIcon(
            modifier = Modifier.align(Alignment.Center).size(28.dp),
            imageVector = XloIcons.Logo,
            contentDescription = stringResource(RCommon.string.xlo_app_logo),
            tint = PolkadotTheme.colors.bg.accent,
        )
    }
}

@Composable
private fun FollowingTab(me: AuthorUiModel?, state: LoadingState<HomeUiState>, callbacks: PostCallbacks) {
    when (state) {
        is LoadingState.Loading -> LoadingScreenState()
        is LoadingState.Error -> DefaultErrorState(stringResource(RCommon.string.xlo_posts_error))
        is LoadingState.Loaded -> FollowedPosts(me, state.data.posts, callbacks)
    }
}

@Composable
private fun FollowedPosts(me: AuthorUiModel?, posts: ImmutableList<PostUiModel>, callbacks: PostCallbacks) {
    val list = rememberLazyListState()
    val newest = posts.firstOrNull()
    var lastNewest by rememberSaveable { mutableStateOf(newest?.ref?.id?.value) }

    // The list stays where it is when posts arrive above it, but whoever writes a post wants to see it.
    LaunchedEffect(newest?.ref) {
        val isNew = newest != null && newest.ref.id.value != lastNewest
        lastNewest = newest?.ref?.id?.value
        if (isNew && me != null && newest?.author?.account == me.account && newest.reason == null) list.scrollToItem(0)
    }

    PostList(Modifier.testTag(HOME_LIST_TAG), list, posts, stringResource(RCommon.string.xlo_following_empty), callbacks)
}
