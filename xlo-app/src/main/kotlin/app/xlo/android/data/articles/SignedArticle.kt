package app.xlo.android.data.articles

import app.xlo.android.domain.articles.Article
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.NotAnArticleException
import io.novasama.substrate_sdk_android.extensions.fromHex
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.common.utils.blake2b256
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val VERSION = 2
private const val ALGORITHM = "sr25519"
private const val SIGNED_CONTEXT = "publish.dot/article/v2/sr25519\u0000"

private val KEY = Regex("0x[0-9a-fA-F]{64}")
private val SIGNATURE = Regex("0x[0-9a-fA-F]{128}")
private val articleJson = Json { ignoreUnknownKeys = true }

@Serializable
private class SignedArticle(val version: Int, val algorithm: String, val publicKey: String, val markdown: String, val signature: String)

fun interface ArticleSignatures {
    fun isValid(signature: ByteArray, message: ByteArray, publicKey: ByteArray): Boolean
}

/** Anything that is not signed in the known way is still an article, but without an author. */
internal fun ArticleSignatures.read(id: ArticleId, file: ByteArray): Result<Article> = runCatching {
    articleJson.decodeFromString<SignedArticle>(file.decodeToString(throwOnInvalidSequence = true))
}.fold(
    onSuccess = { signed -> Result.success(Article(id, signed.publicKey.fromHexOrNull(KEY)?.takeIf { isSigned(signed, it) }?.toDataByteArray(), signed.markdown)) },
    onFailure = { Result.failure(NotAnArticleException()) },
)

private fun ArticleSignatures.isSigned(article: SignedArticle, publicKey: ByteArray): Boolean {
    val signature = article.signature.fromHexOrNull(SIGNATURE)
    val isKnown = article.version == VERSION && article.algorithm == ALGORITHM

    return isKnown && signature != null && isValid(signature, articleMessage(publicKey, article.markdown), publicKey)
}

internal fun articleMessage(publicKey: ByteArray, markdown: String): ByteArray {
    val content = SIGNED_CONTEXT.encodeToByteArray() + publicKey + markdown.encodeToByteArray().blake2b256()

    return "<Bytes>".encodeToByteArray() + content + "</Bytes>".encodeToByteArray()
}

private fun String.fromHexOrNull(shape: Regex): ByteArray? = takeIf(shape::matches)?.fromHex()
