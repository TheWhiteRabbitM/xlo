package app.xlo.android

import app.xlo.android.data.network.Usernames
import app.xlo.android.data.network.changedAccounts
import app.xlo.android.data.network.confirmedUsernames
import app.xlo.android.data.network.operatorOf
import app.xlo.android.data.network.withPeople
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfirmedUsernamesTest {
    private val known = names("ada" to "ada.01", "bruno" to "bruno.02")

    @Test
    fun `a username given to another account by one node alone is refused`() {
        val read = names("mallory" to "ada.01", "bruno" to "bruno.02")

        assertEquals(known, confirmedUsernames(known, read, secondAnswer = names("ada" to "ada.01")))
    }

    @Test
    fun `new, changed and removed usernames count when both nodes say so`() {
        val read = names("ada" to "ada", "chiara" to "chiara.03")

        assertEquals(read, confirmedUsernames(known, read, secondAnswer = read))
    }

    @Test
    fun `a disagreement about one account does not stop the others`() {
        val read = known + names("chiara" to "chiara.03", "mallory" to "vitalik.01")

        assertEquals(known + names("chiara" to "chiara.03"), confirmedUsernames(known, read, secondAnswer = names("chiara" to "chiara.03")))
    }

    @Test
    fun `the first time only what both nodes say is kept`() {
        assertEquals(names("ada" to "ada.01"), confirmedUsernames(emptyMap(), known, secondAnswer = names("ada" to "ada.01", "bruno" to "other.02")))
    }

    @Test
    fun `people who are only on the People chain are added, but cannot take a name or change one`() {
        val people = names("ada" to "other.05", "mallory" to "Bruno.02", "elena" to "elena.07")

        assertEquals(known + names("elena" to "elena.07"), known.withPeople(people))
    }

    @Test
    fun `nothing is asked when nothing changed`() = assertTrue(changedAccounts(known, known).isEmpty())

    @Test
    fun `the nodes of one company are one operator`() {
        assertEquals(operatorOf("wss://rpc-people-polkadot.stakeworld.io"), operatorOf("wss://rpc-asset-hub-polkadot.stakeworld.io"))
        assertNotEquals(operatorOf("wss://asset-hub-polkadot-rpc.n.dwellir.com"), operatorOf("wss://polkadot-asset-hub-rpc.polkadot.io"))
    }

    private fun names(vararg names: Pair<String, String>): Usernames = names.associate { (account, name) -> demoAccount(account) to name }
}
