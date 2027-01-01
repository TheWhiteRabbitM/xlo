package app.xlo.android.data.articles

import android.content.Context
import app.xlo.android.domain.articles.Article
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.ArticleRepository
import app.xlo.android.domain.articles.ListedArticle
import app.xlo.android.domain.articles.NotAnArticleException
import app.xlo.android.domain.articles.RecentArticles
import app.xlo.android.domain.articles.titleOfArticle
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val FOLDER = "articles"
private const val OTHER_FILES = "other_files.txt"
private const val MAX_OTHER_FILES = 2_000

// The largest article seen is 25 KB, and most of the larger files are photos.
private const val MAX_ARTICLE_BYTES = 128 * 1024
private val LISTED_BYTES = 300L..64 * 1024L

// Anybody can fill the network with files: these keep one look at the list small.
private const val MAX_LOOKED_FILES = 150
private const val MAX_LOOKED_BYTES = 2_500_000L
private const val FILES_AT_ONCE = 4

fun interface ArticleFiles {
    suspend fun read(id: ArticleId): Result<ByteArray>
}

@Singleton
class RealArticleRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val files: ArticleFiles,
    private val index: FileIndex,
    private val signatures: ArticleSignatures,
    private val dispatchers: CoroutineDispatchers,
) : ArticleRepository {
    private val folder by lazy { File(context.cacheDir, FOLDER) }
    private val otherFiles by lazy { File(folder, OTHER_FILES) }

    override suspend fun article(id: ArticleId): Result<Article> = withContext(dispatchers.io) {
        val saved = fileOf(id)

        if (saved.exists()) {
            readSaved(id)
        } else {
            files.read(id).flatMap { bytes ->
                if (bytes.size > MAX_ARTICLE_BYTES) {
                    Result.failure(NotAnArticleException())
                } else {
                    signatures.read(id, bytes).onSuccess { save(saved, bytes).logFailure("Failed to keep an article") }
                }
            }
        }
    }

    override suspend fun savedArticle(id: ArticleId): Article? = withContext(dispatchers.io) {
        if (fileOf(id).exists()) readSaved(id).logFailure("Failed to read a saved article").getOrNull() else null
    }

    override suspend fun expiryOf(id: ArticleId): Result<Long?> = withContext(dispatchers.io) { index.expiriesOf(setOf(id)).map { it[id] } }

    override fun recent(): Flow<Result<RecentArticles>> = flow {
        index.files().logFailure("Failed to read which files the network has").fold(
            onSuccess = { lookThrough(it) },
            onFailure = { emit(Result.failure(it)) },
        )
    }.flowOn(dispatchers.io)

    private fun fileOf(id: ArticleId) = File(folder, id.cid)

    private suspend fun readSaved(id: ArticleId): Result<Article> = runCancellableCatching { fileOf(id).readBytes() }.flatMap { signatures.read(id, it) }

    private suspend fun FlowCollector<Result<RecentArticles>>.lookThrough(indexed: List<IndexedFile>) {
        val others = knownOtherFiles()
        val batches = indexed.filter { it.size in LISTED_BYTES && it.id.cid !in others }.withinLimits().chunked(FILES_AT_ONCE)
        val found = mutableListOf<ListedArticle>()
        val refused = mutableListOf<String>()
        var hasGaps = false

        emit(Result.success(RecentArticles(emptyList(), isComplete = batches.isEmpty(), hasGaps = false)))
        batches.forEachIndexed { number, batch ->
            val answers = coroutineScope { batch.map { file -> async { file to article(file.id) } }.awaitAll() }
            answers.forEach { (file, answer) ->
                answer.fold(
                    onSuccess = { found += ListedArticle(it, titleOfArticle(it.markdown), file.expiresAtSeconds) },
                    onFailure = { if (it is NotAnArticleException) refused += file.id.cid else hasGaps = true },
                )
            }
            emit(Result.success(RecentArticles(found.forReaders(), isComplete = number == batches.lastIndex, hasGaps)))
        }
        if (refused.isNotEmpty()) save(otherFiles, (others + refused).takeLast(MAX_OTHER_FILES).joinToString("\n").encodeToByteArray())
    }

    private fun List<IndexedFile>.withinLimits(): List<IndexedFile> {
        var bytes = 0L

        return take(MAX_LOOKED_FILES).takeWhile { file ->
            bytes += file.size
            bytes <= MAX_LOOKED_BYTES
        }
    }

    // Authors store a corrected article again, and only the last one matters.
    private fun List<ListedArticle>.forReaders(): List<ListedArticle> = filter { it.article.author != null }
        .distinctBy { if (it.title == null) it.article.id else it.article.author to it.title }

    private fun knownOtherFiles(): List<String> = if (otherFiles.exists()) runCatching { otherFiles.readLines() }.getOrDefault(emptyList()) else emptyList()

    private fun save(file: File, bytes: ByteArray): Result<Unit> = runCatching {
        folder.mkdirs()
        val unfinished = File(folder, UUID.randomUUID().toString())
        unfinished.writeBytes(bytes)
        check(unfinished.renameTo(file)) { "Rename failed" }
    }
}
