package io.paritytech.polkadotapp.feature_posts_impl.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SafeNameTest {
    @Test
    fun `characters that nobody sees are removed`() {
        val invisible = listOf("\u200B", "\u200C", "\u200D", "\u2060", "\uFEFF", "\u061C", "\u00AD", "\u202E", "\u3164", "\u2800", "\uFE0F", "\uDB40\uDC41", "\uDB40\uDD00")

        invisible.forEach { assertEquals("Ada", "A${it}da$it".toSafeName(50)) }
    }

    @Test
    fun `composed emoji stay whole`() {
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        val heartOnFire = "\u2764\uFE0F\u200D\uD83D\uDD25"
        val runner = "\uD83C\uDFC3\uD83C\uDFFD\u200D\u2640\uFE0F"
        val keycap = "1\uFE0F\u20E3"
        val england = "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F"

        listOf(family, heartOnFire, runner, keycap, england).forEach { assertEquals("Ada $it", "Ada $it".toSafeName(50)) }
    }

    @Test
    fun `a name made only of nothing is empty`() = assertEquals("", "\u3164 \u200B\u2800".toSafeName(50))

    @Test
    fun `other alphabets stay as they are`() {
        listOf("Željko", "Мария", "محمد", "王小明", "김민준", "नेहा").forEach { assertEquals(it, it.toSafeName(50)) }
    }
}
