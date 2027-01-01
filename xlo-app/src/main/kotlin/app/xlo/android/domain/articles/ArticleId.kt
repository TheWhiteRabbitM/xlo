package app.xlo.android.domain.articles

import app.xlo.android.domain.TextLink
import app.xlo.android.domain.textLinks
import io.ipfs.multihash.Multihash
import io.paritytech.polkadotapp.tools_ipfs_api.Cid
import java.net.URI

private const val HASH_BYTES = 32
private const val READER_HOST = "publishing.dot.li"

private val CID = Regex("(?<![A-Za-z0-9])b[a-z2-7]{50,70}(?![A-Za-z0-9])")
private val HASHINGS = setOf(Multihash.Type.blake2b_256, Multihash.Type.sha2_256)

/** The address of an article on the network, which is made from the hash of its bytes. */
data class ArticleId(val cid: String) {
    /** Opens the article in any browser, and in XLo. */
    val link: String get() = "https://$READER_HOST/#$cid"
}

/** @property range where the link is in the text */
class ArticleLink(val id: ArticleId, val range: IntRange)

fun Cid.toArticleId(): ArticleId? {
    val canBeArticle = version == 1L && codec == Cid.Codec.Raw && type in HASHINGS && hash.size == HASH_BYTES

    return if (canBeArticle) ArticleId(toString()) else null
}

/** Finds the address of an article in what the user pasted, which can be a whole link. */
fun articleIdIn(text: String): ArticleId? = CID.findAll(text).firstNotNullOfOrNull { match ->
    runCatching { Cid.decode(match.value) }.getOrNull()?.toArticleId()
}

/** Null for a link that does not open an article, also when it has an address of the network in it. */
fun articleIdOfLink(url: String): ArticleId? {
    val host = runCatching { URI(url).host }.getOrNull()

    return if (host.equals(READER_HOST, ignoreCase = true)) articleIdIn(url) else null
}

fun String.firstArticleLink(): ArticleLink? = textLinks().filterIsInstance<TextLink.Web>().firstNotNullOfOrNull { link ->
    articleIdOfLink(link.url)?.let { ArticleLink(it, link.range) }
}

/** The text to read next to the article itself: a link at the end says nothing more, one in the middle belongs to its sentence. */
fun String.withoutFinal(link: ArticleLink): String = if (substring(link.range.last + 1).isBlank()) take(link.range.first).trimEnd() else this
