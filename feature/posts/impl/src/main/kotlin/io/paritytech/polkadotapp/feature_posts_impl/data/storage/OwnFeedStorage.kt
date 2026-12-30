package io.paritytech.polkadotapp.feature_posts_impl.data.storage

import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import javax.inject.Inject

private const val KEY_PREFIX = "XloOwnFeed:"
private const val REPLACED_KEY_PREFIX = "XloReplacedFeeds:"
private const val SEPARATOR = "\n"

// A node that is late can be several feeds behind.
private const val MAX_REPLACED = 20

/** What the user last published, in case the network drops it. */
class OwnFeedStorage @Inject constructor(
    private val preferences: Preferences,
    private val feedCodec: FeedCodec,
) {
    fun feedOf(author: AccountId): Feed {
        val saved = preferences.getString(KEY_PREFIX + author) ?: return Feed.EMPTY

        return feedCodec.decode(saved.fromHex()).getOrDefault(Feed.EMPTY)
    }

    /** Whether [feed] is one of the last that the saved feed took the place of. */
    fun isReplaced(author: AccountId, feed: ByteArray): Boolean = feed.hash() in replacedBy(author)

    fun save(author: AccountId, feed: ByteArray, replaced: ByteArray?) {
        preferences.putString(KEY_PREFIX + author, feed.toHexString(withPrefix = true))
        // Taking back a like brings back the very same feed as before, which is then the current one.
        val older = (listOfNotNull(replaced?.hash()) + replacedBy(author)).distinct() - feed.hash()
        preferences.putString(REPLACED_KEY_PREFIX + author, older.take(MAX_REPLACED).joinToString(SEPARATOR))
    }

    private fun replacedBy(author: AccountId): List<String> = preferences.getString(REPLACED_KEY_PREFIX + author).orEmpty().split(SEPARATOR)

    private fun ByteArray.hash(): String = blake2b256().toHexString(withPrefix = true)
}
