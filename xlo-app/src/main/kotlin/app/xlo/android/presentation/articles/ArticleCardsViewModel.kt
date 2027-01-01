package app.xlo.android.presentation.articles

import androidx.compose.runtime.Immutable
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.articles.Article
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.ArticleRepository
import app.xlo.android.domain.articles.NotAnArticleException
import app.xlo.android.domain.articles.RichPicture
import app.xlo.android.domain.articles.pictureOfArticle
import app.xlo.android.domain.articles.titleOfArticle
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What posts show of the articles they link to. */
interface ArticleCardsContract {
    /** An article that is not here shows as a plain link. */
    val cards: StateFlow<ImmutableMap<ArticleId, ArticleCardUiModel>>

    /** @param isDownloadAllowed false when only an article that is already on the phone may be shown */
    fun onLinkShown(id: ArticleId, isDownloadAllowed: Boolean)
}

/**
 * @property author null when nobody can say who wrote it
 * @property picture the first of the article, null when it has none that the network keeps
 */
@Immutable
data class ArticleCardUiModel(val title: String?, val author: AuthorUiModel?, val picture: RichPicture?)

@HiltViewModel
class ArticleCardsViewModel @Inject constructor(
    private val articleRepository: ArticleRepository,
    private val dispatchers: CoroutineDispatchers,
    postUiMapper: PostUiMapper,
    mutedRepository: MutedRepository,
    authorDirectory: AuthorDirectory,
) : BaseViewModel(), ArticleCardsContract {
    private val articles = MutableStateFlow<Map<ArticleId, LinkedArticle>>(emptyMap())
    private val asked = mutableSetOf<ArticleId>()

    override val cards: StateFlow<ImmutableMap<ArticleId, ArticleCardUiModel>> = combine(
        articles,
        mutedRepository.muted(),
        authorDirectory.profileChanges(),
    ) { articles, muted, _ ->
        articles.filterValues { it.hiddenAs?.let(muted::hides) != true }
            .mapValues { (_, article) -> ArticleCardUiModel(article.title, article.author?.let(postUiMapper::toAuthor), article.picture) }
            .toImmutableMap()
    }
        .stateIn(this, SharingStarted.Eagerly, persistentMapOf())

    override fun onLinkShown(id: ArticleId, isDownloadAllowed: Boolean) = launchUnit {
        if (id in articles.value) return@launchUnit

        val saved = articleRepository.savedArticle(id)
        val article = if (saved == null && isDownloadAllowed && asked.add(id)) download(id) else saved
        if (article != null) {
            val linked = withContext(dispatchers.computation) {
                LinkedArticle(titleOfArticle(article.markdown), article.author, pictureOfArticle(article.markdown), article.hiddenAs)
            }
            articles.update { it + (id to linked) }
        }
    }

    private suspend fun download(id: ArticleId): Article? = articleRepository.article(id)
        .logFailure("Failed to load the article of a post")
        // What is not an article never becomes one, the rest can be asked for again.
        .onFailure { if (it !is NotAnArticleException) asked -= id }
        .getOrNull()

    private class LinkedArticle(val title: String?, val author: AccountId?, val picture: RichPicture?, val hiddenAs: PostRef?)
}
