package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId

interface PostPublisher {
    /**
     * Publishes [thread] as public, unencrypted posts signed by the user's account, each one replying to the one
     * before it: all of them or none. The oldest posts drop out of the feed once it is full. A reply lives in the
     * replier's own feed: only readers who already know the replier's account can see it. The files of the posts
     * must have been stored already. Returns the ids in the order of the thread.
     */
    suspend fun publish(thread: List<PostDraft>): Result<List<PublicPostId>>

    /** How many of the oldest posts leave the network to make room for [thread], as far as this phone knows. */
    suspend fun postsLeavingWith(thread: List<PostDraft>): Int

    /**
     * Takes the user's own [post] out of their feed, with what they reacted to it. Copies made by others stay, and so do
     * its files until the network drops them.
     */
    suspend fun delete(post: PostRef): Result<Unit>
}
