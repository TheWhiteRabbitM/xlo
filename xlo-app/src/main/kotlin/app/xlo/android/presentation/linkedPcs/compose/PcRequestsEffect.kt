package app.xlo.android.presentation.linkedPcs.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.presentation.common.compose.AskSayLoEffect
import app.xlo.android.presentation.common.compose.MediaTile
import app.xlo.android.presentation.common.compose.QuotedPost
import app.xlo.android.presentation.common.compose.XloButton
import app.xlo.android.presentation.common.compose.XloOutlinedButton
import app.xlo.android.presentation.common.compose.described
import app.xlo.android.presentation.linkedPcs.PcConfirmation
import app.xlo.android.presentation.linkedPcs.PcPostUiModel
import app.xlo.android.presentation.linkedPcs.PcRequestsViewModel
import io.paritytech.polkadotapp.design.components.avatar.PolkadotAvatar
import io.paritytech.polkadotapp.design.components.bottomsheet.NovaModalBottomSheet
import io.paritytech.polkadotapp.design.components.image.NovaAsyncImage
import io.paritytech.polkadotapp.design.components.text.NovaText
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import kotlinx.collections.immutable.ImmutableList
import io.paritytech.polkadotapp.common.R as RCommon

private const val BANNER_RATIO = 3f
private val PictureShape = RoundedCornerShape(12.dp)

@Composable
fun PcRequestsEffect(requests: PcRequestsViewModel) {
    val confirmation by requests.confirmation.collectAsStateWithLifecycle()

    AskSayLoEffect(requests.publishing)
    confirmation?.let { asked -> PcConfirmationSheet(asked, onAnswer = { isYes -> requests.onAnswered(asked, isYes) }) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PcConfirmationSheet(confirmation: PcConfirmation, onAnswer: (Boolean) -> Unit) {
    NovaModalBottomSheet(isVisible = true, onDismissRequest = { onAnswer(false) }) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(PolkadotTheme.spacings.large),
            verticalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.medium),
        ) {
            NovaText(text = stringResource(titleOf(confirmation), confirmation.pcName), style = PolkadotTheme.typography.title.large.copy(fontWeight = FontWeight.Bold))
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.medium),
            ) {
                when (confirmation) {
                    is PcConfirmation.Publish -> PostsToPublish(confirmation)
                    is PcConfirmation.Delete -> PostToDelete(confirmation)
                    is PcConfirmation.SaveProfile -> ProfileToSave(confirmation)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.medium)) {
                XloOutlinedButton(stringResource(if (confirmation is PcConfirmation.Publish) RCommon.string.xlo_pcs_refuse_post else RCommon.string.common_cancel)) { onAnswer(false) }
                XloButton(stringResource(actionOf(confirmation)), enabled = true, loading = false) { onAnswer(true) }
            }
        }
    }
}

private fun titleOf(confirmation: PcConfirmation): Int = when (confirmation) {
    is PcConfirmation.Publish -> RCommon.string.xlo_pcs_asks_post
    is PcConfirmation.Delete -> RCommon.string.xlo_pcs_asks_delete
    is PcConfirmation.SaveProfile -> RCommon.string.xlo_pcs_asks_profile
}

private fun actionOf(confirmation: PcConfirmation): Int = when (confirmation) {
    is PcConfirmation.Publish -> RCommon.string.xlo_write_publish
    is PcConfirmation.Delete -> RCommon.string.xlo_delete_action
    is PcConfirmation.SaveProfile -> RCommon.string.xlo_profile_save
}

@Composable
private fun PostsToPublish(confirmation: PcConfirmation.Publish) {
    confirmation.replyToHandle?.let { Explanation(stringResource(RCommon.string.xlo_pcs_reply_to, it)) }
    confirmation.posts.forEachIndexed { index, post ->
        if (index > 0) HorizontalDivider(thickness = 0.5.dp, color = PolkadotTheme.colors.stroke.primary)
        PostToPublish(post)
    }
    confirmation.quote?.let { QuotedPost(Modifier, it, onMediaClick = { _, _ -> }) }
    if (confirmation.leavingPosts > 0) Explanation(pluralStringResource(RCommon.plurals.xlo_write_leaving, confirmation.leavingPosts, confirmation.leavingPosts))
}

@Composable
private fun PostToPublish(post: PcPostUiModel) {
    if (post.text.isNotEmpty()) NovaText(text = post.text, style = PolkadotTheme.typography.body.large)
    if (post.media.isNotEmpty()) Pictures(post.media)
}

@Composable
private fun Pictures(media: ImmutableList<PostMedia>) {
    Row(horizontalArrangement = Arrangement.spacedBy(PolkadotTheme.spacings.small)) {
        media.forEach { MediaTile(modifier = Modifier.weight(1f, fill = false).widthIn(max = 160.dp).aspectRatio(1f).clip(PictureShape), media = it, onClick = {}) }
    }
}

@Composable
private fun PostToDelete(confirmation: PcConfirmation.Delete) {
    if (!confirmation.text.isNullOrEmpty()) NovaText(text = confirmation.text, style = PolkadotTheme.typography.body.large)
    Explanation(stringResource(RCommon.string.xlo_delete_text))
}

@Composable
private fun ProfileToSave(confirmation: PcConfirmation.SaveProfile) {
    confirmation.name?.let { WrittenChange(stringResource(RCommon.string.xlo_profile_name), it) }
    confirmation.bio?.let { WrittenChange(stringResource(RCommon.string.xlo_profile_bio), it) }
    confirmation.avatar?.let { PolkadotAvatar(model = it, modifier = Modifier.size(80.dp).described(stringResource(RCommon.string.xlo_pcs_photo_new))) }
    if (confirmation.isAvatarRemoved) Explanation(stringResource(RCommon.string.xlo_pcs_photo_removed))
    confirmation.coverPhoto?.let {
        NovaAsyncImage(
            modifier = Modifier.fillMaxWidth().aspectRatio(BANNER_RATIO).clip(PictureShape),
            model = it,
            contentDescription = stringResource(RCommon.string.xlo_pcs_banner_new),
        )
    }
    if (confirmation.isCoverPhotoRemoved) Explanation(stringResource(RCommon.string.xlo_pcs_banner_removed))
    if (confirmation.isCoverChanged) Explanation(stringResource(RCommon.string.xlo_pcs_banner_color))
}

@Composable
private fun WrittenChange(label: String, value: String) {
    Column {
        Explanation(label)
        NovaText(text = value.ifEmpty { "—" }, style = PolkadotTheme.typography.body.large)
    }
}

@Composable
private fun Explanation(text: String) = NovaText(text = text, style = PolkadotTheme.typography.body.medium, color = PolkadotTheme.colors.fg.secondary)
