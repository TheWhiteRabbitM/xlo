package app.xlo.android.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

private val ALERT_KINDS = setOf(NotificationKind.Reply, NotificationKind.Mention, NotificationKind.Quote)

/** Looks for answers, mentions and quotes that the user has not seen, and tells each of them once. */
@Singleton
class CheckAlertsUseCase @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val settingsRepository: AlertSettingsRepository,
    private val alertPublisher: AlertPublisher,
) {
    private val lock = Mutex()

    suspend operator fun invoke(): Result<Unit> = lock.withLock {
        val settings = settingsRepository.settings().first()
        if (!settings.isOn || !alertPublisher.isAllowed()) return Result.success(Unit)

        notificationRepository.freshUnseen().map { unseen ->
            val worthTelling = unseen.filter { it.kind in ALERT_KINDS && it.createdAtSeconds >= settings.onSinceSeconds }
            val told = settingsRepository.toldKeys
            settingsRepository.toldKeys = worthTelling.map { it.key }.toSet()

            val news = worthTelling.filter { it.key !in told }
            if (news.isNotEmpty()) alertPublisher.show(news)
        }
    }
}
