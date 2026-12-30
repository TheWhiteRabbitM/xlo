package app.xlo.android.presentation.profile

import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.SaveFailures
import app.xlo.android.presentation.common.compose.PersonUiModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface ProfileContract {
    val state: StateFlow<LoadingState<ProfileUiState>>

    val saveFailures: SaveFailures

    fun onFollowToggled()

    fun onBlockToggled()
}

data class ProfileUiState(
    val person: PersonUiModel,
    val bio: String,
    val cover: Int,
    val coverPhoto: String?,
    val isCoverPhotoCovered: Boolean,
    val isBlocked: Boolean,
    val ownFollowingCount: Int?,
    val posts: ImmutableList<PostUiModel>,
    val replies: ImmutableList<PostUiModel>,
)
