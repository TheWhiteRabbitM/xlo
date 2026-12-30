package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import kotlinx.coroutines.flow.Flow

/** What the user does not want to see. It stays on this phone and nobody is told. */
interface MutedRepository {
    fun muted(): Flow<Muted>

    suspend fun hide(post: PostRef): Result<Unit>

    suspend fun showHiddenPosts(): Result<Unit>

    suspend fun block(account: AccountId): Result<Unit>

    suspend fun unblock(account: AccountId): Result<Unit>
}

data class Muted(val people: Set<AccountId>, val posts: Set<PostRef>) {
    fun hides(post: PostRef): Boolean = post in posts || post.author in people
}

fun PublicFeeds.without(muted: Muted) = PublicFeeds(
    posts = posts.filterNot { muted.hides(it.ref) },
    reactions = reactions.filterNot { it.author in muted.people },
)
