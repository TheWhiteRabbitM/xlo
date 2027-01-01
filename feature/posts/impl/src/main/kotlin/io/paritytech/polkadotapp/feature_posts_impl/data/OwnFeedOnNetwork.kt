package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.AccountId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** @property data the feed of [author] on the network, null when the network has none. */
class OwnFeedAnswer(val author: AccountId, val data: ByteArray?)

/** What the network last said about the user's feed, while it was asked for everybody's. */
@Singleton
class OwnFeedOnNetwork @Inject constructor() {
    private val last = MutableStateFlow<OwnFeedAnswer?>(null)

    /** Null until the network answers. */
    val answer: StateFlow<OwnFeedAnswer?> = last

    fun update(answer: OwnFeedAnswer) {
        last.value = answer
    }
}
