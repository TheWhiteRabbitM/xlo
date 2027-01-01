package io.paritytech.polkadotapp.feature_posts_impl.data.storage

import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/**
 * A value of which every account used on this phone has its own. So does whoever reads without an account: signing in
 * moves that value to the account.
 */
class AccountStorage<T : Any>(
    private val preferences: Preferences,
    private val feedOwner: FeedOwner,
    private val key: String,
    private val empty: T,
    private val serializer: PreferencesSingleValueSerializer<T>,
    private val merge: (own: T, guest: T) -> T,
) {
    private val updateLock = Mutex()
    private val guestKey = "$key:guest"

    /** The value of whoever is signed in, or of the guest while nobody is. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun values(): Flow<T> = feedOwner.account.flatMapLatest { account ->
        if (account == null) preferences.keyFlow(guestKey).map { savedAt(guestKey) } else preferences.keyFlow(keyOf(account)).map { valueOf(account) }
    }

    fun valueOf(account: AccountId): T {
        if (account == feedOwner.account.value) {
            takeSharedValue(account)
            takeGuestValue(account)
        }
        return savedAt(keyOf(account))
    }

    /** Changes the value of whoever is signed in, or of the guest while nobody is. */
    suspend fun update(change: (T) -> T): Result<Unit> {
        val account = feedOwner.account.value

        return if (account == null) updateGuest(change) else update(account, change)
    }

    suspend fun update(account: AccountId, change: (T) -> T): Result<Unit> = runCancellableCatching {
        updateLock.withLock { preferences.putString(keyOf(account), serializer.toString(change(valueOf(account)))) }
    }

    private suspend fun updateGuest(change: (T) -> T): Result<Unit> = runCancellableCatching {
        updateLock.withLock { preferences.putString(guestKey, serializer.toString(change(savedAt(guestKey)))) }
    }

    private fun savedAt(key: String): T = preferences.getString(key)?.let(serializer::fromString) ?: empty

    @Synchronized
    private fun takeGuestValue(account: AccountId) {
        if (preferences.getString(guestKey) == null) return
        preferences.putString(keyOf(account), serializer.toString(merge(savedAt(keyOf(account)), savedAt(guestKey))))
        preferences.removeField(guestKey)
    }

    // The first version kept one value for the whole phone: it goes to whoever is signed in after the update.
    @Synchronized
    private fun takeSharedValue(account: AccountId) {
        val shared = preferences.getString(key) ?: return
        if (preferences.getString(keyOf(account)) == null) preferences.putString(keyOf(account), shared)
        preferences.removeField(key)
    }

    private fun keyOf(account: AccountId) = "$key:$account"
}

class AccountStorageFactory @Inject constructor(
    private val preferences: Preferences,
    private val feedOwner: FeedOwner,
) {
    /** @param merge joins what the account already had with what was saved before signing in */
    fun <T : Any> create(key: String, empty: T, serializer: PreferencesSingleValueSerializer<T>, merge: (own: T, guest: T) -> T): AccountStorage<T> {
        return AccountStorage(preferences, feedOwner, key, empty, serializer, merge)
    }
}
