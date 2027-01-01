package app.xlo.android.presentation.content

import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.SaveFailures
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ContentContract {
    /** Null for the moment it takes to read it. */
    val state: StateFlow<ContentUiState?>

    /** Emits the string to show. */
    val messages: Flow<Int>
    val saveFailures: SaveFailures

    fun onForYouToggled(isOn: Boolean)

    fun onPhotosOnlyOnTapToggled(isOn: Boolean)

    fun onPostHidden(post: PostRef)

    fun onArticleHidden(id: ArticleId, author: AccountId)

    fun onAuthorBlocked(account: AccountId)

    fun onShowHiddenPosts()

    fun onBlockToggled(account: AccountId)
}

data class ContentUiState(val isForYouOn: Boolean, val arePhotosOnlyOnTap: Boolean, val hiddenPostCount: Int, val blocked: ImmutableList<AuthorUiModel>)
