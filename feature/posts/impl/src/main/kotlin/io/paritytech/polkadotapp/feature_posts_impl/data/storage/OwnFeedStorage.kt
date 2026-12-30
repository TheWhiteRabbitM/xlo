package io.paritytech.polkadotapp.feature_posts_impl.data.storage

import io.novasama.substrate_sdk_android.extensions.fromHex
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.feature_posts_api.domain.OldTestPosts
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.Feed
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import javax.inject.Inject

private const val KEY_PREFIX = "XloOwnFeed:"
private const val REPLACED_KEY_PREFIX = "XloReplacedFeeds:"
private const val AFTER_TESTS_PREFIX = "Public"
private const val SEPARATOR = "\n"

// A node that is late can be several feeds behind.
private const val MAX_REPLACED = 20

/** What the user last published, in case the network drops it. Of the [oldTestPosts] only the profile is kept. */
class OwnFeedStorage @Inject constructor(
    private val preferences: Preferences,
    private val feedCodec: FeedCodec,
    private val oldTestPosts: OldTestPosts,
) {
    private val keyPrefix = currentKey(KEY_PREFIX)
    private val replacedKeyPrefix = currentKey(REPLACED_KEY_PREFIX)

    fun feedOf(author: AccountId): Feed = savedFeed(keyPrefix + author) ?: oldTestProfile(author) ?: Feed.EMPTY

    /** Whether [feed] is one of the last that the saved feed took the place of. */
    fun isReplaced(author: AccountId, feed: ByteArray): Boolean = feed.hash() in replacedBy(author)

    fun save(author: AccountId, feed: ByteArray, replaced: ByteArray?) {
        preferences.putString(keyPrefix + author, feed.toHexString(withPrefix = true))
        // Taking back a like brings back the very same feed as before, which is then the current one.
        val older = (listOfNotNull(replaced?.hash()) + replacedBy(author)).distinct() - feed.hash()
        preferences.putString(replacedKeyPrefix + author, older.take(MAX_REPLACED).joinToString(SEPARATOR))
    }

    /** The next feed starts without the posts published until now. */
    fun forgetPosts(author: AccountId) {
        val saved = preferences.getString(keyPrefix + author)?.fromHex() ?: return
        val withoutPosts = feedCodec.encodeFitting(feedOf(author).copy(posts = emptyList()), newestKept = 0) ?: return
        save(author, withoutPosts, replaced = saved)
    }

    private fun oldTestProfile(author: AccountId): Feed? {
        if (!oldTestPosts.mayExist) return null

        return savedFeed(KEY_PREFIX + author)?.let { Feed.EMPTY.copy(profile = it.profile, coverPhoto = it.coverPhoto) }
    }

    private fun savedFeed(key: String): Feed? = preferences.getString(key)?.let { feedCodec.decode(it.fromHex()).getOrNull() }

    private fun currentKey(prefix: String): String = if (oldTestPosts.mayExist) AFTER_TESTS_PREFIX + prefix else prefix

    private fun replacedBy(author: AccountId): List<String> = preferences.getString(replacedKeyPrefix + author).orEmpty().split(SEPARATOR)

    private fun ByteArray.hash(): String = blake2b256().toHexString(withPrefix = true)
}
