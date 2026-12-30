package io.paritytech.polkadotapp.feature_posts_api.domain.model

import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray

private const val STORED_PREFIX = "xlo-media:"

enum class PostMediaType { Image, Gif, Video }

data class PostMedia(val type: PostMediaType, val uri: String, val width: Int, val height: Int) {
    /** The hash of the bytes, null for a file that is not kept by its hash. */
    val hash: DataByteArray? get() = hashOf(uri)

    companion object {
        fun uriOf(hash: DataByteArray): String = STORED_PREFIX + hash

        fun hashOf(uri: String): DataByteArray? {
            if (!uri.startsWith(STORED_PREFIX)) return null

            return runCatching { uri.removePrefix(STORED_PREFIX).hexToDataByteArray() }.getOrNull()
        }
    }
}
