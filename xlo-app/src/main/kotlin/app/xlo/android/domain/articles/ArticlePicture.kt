package app.xlo.android.domain.articles

import io.paritytech.polkadotapp.common.domain.model.DataByteArray
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray

private const val PREFIX = "xlo-article-media:"

/** The address inside XLo of a picture of an article, which can be larger than those of the posts. */
object ArticlePicture {
    fun uriOf(hash: DataByteArray): String = PREFIX + hash

    fun hashOf(uri: String): DataByteArray? {
        return if (uri.startsWith(PREFIX)) runCatching { uri.removePrefix(PREFIX).hexToDataByteArray() }.getOrNull() else null
    }
}
