package app.xlo.android.presentation.articles.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import app.xlo.android.domain.signatureOf
import app.xlo.android.presentation.common.AuthorUiModel
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import java.text.DateFormat
import java.util.Date

private const val MILLIS_IN_SECOND = 1_000

@Composable
internal fun SecondaryText(text: String) = NovaText(text = text, style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.fg.secondary)

internal fun signatureOf(author: AuthorUiModel): String = signatureOf(author.name, author.handle)

@Composable
internal fun shortDate(seconds: Long): String {
    return DateFormat.getDateInstance(DateFormat.MEDIUM, LocalConfiguration.current.locales[0]).format(Date(seconds * MILLIS_IN_SECOND))
}
