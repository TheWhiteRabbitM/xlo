package app.xlo.android.data.pc

import app.xlo.android.domain.pc.PcAction
import app.xlo.android.domain.pc.PcPost
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_MEDIA
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_PROFILE_BIO_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_PROFILE_NAME_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_THREAD_POSTS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PROFILE_COVERS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Base64

@OptIn(ExperimentalSerializationApi::class)
internal val pcJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

private val HASH = Regex("0x[0-9a-f]{64}")

@Serializable
internal class PcHello(val version: Int, val kind: String, val id: String, val key: String, val nonce: String)

@Serializable
internal class PhoneHello(val key: String, val nonce: String)

@Serializable
internal class PhoneRefusal(val refused: String)

@Serializable
internal class Welcome(val phone: String, val account: String, val username: String, val followed: List<String>)

/** What the phone says after the welcome. */
@Serializable
internal class PhoneMessage(val kind: String, val id: Long?, val isOk: Boolean?, val failure: String?, val followed: List<String>?)

@Serializable
internal class PcMessage(
    val kind: String,
    val id: Long?,
    val name: String?,
    val posts: List<PostToWrite>?,
    val replyTo: Ref?,
    val quote: Ref?,
    val reaction: String?,
    val post: Ref?,
    val account: String?,
    val isOn: Boolean?,
    val changes: Changes?,
) {
    /** Fails for what a computer with XLo would never send. */
    fun toAction(): PcAction = when (kind) {
        "publish" -> {
            val thread = requireNotNull(posts)
            require(thread.size in 1..MAX_THREAD_POSTS && thread.all { it.isValid() })
            PcAction.Publish(thread.map { post -> PcPost(post.text.trim(), post.media.map { it.base64.fromBase64() }) }, replyTo?.toPostRef(), quote?.toPostRef())
        }
        "react" -> PcAction.React(
            kind = when (reaction) {
                "like" -> PostReactionKind.Like
                "share" -> PostReactionKind.Share
                else -> error("Unknown reaction")
            },
            post = requireNotNull(post).toPostRef(),
            isOn = requireNotNull(isOn),
        )
        "delete" -> PcAction.Delete(requireNotNull(post).toPostRef())
        "follow" -> PcAction.Follow(requireNotNull(account).toAccountId(), requireNotNull(isOn))
        "profile" -> requireNotNull(changes).let {
            require((it.name?.length ?: 0) <= MAX_PROFILE_NAME_CHARS && (it.bio?.length ?: 0) <= MAX_PROFILE_BIO_CHARS && (it.cover ?: 0) in 0 until PROFILE_COVERS)
            PcAction.SaveProfile(it.name, it.bio, it.cover, it.avatar?.fromBase64(), it.coverPhoto?.fromBase64())
        }
        else -> error("Unknown request")
    }

    private fun PostToWrite.isValid() = text.trim().length <= MAX_POST_CHARS && media.size <= MAX_POST_MEDIA && (text.isNotBlank() || media.isNotEmpty())
}

@Serializable
internal class PostToWrite(val text: String, val media: List<Media>)

@Serializable
internal class Media(val base64: String)

@Serializable
internal class Ref(val author: String, val id: String) {
    fun toPostRef(): PostRef {
        require(HASH.matches(id))
        return PostRef(author.toAccountId(), PublicPostId(id))
    }
}

@Serializable
internal class Changes(val name: String?, val bio: String?, val avatar: String?, val cover: Int?, val coverPhoto: String?)

internal fun String.fromBase64(): ByteArray = Base64.getDecoder().decode(this)

internal fun ByteArray.toBase64(): String = Base64.getEncoder().encodeToString(this)

private fun String.toAccountId(): AccountId {
    require(HASH.matches(this))
    return hexToDataByteArray()
}
