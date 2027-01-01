package app.xlo.android.data.settings

import app.xlo.android.domain.Muted
import app.xlo.android.domain.MutedRepository
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.AccountStorage
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.AccountStorageFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

private const val PEOPLE_KEY = "XloBlockedAccounts"
private const val POSTS_KEY = "XloHiddenPosts"
private const val LINE = "\n"
private const val ID_SEPARATOR = ':'

// Posts leave the network by themselves, so the oldest choices are of no use.
private const val MAX_HIDDEN_POSTS = 1_000

@Singleton
class RealMutedRepository @Inject constructor(storageFactory: AccountStorageFactory) : MutedRepository {
    private val people = storageFactory.setStorage(PEOPLE_KEY, { it.toString() }, { it.hexToDataByteArray() })
    private val posts = storageFactory.setStorage(
        key = POSTS_KEY,
        write = { "${it.author}$ID_SEPARATOR${it.id.value}" },
        read = { PostRef(it.substringBefore(ID_SEPARATOR).hexToDataByteArray(), PublicPostId(it.substringAfter(ID_SEPARATOR))) },
    )


    override fun muted(): Flow<Muted> = combine(people.values(), posts.values(), ::Muted)

    override suspend fun hide(post: PostRef): Result<Unit> = posts.update { (it + post).toList().takeLast(MAX_HIDDEN_POSTS).toSet() }

    override suspend fun showHiddenPosts(): Result<Unit> = posts.update { emptySet() }

    override suspend fun block(account: AccountId): Result<Unit> = people.update { it + account }

    override suspend fun unblock(account: AccountId): Result<Unit> = people.update { it - account }
}

private fun <T> AccountStorageFactory.setStorage(key: String, write: (T) -> String, read: (String) -> T): AccountStorage<Set<T>> = create(
    key = key,
    empty = emptySet(),
    serializer = PreferencesSingleValueSerializer.from(
        toString = { values -> values.joinToString(LINE, transform = write) },
        fromString = { raw -> raw.split(LINE).filter { it.isNotBlank() }.map(read).toSet() },
    ),
    merge = { own, guest -> own + guest },
)
