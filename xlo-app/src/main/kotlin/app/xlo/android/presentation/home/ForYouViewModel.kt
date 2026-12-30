package app.xlo.android.presentation.home

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.TimelineEntry
import app.xlo.android.domain.forYou
import app.xlo.android.presentation.common.PostUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

// Reading everybody takes about 15 seconds when all goes well.
private val ANSWER_LIMIT = 40.seconds

@HiltViewModel
class ForYouViewModel @Inject constructor(
    knownPostsRepository: KnownPostsRepository,
    followRepository: FollowRepository,
    private val authorDirectory: AuthorDirectory,
    private val postUiMapper: PostUiMapper,
    private val currentTimeContext: CurrentTimeContext,
    dispatchers: CoroutineDispatchers,
) : BaseViewModel(), ForYouContract {
    private val isAtTop = MutableStateFlow(true)
    private val refreshes = MutableStateFlow(0)

    private val retries = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val isLate = retries.transformLatest {
        emit(false)
        delay(ANSWER_LIMIT)
        emit(true)
    }

    private val rankings = combine(knownPostsRepository.feedsOfEverybody(), followRepository.followed(), authorDirectory.me, refreshes, ::Input)
        .runningFold<Input, Result<Ranking>?>(null) { previous, input -> next(previous?.getOrNull(), input) }

    private val shown = combine(rankings, postUiMapper.context()) { result, context ->
        result?.map { ForYouUiState(postUiMapper.toUiModels(it.entries, context), it.hasNewPosts, it.number) }
    }.flowOn(dispatchers.computation)

    override val state: StateFlow<LoadingState<ForYouUiState>> = combine(shown, isLate) { result, isLate ->
        val state = result?.getOrNull()
        when {
            state != null -> LoadingState.Loaded(state)
            isLate -> LoadingState.Error(result?.exceptionOrNull() ?: IllegalStateException("The usernames did not arrive"))
            else -> LoadingState.Loading
        }
    }
        .stateIn(this, SharingStarted.Eagerly, LoadingState.Loading)

    override fun onAtTopChanged(isAtTop: Boolean) {
        this.isAtTop.value = isAtTop
    }

    override fun onRefresh() = refreshes.update { it + 1 }

    override fun onRetry() {
        authorDirectory.retryNames()
        retries.update { it + 1 }
    }

    private fun next(previous: Ranking?, input: Input): Result<Ranking> = input.feeds.fold(
        onSuccess = { Result.success(rank(previous, input, it)) },
        onFailure = { if (previous == null) Result.failure(it) else Result.success(previous) },
    )

    // Posts never change place while they are being read: only new ones, or the user, put them in order again.
    private fun rank(previous: Ranking?, input: Input, feeds: PublicFeeds): Ranking {
        val fresh = feeds.forYou(input.me, input.followed, currentTimeContext.currentTime().epochSeconds)
        val newPosts = fresh.map { it.post }.filter { it.ref !in previous?.known.orEmpty() }
        val isDue = previous == null || previous.entries.isEmpty() || previous.refreshes != input.refreshes || previous.me != input.me ||
            (newPosts.isNotEmpty() && isAtTop.value) || newPosts.any { it.author == input.me }

        return if (isDue) {
            Ranking(fresh, feeds.posts.map { it.ref }.toSet(), hasNewPosts = false, number = (previous?.number ?: 0) + 1, input.refreshes, input.me)
        } else {
            val present = feeds.posts.map { it.ref }.toSet()
            Ranking(previous.entries.filter { it.post.ref in present }, previous.known, newPosts.isNotEmpty(), previous.number, input.refreshes, input.me)
        }
    }

    private class Input(val feeds: Result<PublicFeeds>, val followed: Set<AccountId>, val me: AccountId?, val refreshes: Int)

    /** @property known all the posts there were when the order was made, shown or not. */
    private class Ranking(val entries: List<TimelineEntry>, val known: Set<PostRef>, val hasNewPosts: Boolean, val number: Int, val refreshes: Int, val me: AccountId?)
}
