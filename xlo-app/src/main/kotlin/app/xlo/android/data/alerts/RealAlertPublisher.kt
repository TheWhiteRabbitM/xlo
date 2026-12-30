package app.xlo.android.data.alerts

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.xlo.android.R
import app.xlo.android.XloActivity
import app.xlo.android.domain.AlertPublisher
import app.xlo.android.domain.AuthorDirectory
import app.xlo.android.domain.NotificationKind
import app.xlo.android.domain.XloNotification
import app.xlo.android.domain.signatureOf
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import io.paritytech.polkadotapp.common.R as RCommon

private const val CHANNEL = "xlo_replies_and_mentions"
private const val ALERT_ID = 1
private const val MAX_ALERTS = 5
private const val MAX_ALERTS_EACH = 2

class RealAlertPublisher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val authorDirectory: AuthorDirectory,
) : AlertPublisher {
    private val manager = NotificationManagerCompat.from(context)

    override fun isAllowed(): Boolean = manager.areNotificationsEnabled()

    @SuppressLint("MissingPermission")
    override fun show(news: List<XloNotification>) {
        if (!isAllowed()) return

        // Before Android 13 only the screens know the language chosen in the app.
        val localized = ContextCompat.getContextForLanguage(context)
        createChannel(localized)
        // One person who writes a lot must not hide the others.
        val shown = news.sortedByDescending { it.createdAtSeconds }
            .groupBy { it.actor }
            .flatMap { (_, ofActor) -> ofActor.take(MAX_ALERTS_EACH) }
            .sortedByDescending { it.createdAtSeconds }
            .take(MAX_ALERTS)
        // The latest goes last, to end up on top.
        shown.reversed().forEach { manager.notify(it.key, ALERT_ID, build(it, localized)) }
    }

    override fun clear() = manager.cancelAll()

    private fun build(news: XloNotification, localized: Context) = news.post.text.ifEmpty { localized.getString(RCommon.string.xlo_alert_photo) }.let { text ->
        NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_alert)
            .setContentTitle(localized.getString(titleOf(news.kind), nameOf(news)))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setWhen(news.createdAtSeconds * 1000)
            .setShowWhen(true)
            .setContentIntent(openNotifications())
            .setAutoCancel(true)
            .build()
    }

    private fun nameOf(news: XloNotification): String = authorDirectory.profileOf(news.actor)?.let { signatureOf(it.name, it.handle) } ?: news.actor.toString().take(8)

    @StringRes
    private fun titleOf(kind: NotificationKind): Int = when (kind) {
        NotificationKind.Reply -> RCommon.string.xlo_alert_reply
        NotificationKind.Mention -> RCommon.string.xlo_alert_mention
        NotificationKind.Quote -> RCommon.string.xlo_alert_quote
        NotificationKind.Share -> RCommon.string.xlo_notification_share
        NotificationKind.Like -> RCommon.string.xlo_notification_like
    }

    private fun createChannel(localized: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(localized.getString(RCommon.string.xlo_alerts_channel))
            .build()
        manager.createNotificationChannel(channel)
    }

    private fun openNotifications(): PendingIntent {
        val intent = Intent(context, XloActivity::class.java)
            .putExtra(XloActivity.OPEN_NOTIFICATIONS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
