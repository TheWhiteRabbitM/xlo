package app.xlo.android.domain

import app.xlo.android.domain.saylo.SayLoAccountRepository
import io.paritytech.polkadotapp.feature_posts_api.domain.ProfileRepository
import timber.log.Timber
import javax.inject.Inject

/** Stores the user's cover photo again once the network has forgotten it. If SayLo is locked, the next start of the app tries again. */
class CoverPhotoKeeper @Inject constructor(
    private val accountRepository: SayLoAccountRepository,
    private val profileRepository: ProfileRepository,
    private val mediaRepository: PostMediaRepository,
) {
    suspend fun renew() {
        val photo = accountRepository.accountId.value?.let { profileRepository.profiles.value[it] }?.coverPhoto ?: return

        mediaRepository.upload(photo).onFailure { Timber.w(it, "The cover photo was not stored again") }
    }
}
