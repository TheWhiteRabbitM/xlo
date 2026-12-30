package app.xlo.android.domain

import app.xlo.android.domain.saylo.SayLoAccountRepository
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_posts_api.domain.OwnMediaRepository
import javax.inject.Inject

/** Deletes the prepared photos that no draft, post, bookmark or banner of the accounts used on this phone needs any more. */
class UnusedMediaCleaner @Inject constructor(
    private val accountRepository: SayLoAccountRepository,
    private val draftRepository: DraftRepository,
    private val ownMediaRepository: OwnMediaRepository,
    private val mediaRepository: PostMediaRepository,
) {
    suspend fun clean() {
        // Only a sign-in tells whose are the things saved before every account had its own.
        if (accountRepository.accountId.value == null) return

        val needed = accountRepository.knownAccounts().flatMap { draftRepository.mediaOf(it) + ownMediaRepository.mediaOf(it) }.toSet()
        mediaRepository.deleteUnused(needed).logFailure("Failed to delete the photos that are no longer needed")
    }
}
