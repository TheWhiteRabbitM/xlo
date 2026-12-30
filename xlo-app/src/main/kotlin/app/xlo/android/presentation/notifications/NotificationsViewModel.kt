package app.xlo.android.presentation.notifications

import app.xlo.android.domain.AlertPublisher
import app.xlo.android.domain.NotificationKind
import app.xlo.android.domain.NotificationRepository
import app.xlo.android.presentation.common.PostUiMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import io.paritytech.polkadotapp.common.presentation.loading.LoadingState
import io.paritytech.polkadotapp.common.presentation.screens.BaseViewModel
import io.paritytech.polkadotapp.common.utils.withLoading
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val alertPublisher: AlertPublisher,
    postUiMapper: PostUiMapper,
) : BaseViewModel(), NotificationsContract {
    override val state: StateFlow<LoadingState<NotificationsUiState>> = combine(
        notificationRepository.notifications(),
        postUiMapper.context(),
    ) { result, context ->
        result.map { notifications ->
            val all = notifications.map {
                NotificationUiModel(it.kind, postUiMapper.toAuthor(it.actor), postUiMapper.toUiModel(it.post, context, reason = null))
            }
            NotificationsUiState(
                all = all.toImmutableList(),
                mentions = all.filter { it.kind == NotificationKind.Mention }.toImmutableList(),
            )
        }
    }
        .withLoading("Notifications")
        .stateIn(this, SharingStarted.Eagerly, LoadingState.Loading)

    override val unseenCount: StateFlow<Int> = notificationRepository.unseenCount().stateIn(this, SharingStarted.Eagerly, 0)

    override fun onSeen() {
        notificationRepository.markAllSeen()
        alertPublisher.clear()
    }
}
