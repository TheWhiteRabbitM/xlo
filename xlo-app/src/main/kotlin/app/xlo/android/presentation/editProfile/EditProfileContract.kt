package app.xlo.android.presentation.editProfile

import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.SayLoPublishing
import io.paritytech.polkadotapp.design.components.avatar.AvatarUiModel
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
    val canRemoveAvatar: Boolean get() = avatar is AvatarUiModel.Image
}
