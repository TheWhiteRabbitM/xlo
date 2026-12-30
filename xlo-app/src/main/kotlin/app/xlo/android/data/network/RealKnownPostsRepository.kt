package app.xlo.android.data.network

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.without
import io.paritytech.polkadotapp.chains.multiNetwork.KnownChains
import io.paritytech.polkadotapp.chains.multiNetwork.connection.ChainConnectionRefCounter
import io.paritytech.polkadotapp.chains.multiNetwork.connection.withConnectionEnabled
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.ReactionRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.TimelineRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

private const val KEEP_LISTENING_MILLIS = 5_000L

private val NAMES_LIMIT = 20.seconds
private val ANSWER_LIMIT = 60.seconds

// On a slow network the answers come one group of people at a time.
private val LAST_ANSWER_WAIT = 3.seconds

@Singleton
class RealKnownPostsRepository @Inject constructor(
    private val timelineRepository: TimelineRepository,
    followRepository: FollowRepository,
    reactionRepository: ReactionRepository,
    private val authorDirectory: AuthorDirectory,
    private val mutedRepository: MutedRepository,
    private val connections: ChainConnectionRefCounter,
    private val knownChains: KnownChains,
    dispatchers: CoroutineDispatchers,
) : KnownPostsRepository {
    private val accounts = combine(followRepository.followed(), authorDirectory.everybody(), authorDirectory.me) { followed, everybody, me ->
        everybody + followed + setOfNotNull(me)
    }.distinctUntilChanged()

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.computation)

    // Every screen needs these posts: sharing them keeps a single subscription open on the node.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val published = accounts.flatMapLatest(timelineRepository::feedsOf).shared()

    private val visible = combine(
        published,
        reactionRepository.own(),
        authorDirectory.me,
        mutedRepository.muted(),
    ) { result, own, me, muted ->
        // The user's taps count at once, without waiting for the network to send them back.
        result.map { feeds -> PublicFeeds(feeds.posts, own + feeds.reactions.filter { it.author != me }).without(muted) }
    }.shared()

    override fun feeds(): Flow<Result<PublicFeeds>> = visible

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun feedOf(author: AccountId): Flow<Result<PublicFeeds>> = accounts
        .map { author in it }
        .distinctUntilChanged()
        .flatMapLatest { isKnown -> if (isKnown) published.map { result -> result.map { it.writtenBy(author) } } else feedAskedAlone(author) }

    // While the usernames are loading nobody is known: this waits, and is dropped as soon as the author turns up.
    private fun feedAskedAlone(author: AccountId): Flow<Result<PublicFeeds>> = flow {
        val everybody = withTimeoutOrNull(NAMES_LIMIT) { authorDirectory.everybody().first { it.isNotEmpty() } }.orEmpty()
        if (author !in everybody) emitAll(timelineRepository.feedsOf(setOf(author)))
    }

    private fun PublicFeeds.writtenBy(author: AccountId) = PublicFeeds(posts.filter { it.author == author }, reactions.filter { it.author == author })

    private fun <T> Flow<T>.shared(): Flow<T> = shareIn(scope, SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS), replay = 1)

    // The connection is off while the app is closed, unless somebody asks for it.
    @OptIn(FlowPreview::class)
    override suspend fun fresh(): Result<PublicFeeds> = connections.withConnectionEnabled(knownChains.people, "XloAlerts") {
        withTimeoutOrNull(NAMES_LIMIT) { authorDirectory.everybody().first { it.isNotEmpty() } }
        val answers = timelineRepository.feedsOf(accounts.first()).filter { it.isSuccess }

        withTimeoutOrNull(ANSWER_LIMIT) { answers.debounce(LAST_ANSWER_WAIT).first() }
            ?.map { it.without(mutedRepository.muted().first()) }
            ?: Result.failure(IllegalStateException("The network did not answer"))
    }
}
