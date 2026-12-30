package app.xlo.android.presentation.editProfile

import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.SayLoPublishing
import io.paritytech.polkadotapp.design.components.avatar.AvatarUiModel
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_PROFILE_BIO_CHARS
import io.paritytech.polkadotapp.feature_posts_api.domain.model.MAX_PROFILE_NAME_CHARS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface EditProfileContract {
    val state: StateFlow<EditProfileUiState>

    val saved: Flow<Unit>

    val publishing: SayLoPublishing

    fun onNameChanged(name: String)

    fun onBioChanged(bio: String)

    fun onCoverChosen(cover: Int)

    fun onCoverPhotoPicked(uri: String)

    fun onCoverPhotoRemoved()

    fun onAvatarPicked(uri: String)

    fun onAvatarRemoved()

    fun onSaveClicked()
}

data class EditProfileUiState(
    val handle: String,
    val name: String,
    val bio: String,
    val avatar: AvatarUiModel,
    val cover: Int,
    val coverPhoto: String?,
    val isUploadingCover: Boolean,
    val status: PublishStatus,
) {
    val excessNameChars: Int get() = (name.length - MAX_PROFILE_NAME_CHARS).coerceAtLeast(0)
    val excessBioChars: Int get() = (bio.length - MAX_PROFILE_BIO_CHARS).coerceAtLeast(0)
    val canSave: Boolean get() = status != PublishStatus.Publishing && excessNameChars == 0 && excessBioChars == 0
    val canRemoveAvatar: Boolean get() = avatar is AvatarUiModel.Image
}
