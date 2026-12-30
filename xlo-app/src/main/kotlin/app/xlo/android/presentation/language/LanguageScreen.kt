package app.xlo.android.presentation.language

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.XloTopBar
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import java.util.Locale
import io.paritytech.polkadotapp.common.R as RCommon

// Keep in step with xml/locales_config.
private val LANGUAGES = listOf("it", "en", "es", "fr", "de").map(Locale::forLanguageTag)

@Composable
fun LanguageScreen(onBack: () -> Unit) {
    val chosen = AppCompatDelegate.getApplicationLocales()[0]?.language

    Column(modifier = Modifier.fillMaxSize()) {
        XloTopBar(stringResource(RCommon.string.xlo_language), onBack)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            LanguageRow(stringResource(RCommon.string.xlo_language_system), isChosen = chosen == null) { choose(LocaleListCompat.getEmptyLocaleList()) }
            LANGUAGES.forEach { language ->
                LanguageRow(language.ownName(), isChosen = chosen == language.language) { choose(LocaleListCompat.create(language)) }
            }
        }
    }
}

@Composable
private fun LanguageRow(name: String, isChosen: Boolean, onChoose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isChosen, role = Role.RadioButton, onClick = onChoose)
            .padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.mediumIncreased),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NovaText(text = name, style = PolkadotTheme.typography.body.large)
        if (isChosen) NovaIcon(modifier = Modifier.size(22.dp), imageVector = XloIcons.Check, tint = PolkadotTheme.colors.bg.accent)
    }
    HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
}

private fun choose(locales: LocaleListCompat) = AppCompatDelegate.setApplicationLocales(locales)

private fun Locale.ownName(): String = getDisplayLanguage(this).replaceFirstChar { it.titlecase(this) }
