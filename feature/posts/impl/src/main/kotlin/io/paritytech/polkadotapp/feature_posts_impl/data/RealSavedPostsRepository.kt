package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedOwner
import io.paritytech.polkadotapp.feature_posts_api.domain.SavedPosts
import io.paritytech.polkadotapp.feature_posts_api.domain.SavedPostsRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import io.paritytech.polkadotapp.feature_posts_impl.data.codec.FeedCodec
import io.paritytech.polkadotapp.feature_posts_impl.data.storage.OwnFeedStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transformLatest
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

// A post that the network has kept comes back within seconds.
private val ARRIVING_TIME = 1.minutes

private class Missing(val posts: List<PublicPost>, val arrivingFor: Duration)

@OptIn(ExperimentalCoroutinesApi::class)
class RealSavedPostsRepository @Inject constructor(
    private val feedOwner: FeedOwner,
    private val latestOwnFeed: LatestOwnFeed,
    private val ownFeedStorage: OwnFeedStorage,
    private val ownFeedOnNetwork: OwnFeedOnNetwork,
    private val ownFeedEditor: OwnFeedEditor,
    private val feedCodec: FeedCodec,
) : SavedPostsRepository {
    override fun savedPosts(): Flow<SavedPosts> = feedOwner.account.flatMapLatest { me -> if (me == null) flowOf(SavedPosts.NONE) else savedPostsOf(me) }

    override suspend fun publishAgain(): Result<Unit> = ownFeedEditor.edit { own ->
        if (own.complete == own.onNetwork) null else FeedEdit(own.complete, newestKept = 0)
    }
        .map { }

    private fun savedPostsOf(me: AccountId): Flow<SavedPosts> = combine(
        latestOwnFeed.feedOf(me),
        ownFeedOnNetwork.answer,
        ownFeedEditor.publications,
    ) { _, answer, publications ->
        Missing(
            posts = answer?.takeIf { it.author == me }?.let(::postsMissingFrom).orEmpty(),
            arrivingFor = publications[me]?.let { ARRIVING_TIME - it.elapsedNow() } ?: Duration.ZERO,
        )
    }
        .transformLatest { missing ->
            if (missing.posts.isNotEmpty() && missing.arrivingFor.isPositive()) {
                emit(SavedPosts(missing.posts, areArriving = true))
                delay(missing.arrivingFor)
            }
            emit(SavedPosts(missing.posts, areArriving = false))
        }

    // A feed that did not come from this phone is newer: what it lacks was deleted from another one.
    private fun postsMissingFrom(answer: OwnFeedAnswer): List<PublicPost> {
        val isNewer = answer.data != null && !ownFeedStorage.isReplaced(answer.author, answer.data)
        val online = answer.data?.let { feedCodec.decode(it).getOrNull() }?.posts.orEmpty()

        return if (isNewer) emptyList() else (ownFeedStorage.feedOf(answer.author).posts - online.toSet()).map { it.toPost(answer.author) }
    }
}
