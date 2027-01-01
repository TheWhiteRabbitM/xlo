package app.xlo.android.presentation.writePost

import androidx.annotation.StringRes
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.DraftPost
import app.xlo.android.domain.DraftRepository
import app.xlo.android.domain.GifTooLongException
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.domain.WritePostTarget
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiMapper
import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.QuotedPostUiModel
import app.xlo.android.presentation.common.SayLoPublishing
import app.xlo.android.presentation.common.detailOf
import app.xlo.android.presentation.common.publishFailed
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.PostPublisher
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_POST_MEDIA
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostDraft
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds
import io.paritytech.polkadotapp.common.R as RCommon

private fun draftWith(text: String) = WritePostUiState(
    posts = persistentListOf(ThreadPostUiState(key = 0, text, media = persistentListOf())),
    focused = 0,
    acceptsMedia = true,
    isPreparingMedia = false,
    status = PublishStatus.Idle,
)

private fun emptyPost(key: Int) = ThreadPostUiState(key, text = "", media = persistentListOf())

// Long enough not to write the draft down at every letter.
private val SAVE_DELAY = 300.milliseconds

@HiltViewModel(assistedFactory = WritePostViewModel.Factory::class)
class WritePostViewModel @AssistedInject constructor(
    @Assisted private val account: AccountId,
    @Assisted private val target: WritePostTarget,
    postUiMapper: PostUiMapper,
    private val authorDirectory: AuthorDirectory,
    private val draftRepository: DraftRepository,
    private val postPublisher: PostPublisher,
    private val mediaRepository: PostMediaRepository,
    override val publishing: SayLoPublishing,
) : BaseViewModel(), WritePostContract {

    private val newDraft = draftWith(text = target.sharedText.orEmpty())
    private val publishedEvents = OneShotEventChannel<Unit>()
    private var isVisible = false

    override val me: StateFlow<AuthorUiModel?> = postUiMapper.me(this)

    override val replyToHandle: String? = target.replyTo?.let { postUiMapper.toAuthor(it.author).handle }

    override val quote: StateFlow<QuotedPostUiModel?> = postUiMapper.context()
        .map { context -> target.quote?.let { postUiMapper.toQuoted(it, context) } }
        .stateIn(this, SharingStarted.Eagerly, null)

    override val state = MutableStateFlow(savedDraft())

    @OptIn(ExperimentalCoroutinesApi::class)
    override val leavingPosts: StateFlow<Int> = state.map { it.posts }
        .distinctUntilChanged()
        .mapLatest {
            delay(SAVE_DELAY)
            postPublisher.postsLeavingWith(threadToPublish())
        }
        .stateIn(this, SharingStarted.Eagerly, 0)

    override val published = publishedEvents.receiveAsFlow()

    init {
        launchUnit {
            state.map { it.posts }.distinctUntilChanged().drop(1).collectLatest {
                delay(SAVE_DELAY)
                saveDraft()
            }
        }
    }

    override fun onVisibilityChanged(isVisible: Boolean) {
        this.isVisible = isVisible
        if (!isVisible) launchUnit { saveDraft() }
        if (isVisible) {
            // This model outlives the screen: what is shared again starts with its text again.
            state.update { draft -> if (draft.posts.none { it.hasContent }) newDraft.copy(acceptsMedia = draft.acceptsMedia) else draft }
            launchUnit {
                val acceptsMedia = mediaRepository.canUpload()
                state.update { it.copy(acceptsMedia = acceptsMedia) }
            }
        }
    }

    override fun onPostFocused(index: Int) = state.update { it.copy(focused = index.coerceIn(it.posts.indices)) }

    override fun onTextChanged(index: Int, text: String) = editPost(index) { it.copy(text = text) }

    override fun onPostAdded() {
        if (!state.value.canAddPost) return

        edit { draft ->
            val position = draft.focused + 1
            val added = emptyPost(key = draft.posts.maxOf { it.key } + 1)
            draft.copy(posts = (draft.posts.take(position) + added + draft.posts.drop(position)).toImmutableList(), focused = position)
        }
    }

    override fun onPostRemoved(index: Int) = edit { draft ->
        val remaining = draft.posts.filterIndexed { position, _ -> position != index }

        if (remaining.isEmpty()) draft else draft.copy(posts = remaining.toImmutableList(), focused = (index - 1).coerceAtLeast(0))
    }

    override fun onMediaUnavailable() = state.update { it.copy(status = PublishStatus.Failed(RCommon.string.xlo_media_update_saylo, detail = null)) }

    override fun onMediaPicked(uris: List<String>) {
        if (uris.isEmpty() || !state.value.canAddMedia) return

        val postKey = state.value.focusedPost.key
        state.update { it.copy(isPreparingMedia = true, status = PublishStatus.Idle) }
        launchUnit {
            val prepared = uris.map { uri -> mediaRepository.prepare(uri).onFailure { Timber.e(it, "Failed to prepare a file") } }
            val failure = prepared.firstNotNullOfOrNull { it.exceptionOrNull() }

            state.update { draft ->
                draft.copy(
                    posts = draft.posts.map { if (it.key == postKey) it.withMedia(prepared.mapNotNull { file -> file.getOrNull() }) else it }.toImmutableList(),
                    isPreparingMedia = false,
                    status = if (failure == null) draft.status else PublishStatus.Failed(preparationMessage(failure), detailOf(failure)),
                )
            }
        }
    }

    override fun onMediaRemoved(index: Int, mediaIndex: Int) = editPost(index) { post ->
        post.copy(media = post.media.filterIndexed { position, _ -> position != mediaIndex }.toImmutableList())
    }

    override fun onPublishClicked() {
        if (!state.value.canPublish) return

        state.update { it.copy(status = PublishStatus.Publishing) }
        val thread = threadToPublish()

        launchUnit {
            publishing.run { upload(thread.flatMap { it.media }).flatMap { publish(thread) } }
                .onSuccess {
                    state.update { newDraft.copy(acceptsMedia = it.acceptsMedia) }
                    saveDraft()
                    if (isVisible) publishedEvents.send(Unit)
                }
                .onFailure { error ->
                    Timber.e(error, "Failed to publish the thread")
                    state.update { it.copy(status = publishFailed(error)) }
                }
        }
    }

    // The photos can take minutes: meanwhile somebody else may have signed in.
    private suspend fun publish(thread: List<PostDraft>): Result<Unit> {
        return if (authorDirectory.me.value == account) postPublisher.publish(thread).map { } else Result.failure(FeedPublishException(FeedPublishFailure.NotAllowed))
    }

    private fun threadToPublish(): List<PostDraft> = state.value.posts.filter { it.hasContent }
        .mapIndexed { index, post -> PostDraft(post.text.trim(), target.replyTo.takeIf { index == 0 }, target.quote.takeIf { index == 0 }, post.media) }

    private fun savedDraft(): WritePostUiState {
        val posts = draftRepository.draftOf(account, target).mapIndexed { index, post -> ThreadPostUiState(key = index, post.text, post.media.toImmutableList()) }
        return if (posts.isEmpty()) newDraft else newDraft.copy(posts = posts.toImmutableList())
    }

    private suspend fun saveDraft() {
        val written = state.value.posts.takeIf { it != newDraft.posts }.orEmpty()
        val posts = written.filter { it.hasContent }.map { DraftPost(it.text, it.media) }
        draftRepository.save(account, target, posts).logFailure("Failed to save the draft")
    }

    // One at a time: they share the same storage reservation, and a retry starts from the first one missing.
    private suspend fun upload(files: List<PostMedia>): Result<Unit> {
        return files.mapNotNull { it.hash }.fold(Result.success(Unit)) { result, hash -> result.flatMap { mediaRepository.upload(hash) } }
    }

    private fun ThreadPostUiState.withMedia(added: List<PostMedia>) = copy(media = (media + added).distinct().take(MAX_POST_MEDIA).toImmutableList())

    private fun editPost(index: Int, change: (ThreadPostUiState) -> ThreadPostUiState) = edit { draft ->
        draft.copy(posts = draft.posts.mapIndexed { position, post -> if (position == index) change(post) else post }.toImmutableList())
    }

    private fun edit(change: (WritePostUiState) -> WritePostUiState) {
        if (state.value.status == PublishStatus.Publishing) return

        state.update { change(it).copy(status = PublishStatus.Idle) }
    }

    @StringRes
    private fun preparationMessage(error: Throwable): Int =
        if (error is GifTooLongException) RCommon.string.xlo_gif_too_long else RCommon.string.xlo_media_unreadable

    @AssistedFactory
    interface Factory {
        fun create(account: AccountId, target: WritePostTarget): WritePostViewModel
    }
}
