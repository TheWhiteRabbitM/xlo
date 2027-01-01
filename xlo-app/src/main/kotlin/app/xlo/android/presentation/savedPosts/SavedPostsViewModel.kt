package app.xlo.android.presentation.savedPosts

import androidx.compose.runtime.Immutable
import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.SayLoPublishing
import app.xlo.android.presentation.common.publishFailed
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.feature_posts_api.domain.SavedPostsRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import timber.log.Timber
import javax.inject.Inject

interface SavedPostsContract {
    val state: StateFlow<SavedPostsUiState>

    fun onPublishAgainClicked()
}

/** @property posts the user's own posts that the network does not have. */
@Immutable
data class SavedPostsUiState(val posts: ImmutableSet<PostRef>, val areArriving: Boolean, val status: PublishStatus)

@HiltViewModel
class SavedPostsViewModel @Inject constructor(
    private val savedPostsRepository: SavedPostsRepository,
    val publishing: SayLoPublishing,
) : BaseViewModel(), SavedPostsContract {
    private val status = MutableStateFlow<PublishStatus>(PublishStatus.Idle)

    override val state: StateFlow<SavedPostsUiState> = combine(savedPostsRepository.savedPosts(), status) { saved, status ->
        SavedPostsUiState(saved.posts.map { it.ref }.toImmutableSet(), saved.areArriving, status)
    }
        .stateIn(this, SharingStarted.Eagerly, SavedPostsUiState(persistentSetOf(), areArriving = false, PublishStatus.Idle))

    override fun onPublishAgainClicked() = launchUnit {
        if (status.value == PublishStatus.Publishing) return@launchUnit

        status.value = PublishStatus.Publishing
        status.value = publishing.run { savedPostsRepository.publishAgain() }
            .onFailure { Timber.e(it, "Failed to publish the saved posts again") }
            .fold(onSuccess = { PublishStatus.Idle }, onFailure = ::publishFailed)
    }

    fun onErrorClosed() {
        status.value = PublishStatus.Idle
    }
}
