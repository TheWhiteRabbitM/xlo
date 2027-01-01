package app.xlo.android.presentation.common.compose

import android.icu.text.CompactDecimalFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.domain.TextLink
import app.xlo.android.domain.articles.firstArticleLink
import app.xlo.android.domain.articles.withoutFinal
import app.xlo.android.presentation.articles.ArticleCardsContract
import app.xlo.android.presentation.articles.compose.ArticleCard
import app.xlo.android.presentation.common.PostReasonUiModel
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.photoExpiry.PhotoExpiryContract
import app.xlo.android.presentation.photoExpiry.compose.PhotoExpiryWarning
import app.xlo.android.presentation.savedPosts.compose.SavedPostNotice
import app.xlo.android.presentation.savedPosts.SavedPostsContract
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.ImmutableList
import java.text.NumberFormat
import java.util.Locale
import io.paritytech.polkadotapp.common.R as RCommon

private const val SECONDS_IN_MINUTE = 60
private const val SECONDS_IN_HOUR = 3600
private const val SECONDS_IN_DAY = 86400
private const val FIRST_COMPACT_COUNT = 10_000

private val AvatarSize = 40.dp

@Immutable
class PostCallbacks(
    val onOpen: (PostRef) -> Unit,
    val onAuthorClick: (AccountId) -> Unit,
    val onReply: (PostUiModel) -> Unit,
    val onShare: (PostUiModel) -> Unit,
    val onLike: (PostUiModel) -> Unit,
    val onBookmark: (PostUiModel) -> Unit,
    val onSend: (PostUiModel) -> Unit,
    val onMenu: (PostUiModel) -> Unit,
    val onMediaClick: (ImmutableList<PostMedia>, Int) -> Unit,
    val onLinkClick: (TextLink) -> Unit,
    val articles: ArticleCardsContract,
    val photoExpiry: PhotoExpiryContract,
    val savedPosts: SavedPostsContract,
)

@Composable
fun PostItem(post: PostUiModel, callbacks: PostCallbacks, isFollowedByNext: Boolean = false) {
    Column(modifier = Modifier.clickable { callbacks.onOpen(post.ref) }) {
        if (post.reason != null) Reason(post.reason)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = PolkadotTheme.spacings.mediumIncreased, end = PolkadotTheme.spacings.mediumIncreased, top = PolkadotTheme.spacings.medium)
                .then(if (isFollowedByNext) Modifier.threadLine(AvatarSize, PolkadotTheme.colors.stroke.primary) else Modifier)
        ) {
            PolkadotAvatar(
                model = post.author.avatar,
                modifier = Modifier.size(AvatarSize).described(stringResource(RCommon.string.xlo_avatar, post.author.name)),
                onClick = { callbacks.onAuthorClick(post.author.account) },
            )
            HorizontalSpacer { small }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PostHeader(modifier = Modifier.weight(1f), post = post)
                    PostMenuButton(post, callbacks)
                }
                if (post.replyToHandle != null) ReplyingTo(post.replyToHandle)
                PostBody(post, PolkadotTheme.typography.body.large, callbacks)
                PostActions(post, callbacks)
                if (post.hasThread && !isFollowedByNext) {
                    NovaText(
                        modifier = Modifier.padding(bottom = PolkadotTheme.spacings.medium),
                        text = stringResource(RCommon.string.xlo_thread_show),
                        style = PolkadotTheme.typography.body.large,
                        color = PolkadotTheme.colors.bg.accent,
                    )
                }
            }
        }
        if (!isFollowedByNext) HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
    }
}

/** The line that ties a post to the next one of the thread, from under its avatar down to the next avatar. */
fun Modifier.threadLine(avatarSize: Dp, color: Color): Modifier = drawBehind {
    val x = avatarSize.toPx() / 2
    drawLine(color, start = Offset(x, avatarSize.toPx() + 4.dp.toPx()), end = Offset(x, size.height + 8.dp.toPx()), strokeWidth = 2.dp.toPx())
}

@Composable
fun PostBody(post: PostUiModel, style: TextStyle, callbacks: PostCallbacks) {
    val link = remember(post.text) { post.text.firstArticleLink() }
    val cards by callbacks.articles.cards.collectAsStateWithLifecycle()
    val card = link?.let { cards[it.id] }
    val photosLeaving by callbacks.photoExpiry.warnings.collectAsStateWithLifecycle()
    val savedPosts by callbacks.savedPosts.state.collectAsStateWithLifecycle()
    val text = if (link != null && card != null) post.text.withoutFinal(link) else post.text

    if (link != null) {
        LaunchedEffect(link.id, post.isMediaCovered) { callbacks.articles.onLinkShown(link.id, isDownloadAllowed = !post.isMediaCovered) }
    }
    if (text.isNotEmpty()) PostText(text, style, callbacks.onLinkClick)
    PostMediaOrCover(post.ref, post.media, post.isMediaCovered, callbacks.onMediaClick)
    photosLeaving[post.ref]?.let { PhotoExpiryWarning(it) }
    if (link != null && card != null) {
        ArticleCard(card, post.isMediaCovered, onClick = { callbacks.onLinkClick(TextLink.Web(link.range, link.id.link)) })
    }
    if (post.quote != null) QuotedPost(Modifier.clickable { callbacks.onOpen(post.quote.ref) }, post.quote, callbacks.onMediaClick)
    if (post.ref in savedPosts.posts) SavedPostNotice(savedPosts, callbacks.savedPosts::onPublishAgainClicked)
}

@Composable
private fun Reason(reason: PostReasonUiModel) {
    Row(
        modifier = Modifier.padding(start = 40.dp, end = PolkadotTheme.spacings.mediumIncreased, top = PolkadotTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NovaIcon(modifier = Modifier.size(16.dp), imageVector = reason.icon(), tint = PolkadotTheme.colors.fg.secondary)
        HorizontalSpacer { small }
        NovaText(
            text = reason.text(),
            style = PolkadotTheme.typography.body.small.copy(fontWeight = FontWeight.Bold),
            color = PolkadotTheme.colors.fg.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun PostReasonUiModel.icon(): ImageVector = when (this) {
    PostReasonUiModel.SharedByMe, is PostReasonUiModel.SharedBy -> XloIcons.Repost
    is PostReasonUiModel.QuotedBy -> XloIcons.Quote
    is PostReasonUiModel.RepliedBy -> XloIcons.Reply
    is PostReasonUiModel.LikedBy, PostReasonUiModel.KnownAuthor -> XloIcons.HeartFilled
    is PostReasonUiModel.People -> XloIcons.Person
    PostReasonUiModel.NewVoice -> XloIcons.Star
}

@Composable
private fun PostReasonUiModel.text(): String = when (this) {
    PostReasonUiModel.SharedByMe -> stringResource(RCommon.string.xlo_shared_by_you)
    is PostReasonUiModel.SharedBy -> stringResource(RCommon.string.xlo_shared_by, name)
    is PostReasonUiModel.QuotedBy -> stringResource(RCommon.string.xlo_reason_quoted, name)
    is PostReasonUiModel.RepliedBy -> stringResource(RCommon.string.xlo_reason_replied, name)
    is PostReasonUiModel.LikedBy -> stringResource(RCommon.string.xlo_reason_liked, name)
    is PostReasonUiModel.People -> pluralStringResource(RCommon.plurals.xlo_reason_people, count, count)
    PostReasonUiModel.KnownAuthor -> stringResource(RCommon.string.xlo_reason_known_author)
    PostReasonUiModel.NewVoice -> stringResource(RCommon.string.xlo_reason_new_voice)
}

@Composable
fun PostMenuButton(post: PostUiModel, callbacks: PostCallbacks) {
    val label = stringResource(RCommon.string.xlo_post_menu)
    Box(
        modifier = Modifier
            .reservingOnly(width = 36.dp, height = 20.dp)
            .size(48.dp)
            .clip(PolkadotTheme.shapes.full)
            .clickable(role = Role.Button, onClick = { callbacks.onMenu(post) }),
        contentAlignment = Alignment.Center,
    ) {
        NovaIcon(modifier = Modifier.size(20.dp), imageVector = XloIcons.More, contentDescription = label, tint = PolkadotTheme.colors.fg.secondary)
    }
}

@Composable
fun ReplyingTo(handle: String) {
    NovaText(
        text = stringResource(RCommon.string.xlo_replying_to, handle),
        style = PolkadotTheme.typography.body.medium,
        color = PolkadotTheme.colors.fg.secondary,
        maxLines = 1,
    )
}

@Composable
private fun PostHeader(modifier: Modifier, post: PostUiModel) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        NovaText(
            modifier = Modifier.weight(1f, fill = false),
            text = post.author.name,
            style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        HorizontalSpacer { extraSmall }
        NovaText(
            text = "${post.author.handle} · ${relativeTime(post.createdAtSeconds)}",
            style = PolkadotTheme.typography.body.large,
            color = PolkadotTheme.colors.fg.secondary,
            maxLines = 1,
        )
    }
}

@Composable
fun PostActions(post: PostUiModel, callbacks: PostCallbacks) {
    val idle = PolkadotTheme.colors.fg.secondary

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        PostAction(XloIcons.Reply, stringResource(RCommon.string.xlo_reply), idle, post.replyCount, isOn = null) { callbacks.onReply(post) }
        PostAction(
            icon = XloIcons.Repost,
            label = stringResource(RCommon.string.xlo_share),
            tint = if (post.isShared) PolkadotTheme.colors.bg.accent else idle,
            count = post.shareCount,
            isOn = post.isShared,
        ) { callbacks.onShare(post) }
        PostAction(
            icon = if (post.isLiked) XloIcons.HeartFilled else XloIcons.Heart,
            label = stringResource(RCommon.string.xlo_like),
            tint = if (post.isLiked) PolkadotTheme.colors.fg.error else idle,
            count = post.likeCount,
            isOn = post.isLiked,
        ) { callbacks.onLike(post) }
        PostAction(
            icon = if (post.isBookmarked) XloIcons.BookmarkFilled else XloIcons.Bookmark,
            label = stringResource(RCommon.string.xlo_bookmark),
            tint = if (post.isBookmarked) PolkadotTheme.colors.bg.accent else idle,
            count = 0,
            isOn = post.isBookmarked,
        ) { callbacks.onBookmark(post) }
        PostAction(XloIcons.Share, stringResource(RCommon.string.xlo_send_to_app), idle, count = 0, isOn = null) { callbacks.onSend(post) }
    }
}

@Composable
private fun PostAction(icon: ImageVector, label: String, tint: Color, count: Int, isOn: Boolean?, onClick: () -> Unit) {
    val state = isOn?.let { stringResource(if (it) RCommon.string.xlo_state_on else RCommon.string.xlo_state_off) }

    Row(
        modifier = Modifier
            .semantics { if (state != null) stateDescription = state }
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .padding(vertical = PolkadotTheme.spacings.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NovaIcon(modifier = Modifier.size(18.dp), imageVector = icon, contentDescription = label, tint = tint)
        if (count > 0) {
            HorizontalSpacer { extraSmall }
            NovaText(text = compactCount(count, LocalConfiguration.current.locales[0]), style = PolkadotTheme.typography.body.small, color = tint, maxLines = 1)
        }
    }
}

private fun compactCount(count: Int, locale: Locale): String {
    return if (count < FIRST_COMPACT_COUNT) {
        NumberFormat.getIntegerInstance(locale).format(count)
    } else {
        CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).format(count)
    }
}

@Composable
fun relativeTime(createdAtSeconds: Long): String {
    val elapsed = (System.currentTimeMillis() / 1000 - createdAtSeconds).toInt()

    return when {
        elapsed < SECONDS_IN_MINUTE -> stringResource(RCommon.string.xlo_time_now)
        elapsed < SECONDS_IN_HOUR -> stringResource(RCommon.string.xlo_time_minutes, elapsed / SECONDS_IN_MINUTE)
        elapsed < SECONDS_IN_DAY -> stringResource(RCommon.string.xlo_time_hours, elapsed / SECONDS_IN_HOUR)
        else -> stringResource(RCommon.string.xlo_time_days, elapsed / SECONDS_IN_DAY)
    }
}
