package io.paritytech.polkadotapp.feature_posts_api.domain.model

/** What some accounts keep published now, newest first. It is not an archive: older posts and reactions leave the network. */
class PublicFeeds(val posts: List<PublicPost>, val reactions: List<PostReaction>) {
    companion object {
        val EMPTY = PublicFeeds(posts = emptyList(), reactions = emptyList())
    }
}
