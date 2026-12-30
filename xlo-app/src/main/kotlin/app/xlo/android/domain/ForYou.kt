package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostReactionKind
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicFeeds
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import kotlin.math.ln
import kotlin.math.pow

private const val MAX_POSTS = 200
private const val MAX_BEST = 600
private const val MAX_NEW_VOICES = 100

private const val FRESHNESS_HOURS = 24.0
private const val FRESHNESS_POWER = 1.3
private const val SECONDS_IN_HOUR = 3600.0
private const val JUST_WRITTEN_SECONDS = 600

private const val FOLLOWED_PERSON_WEIGHT = 3.0
private const val FOLLOWED_AUTHOR_AFFINITY = 1.0
private const val AFFINITY_WEIGHT = 0.5

private const val AUTHOR_GAP = 3
private const val REPEATED_AUTHOR_FACTOR = 0.6
private const val NEW_VOICE_EVERY = 4

// From the strongest: of what a person did to a post only the first of these counts.
private enum class Interaction(val weight: Double) { Share(1.0), Quote(1.0), Reply(1.0), Like(0.5) }

private class Candidate(val entry: TimelineEntry, val score: Double, val isNewVoice: Boolean) {
    val author: AccountId get() = entry.post.author
}

/**
 * Everybody's posts in the order of the "For you" tab, worked out on the phone from what the network shows now. The more
 * recent a post is and the more different people reacted to it, the higher it goes; one place in [NEW_VOICE_EVERY] is
 * for somebody to whom nobody reacted yet, once per person. What the user has just written comes first, so that they can see it.
 */
fun PublicFeeds.forYou(me: AccountId?, followed: Set<AccountId>, nowSeconds: Long): List<TimelineEntry> {
    val interactions = interactions()
    val ownInteractions = interactions.filterValues { me in it }.keys
    val knownAuthors = ownInteractions.groupingBy { it.author }.eachCount()
    val firstPosts = posts.withoutAnswers().distinctBy { if (it.media.isEmpty()) it.author to it.text else it.ref }
    val (mine, others) = firstPosts.partition { it.author == me }

    val candidates = others.map { post ->
        val people = interactions[post.ref].orEmpty().filterKeys { it != me }
        val known = (knownAuthors[post.author] ?: 0) - if (post.ref in ownInteractions) 1 else 0
        post.toCandidate(people, followed, known, nowSeconds)
    }

    return mine.filter { nowSeconds - it.createdAtSeconds < JUST_WRITTEN_SECONDS }.toEntries() + candidates.arranged()
}

private fun PublicFeeds.interactions(): Map<PostRef, Map<AccountId, Interaction>> {
    val all = reactions.map { Triple(it.post, it.author, if (it.kind == PostReactionKind.Share) Interaction.Share else Interaction.Like) } +
        posts.mapNotNull { post -> post.quote?.let { Triple(it, post.author, Interaction.Quote) } } +
        posts.mapNotNull { post -> post.replyTo?.let { Triple(it, post.author, Interaction.Reply) } }

    return all.filter { (post, person, _) -> post.author != person }
        .groupBy { (post, _, _) -> post }
        .mapValues { (_, done) -> done.groupBy({ it.second }, { it.third }).mapValues { (_, kinds) -> kinds.min() } }
}

private fun PublicPost.toCandidate(people: Map<AccountId, Interaction>, followed: Set<AccountId>, known: Int, nowSeconds: Long): Candidate {
    val isFollowed = author in followed
    val hours = (nowSeconds - createdAtSeconds).coerceAtLeast(0) / SECONDS_IN_HOUR
    val freshness = (1 + hours / FRESHNESS_HOURS).pow(-FRESHNESS_POWER)
    // The logarithm keeps a crowd, true or made of fake accounts, from hiding everybody else.
    val interest = ln(1 + people.entries.sumOf { (person, done) -> done.weight * if (person in followed) FOLLOWED_PERSON_WEIGHT else 1.0 })
    val affinity = ln(1.0 + known) + if (isFollowed) FOLLOWED_AUTHOR_AFFINITY else 0.0

    return Candidate(
        entry = TimelineEntry(this, reasonOf(people, followed, isFollowed, known)),
        score = freshness * (1 + interest + AFFINITY_WEIGHT * affinity),
        isNewVoice = !isFollowed && people.isEmpty() && known == 0,
    )
}

private fun reasonOf(people: Map<AccountId, Interaction>, followed: Set<AccountId>, isFollowed: Boolean, known: Int): EntryReason? {
    val friend = people.entries.filter { it.key in followed }.minByOrNull { it.value }

    return when {
        friend != null -> when (friend.value) {
            Interaction.Share -> EntryReason.SharedBy(friend.key)
            Interaction.Quote -> EntryReason.QuotedBy(friend.key)
            Interaction.Reply -> EntryReason.RepliedBy(friend.key)
            Interaction.Like -> EntryReason.LikedBy(friend.key)
        }
        isFollowed -> null
        people.isNotEmpty() -> EntryReason.People(people.size)
        known > 0 -> EntryReason.KnownAuthor
        else -> EntryReason.NewVoice
    }
}

private fun List<Candidate>.arranged(): List<TimelineEntry> {
    val byScore = sortedByDescending { it.score }
    val left = (byScore.take(MAX_BEST) + byScore.filter { it.isNewVoice }.distinctBy { it.author }.take(MAX_NEW_VOICES)).distinct().toMutableList()
    val arranged = mutableListOf<Candidate>()
    val postsOf = mutableMapOf<AccountId, Int>()

    while (left.isNotEmpty() && arranged.size < MAX_POSTS) {
        val recentAuthors = arranged.takeLast(AUTHOR_GAP).map { it.author }.toSet()
        val others = left.filter { it.author !in recentAuthors }
        val newVoice = others.takeIf { arranged.size % NEW_VOICE_EVERY == NEW_VOICE_EVERY - 1 }?.firstOrNull { it.isNewVoice && it.author !in postsOf }
        val next = newVoice ?: others.ifEmpty { left }.maxBy { it.score * REPEATED_AUTHOR_FACTOR.pow(postsOf[it.author] ?: 0) }

        arranged += next
        left -= next
        postsOf.merge(next.author, 1, Int::plus)
    }

    return arranged.map { it.entry }
}
