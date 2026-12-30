package io.paritytech.polkadotapp.feature_posts_impl.data.storage

import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/** A value of which every account used on this phone has its own. */
class AccountStorage<T : Any>(
    private val preferences: Preferences,
    private val feedOwner: FeedOwner,
    private val key: String,
    private val empty: T,
    private val serializer: PreferencesSingleValueSerializer<T>,
) {
    private val updateLock = Mutex()

    /** The value of whoever is signed in, [empty] while nobody is. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun values(): Flow<T> = feedOwner.account.flatMapLatest { account ->
        if (account == null) flowOf(empty) else preferences.keyFlow(keyOf(account)).map { valueOf(account) }
    }

    fun valueOf(account: AccountId): T {
        if (account == feedOwner.account.value) takeSharedValue(account)
        return preferences.getString(keyOf(account))?.let(serializer::fromString) ?: empty
    }

    /** Fails while nobody is signed in. */
    suspend fun update(change: (T) -> T): Result<Unit> = runCancellableCatching {
        checkNotNull(feedOwner.account.value) { "Nobody is signed in" }
    }
        .flatMap { update(it, change) }

    suspend fun update(account: AccountId, change: (T) -> T): Result<Unit> = runCancellableCatching {
        updateLock.withLock { preferences.putString(keyOf(account), serializer.toString(change(valueOf(account)))) }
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
    fun <T : Any> create(key: String, empty: T, serializer: PreferencesSingleValueSerializer<T>): AccountStorage<T> {
        return AccountStorage(preferences, feedOwner, key, empty, serializer)
    }
}
