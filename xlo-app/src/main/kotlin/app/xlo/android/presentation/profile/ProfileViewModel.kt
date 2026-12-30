package app.xlo.android.presentation.profile

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.ToggleBlockUseCase
import app.xlo.android.domain.ToggleFollowUseCase
import app.xlo.android.domain.timelineOf
import app.xlo.android.domain.toEntries
import app.xlo.android.domain.without
import app.xlo.android.presentation.common.PostUiMapper
import app.xlo.android.presentation.common.SaveFailures
import app.xlo.android.presentation.common.compose.PersonUiModel
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.common.utils.withLoading
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

@HiltViewModel(assistedFactory = ProfileViewModel.Factory::class)
class ProfileViewModel @AssistedInject constructor(
    @Assisted private val account: AccountId,
    private val knownPostsRepository: KnownPostsRepository,
    followRepository: FollowRepository,
    private val authorDirectory: AuthorDirectory,
    private val mutedRepository: MutedRepository,
    private val postUiMapper: PostUiMapper,
    private val toggleFollow: ToggleFollowUseCase,
    private val toggleBlock: ToggleBlockUseCase,
    override val saveFailures: SaveFailures,
) : BaseViewModel(), ProfileContract {
    override val state: StateFlow<LoadingState<ProfileUiState>> = combine(
        postUiMapper.toUiModels(feeds().map { it.map { feeds -> feeds.timelineOf(setOf(account), setOf(account)) } }),
        postUiMapper.toUiModels(feeds().map { it.map { feeds -> feeds.answersOf(account) } }),
        followRepository.followed(),
        postUiMapper.context(),
        mutedRepository.muted(),
    ) { result, answers, followed, context, muted ->
        result.map { posts ->
            ProfileUiState(
                person = PersonUiModel(postUiMapper.toAuthor(account), isFollowed = account in followed),
                bio = authorDirectory.profileOf(account)?.bio.orEmpty(),
                cover = authorDirectory.profileOf(account)?.cover ?: 0,
                coverPhoto = authorDirectory.profileOf(account)?.coverPhoto?.let(PostMedia::uriOf),
                isCoverPhotoCovered = context.isPhotoCovered(account),
                isBlocked = account in muted.people,
                ownFollowingCount = if (account == context.me) followed.size else null,
                posts = posts,
                replies = answers.getOrDefault(persistentListOf()),
            )
        }
    }
        .withLoading("Profile")
        .stateIn(this, SharingStarted.Eagerly, LoadingState.Loading)

    override fun onFollowToggled() = launchUnit {
        saveFailures.report(toggleFollow(account), "Failed to change the follow state")
    }

    override fun onBlockToggled() = launchUnit {
        saveFailures.report(toggleBlock(account), "Failed to change the block state")
    }

    // The others are needed for what the account shared.
    private fun feeds(): Flow<Result<PublicFeeds>> = combine(
        knownPostsRepository.feedOf(account),
        knownPostsRepository.feeds().map { it.getOrDefault(PublicFeeds.EMPTY) }.onStart { emit(PublicFeeds.EMPTY) },
        authorDirectory.me,
        mutedRepository.muted(),
    ) { result, known, me, muted ->
        result.map { own ->
            val read = if (account == me) emptyList() else own.reactions
            PublicFeeds((own.posts + known.posts).distinctBy { it.ref }, (known.reactions + read).distinct()).without(muted)
        }
    }

    private fun PublicFeeds.answersOf(account: AccountId) = posts
        .filter { post -> post.author == account && post.replyTo.let { it != null && it.author != account } }
        .sortedByDescending { it.createdAtSeconds }
        .toEntries()

    @AssistedFactory
    interface Factory {
        fun create(account: AccountId): ProfileViewModel
    }
}
