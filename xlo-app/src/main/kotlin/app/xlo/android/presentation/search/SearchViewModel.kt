package app.xlo.android.presentation.search

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.ToggleFollowUseCase
import app.xlo.android.domain.toEntries
import app.xlo.android.presentation.common.PostUiMapper
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.SaveFailures
import app.xlo.android.presentation.common.compose.PersonUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    knownPostsRepository: KnownPostsRepository,
    followRepository: FollowRepository,
    authorDirectory: AuthorDirectory,
    private val postUiMapper: PostUiMapper,
    private val toggleFollow: ToggleFollowUseCase,
    override val saveFailures: SaveFailures,
) : BaseViewModel(), SearchContract {
    override val query = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    private val people = query.flatMapLatest(authorDirectory::search)

    override val state: StateFlow<SearchUiState> = combine(
        query,
        people,
        followRepository.followed(),
        postUiMapper.toUiModels(knownPostsRepository.feeds().map { result -> result.map { it.posts.toEntries() } })
            .map<Result<ImmutableList<PostUiModel>>, Result<ImmutableList<PostUiModel>>?> { it }
            .onStart { emit(null) },
    ) { query, peopleResult, followed, postsResult ->
        val term = query.trim()

        SearchUiState(
            term = term,
            isComplete = peopleResult.isSuccess && postsResult?.isSuccess == true,
            people = peopleResult.getOrDefault(emptyList())
                .map { PersonUiModel(postUiMapper.toAuthor(it), isFollowed = it in followed) }
                .toImmutableList(),
            posts = postsResult?.getOrNull().orEmpty()
                .filter { term.isNotEmpty() && it.text.contains(term, ignoreCase = true) }
                .toImmutableList(),
        )
    }
        .stateIn(this, SharingStarted.Eagerly, EMPTY_SEARCH)

    override fun onQueryChanged(query: String) {
        this.query.value = query
    }

    override fun onFollowToggled(account: AccountId) = launchUnit {
        saveFailures.report(toggleFollow(account), "Failed to change the follow state")
    }
}

private val EMPTY_SEARCH = SearchUiState(term = "", isComplete = false, people = persistentListOf(), posts = persistentListOf())
