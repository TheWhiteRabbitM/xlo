package io.paritytech.polkadotapp.feature_posts_impl.data

import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedTopics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FeedTopicsTest {
    @Test
    fun `the topic is the one SayLo publishes under`() {
        val expected = ("saylo:feed:v1:app.xlo.android:".toByteArray(Charsets.UTF_8) + ALICE.value).blake2b256()

        assertEquals(expected.toDataByteArray(), FeedTopics("app.xlo.android").feedTopic(ALICE).toDataByteArray())
    }

    @Test
    fun `each app has its own feed`() {
        assertFalse(FeedTopics("app.xlo.android").feedTopic(ALICE).contentEquals(FeedTopics("app.xlo.android.debug").feedTopic(ALICE)))
    }
}
