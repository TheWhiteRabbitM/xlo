package app.xlo.android.domain

import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import java.io.File

/** The photos and GIFs of the posts, named by the hash of their bytes. */
interface PostMediaRepository {
    /** Whether the installed SayLo can store files. */
    suspend fun canUpload(): Boolean

    /** Makes a small copy of the file, without the place and the device it was taken with, and keeps it on the phone. */
    suspend fun prepare(uri: String): Result<PostMedia>

    /** Makes the prepared file with this [hash] public. It can take minutes; a file already stored is not sent again. */
    suspend fun upload(hash: DataByteArray): Result<Unit>

    /** The network keeps the files for about two weeks: later only the phones that have a copy can show them. */
    suspend fun fileOf(hash: DataByteArray): Result<File>

    /** Like [fileOf], for the pictures of the articles, which can be larger. */
    suspend fun articlePictureOf(hash: DataByteArray): Result<File>

    /** True for a file that can be opened without asking the network. */
    suspend fun isOnPhone(hash: DataByteArray): Boolean

    /** A copy that every app can open. Of a GIF it has only the first frame. */
    suspend fun jpegOf(hash: DataByteArray): Result<File>

    /** A square photo small enough to travel inside the profile. */
    suspend fun prepareAvatar(uri: String): Result<DataByteArray>

    /** Like [prepare], for the wide photo at the top of the profile. Returns its hash. */
    suspend fun prepareCover(uri: String): Result<DataByteArray>

    /** Deletes the files prepared on this phone that are not among the [needed] ones, except the most recent. */
    suspend fun deleteUnused(needed: Set<DataByteArray>): Result<Unit>
}

class GifTooLongException : Exception("The GIF does not fit even when made smaller")
