package app.xlo.android.data.media

import app.xlo.android.data.articles.FileIndex
import app.xlo.android.data.articles.blake2bId
import app.xlo.android.domain.PhotoExpiryRepository
import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class RealPhotoExpiryRepository @Inject constructor(
    private val index: FileIndex,
    private val dispatchers: CoroutineDispatchers,
) : PhotoExpiryRepository {
    override suspend fun expiriesOf(photos: Set<DataByteArray>): Result<Map<DataByteArray, Long?>> = withContext(dispatchers.io) {
        val ids = photos.mapNotNull { photo -> blake2bId(photo.value)?.let { photo to it } }

        index.expiriesOf(ids.map { it.second }.toSet()).map { expiries -> ids.associate { (photo, id) -> photo to expiries[id] } }
    }
}
