package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import kotlinx.coroutines.flow.StateFlow

/** Holds the account the posts belong to. Its key never reaches this app: the owner signs and sends the feed. */
interface FeedOwner {
    /** Null while nobody is signed in. */
    val account: StateFlow<AccountId?>

    /**
     * Replaces the account's public feed. [current] is the feed the new one was built from, so that a feed
     * changed in the meantime is not lost. [photo] is the one of the profile, empty without it: the owner can offer
     * it to the user as their photo there too. Fails with [FeedPublishException].
     */
    suspend fun publish(feed: ByteArray, current: ByteArray?, photo: ByteArray): Result<Unit>
}

enum class FeedPublishFailure { NotAllowed, Locked, Conflict, NoSpace, NoAllowance, TooOften, Offline, Unsupported, TooLong, NoMediaSpace, MediaNotStored, MediaUnsupported, NotConfirmed, Unknown }

/** @property detail what went wrong in technical words, only to be shown. */
class FeedPublishException(val failure: FeedPublishFailure, val detail: String?) : Exception("The feed was not published: $failure, $detail") {
    constructor(failure: FeedPublishFailure) : this(failure, detail = null)
}
