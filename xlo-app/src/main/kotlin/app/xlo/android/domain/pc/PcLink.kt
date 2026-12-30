package app.xlo.android.domain.pc

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** A computer that may ask this phone to publish as [account]. It never has a key of the account. */
data class LinkedPc(val id: String, val name: String, val account: AccountId)

/**
 * The computers of the user, which reach XLo over the network they share with the phone while XLo is open.
 * The phone does what they ask through SayLo, like for a tap on its own screen.
 */
interface PcLink {
    val state: StateFlow<PcLinkState>

    /** Each of them waits for its answer. */
    val requests: Flow<PcRequest>

    /** The computers linked to whoever is signed in. */
    fun linkedPcs(): Flow<List<LinkedPc>>

    /** Shows a new code, good for one computer and for a few minutes. */
    fun showCode()

    fun hideCode()

    fun unlink(id: String)
}

/** @property code null until the phone can be reached. */
data class PcLinkState(val isCodeAsked: Boolean, val code: String?, val hasLocalNetwork: Boolean, val connected: Set<String>)

interface PcRequest {
    val pcName: String
    val account: AccountId
    val action: PcAction

    /** Tells the computer that the user has to confirm on the phone. */
    fun onWaiting()

    fun answer(failure: PcFailure?)

    /** Returns when the computer is gone. */
    suspend fun awaitGone()
}

sealed interface PcFailure {
    data class Publish(val reason: FeedPublishFailure) : PcFailure

    data object MediaUnreadable : PcFailure

    data object GifTooLong : PcFailure
}

sealed interface PcAction {
    class Publish(val posts: List<PcPost>, val replyTo: PostRef?, val quote: PostRef?) : PcAction

    class React(val kind: PostReactionKind, val post: PostRef, val isOn: Boolean) : PcAction

    class Delete(val post: PostRef) : PcAction

    class Follow(val account: AccountId, val isOn: Boolean) : PcAction

    /** Null for what was not touched, an empty file for a photo to remove. */
    class SaveProfile(val name: String?, val bio: String?, val cover: Int?, val avatar: ByteArray?, val coverPhoto: ByteArray?) : PcAction
}

class PcPost(val text: String, val media: List<ByteArray>)
