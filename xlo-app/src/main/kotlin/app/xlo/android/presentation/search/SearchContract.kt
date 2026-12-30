package app.xlo.android.presentation.search

import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.SaveFailures
import app.xlo.android.presentation.common.compose.PersonUiModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface SearchContract {
    val query: StateFlow<String>

    val state: StateFlow<SearchUiState>

    val saveFailures: SaveFailures

    fun onQueryChanged(query: String)

    fun onFollowToggled(account: AccountId)
}

/** @property isComplete false while the usernames or the posts have not arrived. */
data class SearchUiState(
    val term: String,
    val isComplete: Boolean,
    val people: ImmutableList<PersonUiModel>,
    val posts: ImmutableList<PostUiModel>,
)
