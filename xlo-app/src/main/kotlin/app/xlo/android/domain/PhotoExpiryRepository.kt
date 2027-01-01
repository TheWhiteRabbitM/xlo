package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.DataByteArray

interface PhotoExpiryRepository {
    /** When each photo leaves the network, in seconds; null for one that is no longer there. */
    suspend fun expiriesOf(photos: Set<DataByteArray>): Result<Map<DataByteArray, Long?>>
}
