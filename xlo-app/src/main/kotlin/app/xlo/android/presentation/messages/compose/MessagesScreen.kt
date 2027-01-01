package app.xlo.android.presentation.messages.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.xlo.android.presentation.common.compose.MessageWithButton
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun MessagesScreen(onOpenSayLo: () -> Unit) {
    MessageWithButton(stringResource(RCommon.string.xlo_messages_empty), stringResource(RCommon.string.xlo_open_saylo), onOpenSayLo)
}
