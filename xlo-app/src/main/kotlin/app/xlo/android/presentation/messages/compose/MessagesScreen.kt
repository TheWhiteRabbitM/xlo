package app.xlo.android.presentation.messages.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import app.xlo.android.presentation.common.compose.XloButton
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun MessagesScreen(onOpenSayLo: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(PolkadotTheme.spacings.large),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NovaText(
            text = stringResource(RCommon.string.xlo_messages_empty),
            style = PolkadotTheme.typography.body.large,
            color = PolkadotTheme.colors.fg.secondary,
            textAlign = TextAlign.Center,
        )
        VerticalSpacer { large }
        XloButton(stringResource(RCommon.string.xlo_open_saylo), enabled = true, loading = false, onOpenSayLo)
    }
}
