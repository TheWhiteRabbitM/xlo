package app.xlo.android.presentation.editProfile.compose

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.PublishStatus
import app.xlo.android.presentation.common.compose.AskSayLoEffect
import app.xlo.android.presentation.common.compose.ExcessChars
import app.xlo.android.presentation.common.compose.ProfileBanner
import app.xlo.android.presentation.common.compose.PublishError
import app.xlo.android.presentation.common.compose.XloButton
import app.xlo.android.presentation.common.compose.XloOutlinedButton
import app.xlo.android.presentation.common.compose.XloOverlayButton
import app.xlo.android.presentation.common.compose.XloTopBar
import app.xlo.android.presentation.common.compose.described
import app.xlo.android.presentation.common.compose.profileCover
import app.xlo.android.presentation.editProfile.EditProfileContract
import app.xlo.android.presentation.editProfile.EditProfileUiState
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.icon.NovaIcons
import io.paritytech.polkadotapp.design.components.icon.vectors.Close
import io.paritytech.polkadotapp.design.components.icon.vectors.Photocam
import io.paritytech.polkadotapp.design.components.spacer.HorizontalSpacer
import io.paritytech.polkadotapp.design.components.spacer.VerticalSpacer
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.components.text.PolkadotInputField
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.design.utils.collectAsEffect
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PROFILE_COVERS
import io.paritytech.polkadotapp.common.R as RCommon

const val PROFILE_NAME_FIELD_TAG = "profileNameField"
const val PROFILE_BIO_FIELD_TAG = "profileBioField"

@Composable
fun EditProfileScreen(contract: EditProfileContract, onClose: () -> Unit) {
    val state by contract.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { contract.onAvatarPicked(it.toString()) } }

    val coverPicker = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { contract.onCoverPhotoPicked(it.toString()) } }

    contract.saved.collectAsEffect { _, _ -> onClose() }
    AskSayLoEffect(contract.publishing)

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        XloTopBar(stringResource(RCommon.string.xlo_profile_edit), onClose)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            BannerChoice(
                state = state,
                onPick = { coverPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                onRemove = contract::onCoverPhotoRemoved,
            )
            Column(modifier = Modifier.padding(PolkadotTheme.spacings.mediumIncreased)) {
                CoverChoice(state.cover, contract::onCoverChosen)
                VerticalSpacer { medium }
                NovaText(
                    text = stringResource(if (state.isUploadingCover) RCommon.string.xlo_cover_uploading else RCommon.string.xlo_cover_notice),
                    style = PolkadotTheme.typography.body.medium,
                    color = if (state.isUploadingCover) PolkadotTheme.colors.bg.accent else PolkadotTheme.colors.fg.secondary,
                )
                VerticalSpacer { large }
                AvatarChoice(
                    state = state,
                    onPick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                    onRemove = contract::onAvatarRemoved,
                )
                VerticalSpacer { large }
                ProfileField(PROFILE_NAME_FIELD_TAG, stringResource(RCommon.string.xlo_profile_name), state.name, state.excessNameChars, isSingleLine = true, contract::onNameChanged)
                ProfileField(PROFILE_BIO_FIELD_TAG, stringResource(RCommon.string.xlo_profile_bio), state.bio, state.excessBioChars, isSingleLine = false, contract::onBioChanged)
                NovaText(
                    text = stringResource(RCommon.string.xlo_profile_edit_notice, state.handle),
                    style = PolkadotTheme.typography.body.medium,
                    color = PolkadotTheme.colors.fg.secondary,
                )
                if (state.status is PublishStatus.Failed) {
                    VerticalSpacer { medium }
                    PublishError(Modifier, state.status as PublishStatus.Failed)
                }
                VerticalSpacer { large }
                XloButton(
                    text = stringResource(RCommon.string.xlo_profile_save),
                    enabled = state.canSave,
                    loading = state.status == PublishStatus.Publishing,
                    onClick = contract::onSaveClicked,
                )
            }
        }
    }
}

@Composable
private fun BannerChoice(state: EditProfileUiState, onPick: () -> Unit, onRemove: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        ProfileBanner(modifier = Modifier.fillMaxWidth().height(150.dp), cover = state.cover, photo = state.coverPhoto, isPhotoCovered = false)
        Row(horizontalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.medium)) {
            XloOverlayButton(Modifier, size = 44.dp, icon = NovaIcons.Photocam, label = stringResource(RCommon.string.xlo_cover_choose), onClick = onPick)
            if (state.coverPhoto != null) {
                XloOverlayButton(Modifier, size = 44.dp, icon = NovaIcons.Close, label = stringResource(RCommon.string.xlo_cover_remove), onClick = onRemove)
            }
        }
    }
}

@Composable
private fun CoverChoice(selected: Int, onChoose: (Int) -> Unit) {
    val label = stringResource(RCommon.string.xlo_profile_cover)

    Row(horizontalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.medium)) {
        repeat(PROFILE_COVERS) { cover ->
            val border = if (cover == selected) PolkadotTheme.colors.fg.primary else PolkadotTheme.colors.stroke.primary
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .border(2.dp, border, PolkadotTheme.shapes.full)
                    .padding(4.dp)
                    .background(profileCover(cover), PolkadotTheme.shapes.full)
                    .selectable(selected = cover == selected, role = Role.RadioButton, onClick = { onChoose(cover) })
                    .semantics { contentDescription = "$label ${cover + 1}" }
            )
        }
    }
}

@Composable
private fun AvatarChoice(state: EditProfileUiState, onPick: () -> Unit, onRemove: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PolkadotAvatar(model = state.avatar, modifier = Modifier.size(80.dp).described(stringResource(RCommon.string.xlo_profile_photo_choose)), onClick = onPick)
        HorizontalSpacer { medium }
        Column(verticalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.small)) {
            XloOutlinedButton(stringResource(RCommon.string.xlo_profile_photo_choose), onPick)
            if (state.canRemoveAvatar) XloOutlinedButton(stringResource(RCommon.string.xlo_remove_media), onRemove)
        }
    }
}

@Composable
private fun ProfileField(tag: String, label: String, value: String, excessChars: Int, isSingleLine: Boolean, onChange: (String) -> Unit) {
    NovaText(text = label, style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.fg.secondary)
    PolkadotInputField(
        modifier = Modifier.fillMaxWidth().padding(vertical = PolkadotTheme.spacings.small).testTag(tag),
        value = value,
        onValueChange = onChange,
        singleLine = isSingleLine,
    )
    if (excessChars > 0) ExcessChars(excessChars)
    HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
    VerticalSpacer { mediumIncreased }
}
