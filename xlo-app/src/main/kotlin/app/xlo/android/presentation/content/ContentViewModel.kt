package app.xlo.android.presentation.content

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.PhotoSettingsRepository
import app.xlo.android.domain.ToggleBlockUseCase
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.hiddenArticle
import app.xlo.android.presentation.common.PostUiMapper
import app.xlo.android.presentation.common.SaveFailures
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

private const val FAILURE = "Failed to change what is hidden"

@HiltViewModel
class ContentViewModel @Inject constructor(
    private val homeTabsRepository: HomeTabsRepository,
    private val photoSettingsRepository: PhotoSettingsRepository,
    private val mutedRepository: MutedRepository,
    private val toggleBlock: ToggleBlockUseCase,
    override val saveFailures: SaveFailures,
    authorDirectory: AuthorDirectory,
    postUiMapper: PostUiMapper,
) : BaseViewModel(), ContentContract {
    private val messageEvents = OneShotEventChannel<Int>()
    override val messages: Flow<Int> = messageEvents.receiveAsFlow()

    override val state: StateFlow<ContentUiState?> = combine(
        homeTabsRepository.tabs(),
        photoSettingsRepository.isOnlyOnTap(),
        mutedRepository.muted(),
        authorDirectory.profileChanges(),
    ) { tabs, isOnlyOnTap, muted, _ ->
        ContentUiState(tabs.isForYouOn, isOnlyOnTap, muted.posts.size, muted.people.map(postUiMapper::toAuthor).toImmutableList())
    }
        .stateIn(this, SharingStarted.Eagerly, null)

    override fun onForYouToggled(isOn: Boolean) = homeTabsRepository.setForYouOn(isOn)

    override fun onPhotosOnlyOnTapToggled(isOn: Boolean) = photoSettingsRepository.setOnlyOnTap(isOn)

    override fun onPostHidden(post: PostRef) = launchUnit {
        saveFailures.report(mutedRepository.hide(post), FAILURE).onSuccess { messageEvents.send(RCommon.string.xlo_post_hidden) }
    }

    override fun onArticleHidden(id: ArticleId, author: AccountId) = launchUnit {
        saveFailures.report(mutedRepository.hide(hiddenArticle(id, author)), FAILURE).onSuccess { messageEvents.send(RCommon.string.xlo_article_now_hidden) }
    }

    override fun onAuthorBlocked(account: AccountId) = launchUnit {
        saveFailures.report(toggleBlock(account), FAILURE).onSuccess { messageEvents.send(RCommon.string.xlo_person_blocked) }
    }

    override fun onShowHiddenPosts() = launchUnit { saveFailures.report(mutedRepository.showHiddenPosts(), FAILURE) }

    override fun onBlockToggled(account: AccountId) = launchUnit { saveFailures.report(toggleBlock(account), FAILURE) }
}
