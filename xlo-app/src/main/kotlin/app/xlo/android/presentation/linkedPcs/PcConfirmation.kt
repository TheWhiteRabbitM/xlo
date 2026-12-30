package app.xlo.android.presentation.linkedPcs

import app.xlo.android.presentation.common.QuotedPostUiModel
import io.paritytech.polkadotapp.design.components.avatar.AvatarUiModel
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import kotlinx.collections.immutable.ImmutableList

/** What a computer wants to do in the name of the user, who has to see it before. */
sealed interface PcConfirmation {
    val pcName: String

    class Publish(
        override val pcName: String,
        val posts: ImmutableList<PcPostUiModel>,
        val replyToHandle: String?,
        val quote: QuotedPostUiModel?,
        val leavingPosts: Int,
    ) : PcConfirmation

    /** [text] is null for a post that this phone cannot see. */
    class Delete(override val pcName: String, val text: String?) : PcConfirmation

    /** Null for what does not change. */
    class SaveProfile(
        override val pcName: String,
        val name: String?,
        val bio: String?,
        val avatar: AvatarUiModel?,
        val isAvatarRemoved: Boolean,
        val coverPhoto: String?,
        val isCoverPhotoRemoved: Boolean,
        val isCoverChanged: Boolean,
    ) : PcConfirmation
}

class PcPostUiModel(val text: String, val media: ImmutableList<PostMedia>)
