package app.xlo.android.presentation.photoExpiry

import androidx.compose.runtime.Immutable
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.KnownPostsRepository
import app.xlo.android.domain.PhotoExpiryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime

// The network keeps a file for 14 days: before this nothing can be about to leave, and there is no need to ask.
private val FIRST_QUESTION_AGE = 10.days
private val WARNED_BEFORE = 3.days
private val RETRY_DELAY = 1.minutes
private const val ATTEMPTS = 3

interface PhotoExpiryContract {
    /** The user's own posts with photos that are leaving the network, or have left it. */
    val warnings: StateFlow<ImmutableMap<PostRef, PhotoExpiryUiModel>>
}

@Immutable
sealed interface PhotoExpiryUiModel {
    data class Within(val days: Int) : PhotoExpiryUiModel

    data object Gone : PhotoExpiryUiModel
}

@HiltViewModel
class PhotoExpiryViewModel @Inject constructor(
    knownPostsRepository: KnownPostsRepository,
    authorDirectory: AuthorDirectory,
    private val photoExpiryRepository: PhotoExpiryRepository,
    private val currentTimeContext: CurrentTimeContext,
) : BaseViewModel(), PhotoExpiryContract {
    @OptIn(ExperimentalCoroutinesApi::class)
    override val warnings: StateFlow<ImmutableMap<PostRef, PhotoExpiryUiModel>> = combine(knownPostsRepository.feeds(), authorDirectory.me) { feeds, me ->
        val newest = nowSeconds() - FIRST_QUESTION_AGE.inWholeSeconds
        feeds.getOrNull()?.posts.orEmpty()
            .filter { it.author == me && it.createdAtSeconds < newest }
            .associate { post -> post.ref to post.media.mapNotNull { it.hash }.toSet() }
            .filterValues { it.isNotEmpty() }
    }
        .distinctUntilChanged()
        .mapLatest(::warningsOf)
        .stateIn(this, SharingStarted.Eagerly, persistentMapOf())

    private suspend fun warningsOf(posts: Map<PostRef, Set<DataByteArray>>): ImmutableMap<PostRef, PhotoExpiryUiModel> {
        val expiries = if (posts.isEmpty()) emptyMap() else expiriesOf(posts.values.flatten().toSet())

        return posts.mapNotNull { (post, photos) -> warningOf(photos, expiries)?.let { post to it } }.toMap().toImmutableMap()
    }

    /** Empty when the network did not answer: then nothing is said. */
    private suspend fun expiriesOf(photos: Set<DataByteArray>): Map<DataByteArray, Long?> {
        repeat(ATTEMPTS) { attempt ->
            if (attempt > 0) delay(RETRY_DELAY)
            photoExpiryRepository.expiriesOf(photos).logFailure("Failed to read when the photos leave").onSuccess { return it }
        }
        return emptyMap()
    }

    private fun warningOf(photos: Set<DataByteArray>, expiries: Map<DataByteArray, Long?>): PhotoExpiryUiModel? {
        val known = photos.filter { it in expiries }.map { expiries[it] }
        val left = known.filterNotNull().minOrNull()?.let { (it - nowSeconds()).seconds }

        return when {
            null in known -> PhotoExpiryUiModel.Gone
            left != null && left < WARNED_BEFORE -> PhotoExpiryUiModel.Within(days = left.inWholeDays.toInt() + 1)
            else -> null
        }
    }

    @OptIn(ExperimentalTime::class)
    private fun nowSeconds(): Long = currentTimeContext.currentTime().epochSeconds
}
