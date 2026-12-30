package app.xlo.android.presentation.common

import androidx.compose.runtime.Immutable
import app.xlo.android.data.media.toInlineImageUri
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.EntryReason
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.Muted
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.PhotoSettingsRepository
import app.xlo.android.domain.TimelineEntry
import app.xlo.android.domain.signatureOf
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.toSubstrateAddress
import io.paritytech.polkadotapp.design.components.avatar.AvatarUiModel
import io.paritytech.polkadotapp.design.configs.colors.AvatarColorScheme
import io.paritytech.polkadotapp.feature_posts_api.domain.BookmarkRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

private const val POLKADOT_PREFIX: Short = 0
private const val ADDRESS_EDGE_CHARS = 6

@Immutable
data class AuthorUiModel(
    val account: AccountId,
    val name: String,
    val handle: String,
    val avatar: AvatarUiModel,
)

@Immutable
data class PostUiModel(
    val ref: PostRef,
    val author: AuthorUiModel,
    val text: String,
    val createdAtSeconds: Long,
    val replyTo: PostRef?,
    val replyToHandle: String?,
    val quote: QuotedPostUiModel?,
    val media: ImmutableList<PostMedia>,
    val isMediaCovered: Boolean,
    val reason: PostReasonUiModel?,
    val replyCount: Int,
    val shareCount: Int,
    val likeCount: Int,
    val hasThread: Boolean,
    val isShared: Boolean,
    val isLiked: Boolean,
    val isBookmarked: Boolean,
    val isMine: Boolean,
)

fun PostUiModel.toPublicPost() = PublicPost(ref.id, ref.author, text, createdAtSeconds, replyTo, quote?.ref, media)

sealed interface PostReasonUiModel {
    data object SharedByMe : PostReasonUiModel

    data class SharedBy(val name: String) : PostReasonUiModel

    data class QuotedBy(val name: String) : PostReasonUiModel

    data class RepliedBy(val name: String) : PostReasonUiModel

    data class LikedBy(val name: String) : PostReasonUiModel

    data class People(val count: Int) : PostReasonUiModel

    data object KnownAuthor : PostReasonUiModel

    data object NewVoice : PostReasonUiModel
}

/** @property content null when the user hid the post, or else when the author no longer keeps it published. */
@Immutable
data class QuotedPostUiModel(val ref: PostRef, val content: QuotedContent?, val isHidden: Boolean)

@Immutable
data class QuotedContent(
    val author: AuthorUiModel,
    val text: String,
    val createdAtSeconds: Long,
    val media: ImmutableList<PostMedia>,
    val isMediaCovered: Boolean,
)

class PostUiContext(
    feeds: PublicFeeds,
    val bookmarked: Set<PostRef>,
    private val muted: Muted,
    private val downloaded: Set<AccountId>,
    val me: AccountId?,
) {
    val posts = feeds.posts.associateBy { it.ref }
    val continued = feeds.posts.continued()

    private val replies = feeds.posts.mapNotNull { it.replyTo }.groupingBy { it }.eachCount()
    private val quoters = feeds.posts.mapNotNull { post -> post.quote?.let { it to post.author } }.groupBy({ it.first }, { it.second })
    private val sharers = feeds.authorsOf(PostReactionKind.Share)
    private val likers = feeds.authorsOf(PostReactionKind.Like)
    private val shared = sharers.filterValues { me in it }.keys
    private val liked = likers.filterValues { me in it }.keys

    fun replyCount(post: PostRef): Int = replies[post] ?: 0

    /** How many people shared or quoted it, each of them once. */
    fun shareCount(post: PostRef): Int = (sharers[post].orEmpty() + quoters[post].orEmpty()).size

    fun likeCount(post: PostRef): Int = likers[post].orEmpty().size

    fun isShared(post: PostRef): Boolean = post in shared

    fun isLiked(post: PostRef): Boolean = post in liked

    /** Whether the photos of [author] wait for a tap before they are downloaded. */
    fun isPhotoCovered(author: AccountId): Boolean = author !in downloaded

    fun isHidden(post: PostRef): Boolean = muted.hides(post)

    private fun PublicFeeds.authorsOf(kind: PostReactionKind): Map<PostRef, Set<AccountId>> {
        return reactions.filter { it.kind == kind }.groupBy({ it.post }, { it.author }).mapValues { (_, authors) -> authors.toSet() }
    }
}

class PostUiMapper @Inject constructor(
    private val authorDirectory: AuthorDirectory,
    private val knownPostsRepository: KnownPostsRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val followRepository: FollowRepository,
    private val mutedRepository: MutedRepository,
    private val photoSettingsRepository: PhotoSettingsRepository,
) {
    /** Emits again whenever a name, a bookmark or a reaction changes. */
    fun context(): Flow<PostUiContext> = combine(
        knownPostsRepository.feeds().map { it.getOrDefault(PublicFeeds.EMPTY) }.onStart { emit(PublicFeeds.EMPTY) },
        bookmarkRepository.bookmarks(),
        downloadedAuthors(),
        mutedRepository.muted(),
        authorDirectory.profileChanges(),
    ) { feeds, bookmarks, downloaded, muted, _ ->
        val me = authorDirectory.me.value
        PostUiContext(feeds, bookmarks.map { it.ref }.toSet(), muted, downloaded + setOfNotNull(me), me)
    }

    private fun downloadedAuthors(): Flow<Set<AccountId>> = combine(followRepository.followed(), photoSettingsRepository.isOnlyOnTap()) { followed, isOnlyOnTap ->
        if (isOnlyOnTap) emptySet() else followed
    }

    fun toUiModels(entries: Flow<Result<List<TimelineEntry>>>): Flow<Result<ImmutableList<PostUiModel>>> {
        return combine(entries, context()) { result, context ->
            result.map { toUiModels(it, context) }
        }
    }

    fun toUiModels(entries: List<TimelineEntry>, context: PostUiContext): ImmutableList<PostUiModel> {
        val continued = context.continued + entries.map { it.post }.continued()

        return entries.map { toUiModel(it.post, context, it.reason).copy(hasThread = it.post.ref in continued) }.toImmutableList()
    }

    /** To be used only while somebody is signed in; it keeps the last account after a sign-out. */
    fun me(scope: CoroutineScope): StateFlow<AuthorUiModel> {
        return combine(authorDirectory.me.filterNotNull(), authorDirectory.profileChanges()) { me, _ -> toAuthor(me) }
            .stateIn(scope, SharingStarted.Eagerly, toAuthor(requireNotNull(authorDirectory.me.value) { "Nobody is signed in" }))
    }

    fun toAuthor(account: AccountId): AuthorUiModel {
        val address = account.toSubstrateAddress(POLKADOT_PREFIX)
        val shortAddress = "${address.take(ADDRESS_EDGE_CHARS)}…${address.takeLast(ADDRESS_EDGE_CHARS)}"
        val profile = authorDirectory.profileOf(account)
        val name = profile?.name ?: shortAddress

        return AuthorUiModel(
            account = account,
            name = name,
            handle = profile?.handle ?: shortAddress,
            avatar = profile?.avatar?.let { AvatarUiModel.Image(it.toInlineImageUri()) } ?: AvatarUiModel.Name(name, AvatarColorScheme.from(account.value)),
        )
    }

    fun toUiModel(post: PublicPost, context: PostUiContext, reason: EntryReason?): PostUiModel {
        return PostUiModel(
            ref = post.ref,
            author = toAuthor(post.author),
            text = post.text,
            createdAtSeconds = post.createdAtSeconds,
            replyTo = post.replyTo,
            replyToHandle = post.replyTo?.takeIf { it.author != post.author }?.let { toAuthor(it.author).handle },
            quote = post.quote?.let { toQuoted(it, context) },
            media = post.media.toImmutableList(),
            isMediaCovered = context.isPhotoCovered(post.author),
            reason = reason?.let(::toUiModel),
            replyCount = context.replyCount(post.ref),
            shareCount = context.shareCount(post.ref),
            likeCount = context.likeCount(post.ref),
            hasThread = post.ref in context.continued,
            isShared = context.isShared(post.ref),
            isLiked = context.isLiked(post.ref),
            isBookmarked = post.ref in context.bookmarked,
            isMine = post.author == context.me,
        )
    }

    private fun toUiModel(reason: EntryReason): PostReasonUiModel = when (reason) {
        is EntryReason.SharedBy ->
            if (reason.account == authorDirectory.me.value) PostReasonUiModel.SharedByMe else PostReasonUiModel.SharedBy(signature(reason.account))
        is EntryReason.QuotedBy -> PostReasonUiModel.QuotedBy(signature(reason.account))
        is EntryReason.RepliedBy -> PostReasonUiModel.RepliedBy(signature(reason.account))
        is EntryReason.LikedBy -> PostReasonUiModel.LikedBy(signature(reason.account))
        is EntryReason.People -> PostReasonUiModel.People(reason.count)
        EntryReason.KnownAuthor -> PostReasonUiModel.KnownAuthor
        EntryReason.NewVoice -> PostReasonUiModel.NewVoice
    }

    private fun signature(account: AccountId): String = toAuthor(account).let { signatureOf(it.name, it.handle) }

    fun toQuoted(ref: PostRef, context: PostUiContext): QuotedPostUiModel {
        val content = context.posts[ref]?.let {
            QuotedContent(
                author = toAuthor(it.author),
                text = it.text,
                createdAtSeconds = it.createdAtSeconds,
                media = it.media.toImmutableList(),
                isMediaCovered = context.isPhotoCovered(it.author),
            )
        }
        return QuotedPostUiModel(ref, content, isHidden = context.isHidden(ref))
    }
}

private fun List<PublicPost>.continued(): Set<PostRef> = filter { it.replyTo?.author == it.author }.mapNotNull { it.replyTo }.toSet()
