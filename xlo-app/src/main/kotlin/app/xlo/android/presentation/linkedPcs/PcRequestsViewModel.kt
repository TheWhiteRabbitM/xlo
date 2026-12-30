package app.xlo.android.presentation.linkedPcs

import app.xlo.android.data.media.toInlineImageUri
import app.xlo.android.data.pc.PcFiles
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.GifTooLongException
import app.xlo.android.domain.MutedRepository
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.domain.pc.PcAction
import app.xlo.android.domain.pc.PcFailure
import app.xlo.android.domain.pc.PcLink
import app.xlo.android.domain.pc.PcRequest
import app.xlo.android.presentation.common.PostUiMapper
import app.xlo.android.presentation.common.SayLoPublishing
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.design.components.avatar.AvatarUiModel
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.FollowRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.PostPublisher
import io.paritytech.polkadotapp.feature_posts_api.domain.ProfileRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.ReactionRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.Changed
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.ProfileChanges
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

private val CONFIRMATION_TIMEOUT = 3.minutes

private class RefusedMediaException(val failure: PcFailure, cause: Throwable) : Exception(cause)

/** Does what the linked computers ask, after the user confirmed what everybody will see. */
@HiltViewModel
class PcRequestsViewModel @Inject constructor(
    pcLink: PcLink,
    private val pcFiles: PcFiles,
    private val postPublisher: PostPublisher,
    private val mediaRepository: PostMediaRepository,
    private val reactionRepository: ReactionRepository,
    private val followRepository: FollowRepository,
    private val mutedRepository: MutedRepository,
    private val profileRepository: ProfileRepository,
    private val authorDirectory: AuthorDirectory,
    private val postUiMapper: PostUiMapper,
    val publishing: SayLoPublishing,
) : BaseViewModel() {
    private val confirmationLock = Mutex()
    private val asked = MutableStateFlow<PcConfirmation?>(null)
    private var decision = CompletableDeferred<Boolean>()

    /** What waits for the user. */
    val confirmation: StateFlow<PcConfirmation?> = asked

    init {
        launchUnit { pcLink.requests.collect { request -> launch { handle(request) } } }
    }

    /** [confirmation] is the one the user saw: another could have taken its place meanwhile. */
    fun onAnswered(confirmation: PcConfirmation, isYes: Boolean) {
        if (asked.value === confirmation) decision.complete(isYes)
    }

    private suspend fun handle(request: PcRequest) {
        val error = ifStillSignedIn(request.account) { perform(request) }.exceptionOrNull()
        if (error != null) Timber.e(error, "A computer asked for something that failed")
        request.answer(
            when (error) {
                null -> null
                is RefusedMediaException -> error.failure
                is FeedPublishException -> PcFailure.Publish(error.failure)
                else -> PcFailure.Publish(FeedPublishFailure.Unknown)
            }
        )
    }

    private suspend fun perform(request: PcRequest): Result<Unit> = when (val action = request.action) {
        is PcAction.React -> publishing.run { ifStillSignedIn(request.account) { reactionRepository.set(action.kind, action.post, action.isOn) } }
        is PcAction.Follow -> when {
            action.account == request.account -> failure(FeedPublishFailure.Unknown)
            action.isOn -> mutedRepository.unblock(action.account).flatMap { followRepository.follow(action.account) }
            else -> followRepository.unfollow(action.account)
        }
        is PcAction.Publish -> publish(request, action)
        is PcAction.Delete -> delete(request, action)
        is PcAction.SaveProfile -> saveProfile(request, action)
    }

    private suspend fun publish(request: PcRequest, action: PcAction.Publish): Result<Unit> {
        return action.posts.mapAll { post -> post.media.mapAll { prepare(it, mediaRepository::prepare) }.map { PcPostUiModel(post.text, it.distinct().toImmutableList()) } }
            .flatMap { posts ->
                val drafts = posts.mapIndexed { index, post -> PostDraft(post.text, action.replyTo.takeIf { index == 0 }, action.quote.takeIf { index == 0 }, post.media) }
                val confirmation = PcConfirmation.Publish(
                    pcName = request.pcName,
                    posts = posts.toImmutableList(),
                    replyToHandle = action.replyTo?.let { postUiMapper.toAuthor(it.author).handle },
                    quote = action.quote?.let { postUiMapper.toQuoted(it, postUiMapper.context().first()) },
                    leavingPosts = postPublisher.postsLeavingWith(drafts),
                )

                confirm(request, confirmation).flatMap {
                    publishing.run { upload(posts.flatMap { it.media }).flatMap { ifStillSignedIn(request.account) { postPublisher.publish(drafts).map { } } } }
                }
            }
    }

    private suspend fun delete(request: PcRequest, action: PcAction.Delete): Result<Unit> {
        if (action.post.author != request.account) return failure(FeedPublishFailure.Unknown)
        val text = postUiMapper.context().first().posts[action.post]?.text

        return confirm(request, PcConfirmation.Delete(request.pcName, text))
            .flatMap { publishing.run { ifStillSignedIn(request.account) { postPublisher.delete(action.post) } } }
    }

    private suspend fun saveProfile(request: PcRequest, action: PcAction.SaveProfile): Result<Unit> {
        return changedPhoto(action.avatar, mediaRepository::prepareAvatar).flatMap { avatar ->
            changedPhoto(action.coverPhoto, mediaRepository::prepareCover).flatMap { coverPhoto ->
                val newCover = coverPhoto?.value
                val confirmation = PcConfirmation.SaveProfile(
                    pcName = request.pcName,
                    name = action.name,
                    bio = action.bio,
                    avatar = avatar?.value?.let { AvatarUiModel.Image(it.toInlineImageUri()) },
                    isAvatarRemoved = avatar != null && avatar.value == null,
                    coverPhoto = newCover?.let(PostMedia::uriOf),
                    isCoverPhotoRemoved = coverPhoto != null && newCover == null,
                    isCoverChanged = action.cover != null,
                )
                val changes = ProfileChanges(action.name, action.bio, avatar, action.cover, coverPhoto)

                confirm(request, confirmation).flatMap {
                    publishing.run {
                        (if (newCover == null) Result.success(Unit) else mediaRepository.upload(newCover))
                            .flatMap { ifStillSignedIn(request.account) { profileRepository.save(changes) } }
                    }
                }
            }
        }
    }

    private suspend fun changedPhoto(bytes: ByteArray?, prepare: suspend (String) -> Result<DataByteArray>): Result<Changed<DataByteArray?>?> = when {
        bytes == null -> Result.success(null)
        bytes.isEmpty() -> Result.success(Changed(null))
        else -> prepare(bytes, prepare).map { Changed(it) }
    }

    private suspend fun <T> prepare(bytes: ByteArray, prepare: suspend (String) -> Result<T>): Result<T> = pcFiles.lend(bytes, prepare).fold(
        onSuccess = { Result.success(it) },
        onFailure = { Result.failure(RefusedMediaException(if (it is GifTooLongException) PcFailure.GifTooLong else PcFailure.MediaUnreadable, it)) },
    )

    private suspend fun upload(files: List<PostMedia>): Result<Unit> = files.mapNotNull { it.hash }.mapAll { mediaRepository.upload(it) }.map { }

    /** One question at a time. It is taken back when the computer leaves. */
    private suspend fun confirm(request: PcRequest, confirmation: PcConfirmation): Result<Unit> = confirmationLock.withLock {
        val answer = CompletableDeferred<Boolean>()
        decision = answer
        asked.value = confirmation
        request.onWaiting()
        val isYes = try {
            coroutineScope {
                val leaving = launch {
                    request.awaitGone()
                    answer.complete(false)
                }
                withTimeoutOrNull(CONFIRMATION_TIMEOUT) { answer.await() }.also { leaving.cancel() }
            }
        } finally {
            asked.value = null
        }

        if (isYes == true) Result.success(Unit) else failure(FeedPublishFailure.NotConfirmed)
    }

    // The photos and the question can take minutes: meanwhile somebody else may have signed in.
    private suspend fun ifStillSignedIn(account: AccountId, action: suspend () -> Result<Unit>): Result<Unit> =
        if (authorDirectory.me.value == account) action() else failure(FeedPublishFailure.NotAllowed)

    private fun failure(reason: FeedPublishFailure) = Result.failure<Unit>(FeedPublishException(reason))

    private suspend fun <T, R> List<T>.mapAll(transform: suspend (T) -> Result<R>): Result<List<R>> =
        fold(Result.success(emptyList())) { result, item -> result.flatMap { all -> transform(item).map { all + it } } }
}
