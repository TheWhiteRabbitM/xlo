package app.xlo.android.data.settings

import app.xlo.android.domain.Muted
import app.xlo.android.domain.MutedRepository
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorage
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

private const val PEOPLE_KEY = "XloBlockedAccounts"
private const val POSTS_KEY = "XloHiddenPosts"
private const val LINE = "\n"
private const val ID_SEPARATOR = ':'

// Posts leave the network by themselves, so the oldest choices are of no use.
private const val MAX_HIDDEN_POSTS = 1_000

@Singleton
class RealMutedRepository @Inject constructor(storageFactory: SingleValueStorageFactory) : MutedRepository {
    private val people = storageFactory.setStorage(PEOPLE_KEY, { it.toString() }, { it.hexToDataByteArray() })
    private val posts = storageFactory.setStorage(
        key = POSTS_KEY,
        write = { "${it.author}$ID_SEPARATOR${it.id.value}" },
        read = { PostRef(it.substringBefore(ID_SEPARATOR).hexToDataByteArray(), PublicPostId(it.substringAfter(ID_SEPARATOR))) },
    )
    private val updateLock = Mutex()

    override fun muted(): Flow<Muted> = combine(people.valueFlow(), posts.valueFlow()) { people, posts -> Muted(people.orEmpty(), posts.orEmpty()) }

    override suspend fun hide(post: PostRef): Result<Unit> = posts.update { (it + post).toList().takeLast(MAX_HIDDEN_POSTS).toSet() }

    override suspend fun showHiddenPosts(): Result<Unit> = posts.update { emptySet() }

    override suspend fun block(account: AccountId): Result<Unit> = people.update { it + account }

    override suspend fun unblock(account: AccountId): Result<Unit> = people.update { it - account }

    private suspend fun <T> SingleValueStorage<Set<T>>.update(change: (Set<T>) -> Set<T>): Result<Unit> = runCancellableCatching {
        updateLock.withLock { saveValue(change(getValue().orEmpty())) }
    }
}

private fun <T> SingleValueStorageFactory.setStorage(key: String, write: (T) -> String, read: (String) -> T): SingleValueStorage<Set<T>> = preferences(
    key = key,
    default = emptySet(),
    serializer = PreferencesSingleValueSerializer.from(
        toString = { values -> values.joinToString(LINE, transform = write) },
        fromString = { raw -> raw.split(LINE).filter { it.isNotBlank() }.map(read).toSet() },
    ),
)
