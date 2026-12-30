package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost

/** @property reason why the post is here, null when it is here because of its author. */
class TimelineEntry(val post: PublicPost, val reason: EntryReason?)

sealed interface EntryReason {
    class SharedBy(val account: AccountId) : EntryReason

    class QuotedBy(val account: AccountId) : EntryReason

    class RepliedBy(val account: AccountId) : EntryReason

    class LikedBy(val account: AccountId) : EntryReason

    /** @property count how many different people shared, quoted, answered or liked it. */
    class People(val count: Int) : EntryReason

    /** The user reacted to other posts of the same author. */
    data object KnownAuthor : EntryReason

    /** Nobody reacted yet. */
    data object NewVoice : EntryReason
}

fun List<PublicPost>.toEntries(): List<TimelineEntry> = map { TimelineEntry(it, reason = null) }

/** The posts of [authors] and those that [sharers] shared, from the latest to be written or shared. Each post is there once. */
fun PublicFeeds.timelineOf(authors: Set<AccountId>, sharers: Set<AccountId>): List<TimelineEntry> {
    val byRef = posts.associateBy { it.ref }
    val written = posts.filter { it.author in authors }.withoutAnswers().map { it.createdAtSeconds to TimelineEntry(it, reason = null) }
    val shared = reactions.filter { it.kind == PostReactionKind.Share && it.author in sharers }
        .mapNotNull { share -> byRef[share.post]?.let { share.createdAtSeconds to TimelineEntry(it, EntryReason.SharedBy(share.author)) } }

    return (written + shared).sortedByDescending { (atSeconds, _) -> atSeconds }
        .map { (_, entry) -> entry }
        .distinctBy { it.post.ref }
}

// Of a thread only the first post is left: the rest is read by opening it.
internal fun List<PublicPost>.withoutAnswers(): List<PublicPost> {
    val present = map { it.ref }.toSet()

    return filterNot { post ->
        val parent = post.replyTo
        parent != null && (parent.author != post.author || parent in present)
    }
}
