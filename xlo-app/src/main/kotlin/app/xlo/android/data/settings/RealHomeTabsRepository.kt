package app.xlo.android.data.settings

import app.xlo.android.domain.HomeTabs
import app.xlo.android.domain.HomeTabsRepository
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

private const val ON_KEY = "XloForYouOn"
private const val SELECTED_KEY = "XloForYouSelected"

class RealHomeTabsRepository @Inject constructor(private val preferences: Preferences) : HomeTabsRepository {
    override fun tabs(): Flow<HomeTabs> = combine(
        preferences.booleanFlow(ON_KEY, defaultValue = true),
        preferences.booleanFlow(SELECTED_KEY, defaultValue = true),
        ::HomeTabs,
    )

    override fun setForYouOn(isOn: Boolean) = preferences.putBoolean(ON_KEY, isOn)

    override fun selectForYou(isSelected: Boolean) = preferences.putBoolean(SELECTED_KEY, isSelected)
}
