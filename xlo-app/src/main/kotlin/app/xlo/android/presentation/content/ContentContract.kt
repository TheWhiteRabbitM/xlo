package app.xlo.android.presentation.content

import app.xlo.android.presentation.common.AuthorUiModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface ContentContract {
    /** Null for the moment it takes to read it. */
    val state: StateFlow<ContentUiState?>

    fun onForYouToggled(isOn: Boolean)

    fun onPostHidden(post: PostRef)

    fun onShowHiddenPosts()

    fun onBlockToggled(account: AccountId)
}

data class ContentUiState(val isForYouOn: Boolean, val hiddenPostCount: Int, val blocked: ImmutableList<AuthorUiModel>)
