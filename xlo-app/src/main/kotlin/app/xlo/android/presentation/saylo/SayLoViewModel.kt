package app.xlo.android.presentation.saylo

import app.xlo.android.data.saylo.SayLoConnectResult
import app.xlo.android.domain.saylo.CheckSayLoAccountUseCase
import app.xlo.android.domain.saylo.SayLoAccountRepository
import app.xlo.android.domain.saylo.SayLoAvailability
import app.xlo.android.domain.saylo.SayLoGateway
import app.xlo.android.domain.saylo.SignOutUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.launchUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

@HiltViewModel
class SayLoViewModel @Inject constructor(
    private val accountRepository: SayLoAccountRepository,
    private val gateway: SayLoGateway,
    private val checkSayLoAccount: CheckSayLoAccountUseCase,
    private val signOut: SignOutUseCase,
    private val dispatchers: CoroutineDispatchers,
) : BaseViewModel(), SayLoContract {
    private val notice = MutableStateFlow<SayLoNotice?>(null)
    private val requests = OneShotEventChannel<String>()

    override val state: StateFlow<SayLoUiState> = combine(accountRepository.account, notice) { account, notice ->
        SayLoUiState(account, notice)
    }
        .stateIn(this, SharingStarted.Eagerly, SayLoUiState(accountRepository.account.value, notice = null))

    override val connectRequests: Flow<String> = requests.receiveAsFlow()

    private val openFailureEvents = OneShotEventChannel<Int>()
    override val openFailures: Flow<Int> = openFailureEvents.receiveAsFlow()

    override fun onConnectClicked() = launchUnit {
        notice.value = null

        when (val sayLo = withContext(dispatchers.io) { gateway.availability() }) {
            is SayLoAvailability.Ready -> requests.send(sayLo.sayLoPackage)
            SayLoAvailability.NotInstalled -> notice.value = SayLoNotice.NotInstalled
            SayLoAvailability.NotGenuine -> notice.value = SayLoNotice.NotGenuine
            SayLoAvailability.Outdated -> notice.value = SayLoNotice.Outdated
        }
    }

    override fun onConnectResult(result: SayLoConnectResult) = when (result) {
        is SayLoConnectResult.Connected -> accountRepository.save(result.account)
        SayLoConnectResult.Denied -> notice.value = SayLoNotice.Denied
        SayLoConnectResult.NotReady -> notice.value = SayLoNotice.NotReady
        SayLoConnectResult.Unfinished -> notice.value = SayLoNotice.Unfinished
    }

    override fun onConnectUnavailable() {
        notice.value = SayLoNotice.Outdated
    }

    override fun onSignOutClicked() {
        notice.value = null
        signOut()
    }

    override fun onSignInLeft() {
        notice.value = null
    }

    override fun onOpenSayLoClicked() = launchUnit {
        when (val sayLo = withContext(dispatchers.io) { gateway.availability() }) {
            is SayLoAvailability.Ready -> if (!gateway.open(sayLo.sayLoPackage)) openFailureEvents.send(RCommon.string.xlo_saylo_not_opened)
            SayLoAvailability.NotInstalled -> openFailureEvents.send(SayLoNotice.NotInstalled.message)
            SayLoAvailability.NotGenuine -> openFailureEvents.send(SayLoNotice.NotGenuine.message)
            SayLoAvailability.Outdated -> openFailureEvents.send(SayLoNotice.Outdated.message)
        }
    }

    override fun onAppStarted() = launchUnit {
        if (checkSayLoAccount()) notice.value = SayLoNotice.Disconnected
    }
}
