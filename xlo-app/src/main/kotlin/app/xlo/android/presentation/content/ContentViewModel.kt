package app.xlo.android.presentation.content

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.ToggleBlockUseCase
import app.xlo.android.presentation.common.PostUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

private const val FAILURE = "Failed to change what is hidden"

@HiltViewModel
class ContentViewModel @Inject constructor(
    private val homeTabsRepository: HomeTabsRepository,
    private val mutedRepository: MutedRepository,
    private val toggleBlock: ToggleBlockUseCase,
    authorDirectory: AuthorDirectory,
    postUiMapper: PostUiMapper,
) : BaseViewModel(), ContentContract {
    override val state: StateFlow<ContentUiState?> = combine(
        homeTabsRepository.tabs(),
        mutedRepository.muted(),
        authorDirectory.profileChanges(),
    ) { tabs, muted, _ ->
        ContentUiState(tabs.isForYouOn, muted.posts.size, muted.people.map(postUiMapper::toAuthor).toImmutableList())
    }
        .stateIn(this, SharingStarted.Eagerly, null)

    override fun onForYouToggled(isOn: Boolean) = homeTabsRepository.setForYouOn(isOn)

    override fun onPostHidden(post: PostRef) = launchUnit { mutedRepository.hide(post).logFailure(FAILURE) }

    override fun onShowHiddenPosts() = launchUnit { mutedRepository.showHiddenPosts().logFailure(FAILURE) }

    override fun onBlockToggled(account: AccountId) = launchUnit { toggleBlock(account).logFailure(FAILURE) }
}
