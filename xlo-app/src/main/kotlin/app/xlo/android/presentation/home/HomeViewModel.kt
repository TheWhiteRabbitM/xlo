package app.xlo.android.presentation.home

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.HomeTabs
import app.xlo.android.domain.HomeTabsRepository
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.TimelineEntry
import app.xlo.android.domain.timelineOf
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.withLoading
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    knownPostsRepository: KnownPostsRepository,
    followRepository: FollowRepository,
    private val authorDirectory: AuthorDirectory,
    postUiMapper: PostUiMapper,
    private val homeTabsRepository: HomeTabsRepository,
) : BaseViewModel(), HomeContract {
    override val me: StateFlow<AuthorUiModel?> = postUiMapper.me(this)

    override val tabs: StateFlow<HomeTabs?> = homeTabsRepository.tabs().stateIn(this, SharingStarted.Eagerly, null)

    override val state: StateFlow<LoadingState<HomeUiState>> = combine(
        postUiMapper.toUiModels(followedPosts(knownPostsRepository, followRepository)),
        followRepository.followed(),
    ) { result, followed ->
        result.map { posts -> HomeUiState(posts, followingCount = followed.size) }
    }
        .withLoading("Home")
        .stateIn(this, SharingStarted.Eagerly, LoadingState.Loading)

    override fun onTabSelected(isForYou: Boolean) = homeTabsRepository.selectForYou(isForYou)

    // The user's own shares stay in their profile: here they would move the post away from under the finger.
    private fun followedPosts(knownPostsRepository: KnownPostsRepository, followRepository: FollowRepository): Flow<Result<List<TimelineEntry>>> {
        return combine(knownPostsRepository.feeds(), followRepository.followed(), authorDirectory.me) { result, followed, me ->
            result.map { it.timelineOf(authors = followed + setOfNotNull(me), sharers = followed) }
        }
    }
}
