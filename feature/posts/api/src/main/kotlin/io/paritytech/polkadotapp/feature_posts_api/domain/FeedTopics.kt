package io.paritytech.polkadotapp.feature_posts_api.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.feature_statement_store_api.data.StatementTopic

private const val PREFIX = "saylo:feed:v1:"

/**
 * Where SayLo puts the feeds published through [publisherPackage]. They are derived from public data alone, so
 * whoever knows an account can read its feed. Debug and release builds of XLo share the same feeds.
 */
class FeedTopics(private val publisherPackage: String) {
    fun feedTopic(author: AccountId): StatementTopic = ("$PREFIX$publisherPackage:".encodeToByteArray() + author.value).blake2b256()
}
