package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPost
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun notifications(): Flow<Result<List<XloNotification>>>

    /** Asks the network now, even while the app is closed, for the notifications that arrived since [markAllSeen] was last called. */
    suspend fun freshUnseen(): Result<List<XloNotification>>

    /** Notifications that arrived since [markAllSeen] was last called. */
    fun unseenCount(): Flow<Int>

    fun markAllSeen()
}

enum class NotificationKind { Reply, Mention, Quote, Share, Like }

/** @property post what [actor] wrote, or the user's post that they shared or liked. */
class XloNotification(
    val kind: NotificationKind,
    val actor: AccountId,
    val post: PublicPost,
    val createdAtSeconds: Long,
) {
    val key: String get() = "${kind.name}:$actor:${post.ref.id.value}"
}
