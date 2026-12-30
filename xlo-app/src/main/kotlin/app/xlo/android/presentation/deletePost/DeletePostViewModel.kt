package app.xlo.android.presentation.deletePost

import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.SayLoPublishing
import app.xlo.android.presentation.common.toPublicPost
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.feature_posts_api.domain.BookmarkRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.PostPublisher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import timber.log.Timber
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

@HiltViewModel
class DeletePostViewModel @Inject constructor(
    private val postPublisher: PostPublisher,
    private val bookmarkRepository: BookmarkRepository,
    val publishing: SayLoPublishing,
) : BaseViewModel() {
    private val messageEvents = OneShotEventChannel<Int>()

    /** Emits the string to show. */
    val messages: Flow<Int> = messageEvents.receiveAsFlow()

    fun onDeleteConfirmed(post: PostUiModel) = launchUnit {
        // SayLo may have to wait some seconds after the last change to the feed.
        messageEvents.send(RCommon.string.xlo_deleting_post)
        publishing.run { postPublisher.delete(post.ref) }
            .onSuccess {
                if (post.isBookmarked) bookmarkRepository.toggle(post.toPublicPost()).onFailure { Timber.e(it, "Failed to remove the bookmark") }
                messageEvents.send(RCommon.string.xlo_post_deleted)
            }
            .onFailure {
                Timber.e(it, "Failed to delete a post")
                messageEvents.send(RCommon.string.xlo_delete_error)
            }
    }
}
