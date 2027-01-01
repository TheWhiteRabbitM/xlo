package app.xlo.android.presentation.articles

import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.presentation.common.AuthorUiModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ArticlesContract {
    val state: StateFlow<ArticlesUiState>

    /** Emits the article whose address the user wrote. */
    val opened: Flow<ArticleId>

    /** Looks for articles, if it did not do it a short while ago. */
    fun onShown()

    fun onRetry()

    fun onAddressChanged(address: String)

    fun onOpenClicked()
}

data class ArticlesUiState(val address: String, val isAddressWrong: Boolean, val list: ArticleListUiState)

sealed interface ArticleListUiState {
    data object Failed : ArticleListUiState

    data class Found(val articles: ImmutableList<ArticleRowUiModel>, val isComplete: Boolean, val hasGaps: Boolean) : ArticleListUiState
}

data class ArticleRowUiModel(val id: ArticleId, val title: String?, val author: AuthorUiModel, val expiresAtSeconds: Long)
