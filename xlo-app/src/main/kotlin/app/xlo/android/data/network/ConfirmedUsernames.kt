package app.xlo.android.data.network

import io.paritytech.polkadotapp.common.domain.model.AccountId

typealias Usernames = Map<AccountId, String>

/** The accounts about which [read] says something else than what was [confirmed] before. */
fun changedAccounts(confirmed: Usernames, read: Usernames): Set<AccountId> =
    (confirmed.keys + read.keys).filterTo(mutableSetOf()) { confirmed[it] != read[it] }

/**
 * A change counts only when two operators agree on it: [secondAnswer] is what another one says about the
 * [changedAccounts]. Otherwise things stay as they were, and a new username is left out until the next check.
 */
fun confirmedUsernames(confirmed: Usernames, read: Usernames, secondAnswer: Usernames): Usernames {
    val changed = changedAccounts(confirmed, read)
    val agreed = changed.filter { read[it] == secondAnswer[it] }

    return (confirmed - agreed.toSet()) + read.filterKeys(agreed.toSet()::contains)
}
