package app.xlo.android.presentation.writePost

import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.QuotedPostUiModel
import app.xlo.android.presentation.common.SayLoPublishing
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_MEDIA
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_THREAD_POSTS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface WritePostContract {
    val me: StateFlow<AuthorUiModel?>

    val replyToHandle: String?

    /** The post being quoted, if any. */
    val quote: StateFlow<QuotedPostUiModel?>

    val state: StateFlow<WritePostUiState>

    /** How many of the user's oldest posts leave the network if this one is published. */
    val leavingPosts: StateFlow<Int>
    val published: Flow<Unit>

    val publishing: SayLoPublishing

    /** While hidden the draft can still go out, but nobody has to be sent back from a screen they already left. */
    fun onVisibilityChanged(isVisible: Boolean)

    fun onPostFocused(index: Int)

    fun onTextChanged(index: Int, text: String)

    fun onPostAdded()

    fun onPostRemoved(index: Int)

    /** Photos and GIFs need a SayLo that can store them. */
    fun onMediaUnavailable()

    fun onMediaPicked(uris: List<String>)

    fun onMediaRemoved(index: Int, mediaIndex: Int)

    fun onPublishClicked()
}

/** @property key stays the same when the posts before this one are removed. */
data class ThreadPostUiState(val key: Int, val text: String, val media: ImmutableList<PostMedia>) {
    val hasContent: Boolean get() = text.isNotBlank() || media.isNotEmpty()
    val excessChars: Int get() = (text.trim().length - MAX_POST_CHARS).coerceAtLeast(0)
}

data class WritePostUiState(
    val posts: ImmutableList<ThreadPostUiState>,
    val focused: Int,
    val acceptsMedia: Boolean,
    val isPreparingMedia: Boolean,
    val status: PublishStatus,
) {
    private val isBusy: Boolean get() = isPreparingMedia || status == PublishStatus.Publishing

    val focusedPost: ThreadPostUiState get() = posts[focused]

    val isThread: Boolean get() = posts.size > 1

    val isUploading: Boolean get() = status == PublishStatus.Publishing && posts.any { it.media.isNotEmpty() }

    val canPublish: Boolean get() = posts.any { it.hasContent } && posts.none { it.excessChars > 0 } && !isBusy

    val canAddPost: Boolean get() = posts.all { it.hasContent } && posts.size < MAX_THREAD_POSTS && !isBusy

    val canAddMedia: Boolean get() = focusedPost.media.size < MAX_POST_MEDIA && !isBusy
}
