package app.xlo.android.presentation.common.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.xlo.android.presentation.common.PublishStatus
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun PublishError(modifier: Modifier, error: PublishStatus.Failed) {
    Column(modifier = modifier) {
        NovaText(text = stringResource(error.message), style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.fg.error)
        if (error.detail != null) {
            SelectionContainer {
                NovaText(
                    text = stringResource(RCommon.string.xlo_error_detail, error.detail),
                    style = PolkadotTheme.typography.body.small,
                    color = PolkadotTheme.colors.fg.secondary,
                )
            }
        }
    }
}

/** Says by how much a text is too long, so that nothing pasted disappears without a word. */
@Composable
fun ExcessChars(count: Int) {
    NovaText(
        text = pluralStringResource(RCommon.plurals.xlo_excess_chars, count, count),
        style = PolkadotTheme.typography.body.medium,
        color = PolkadotTheme.colors.fg.error,
    )
}
