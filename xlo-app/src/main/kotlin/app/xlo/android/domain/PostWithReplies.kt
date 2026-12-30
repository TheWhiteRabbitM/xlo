package app.xlo.android.domain

import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_THREAD_POSTS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost

private const val MAX_PARENTS = 20

/** @property thread the posts with which the author goes on after [post]. */
class PostWithReplies(
    val parents: List<PublicPost>,
    val post: PublicPost,
    val thread: List<PublicPost>,
    val replies: List<PublicPost>,
)

/** Null when the author no longer keeps the post published. */
fun List<PublicPost>.withRepliesOf(ref: PostRef): PostWithReplies? {
    val byRef = associateBy { it.ref }
    val post = byRef[ref] ?: return null
    val parents = generateSequence(post) { child -> child.replyTo?.let(byRef::get) }.drop(1).take(MAX_PARENTS).toList()

    val thread = generateSequence(post) { previous ->
        filter { it.replyTo == previous.ref && it.author == post.author && it.createdAtSeconds >= previous.createdAtSeconds }.minByOrNull { it.createdAtSeconds }
    }.drop(1).take(MAX_THREAD_POSTS).toList()

    return PostWithReplies(
        parents = parents.reversed(),
        post = post,
        thread = thread,
        replies = filter { it.replyTo == ref && it.ref != thread.firstOrNull()?.ref }.sortedBy { it.createdAtSeconds },
    )
}
