package app.xlo.android.domain

import kotlinx.coroutines.flow.Flow

interface HomeTabsRepository {
    fun tabs(): Flow<HomeTabs>

    fun setForYouOn(isOn: Boolean)

    fun selectForYou(isSelected: Boolean)
}

/** @property isForYouOn whether the user wants the "For you" tab at all. */
data class HomeTabs(val isForYouOn: Boolean, val isForYouSelected: Boolean) {
    val showsForYou: Boolean get() = isForYouOn && isForYouSelected
}
