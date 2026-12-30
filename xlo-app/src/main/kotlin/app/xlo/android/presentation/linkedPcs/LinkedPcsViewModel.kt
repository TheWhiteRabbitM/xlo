package app.xlo.android.presentation.linkedPcs

import app.xlo.android.domain.pc.LinkedPc
import app.xlo.android.domain.pc.PcLink
import app.xlo.android.domain.pc.PcLinkState
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class LinkedPcsViewModel @Inject constructor(private val pcLink: PcLink) : BaseViewModel(), LinkedPcsContract {
    override val state: StateFlow<LinkedPcsUiState> = combine(pcLink.linkedPcs(), pcLink.state, ::toUiState)
        .stateIn(this, SharingStarted.Eagerly, LinkedPcsUiState(persistentListOf(), LinkingUiState.Closed))

    override fun onLinkClicked() = pcLink.showCode()

    override fun onCodeClosed() = pcLink.hideCode()

    override fun onUnlinkClicked(id: String) = pcLink.unlink(id)

    private fun toUiState(pcs: List<LinkedPc>, link: PcLinkState) = LinkedPcsUiState(
        pcs = pcs.map { LinkedPcUiModel(it.id, it.name, isConnected = it.id in link.connected) }.toImmutableList(),
        linking = when {
            !link.isCodeAsked -> LinkingUiState.Closed
            link.code != null -> LinkingUiState.Code(link.code)
            link.hasLocalNetwork -> LinkingUiState.Preparing
            else -> LinkingUiState.NoNetwork
        },
    )
}
