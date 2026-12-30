package app.xlo.android.presentation.search

import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.compose.PersonUiModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface SearchContract {
    val query: StateFlow<String>

    val state: StateFlow<SearchUiState>

    fun onQueryChanged(query: String)

    fun onFollowToggled(account: AccountId)
}

data class SearchUiState(
    val term: String,
    val namesLoaded: Boolean,
    val people: ImmutableList<PersonUiModel>,
    val posts: ImmutableList<PostUiModel>,
)
