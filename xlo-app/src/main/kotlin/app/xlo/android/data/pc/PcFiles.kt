package app.xlo.android.data.pc

import android.content.Context
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

private const val FOLDER = "fromPc"

/** Lends a file that a computer sent to who prepares the photos the user picks on the phone. */
class PcFiles @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: CoroutineDispatchers,
) {
    suspend fun <T> lend(bytes: ByteArray, use: suspend (uri: String) -> Result<T>): Result<T> {
        val file = File(File(context.cacheDir, FOLDER), UUID.randomUUID().toString())

        return try {
            withContext(dispatchers.io) {
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
            }
            use(file.toUri().toString())
        } finally {
            file.delete()
        }
    }
}
