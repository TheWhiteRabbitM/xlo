package app.xlo.android.presentation.profile.compose

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.compose.FollowButton
import app.xlo.android.presentation.common.compose.FollowingCount
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.PostItem
import app.xlo.android.presentation.common.compose.ProfileBanner
import app.xlo.android.presentation.common.compose.SaveFailuresEffect
import app.xlo.android.presentation.common.compose.WriteButtonClearance
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.XloOutlinedButton
import app.xlo.android.presentation.common.compose.XloOverlayButton
import app.xlo.android.presentation.common.compose.XloTabs
import app.xlo.android.presentation.common.compose.silent
import app.xlo.android.presentation.profile.ProfileContract
import app.xlo.android.presentation.profile.ProfileUiState
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.common.presentation.loading.dataOrNull
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.error.DefaultErrorState
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.ArrowLeft
import io.paritytech.polkadotapp.design.components.progress.LoadingScreenState
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import kotlinx.collections.immutable.toImmutableList
import io.paritytech.polkadotapp.common.R as RCommon

private val CoverHeight = 150.dp
private val AvatarSize = 80.dp

@Composable
fun ProfileScreen(contract: ProfileContract, callbacks: PostCallbacks, onEdit: () -> Unit, onBack: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()

    SaveFailuresEffect(contract.saveFailures)
    ProfileScreenInternal(state, callbacks, onEdit, onBack, contract::onFollowToggled, contract::onBlockToggled)
}

@Composable
private fun ProfileScreenInternal(
    state: LoadingState<ProfileUiState>,
    callbacks: PostCallbacks,
    onEdit: () -> Unit,
    onBack: () -> Unit,
    onFollowToggle: () -> Unit,
    onBlockToggle: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (state) {
            is LoadingState.Loading -> LoadingScreenState()
            is LoadingState.Error -> DefaultErrorState(stringResource(RCommon.string.xlo_posts_error))
            is LoadingState.Loaded -> ProfileContent(state.data, callbacks, onEdit, onFollowToggle, onBlockToggle)
        }
        XloOverlayButton(
            modifier = Modifier.statusBarsPadding().padding(PolkadotTheme.spacings.small),
            size = 36.dp,
            icon = NovaIcons.ArrowLeft,
            label = stringResource(RCommon.string.xlo_back),
            onClick = onBack,
        )
        state.dataOrNull?.takeIf { it.ownFollowingCount == null && !it.isBlocked }?.let {
            XloOverlayButton(
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(PolkadotTheme.spacings.small),
                size = 36.dp,
                icon = XloIcons.Block,
                label = stringResource(RCommon.string.xlo_block, it.person.author.handle),
                onClick = onBlockToggle,
            )
        }
    }
}

@Composable
private fun ProfileContent(state: ProfileUiState, callbacks: PostCallbacks, onEdit: () -> Unit, onFollowToggle: () -> Unit, onBlockToggle: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(RCommon.string.xlo_profile_posts) to state.posts,
        stringResource(RCommon.string.xlo_profile_replies) to state.replies,
    )
    val posts = tabs[tab].second

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = WriteButtonClearance) {
        item { ProfileHeader(state, onEdit, onFollowToggle, onBlockToggle) }
        item { XloTabs(titles = tabs.map { it.first }.toImmutableList(), selected = tab, onSelect = { tab = it }) }
        if (posts.isEmpty()) {
            item {
                NovaText(
                    modifier = Modifier.padding(PolkadotTheme.spacings.large),
                    text = stringResource(if (state.isBlocked) RCommon.string.xlo_profile_blocked else RCommon.string.xlo_profile_no_posts),
                    color = PolkadotTheme.colors.fg.secondary,
                )
            }
        }
        items(posts, key = { it.ref.id.value }) { post -> PostItem(post, callbacks) }
    }
}

@Composable
private fun ProfileHeader(state: ProfileUiState, onEdit: () -> Unit, onFollowToggle: () -> Unit, onBlockToggle: () -> Unit) {
    val author = state.person.author

    Box(modifier = Modifier.fillMaxWidth()) {
        ProfileBanner(modifier = Modifier.fillMaxWidth().height(CoverHeight), cover = state.cover, photo = state.coverPhoto, isPhotoCovered = state.isCoverPhotoCovered)
        PolkadotAvatar(
            model = author.avatar,
            modifier = Modifier
                .padding(start = PolkadotTheme.spacings.mediumIncreased)
                .offset(y = CoverHeight - AvatarSize / 2)
                .size(AvatarSize)
                .border(4.dp, PolkadotTheme.colors.bg.surface.main, PolkadotTheme.shapes.full)
                .padding(4.dp)
                .silent(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = CoverHeight + PolkadotTheme.spacings.small, end = PolkadotTheme.spacings.mediumIncreased)
        ) {
            when {
                state.ownFollowingCount != null -> XloOutlinedButton(stringResource(RCommon.string.xlo_profile_edit), onEdit)
                state.isBlocked -> XloOutlinedButton(stringResource(RCommon.string.xlo_unblock), onBlockToggle)
                else -> FollowButton(state.person.isFollowed, onFollowToggle)
            }
        }
        Column(
            modifier = Modifier.padding(
                start = PolkadotTheme.spacings.mediumIncreased,
                end = PolkadotTheme.spacings.mediumIncreased,
                top = CoverHeight + AvatarSize / 2 + PolkadotTheme.spacings.small,
            )
        ) {
            NovaText(text = author.name, style = PolkadotTheme.typography.headline.small.copy(fontWeight = FontWeight.Bold))
            NovaText(text = author.handle, style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.fg.secondary)
            VerticalSpacer { medium }
            if (state.bio.isNotEmpty()) {
                NovaText(text = state.bio, style = PolkadotTheme.typography.body.large)
                VerticalSpacer { medium }
            }
            if (state.ownFollowingCount != null) {
                FollowingCount(state.ownFollowingCount)
                VerticalSpacer { small }
            }
        }
    }
}
