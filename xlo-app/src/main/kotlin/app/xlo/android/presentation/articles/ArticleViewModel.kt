package app.xlo.android.presentation.articles

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.Muted
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.articles.Article
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.ArticleRepository
import app.xlo.android.domain.articles.MarkdownBlock
import app.xlo.android.domain.articles.NotAnArticleException
import app.xlo.android.domain.articles.titleOfArticle
import app.xlo.android.domain.articles.toMarkdownBlocks
import app.xlo.android.presentation.common.PostUiMapper
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.logFailure
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.days

private val SOON = 3.days

@HiltViewModel(assistedFactory = ArticleViewModel.Factory::class)
class ArticleViewModel @AssistedInject constructor(
    @Assisted private val id: ArticleId,
    private val articleRepository: ArticleRepository,
    private val postUiMapper: PostUiMapper,
    private val authorDirectory: AuthorDirectory,
    private val dispatchers: CoroutineDispatchers,
    mutedRepository: MutedRepository,
) : BaseViewModel(), ArticleContract {
    private val attempts = MutableStateFlow(0)

    override val state: StateFlow<ArticleUiState> = combine(
        onEachAttempt { readArticle() },
        onEachAttempt { readExpiry() },
        mutedRepository.muted(),
        authorDirectory.profileChanges(),
    ) { article, expiry, muted, _ -> toUiState(article, expiry ?: ArticleExpiryUiState.Reading, muted) }
        .stateIn(this, SharingStarted.Eagerly, ArticleUiState.Loading)

    override fun onRetry() {
        attempts.value++
    }

    /** Null while it is being read. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> onEachAttempt(read: suspend () -> T): Flow<T?> = attempts.flatMapLatest {
        flow {
            emit(null)
            emit(read())
        }
    }

    private suspend fun readArticle(): Result<ReadArticle> = articleRepository.article(id)
        .logFailure("Failed to open an article")
        .map { withContext(dispatchers.computation) { ReadArticle(it, titleOfArticle(it.markdown), it.markdown.toMarkdownBlocks().toImmutableList()) } }

    private suspend fun readExpiry(): ArticleExpiryUiState = articleRepository.expiryOf(id)
        .logFailure("Failed to read how long an article stays")
        .fold(
            onSuccess = { if (it == null) ArticleExpiryUiState.Gone else ArticleExpiryUiState.Until(it, isSoon = it < System.currentTimeMillis() / 1_000 + SOON.inWholeSeconds) },
            onFailure = { ArticleExpiryUiState.Unknown },
        )

    private fun toUiState(read: Result<ReadArticle>?, expiry: ArticleExpiryUiState, muted: Muted): ArticleUiState = when {
        read == null -> ArticleUiState.Loading
        else -> read.fold(
            onSuccess = { toUiState(it, expiry, muted) },
            onFailure = { if (it is NotAnArticleException) ArticleUiState.Unreadable else ArticleUiState.Unreachable },
        )
    }

    private fun toUiState(read: ReadArticle, expiry: ArticleExpiryUiState, muted: Muted): ArticleUiState {
        val author = read.article.author
        val isHidden = read.article.hiddenAs?.let(muted::hides) == true

        return if (isHidden) {
            ArticleUiState.Hidden
        } else {
            ArticleUiState.Shown(
                id = id,
                title = read.title,
                author = author?.let(postUiMapper::toAuthor),
                isMine = author != null && author == authorDirectory.me.value,
                expiry = expiry,
                blocks = read.blocks,
            )
        }
    }

    private class ReadArticle(val article: Article, val title: String?, val blocks: ImmutableList<MarkdownBlock>)

    @AssistedFactory
    interface Factory {
        fun create(id: ArticleId): ArticleViewModel
    }
}
