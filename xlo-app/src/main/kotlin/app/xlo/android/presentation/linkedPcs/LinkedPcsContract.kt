package app.xlo.android.presentation.linkedPcs

import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface LinkedPcsContract {
    val state: StateFlow<LinkedPcsUiState>

    fun onLinkClicked()

    fun onCodeClosed()

    fun onUnlinkClicked(id: String)
}

data class LinkedPcsUiState(val pcs: ImmutableList<LinkedPcUiModel>, val linking: LinkingUiState)

data class LinkedPcUiModel(val id: String, val name: String, val isConnected: Boolean)

sealed interface LinkingUiState {
    data object Closed : LinkingUiState

    data object NoNetwork : LinkingUiState

    data object Preparing : LinkingUiState

    data class Code(val code: String) : LinkingUiState
}
