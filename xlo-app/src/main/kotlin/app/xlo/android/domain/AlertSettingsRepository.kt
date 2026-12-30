package app.xlo.android.domain

import kotlinx.coroutines.flow.Flow

interface AlertSettingsRepository {
    fun settings(): Flow<AlertSettings>

    /** From now on the phone looks for news also while the app is closed, or stops doing it. */
    fun setOn(isOn: Boolean)

    /** What was already told and is still there, so that it is not told twice. */
    var toldKeys: Set<String>
}

/** @property onSinceSeconds what came before is not worth an alert. @property wasAsked whether the user has chosen. */
data class AlertSettings(val isOn: Boolean, val onSinceSeconds: Long, val wasAsked: Boolean)
