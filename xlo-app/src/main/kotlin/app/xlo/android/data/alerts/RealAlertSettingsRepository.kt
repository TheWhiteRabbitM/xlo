package app.xlo.android.data.alerts

import android.content.Context
import app.xlo.android.domain.AlertSettings
import app.xlo.android.domain.AlertSettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.data.storage.preferences.edit
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import kotlin.time.ExperimentalTime

private const val ON_KEY = "XloAlertsOn"
private const val SINCE_KEY = "XloAlertsSince"
private const val ASKED_KEY = "XloAlertsAsked"
private const val TOLD_KEY = "XloAlertsTold"

class RealAlertSettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: Preferences,
    private val currentTimeContext: CurrentTimeContext,
) : AlertSettingsRepository {
    override var toldKeys: Set<String>
        get() = preferences.getStringSet(TOLD_KEY)
        set(value) = preferences.putStringSet(TOLD_KEY, value)

    override fun settings(): Flow<AlertSettings> = combine(
        preferences.booleanFlow(ON_KEY, defaultValue = false),
        preferences.longFlow(SINCE_KEY, 0),
        preferences.booleanFlow(ASKED_KEY, defaultValue = false),
        ::AlertSettings,
    )

    @OptIn(ExperimentalTime::class)
    override fun setOn(isOn: Boolean) {
        preferences.edit {
            putLong(SINCE_KEY, currentTimeContext.currentTime().epochSeconds)
            putBoolean(ON_KEY, isOn)
            putBoolean(ASKED_KEY, true)
        }
        if (isOn) AlertsWorker.schedule(context) else AlertsWorker.cancel(context)
    }
}
