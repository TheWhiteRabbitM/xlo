package app.xlo.android.presentation.sendPost

import android.net.Uri
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.presentation.common.PostUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.data.storage.file.FileProvider
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject

@HiltViewModel
class SendPostViewModel @Inject constructor(
    private val postMediaRepository: PostMediaRepository,
    private val fileProvider: FileProvider,
) : BaseViewModel() {
    private val ready = OneShotEventChannel<PostToSend>()
    private val isPreparing = MutableStateFlow(false)

    val posts: Flow<PostToSend> = ready.receiveAsFlow()

    fun onSendClicked(post: PostUiModel) = launchUnit {
        if (!isPreparing.compareAndSet(expect = false, update = true)) return@launchUnit

        try {
            val quoted = post.quote?.content
            val images = imagesOf(post.media, post.isMediaCovered) + quoted?.let { imagesOf(it.media, it.isMediaCovered) }.orEmpty()
            ready.send(PostToSend(post, images, hasMissingImages = images.size < post.media.size + quoted?.media.orEmpty().size))
        } finally {
            isPreparing.value = false
        }
    }

    // The files may have to come from the network, each with its own time limit.
    private suspend fun imagesOf(media: List<PostMedia>, isCovered: Boolean): List<Uri> = coroutineScope {
        media.map { async { imageOf(it, isCovered) } }.awaitAll().filterNotNull()
    }

    // A covered photo is downloaded only by the tap that uncovers it.
    private suspend fun imageOf(media: PostMedia, isCovered: Boolean): Uri? {
        val hash = media.hash?.takeIf { !isCovered || postMediaRepository.isOnPhone(it) } ?: return null

        return postMediaRepository.jpegOf(hash)
            .flatMap { runCancellableCatching { fileProvider.uriOf(it) } }
            .logFailure("Failed to prepare a photo for another app")
            .getOrNull()
    }
}
