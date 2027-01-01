package app.xlo.android.presentation.common.compose

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.ArrowLeft
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun XloTopBar(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.statusBarsPadding().fillMaxWidth().height(53.dp).padding(horizontal = PolkadotTheme.spacings.tiny),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            NovaIcon(
                modifier = Modifier.size(22.dp),
                imageVector = NovaIcons.ArrowLeft,
                contentDescription = stringResource(RCommon.string.xlo_back),
            )
        }
        HorizontalSpacer { medium }
        NovaText(modifier = Modifier.weight(1f), text = title, style = PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Bold))
        action()
    }
}
