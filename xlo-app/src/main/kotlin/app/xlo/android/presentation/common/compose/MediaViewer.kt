package app.xlo.android.presentation.common.compose

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import io.paritytech.polkadotapp.common.presentation.compose.video.VideoPlayerControlsContainer
import io.paritytech.polkadotapp.common.presentation.compose.video.rememberExoPlayer
import io.paritytech.polkadotapp.common.presentation.compose.video.toDefaultMediaSource
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.Close
import io.paritytech.polkadotapp.design.components.image.NovaAsyncImage
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import kotlinx.collections.immutable.ImmutableList
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import io.paritytech.polkadotapp.common.R as RCommon

const val MEDIA_VIEWER_TAG = "mediaViewer"

@Composable
fun MediaViewer(media: ImmutableList<PostMedia>, startIndex: Int, onClose: () -> Unit) {
    val pager = rememberPagerState(initialPage = startIndex) { media.size }

    BackHandler(onBack = onClose)

    Box(modifier = Modifier.fillMaxSize().background(Color.Black).testTag(MEDIA_VIEWER_TAG)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val item = media[page]
            when (item.type) {
                PostMediaType.Image, PostMediaType.Gif -> PhotoPage(item.uri)

                PostMediaType.Video -> if (page == pager.settledPage) VideoPage(item.uri)
            }
        }
        IconButton(modifier = Modifier.statusBarsPadding().padding(PolkadotTheme.spacings.small), onClick = onClose) {
            NovaIcon(
                imageVector = NovaIcons.Close,
                contentDescription = stringResource(RCommon.string.xlo_close),
                tint = PolkadotTheme.colors.fg.staticWhite,
            )
        }
    }
}

@Composable
private fun PhotoPage(uri: String) {
    val zoom = rememberZoomableState()
    var photoSize by remember(uri) { mutableStateOf<Size?>(null) }

    LaunchedEffect(photoSize) {
        photoSize?.let { zoom.setContentLocation(ZoomableContentLocation.scaledToFitAndCenterAligned(it)) }
    }

    NovaAsyncImage(
        modifier = Modifier.fillMaxSize().zoomable(zoom),
        model = uri,
        contentDescription = stringResource(RCommon.string.xlo_photo),
        contentScale = ContentScale.Fit,
        onSuccess = { photoSize = it.painter.intrinsicSize },
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(uri: String) {
    val context = LocalContext.current
    val source = remember(uri) { uri.toUri().toDefaultMediaSource(context) }
    val player = rememberExoPlayer(source)

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.pause() }

    VideoPlayerControlsContainer(
        player = player,
        modifier = Modifier.fillMaxSize(),
        controlsInsets = WindowInsets.navigationBars,
    ) {
        ContentFrame(modifier = Modifier.fillMaxSize(), player = player, contentScale = ContentScale.Fit)
    }
}
