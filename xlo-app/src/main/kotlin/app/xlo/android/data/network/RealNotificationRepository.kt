package app.xlo.android.data.network

import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.NotificationKind
import app.xlo.android.domain.NotificationRepository
import app.xlo.android.domain.XloNotification
import io.paritytech.polkadotapp.common.data.storage.preferences.Preferences
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReaction
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

private const val SEEN_UNTIL_KEY = "XloNotificationsSeenUntil"

class RealNotificationRepository @Inject constructor(
    private val knownPostsRepository: KnownPostsRepository,
    private val authorDirectory: AuthorDirectory,
    private val preferences: Preferences,
    private val currentTimeContext: CurrentTimeContext,
) : NotificationRepository {
    override fun notifications(): Flow<Result<List<XloNotification>>> = combine(
        knownPostsRepository.feeds(),
        authorDirectory.me,
        authorDirectory.profileChanges(),
    ) { result, me, _ ->
        result.map { feeds -> if (me == null) emptyList() else feeds.notificationsFor(me) }
    }

    override suspend fun freshUnseen(): Result<List<XloNotification>> = knownPostsRepository.fresh().map { feeds ->
        val seenUntil = preferences.getLong(SEEN_UNTIL_KEY, 0)

        authorDirectory.me.value?.let { feeds.notificationsFor(it) }.orEmpty().filter { it.createdAtSeconds > seenUntil }
    }

    override fun unseenCount(): Flow<Int> = combine(notifications(), preferences.longFlow(SEEN_UNTIL_KEY, 0)) { result, seenUntil ->
        result.getOrDefault(emptyList()).count { it.createdAtSeconds > seenUntil }
    }

    override fun markAllSeen() = preferences.putLong(SEEN_UNTIL_KEY, currentTimeContext.currentTime().epochSeconds)

    private fun PublicFeeds.notificationsFor(me: AccountId): List<XloNotification> {
        val mine = posts.filter { it.author == me }.associateBy { it.ref }
        val written = posts.filter { it.author != me }.mapNotNull { post ->
            kindOf(post, me)?.let { XloNotification(it, post.author, post, post.createdAtSeconds) }
        }
        val reacted = reactions.filter { it.author != me }.mapNotNull { reaction ->
            mine[reaction.post]?.let { XloNotification(kindOf(reaction), reaction.author, it, reaction.createdAtSeconds) }
        }

        return (written + reacted).sortedByDescending { it.createdAtSeconds }
    }

    private fun kindOf(post: PublicPost, me: AccountId): NotificationKind? = when {
        post.replyTo?.author == me -> NotificationKind.Reply
        post.quote?.author == me -> NotificationKind.Quote
        post.mentions(me) -> NotificationKind.Mention
        else -> null
    }

    private fun kindOf(reaction: PostReaction): NotificationKind = when (reaction.kind) {
        PostReactionKind.Share -> NotificationKind.Share
        PostReactionKind.Like -> NotificationKind.Like
    }

    private fun PublicPost.mentions(account: AccountId): Boolean {
        val handle = authorDirectory.profileOf(account)?.handle ?: return false

        return Regex(Regex.escape(handle) + "(?!\\w|[.-]\\d)", RegexOption.IGNORE_CASE).containsMatchIn(text)
    }
}
