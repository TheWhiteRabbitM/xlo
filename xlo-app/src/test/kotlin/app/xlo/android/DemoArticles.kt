package app.xlo.android

import app.xlo.android.data.articles.ArticleFiles
import app.xlo.android.data.articles.ArticleSignatures
import app.xlo.android.data.articles.FileIndex
import app.xlo.android.data.articles.IndexedFile
import app.xlo.android.data.articles.articleMessage
import app.xlo.android.data.media.RealPhotoExpiryRepository
import app.xlo.android.di.ArticlesModule
import app.xlo.android.domain.PhotoExpiryRepository
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.toArticleId
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import io.ipfs.multihash.Multihash
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.tools_ipfs_api.Cid
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

private const val DAY_MILLIS = 86_400_000L

/** A small network of files. Its signatures are made from the text, so a changed text does not match any more. */
@Singleton
class DemoArticles @Inject constructor() : FileIndex, ArticleFiles, ArticleSignatures {
    private val files = linkedMapOf<ArticleId, ByteArray>()
    val asked = mutableListOf<ArticleId>()
    var isOnline = true
    var daysLeft = 10

    fun publish(author: String, markdown: String): ArticleId = store(article(author, markdown, signed = markdown))

    fun publishForged(author: String, markdown: String): ArticleId = store(article(author, markdown, signed = "$markdown."))

    fun store(file: ByteArray): ArticleId {
        val id = checkNotNull(Cid.buildCidV1(Cid.Codec.Raw, Multihash.Type.blake2b_256, file.blake2b256()).toArticleId())
        files[id] = file

        return id
    }

    private fun article(author: String, markdown: String, signed: String): ByteArray {
        val key = demoAccount(author).value
        val half = articleMessage(key, signed).blake2b256()

        return buildJsonObject {
            put("version", 2)
            put("algorithm", "sr25519")
            put("publicKey", key.toHexString(withPrefix = true))
            put("markdown", markdown)
            put("signature", (half + half).toHexString(withPrefix = true))
        }.toString().encodeToByteArray()
    }

    override suspend fun files(): Result<List<IndexedFile>> = answer {
        files.entries.reversed().map { (id, file) -> IndexedFile(id, file.size.toLong(), expiry()) }
    }

    /** The photos of the posts that the network still has, and for how many days. */
    val photoDays = mutableMapOf<ArticleId, Int>()
    val askedExpiries = mutableListOf<ArticleId>()

    override suspend fun expiriesOf(ids: Set<ArticleId>): Result<Map<ArticleId, Long?>> = answer {
        askedExpiries += ids
        ids.associateWith { id -> if (id in files) expiry() else photoDays[id]?.let { now() + it * DAY_MILLIS / 1_000 - 60 } }
    }

    private fun now() = System.currentTimeMillis() / 1_000

    override suspend fun read(id: ArticleId): Result<ByteArray> = answer {
        synchronized(asked) { asked += id }
        files.getValue(id)
    }

    override fun isValid(signature: ByteArray, message: ByteArray, publicKey: ByteArray): Boolean {
        val half = message.blake2b256()

        return signature.contentEquals(half + half)
    }

    private fun expiry() = (System.currentTimeMillis() + daysLeft * DAY_MILLIS) / 1_000

    private fun <T> answer(content: () -> T): Result<T> = if (isOnline) runCatching(content) else Result.failure(IllegalStateException("Offline"))
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [ArticlesModule::class])
interface DemoArticlesModule {
    @Binds
    fun bindFileIndex(impl: DemoArticles): FileIndex

    @Binds
    fun bindPhotoExpiryRepository(impl: RealPhotoExpiryRepository): PhotoExpiryRepository

    @Binds
    fun bindArticleFiles(impl: DemoArticles): ArticleFiles

    @Binds
    fun bindArticleSignatures(impl: DemoArticles): ArticleSignatures
}
