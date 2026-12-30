package app.xlo.android.presentation.linkedPcs.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.compose.XloButton
import app.xlo.android.presentation.common.compose.XloOutlinedButton
import app.xlo.android.presentation.common.compose.XloTopBar
import app.xlo.android.presentation.linkedPcs.LinkedPcUiModel
import app.xlo.android.presentation.linkedPcs.LinkedPcsContract
import app.xlo.android.presentation.linkedPcs.LinkingUiState
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

const val PC_CODE_TAG = "pcCode"
private val CodeShape = RoundedCornerShape(12.dp)

@Composable
fun LinkedPcsScreen(contract: LinkedPcsContract, onBack: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()

    KeepScreenOn()
    DisposableEffect(contract) { onDispose(contract::onCodeClosed) }

    Column(modifier = Modifier.fillMaxSize()) {
        XloTopBar(stringResource(RCommon.string.xlo_pcs), onBack)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(PolkadotTheme.spacings.mediumIncreased),
            verticalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.medium),
        ) {
            Explanation(stringResource(RCommon.string.xlo_pcs_explained))
            Linking(state.linking, contract::onLinkClicked)
            HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
            if (state.pcs.isEmpty()) NovaText(text = stringResource(RCommon.string.xlo_pcs_none), style = PolkadotTheme.typography.body.large)
            state.pcs.forEach { pc -> LinkedPcRow(pc, onUnlink = { contract.onUnlinkClicked(pc.id) }) }
            Explanation(stringResource(RCommon.string.xlo_pcs_rights))
        }
    }
}

/** A computer reaches the phone only while XLo is on the screen. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Linking(linking: LinkingUiState, onLink: () -> Unit) {
    when (linking) {
        LinkingUiState.Closed -> XloButton(stringResource(RCommon.string.xlo_pcs_link), enabled = true, loading = false, onClick = onLink)
        LinkingUiState.NoNetwork -> NovaText(text = stringResource(RCommon.string.xlo_pcs_no_network), style = PolkadotTheme.typography.body.large)
        LinkingUiState.Preparing -> NovaText(text = stringResource(RCommon.string.xlo_pcs_code_loading), style = PolkadotTheme.typography.body.large)
        is LinkingUiState.Code -> {
            NovaText(text = stringResource(RCommon.string.xlo_pcs_code_title), style = PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Bold))
            Code(linking.code)
            Explanation(stringResource(RCommon.string.xlo_pcs_code_explained))
        }
    }
}

@Composable
private fun Code(code: String) {
    val label = stringResource(RCommon.string.xlo_pcs_code_label)

    NovaText(
        modifier = Modifier
            .fillMaxWidth()
            .background(PolkadotTheme.colors.bg.surface.container, CodeShape)
            .padding(vertical = PolkadotTheme.spacings.large)
            .testTag(PC_CODE_TAG)
            .semantics { contentDescription = "$label: ${code.toList().joinToString(" ")}" },
        text = code,
        style = PolkadotTheme.typography.title.large.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun LinkedPcRow(pc: LinkedPcUiModel, onUnlink: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            NovaText(text = pc.name, style = PolkadotTheme.typography.body.large.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            Explanation(stringResource(if (pc.isConnected) RCommon.string.xlo_pcs_connected else RCommon.string.xlo_pcs_not_connected))
        }
        XloOutlinedButton(stringResource(RCommon.string.xlo_pcs_unlink), onUnlink)
    }
}

@Composable
private fun Explanation(text: String) = NovaText(text = text, style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.fg.secondary)
