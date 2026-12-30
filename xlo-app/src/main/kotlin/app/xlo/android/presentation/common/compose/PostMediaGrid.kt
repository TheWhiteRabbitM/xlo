package app.xlo.android.presentation.common.compose

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.VideoPlay
import io.paritytech.polkadotapp.design.components.image.NovaAsyncImage
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.ImmutableList
import io.paritytech.polkadotapp.common.R as RCommon

private val MediaShape = RoundedCornerShape(16.dp)
private val MediaGap = 2.dp

/** The images of a post, covered until a tap when they come from somebody the user does not follow, or always if the user wants so. */
@Composable
fun PostMediaOrCover(post: PostRef, media: ImmutableList<PostMedia>, isCovered: Boolean, onMediaClick: (ImmutableList<PostMedia>, Int) -> Unit) {
    var isUncovered by rememberSaveable(post.id.value) { mutableStateOf(false) }

    when {
        media.isEmpty() -> Unit
        isCovered && !isUncovered -> CoveredMedia(onClick = { isUncovered = true })
        else -> PostMediaGrid(media, onClick = { onMediaClick(media, it) })
    }
}

@Composable
private fun PostMediaGrid(media: ImmutableList<PostMedia>, onClick: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .padding(top = PolkadotTheme.spacings.small)
            .fillMaxWidth()
            .aspectRatio(media.singleOrNull()?.shownRatio() ?: (16 / 9f))
            .clip(MediaShape)
            .border(0.5.dp, PolkadotTheme.colors.stroke.primary, MediaShape),
        horizontalArrangement = Arrangement.spacedBy(MediaGap),
    ) {
        columnsFor(media.size).forEach { column ->
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MediaGap)) {
                column.forEach { index ->
                    MediaTile(modifier = Modifier.weight(1f).fillMaxWidth(), media = media[index], onClick = { onClick(index) })
                }
            }
        }
    }
}

/** Stands for images that nothing has downloaded yet: only a tap does. */
@Composable
private fun CoveredMedia(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(top = PolkadotTheme.spacings.small)
            .fillMaxWidth()
            .aspectRatio(16 / 9f)
            .clip(MediaShape)
            .background(PolkadotTheme.colors.bg.surface.container)
            .clickable(onClick = onClick)
            .padding(PolkadotTheme.spacings.large),
        contentAlignment = Alignment.Center,
    ) {
        NovaText(
            text = stringResource(RCommon.string.xlo_media_covered),
            style = PolkadotTheme.typography.body.medium,
            color = PolkadotTheme.colors.fg.secondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun MediaTile(modifier: Modifier, media: PostMedia, onClick: () -> Unit) {
    val isVideo = media.type == PostMediaType.Video
    var state by remember(media.uri) { mutableStateOf(MediaState.Loading) }

    Box(modifier = modifier) {
        NovaAsyncImage(
            modifier = Modifier.fillMaxSize().background(PolkadotTheme.colors.bg.surface.container).clickable(onClick = onClick),
            model = media.uri,
            contentDescription = stringResource(labelOf(media.type)),
            contentScale = ContentScale.Crop,
            onSuccess = { state = MediaState.Shown },
            onError = { state = MediaState.Gone },
        )
        if (state == MediaState.Gone) {
            NovaText(
                modifier = Modifier.align(Alignment.Center).padding(PolkadotTheme.spacings.medium),
                text = stringResource(RCommon.string.xlo_media_gone),
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.fg.secondary,
                textAlign = TextAlign.Center,
            )
        }
        if (media.type == PostMediaType.Gif && state == MediaState.Shown) {
            NovaText(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(PolkadotTheme.spacings.small)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(horizontal = PolkadotTheme.spacings.extraSmall),
                text = stringResource(RCommon.string.xlo_gif),
                style = PolkadotTheme.typography.body.small.copy(fontWeight = FontWeight.Bold),
                color = PolkadotTheme.colors.fg.staticWhite,
            )
        }
        if (isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .background(PolkadotTheme.colors.bg.accent, PolkadotTheme.shapes.full),
                contentAlignment = Alignment.Center,
            ) {
                NovaIcon(
                    modifier = Modifier.size(24.dp),
                    imageVector = NovaIcons.VideoPlay,
                    tint = PolkadotTheme.colors.fg.staticWhite,
                )
            }
        }
    }
}

private enum class MediaState { Loading, Shown, Gone }

@StringRes
private fun labelOf(type: PostMediaType): Int = when (type) {
    PostMediaType.Image -> RCommon.string.xlo_photo
    PostMediaType.Gif -> RCommon.string.xlo_gif
    PostMediaType.Video -> RCommon.string.xlo_video
}

// A very tall photo would push the next posts off the screen.
private fun PostMedia.shownRatio(): Float = (width / height.toFloat()).coerceIn(3 / 4f, 2f)

private fun columnsFor(count: Int): List<List<Int>> = when (count) {
    1 -> listOf(listOf(0))
    2 -> listOf(listOf(0), listOf(1))
    3 -> listOf(listOf(0), listOf(1, 2))
    else -> listOf(listOf(0, 2), listOf(1, 3))
}
