package app.xlo.android.presentation.common

import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.logFailure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject

/** Lets a screen say that a change was not saved on the phone, instead of keeping quiet. */
class SaveFailures @Inject constructor() {
    private val failures = OneShotEventChannel<Unit>()
    val events: Flow<Unit> = failures.receiveAsFlow()

    suspend fun report(result: Result<Unit>, what: String): Result<Unit> {
        return result.logFailure(what).onFailure { failures.send(Unit) }
    }
}
