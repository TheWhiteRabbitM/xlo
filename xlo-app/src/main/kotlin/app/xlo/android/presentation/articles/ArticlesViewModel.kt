package app.xlo.android.presentation.articles

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.Muted
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.ArticleRepository
import app.xlo.android.domain.articles.ListedArticle
import app.xlo.android.domain.articles.RecentArticles
import app.xlo.android.domain.articles.articleIdIn
import app.xlo.android.presentation.common.PostUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.launchUnit
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime

private val NOTHING_YET = RecentArticles(emptyList(), isComplete = false, hasGaps = false)
private val FRESH_FOR = 10.minutes

@HiltViewModel
class ArticlesViewModel @Inject constructor(
    private val articleRepository: ArticleRepository,
    private val postUiMapper: PostUiMapper,
    private val currentTimeContext: CurrentTimeContext,
    mutedRepository: MutedRepository,
    authorDirectory: AuthorDirectory,
) : BaseViewModel(), ArticlesContract {
    private val address = MutableStateFlow(WrittenAddress(text = "", isWrong = false))

    /** When the last look started, null before the first one. */
    private val lookedAt = MutableStateFlow<Long?>(null)
    private var hasFailed = false

    private val openedEvents = OneShotEventChannel<ArticleId>()
    override val opened: Flow<ArticleId> = openedEvents.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val recent: Flow<Result<RecentArticles>> = lookedAt.filterNotNull()
        .flatMapLatest { articleRepository.recent().onEach { hasFailed = it.isFailure }.onStart { emit(Result.success(NOTHING_YET)) } }
        .onStart { emit(Result.success(NOTHING_YET)) }

    override val state: StateFlow<ArticlesUiState> = combine(
        address,
        recent,
        mutedRepository.muted(),
        authorDirectory.profileChanges(),
    ) { address, recent, muted, _ ->
        ArticlesUiState(address.text, address.isWrong, recent.fold(onSuccess = { it.toUiState(muted) }, onFailure = { ArticleListUiState.Failed }))
    }
        .stateIn(this, SharingStarted.Eagerly, ArticlesUiState("", isAddressWrong = false, EMPTY_LIST))

    override fun onShown() {
        val isFresh = lookedAt.value?.let { now() - it < FRESH_FOR.inWholeMilliseconds } == true
        if (hasFailed || !isFresh) look()
    }

    override fun onRetry() = look()

    override fun onAddressChanged(address: String) {
        this.address.value = WrittenAddress(address, isWrong = false)
    }

    override fun onOpenClicked() = launchUnit {
        val id = articleIdIn(address.value.text)
        address.value = if (id == null) address.value.copy(isWrong = true) else WrittenAddress(text = "", isWrong = false)
        id?.let { openedEvents.send(it) }
    }

    private fun look() {
        hasFailed = false
        lookedAt.value = now()
    }

    @OptIn(ExperimentalTime::class)
    private fun now(): Long = currentTimeContext.currentTime().toEpochMilliseconds()

    private fun RecentArticles.toUiState(muted: Muted) = ArticleListUiState.Found(
        articles = articles.filterNot { listed -> listed.article.hiddenAs?.let(muted::hides) == true }.mapNotNull(::toRow).toImmutableList(),
        isComplete = isComplete,
        hasGaps = hasGaps,
    )

    private fun toRow(listed: ListedArticle): ArticleRowUiModel? = listed.article.author?.let { author ->
        ArticleRowUiModel(listed.article.id, listed.title, postUiMapper.toAuthor(author), listed.expiresAtSeconds)
    }

    private data class WrittenAddress(val text: String, val isWrong: Boolean)
}

private val EMPTY_LIST = ArticleListUiState.Found(persistentListOf(), isComplete = false, hasGaps = false)
