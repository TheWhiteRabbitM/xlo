package app.xlo.android.presentation.search.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.compose.PersonRow
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.PostItem
import app.xlo.android.presentation.common.compose.SaveFailuresEffect
import app.xlo.android.presentation.common.compose.WriteButtonClearance
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.search.SearchContract
import app.xlo.android.presentation.search.SearchUiState
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.surface.PolkadotSurface
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.components.text.PolkadotInputField
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun SearchScreen(contract: SearchContract, callbacks: PostCallbacks) {
    val query by contract.query.collectAsStateWithLifecycle()
    val state by contract.state.collectAsStateWithLifecycle()

    SaveFailuresEffect(contract.saveFailures)
    SearchScreenInternal(query, state, callbacks, contract::onQueryChanged, contract::onFollowToggled)
}

@Composable
private fun SearchScreenInternal(
    query: String,
    state: SearchUiState,
    callbacks: PostCallbacks,
    onQueryChange: (String) -> Unit,
    onFollowToggle: (AccountId) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        SearchField(query, onQueryChange)
        when {
            state.term.isEmpty() -> SearchMessage(stringResource(RCommon.string.xlo_search_hint))

            else -> SearchResults(state, callbacks, onFollowToggle)
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    PolkadotSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.small),
        shape = PolkadotTheme.shapes.full,
        color = PolkadotTheme.colors.bg.surface.container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = PolkadotTheme.spacings.mediumIncreased, vertical = PolkadotTheme.spacings.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NovaIcon(modifier = Modifier.size(20.dp), imageVector = XloIcons.Search, tint = PolkadotTheme.colors.fg.secondary)
            HorizontalSpacer { small }
            PolkadotInputField(
                modifier = Modifier.weight(1f),
                value = query,
                onValueChange = onQueryChange,
                placeholder = { NovaText(stringResource(RCommon.string.xlo_search_placeholder)) },
            )
        }
    }
}

@Composable
private fun SearchResults(state: SearchUiState, callbacks: PostCallbacks, onFollowToggle: (AccountId) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = WriteButtonClearance) {
        if (!state.isComplete) {
            item { SearchMessage(stringResource(RCommon.string.xlo_search_incomplete)) }
        } else if (state.people.isEmpty() && state.posts.isEmpty()) {
            item { SearchMessage(stringResource(RCommon.string.xlo_search_no_results)) }
        }
        if (state.people.isNotEmpty()) {
            item {
                NovaText(
                    modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased),
                    text = stringResource(RCommon.string.xlo_search_people),
                    style = PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Bold),
                )
            }
            items(state.people, key = { it.author.handle }) { person ->
                PersonRow(
                    person = person,
                    onClick = { callbacks.onAuthorClick(person.author.account) },
                    onFollowToggle = { onFollowToggle(person.author.account) },
                )
            }
        }
        items(state.posts, key = { it.ref.id.value }) { post -> PostItem(post, callbacks) }
    }
}

@Composable
private fun SearchMessage(text: String) {
    NovaText(
        modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased),
        text = text,
        color = PolkadotTheme.colors.fg.secondary,
    )
}
