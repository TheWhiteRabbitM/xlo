package app.xlo.android.data.drafts

import app.xlo.android.domain.DraftPost
import app.xlo.android.domain.DraftRepository
import app.xlo.android.domain.WritePostTarget
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMediaType
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.AccountStorageFactory
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private const val KEY = "XloDrafts"
private const val MAX_DRAFTS = 20

/** @property sharedText is missing in the drafts of the first versions */
@Serializable
private class SavedDraft(val replyTo: SavedRef?, val quote: SavedRef?, val sharedText: String? = null, val posts: List<SavedPost>)

@Serializable
private data class SavedRef(val author: String, val id: String)

@Serializable
private class SavedPost(val text: String, val media: List<SavedMedia>)

@Serializable
private class SavedMedia(val type: PostMediaType, val uri: String, val width: Int, val height: Int)

@Singleton
class RealDraftRepository @Inject constructor(storageFactory: AccountStorageFactory) : DraftRepository {
    private val storage = storageFactory.create(
        key = KEY,
        empty = emptyList(),
        serializer = PreferencesSingleValueSerializer.json(Json, ListSerializer(SavedDraft.serializer())),
        // Only an account can write.
        merge = { own, _ -> own },
    )

    override fun draftOf(account: AccountId, target: WritePostTarget): List<DraftPost> {
        return storage.valueOf(account).firstOrNull { it.isFor(target) }?.posts.orEmpty().map { it.toDraftPost() }
    }

    override suspend fun save(account: AccountId, target: WritePostTarget, posts: List<DraftPost>): Result<Unit> = storage.update(account) { drafts ->
        val others = drafts.filterNot { it.isFor(target) }
        if (posts.isEmpty()) others else (listOf(SavedDraft(target.replyTo?.toSaved(), target.quote?.toSaved(), target.sharedText, posts.map { it.toSaved() })) + others).take(MAX_DRAFTS)
    }

    override fun mediaOf(account: AccountId): Set<DataByteArray> {
        return storage.valueOf(account).flatMap { it.posts }.flatMap { it.media }.mapNotNull { PostMedia.hashOf(it.uri) }.toSet()
    }

    private fun SavedDraft.isFor(target: WritePostTarget) =
        replyTo == target.replyTo?.toSaved() && quote == target.quote?.toSaved() && sharedText == target.sharedText

    private fun PostRef.toSaved() = SavedRef(author.toString(), id.value)

    private fun DraftPost.toSaved() = SavedPost(text, media.map { SavedMedia(it.type, it.uri, it.width, it.height) })

    private fun SavedPost.toDraftPost() = DraftPost(text, media.map { PostMedia(it.type, it.uri, it.width, it.height) })
}
