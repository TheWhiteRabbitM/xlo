package app.xlo.android.presentation.common.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.image.NovaAsyncImage
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

/** Without the photo, or while it cannot be read, the color shows. A covered photo is not even downloaded before a tap. */
@Composable
fun ProfileBanner(modifier: Modifier, cover: Int, photo: String?, isPhotoCovered: Boolean) {
    var isUncovered by rememberSaveable(photo) { mutableStateOf(false) }

    Box(modifier = modifier.background(profileCover(cover)), contentAlignment = Alignment.Center) {
        when {
            photo == null -> Unit
            isPhotoCovered && !isUncovered -> NovaText(
                modifier = Modifier.fillMaxSize().clickable { isUncovered = true }.wrapContentHeight().padding(horizontal = 56.dp),
                text = stringResource(RCommon.string.xlo_media_covered),
                style = PolkadotTheme.typography.body.medium,
                color = PolkadotTheme.colors.fg.staticWhite,
                textAlign = TextAlign.Center,
            )
            else -> NovaAsyncImage(modifier = Modifier.matchParentSize(), model = photo, contentDescription = null, contentScale = ContentScale.Crop)
        }
    }
}

/** The covers a profile can choose from: only the number travels with the profile. */
@Composable
fun profileCover(cover: Int): Brush = when (cover) {
    1 -> Brush.linearGradient(listOf(Color(0xFF134E5E), Color(0xFF71B280)))
    2 -> Brush.linearGradient(listOf(Color(0xFFB24592), Color(0xFFF15F79)))
    3 -> Brush.linearGradient(listOf(Color(0xFFE65C00), Color(0xFFF9D423)))
    4 -> Brush.linearGradient(listOf(Color(0xFF41295A), Color(0xFF8E54E9)))
    5 -> Brush.linearGradient(listOf(Color(0xFF232526), Color(0xFF5C6670)))
    else -> Brush.linearGradient(listOf(PolkadotTheme.colors.bg.surface.nested, PolkadotTheme.colors.bg.accent))
}
