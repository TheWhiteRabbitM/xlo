package app.xlo.android.domain.articles

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import kotlinx.coroutines.flow.Flow

/**
 * Something long that anybody can store on the network.
 *
 * @property author who signed exactly this text, null when that could not be verified
 */
data class Article(val id: ArticleId, val author: AccountId?, val markdown: String) {
    /** Null when it has no author: then it cannot be hidden, and no list shows it. */
    val hiddenAs: PostRef? get() = author?.let { hiddenArticle(id, it) }
}

/** How an article is remembered among the posts that the user hid. */
fun hiddenArticle(id: ArticleId, author: AccountId) = PostRef(author, PublicPostId(id.cid))

/** @property expiresAtSeconds about when the network forgets it, if nobody renews it */
data class ListedArticle(val article: Article, val title: String?, val expiresAtSeconds: Long)

/** @property hasGaps whether some files could not be read, so that articles may be missing */
data class RecentArticles(val articles: List<ListedArticle>, val isComplete: Boolean, val hasGaps: Boolean)

interface ArticleRepository {
    /** Fails with [NotAnArticleException] for a file that is something else. */
    suspend fun article(id: ArticleId): Result<Article>

    /** What [article] gives without asking the network, null if it was never read or the phone forgot it. */
    suspend fun savedArticle(id: ArticleId): Article?

    /** About when the network forgets it, null if it already did. */
    suspend fun expiryOf(id: ArticleId): Result<Long?>

    /** Looks through the files that the network has now and emits again as it finds articles, only those with a good signature. */
    fun recent(): Flow<Result<RecentArticles>>
}

class NotAnArticleException : Exception("Not an article that XLo can read")
