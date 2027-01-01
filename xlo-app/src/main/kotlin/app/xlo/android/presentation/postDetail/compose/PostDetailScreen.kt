package app.xlo.android.presentation.postDetail.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.compose.EmptyTab
import app.xlo.android.presentation.common.compose.OwnAvatar
import app.xlo.android.presentation.common.compose.PostActions
import app.xlo.android.presentation.common.compose.PostBody
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.PostItem
import app.xlo.android.presentation.common.compose.PostMenuButton
import app.xlo.android.presentation.common.compose.ReplyingTo
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.XloTopBar
import app.xlo.android.presentation.common.compose.silent
import app.xlo.android.presentation.postDetail.PostDetailContract
import app.xlo.android.presentation.postDetail.PostDetailUiState
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.error.DefaultErrorState
import io.paritytech.polkadotapp.design.components.progress.LoadingScreenState
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun PostDetailScreen(contract: PostDetailContract, callbacks: PostCallbacks, onBack: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()
    val me by contract.me.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        XloTopBar(stringResource(RCommon.string.xlo_post_title), onBack)
        when (val current = state) {
            is LoadingState.Loading -> LoadingScreenState()
            is LoadingState.Error -> DefaultErrorState(stringResource(RCommon.string.xlo_posts_error))
            is LoadingState.Loaded -> when (val detail = current.data) {
                PostDetailUiState.Gone -> EmptyTab(XloIcons.Reply, stringResource(RCommon.string.xlo_post_gone))
                is PostDetailUiState.Available -> PostWithRepliesContent(me, detail, callbacks)
            }
        }
    }
}

@Composable
private fun ColumnScope.PostWithRepliesContent(me: AuthorUiModel?, state: PostDetailUiState.Available, callbacks: PostCallbacks) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = state.parents.size)

    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), state = list) {
        items(state.parents, key = { it.ref.id.value }) { PostItem(it, callbacks, isFollowedByNext = true) }
        item(key = state.post.ref.id.value) { FocusedPost(state.post, callbacks) }
        itemsIndexed(state.thread, key = { _, post -> post.ref.id.value }) { index, post ->
            PostItem(post, callbacks, isFollowedByNext = index < state.thread.lastIndex)
        }
        items(state.replies, key = { it.ref.id.value }) { PostItem(it, callbacks) }
    }
    ReplyBar(me) { callbacks.onReply(state.post) }
}

@Composable
private fun FocusedPost(post: PostUiModel, callbacks: PostCallbacks) {
    Column(modifier = Modifier.padding(horizontal = PolkadotTheme.spacings.mediumIncreased)) {
        VerticalSpacer { medium }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { callbacks.onAuthorClick(post.author.account) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PolkadotAvatar(model = post.author.avatar, modifier = Modifier.size(40.dp).silent())
            HorizontalSpacer { small }
            Column(modifier = Modifier.weight(1f)) {
                NovaText(text = post.author.name, style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                NovaText(
                    text = post.author.handle,
                    style = PolkadotTheme.typography.body.medium,
                    color = PolkadotTheme.colors.fg.secondary,
                    maxLines = 1,
                )
            }
            PostMenuButton(post, callbacks)
        }
        VerticalSpacer { medium }
        if (post.replyToHandle != null) ReplyingTo(post.replyToHandle)
        PostBody(post, PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Normal), callbacks)
        VerticalSpacer { medium }
        NovaText(text = fullDate(post, LocalConfiguration.current.locales[0]), style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.fg.secondary)
        VerticalSpacer { medium }
        HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
        PostActions(post, callbacks)
    }
    HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
}

@Composable
private fun ReplyBar(me: AuthorUiModel?, onClick: () -> Unit) {
    HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OwnAvatar(me, Modifier.size(32.dp).silent())
        HorizontalSpacer { small }
        NovaText(
            text = stringResource(RCommon.string.xlo_reply_placeholder),
            style = PolkadotTheme.typography.body.large,
            color = PolkadotTheme.colors.fg.secondary,
        )
    }
}

private fun fullDate(post: PostUiModel, locale: Locale): String {
    val date = Date(post.createdAtSeconds * 1000)
    val time = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(date)
    val day = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(date)

    return "$time · $day"
}
