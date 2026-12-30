package app.xlo.android.presentation.editProfile

import app.xlo.android.data.media.toInlineImageUri
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.PostMediaRepository
import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.SayLoPublishing
import app.xlo.android.presentation.common.detailOf
import app.xlo.android.presentation.common.publishFailed
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.OneShotEventChannel
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.launchUnit
import io.paritytech.polkadotapp.design.components.avatar.AvatarUiModel
import io.paritytech.polkadotapp.design.configs.colors.AvatarColorScheme
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishException
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedPublishFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.ProfileRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.model.Changed
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.ProfileChanges
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import timber.log.Timber
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    authorDirectory: AuthorDirectory,
    private val profileRepository: ProfileRepository,
    private val mediaRepository: PostMediaRepository,
    override val publishing: SayLoPublishing,
) : BaseViewModel(), EditProfileContract {
    private val me = requireNotNull(authorDirectory.me.value) { "Nobody is signed in" }
    private val handle = authorDirectory.profileOf(me)?.handle.orEmpty()
    private val savedEvents = OneShotEventChannel<Unit>()

    // Only what the user touched: the rest may not have arrived from the network yet, and must not be deleted.
    private val changes = MutableStateFlow(ProfileChanges.NONE)
    private val status = MutableStateFlow<PublishStatus>(PublishStatus.Idle)

    override val state: StateFlow<EditProfileUiState> = combine(changes, profileRepository.profiles, status) { _, _, status -> toUiState(status) }
        .stateIn(this, SharingStarted.Eagerly, toUiState(PublishStatus.Idle))

    override val saved = savedEvents.receiveAsFlow()

    override fun onNameChanged(name: String) = edit { it.copy(name = name) }

    override fun onBioChanged(bio: String) = edit { it.copy(bio = bio) }

    // The color takes the place of the photo the user sees, not of one that is still on its way.
    override fun onCoverChosen(cover: Int) = edit { it.copy(cover = cover, coverPhoto = if (current().coverPhoto == null) it.coverPhoto else Changed(null)) }

    override fun onCoverPhotoPicked(uri: String) = launchUnit {
        mediaRepository.prepareCover(uri)
            .onSuccess { photo -> edit { it.copy(coverPhoto = Changed(photo)) } }
            .onFailure(::onPhotoUnreadable)
    }

    override fun onCoverPhotoRemoved() = edit { it.copy(coverPhoto = Changed(null)) }

    override fun onAvatarRemoved() = edit { it.copy(avatar = Changed(null)) }

    override fun onAvatarPicked(uri: String) = launchUnit {
        mediaRepository.prepareAvatar(uri)
            .onSuccess { avatar -> edit { it.copy(avatar = Changed(avatar)) } }
            .onFailure(::onPhotoUnreadable)
    }

    override fun onSaveClicked() {
        if (status.value == PublishStatus.Publishing || !state.value.canSave) return
        status.value = PublishStatus.Publishing
        launchUnit {
            publishing.run { uploadNewCover().flatMap { profileRepository.save(changes.value) } }
                .onSuccess {
                    changes.value = ProfileChanges.NONE
                    status.value = PublishStatus.Idle
                    savedEvents.send(Unit)
                }
                .onFailure {
                    Timber.e(it, "Failed to save the profile")
                    status.value = profileFailure(it)
                }
        }
    }

    private fun onPhotoUnreadable(error: Throwable) {
        Timber.e(error, "Failed to prepare a photo of the profile")
        status.value = PublishStatus.Failed(RCommon.string.xlo_media_unreadable, detailOf(error))
    }

    private suspend fun uploadNewCover(): Result<Unit> = newCoverPhoto()?.let { mediaRepository.upload(it) } ?: Result.success(Unit)

    private fun newCoverPhoto(): DataByteArray? = changes.value.coverPhoto?.value?.takeIf { it != profileRepository.profiles.value[me]?.coverPhoto }

    private fun profileFailure(error: Throwable): PublishStatus.Failed = when ((error as? FeedPublishException)?.failure) {
        FeedPublishFailure.MediaNotStored -> PublishStatus.Failed(RCommon.string.xlo_cover_not_stored, detailOf(error))
        FeedPublishFailure.NoMediaSpace -> PublishStatus.Failed(RCommon.string.xlo_cover_no_space, detailOf(error))
        else -> publishFailed(error)
    }

    private fun current(): PublicProfile = changes.value.appliedTo(profileRepository.profiles.value[me] ?: PublicProfile.EMPTY)

    private fun edit(change: (ProfileChanges) -> ProfileChanges) {
        if (status.value == PublishStatus.Publishing) return

        changes.value = change(changes.value)
        status.value = PublishStatus.Idle
    }

    private fun toUiState(status: PublishStatus): EditProfileUiState {
        val profile = current()
        val shownName = profile.name.ifBlank { handle.removePrefix("@") }

        return EditProfileUiState(
            handle = handle,
            name = profile.name,
            bio = profile.bio,
            avatar = profile.avatar?.let { AvatarUiModel.Image(it.toInlineImageUri()) } ?: AvatarUiModel.Name(shownName, AvatarColorScheme.from(me.value)),
            cover = profile.cover,
            coverPhoto = profile.coverPhoto?.let(PostMedia::uriOf),
            isUploadingCover = status == PublishStatus.Publishing && newCoverPhoto() != null,
            status = status,
        )
    }
}
