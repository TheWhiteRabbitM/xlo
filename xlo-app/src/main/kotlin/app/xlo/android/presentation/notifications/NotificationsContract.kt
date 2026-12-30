package app.xlo.android.presentation.notifications

import androidx.compose.runtime.Immutable
import app.xlo.android.domain.NotificationKind
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow

interface NotificationsContract {
    val state: StateFlow<LoadingState<NotificationsUiState>>

    val unseenCount: StateFlow<Int>

    fun onSeen()
}

data class NotificationsUiState(
    val all: ImmutableList<NotificationUiModel>,
    val mentions: ImmutableList<NotificationUiModel>,
)

@Immutable
data class NotificationUiModel(
    val kind: NotificationKind,
    val actor: AuthorUiModel,
    val post: PostUiModel,
) {
    val key: String get() = "${kind.name}:${actor.account}:${post.ref.id.value}"
}
