package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef

/** What the user is writing, kept on this phone until it is published. Each account has its own drafts. */
interface DraftRepository {
    fun draftOf(account: AccountId, target: WritePostTarget): List<DraftPost>

    /** Without [posts] the draft is forgotten. Of too many drafts only the latest are kept. */
    suspend fun save(account: AccountId, target: WritePostTarget, posts: List<DraftPost>): Result<Unit>

    fun mediaOf(account: AccountId): Set<DataByteArray>
}

/** What the first post of a draft answers or quotes. */
data class WritePostTarget(val replyTo: PostRef?, val quote: PostRef?)

data class DraftPost(val text: String, val media: List<PostMedia>)
