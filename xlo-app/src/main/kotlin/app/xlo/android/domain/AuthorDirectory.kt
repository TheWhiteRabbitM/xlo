package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthorDirectory {
    /** Null while nobody is signed in. */
    val me: StateFlow<AccountId?>

    /** Whether the registered usernames are known: until then [accountOf] finds nobody but the user. */
    fun areNamesLoaded(): Boolean

    /** Asks for the usernames again without waiting for the next attempt, if they are missing. */
    fun retryNames()

    fun profileOf(account: AccountId): AuthorProfile?

    /** Who has the registered [username], whatever its case. */
    fun accountOf(username: String): AccountId?

    /** Emits at once, then every time a profile changes. */
    fun profileChanges(): Flow<Unit>

    /** The accounts of all the registered usernames, none until they are loaded. */
    fun everybody(): Flow<Set<AccountId>>

    /** People whose username matches [term]; a failure means the names could not be loaded yet. */
    fun search(term: String): Flow<Result<List<AccountId>>>
}

/** [handle] is the registered username and proves who it is; everything else is what the author wrote. */
data class AuthorProfile(
    val name: String,
    val handle: String,
    val bio: String,
    val avatar: DataByteArray?,
    val cover: Int,
    val coverPhoto: DataByteArray?,
)

/** For where a single name is shown: the username comes first, because only that one proves who it is and a long name could push it out. */
fun signatureOf(name: String, handle: String): String =
    if (name.equals(handle.removePrefix("@"), ignoreCase = true) || name == handle) handle else "$handle ($name)"

fun authorProfile(username: String, handle: String, written: PublicProfile?) = AuthorProfile(
    name = written?.name?.takeIf { it.isNotEmpty() } ?: username,
    handle = handle,
    bio = written?.bio.orEmpty(),
    avatar = written?.avatar,
    cover = written?.cover ?: 0,
    coverPhoto = written?.coverPhoto,
)
