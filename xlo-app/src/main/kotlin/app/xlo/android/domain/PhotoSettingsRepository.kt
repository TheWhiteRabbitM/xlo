package app.xlo.android.domain

import kotlinx.coroutines.flow.Flow

interface PhotoSettingsRepository {
    /** Whether the photos of everybody wait for a tap, also of the people the user follows. */
    fun isOnlyOnTap(): Flow<Boolean>

    fun setOnlyOnTap(isOn: Boolean)
}
