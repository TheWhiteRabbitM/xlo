package app.xlo.android.presentation.articles

import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.MarkdownBlock
import app.xlo.android.presentation.common.AuthorUiModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface ArticleContract {
    val state: StateFlow<ArticleUiState>

    fun onRetry()
}

sealed interface ArticleUiState {
    data object Loading : ArticleUiState

    data object Unreachable : ArticleUiState

    data object Unreadable : ArticleUiState

    data object Hidden : ArticleUiState

    /** @property author null when nobody can say who wrote it */
    data class Shown(
        val id: ArticleId,
        val title: String?,
        val author: AuthorUiModel?,
        val isMine: Boolean,
        val expiry: ArticleExpiryUiState,
        val blocks: ImmutableList<MarkdownBlock>,
    ) : ArticleUiState
}

sealed interface ArticleExpiryUiState {
    data object Reading : ArticleExpiryUiState

    data object Unknown : ArticleExpiryUiState

    data object Gone : ArticleExpiryUiState

    /** @property isSoon whether a link sent now may stop working before it is read */
    data class Until(val seconds: Long, val isSoon: Boolean) : ArticleExpiryUiState
}
