package app.xlo.android.data.settings

import app.xlo.android.domain.PhotoSettingsRepository
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

private const val ONLY_ON_TAP_KEY = "XloPhotosOnlyOnTap"

class RealPhotoSettingsRepository @Inject constructor(private val preferences: Preferences) : PhotoSettingsRepository {
    override fun isOnlyOnTap(): Flow<Boolean> = preferences.booleanFlow(ONLY_ON_TAP_KEY, defaultValue = false)

    override fun setOnlyOnTap(isOn: Boolean) = preferences.putBoolean(ONLY_ON_TAP_KEY, isOn)
}
