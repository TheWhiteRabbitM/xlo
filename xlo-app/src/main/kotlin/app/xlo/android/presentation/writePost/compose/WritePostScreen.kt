package app.xlo.android.presentation.writePost.compose

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.domain.articles.firstArticleLink
import app.xlo.android.presentation.articles.ArticleCardsContract
import app.xlo.android.presentation.articles.compose.ArticleCard
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.QuotedPostUiModel
import app.xlo.android.presentation.common.compose.AskSayLoEffect
import app.xlo.android.presentation.common.compose.ExcessChars
import app.xlo.android.presentation.common.compose.MediaTile
import app.xlo.android.presentation.common.compose.OwnAvatar
import app.xlo.android.presentation.common.compose.PublishError
import app.xlo.android.presentation.common.compose.QuotedPost
import app.xlo.android.presentation.common.compose.ReplyingTo
import app.xlo.android.presentation.common.compose.XloButton
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.XloOverlayButton
import app.xlo.android.presentation.common.compose.silent
import app.xlo.android.presentation.common.compose.threadLine
import app.xlo.android.presentation.writePost.ThreadPostUiState
import app.xlo.android.presentation.writePost.WritePostContract
import app.xlo.android.presentation.writePost.WritePostUiState
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.Close
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.components.text.PolkadotInputField
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.design.utils.collectAsEffect
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_MEDIA
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import kotlinx.collections.immutable.ImmutableList
import io.paritytech.polkadotapp.common.R as RCommon

const val WRITE_POST_FIELD_TAG = "writePostField"

private const val GIF_MIME_TYPE = "image/gif"

private val PickedMediaShape = RoundedCornerShape(16.dp)
private val AvatarSize = 40.dp

@Composable
fun WritePostScreen(contract: WritePostContract, articles: ArticleCardsContract, onClose: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()
    val me by contract.me.collectAsStateWithLifecycle()
    val leavingPosts by contract.leavingPosts.collectAsStateWithLifecycle()
    val quote by contract.quote.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia(MAX_POST_MEDIA)) { uris ->
        contract.onMediaPicked(uris.map { it.toString() })
    }

    DisposableEffect(contract) {
        contract.onVisibilityChanged(isVisible = true)
        onDispose { contract.onVisibilityChanged(isVisible = false) }
    }
    contract.published.collectAsEffect { _, _ -> onClose() }
    AskSayLoEffect(contract.publishing)

    WritePostScreenInternal(
        me = me,
        replyToHandle = contract.replyToHandle,
        quote = quote,
        state = state,
        leavingPosts = leavingPosts,
        articles = articles,
        callbacks = remember(contract) {
            WritePostCallbacks(
                onFocus = contract::onPostFocused,
                onTextChange = contract::onTextChanged,
                onRemovePost = contract::onPostRemoved,
                onRemoveMedia = contract::onMediaRemoved,
            )
        },
        onAddPost = contract::onPostAdded,
        onAddPhoto = { if (state.acceptsMedia) picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) else contract.onMediaUnavailable() },
        onAddGif = {
            if (state.acceptsMedia) picker.launch(PickVisualMediaRequest(PickVisualMedia.SingleMimeType(GIF_MIME_TYPE))) else contract.onMediaUnavailable()
        },
        onPublish = contract::onPublishClicked,
        onClose = onClose,
    )
}

@Immutable
private class WritePostCallbacks(
    val onFocus: (Int) -> Unit,
    val onTextChange: (Int, String) -> Unit,
    val onRemovePost: (Int) -> Unit,
    val onRemoveMedia: (Int, Int) -> Unit,
)

@Composable
private fun WritePostScreenInternal(
    me: AuthorUiModel?,
    replyToHandle: String?,
    quote: QuotedPostUiModel?,
    state: WritePostUiState,
    leavingPosts: Int,
    articles: ArticleCardsContract,
    callbacks: WritePostCallbacks,
    onAddPost: () -> Unit,
    onAddPhoto: () -> Unit,
    onAddGif: () -> Unit,
    onPublish: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        WritePostBar(state, isReply = replyToHandle != null, onPublish, onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(PolkadotTheme.spacings.mediumIncreased)
        ) {
            state.posts.forEachIndexed { index, post ->
                key(post.key) {
                    ThreadPost(me, replyToHandle.takeIf { index == 0 }, quote.takeIf { index == 0 }, post, index, isLast = index == state.posts.lastIndex, isThread = state.isThread, articles, callbacks)
                }
            }
        }
        WritePostStatus(state, leavingPosts)
        WritePostFooter(state, onAddPost, onAddPhoto, onAddGif)
    }
}

@Composable
private fun ThreadPost(
    me: AuthorUiModel?,
    replyToHandle: String?,
    quote: QuotedPostUiModel?,
    post: ThreadPostUiState,
    index: Int,
    isLast: Boolean,
    isThread: Boolean,
    articles: ArticleCardsContract,
    callbacks: WritePostCallbacks,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }

    Row(modifier = Modifier.fillMaxWidth().then(if (isLast) Modifier else Modifier.threadLine(AvatarSize, PolkadotTheme.colors.stroke.primary))) {
        OwnAvatar(me, Modifier.size(AvatarSize).silent())
        HorizontalSpacer { medium }
        Column(modifier = Modifier.weight(1f).padding(bottom = PolkadotTheme.spacings.medium)) {
            if (replyToHandle != null) ReplyingTo(replyToHandle)
            PolkadotInputField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = PolkadotTheme.spacings.small)
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (it.isFocused) callbacks.onFocus(index) }
                    .testTag(WRITE_POST_FIELD_TAG),
                value = post.text,
                onValueChange = { callbacks.onTextChange(index, it) },
                singleLine = false,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                placeholder = { NovaText(stringResource(placeholderFor(index, isReply = replyToHandle != null, isQuote = quote != null))) },
            )
            LinkedArticlePreview(post.text, articles)
            PickedMedia(post.media, onRemove = { callbacks.onRemoveMedia(index, it) })
            if (quote != null) QuotedPost(Modifier, quote, onMediaClick = { _, _ -> })
        }
        if (isThread) {
            IconButton(modifier = Modifier.size(32.dp), onClick = { callbacks.onRemovePost(index) }) {
                NovaIcon(
                    modifier = Modifier.size(16.dp),
                    imageVector = NovaIcons.Close,
                    contentDescription = stringResource(RCommon.string.xlo_thread_remove_post),
                    tint = PolkadotTheme.colors.fg.secondary,
                )
            }
        }
    }
}

/** What the readers will see in place of the link. */
@Composable
private fun LinkedArticlePreview(text: String, articles: ArticleCardsContract) {
    val id = remember(text) { text.firstArticleLink()?.id }
    val cards by articles.cards.collectAsStateWithLifecycle()

    if (id != null) {
        LaunchedEffect(id) { articles.onLinkShown(id, isDownloadAllowed = true) }
        cards[id]?.let { ArticleCard(it, isPictureCovered = false, onClick = {}) }
    }
}

@StringRes
private fun placeholderFor(index: Int, isReply: Boolean, isQuote: Boolean): Int = when {
    index > 0 -> RCommon.string.xlo_thread_placeholder
    isReply -> RCommon.string.xlo_reply_placeholder
    isQuote -> RCommon.string.xlo_quote_placeholder
    else -> RCommon.string.xlo_write_placeholder
}

@Composable
private fun PickedMedia(media: ImmutableList<PostMedia>, onRemove: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.small)) {
        media.forEachIndexed { index, item ->
            Box(modifier = Modifier.weight(1f, fill = false).widthIn(max = 160.dp).aspectRatio(1f).clip(PickedMediaShape)) {
                MediaTile(modifier = Modifier.fillMaxSize(), media = item, onClick = {})
                XloOverlayButton(
                    modifier = Modifier.align(Alignment.TopEnd).padding(PolkadotTheme.spacings.extraSmall),
                    size = 28.dp,
                    icon = NovaIcons.Close,
                    label = stringResource(RCommon.string.xlo_remove_media),
                    onClick = { onRemove(index) },
                )
            }
        }
    }
}

@Composable
private fun WritePostBar(state: WritePostUiState, isReply: Boolean, onPublish: () -> Unit, onClose: () -> Unit) {
    val action = when {
        state.isThread -> RCommon.string.xlo_thread_publish
        isReply -> RCommon.string.xlo_reply
        else -> RCommon.string.xlo_write_publish
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(53.dp)
            .padding(start = PolkadotTheme.spacings.tiny, end = PolkadotTheme.spacings.mediumIncreased),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            NovaIcon(imageVector = NovaIcons.Close, contentDescription = stringResource(RCommon.string.xlo_close))
        }
        XloButton(
            text = stringResource(action),
            enabled = state.canPublish,
            loading = state.status == PublishStatus.Publishing,
            onClick = onPublish,
        )
    }
}

@Composable
private fun WritePostStatus(state: WritePostUiState, leavingPosts: Int) {
    val status = state.status
    val message = when {
        state.isPreparingMedia -> RCommon.string.xlo_media_preparing
        state.isUploading -> RCommon.string.xlo_media_uploading
        state.posts.any { it.media.isNotEmpty() } -> RCommon.string.xlo_media_public_notice
        else -> RCommon.string.xlo_write_public_notice
    }

    val modifier = Modifier.padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.medium)

    val excess = state.posts.sumOf { it.excessChars }

    Column(modifier = modifier) {
        when {
            status is PublishStatus.Failed -> PublishError(Modifier, status)
            excess > 0 -> ExcessChars(excess)
            else -> NovaText(text = stringResource(message), style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.bg.accent)
        }
        if (leavingPosts > 0) {
            NovaText(
                modifier = Modifier.padding(top = PolkadotTheme.spacings.small),
                text = pluralStringResource(RCommon.plurals.xlo_write_leaving, leavingPosts, leavingPosts),
                style = PolkadotTheme.typography.body.medium,
            )
        }
    }
}

@Composable
private fun WritePostFooter(state: WritePostUiState, onAddPost: () -> Unit, onAddPhoto: () -> Unit, onAddGif: () -> Unit) {
    val length = state.focusedPost.text.length
    val remaining = stringResource(RCommon.string.xlo_write_remaining, MAX_POST_CHARS - length)

    HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = PolkadotTheme.spacings.tiny),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FooterButton(XloIcons.Photo, stringResource(RCommon.string.xlo_add_photo), state.canAddMedia, onAddPhoto)
        FooterButton(XloIcons.Gif, stringResource(RCommon.string.xlo_add_gif), state.canAddMedia, onAddGif)
        Box(modifier = Modifier.weight(1f))
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp).semantics { contentDescription = remaining },
            progress = { (length / MAX_POST_CHARS.toFloat()).coerceAtMost(1f) },
            color = if (length > MAX_POST_CHARS) PolkadotTheme.colors.fg.error else PolkadotTheme.colors.bg.accent,
            trackColor = PolkadotTheme.colors.stroke.primary,
            strokeWidth = 2.dp,
        )
        HorizontalSpacer { small }
        FooterButton(XloIcons.AddPost, stringResource(RCommon.string.xlo_thread_add_post), state.canAddPost, onAddPost)
    }
}

@Composable
private fun FooterButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(enabled = enabled, onClick = onClick) {
        NovaIcon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) PolkadotTheme.colors.bg.accent else PolkadotTheme.colors.fg.disabled,
        )
    }
}
