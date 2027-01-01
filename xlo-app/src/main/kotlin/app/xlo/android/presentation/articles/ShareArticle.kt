package app.xlo.android.presentation.articles

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.core.app.ShareCompat
import androidx.core.content.getSystemService
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.presentation.common.compose.showToast
import app.xlo.android.withoutXlo
import io.paritytech.polkadotapp.common.R as RCommon

private const val TEXT_TYPE = "text/plain"

/** Only text: many apps drop the text that comes with a picture, and the link would be lost. */
fun Context.sendArticle(id: ArticleId, title: String?) {
    val text = listOfNotNull(title, id.link).joinToString("\n")
    startActivity(ShareCompat.IntentBuilder(this).setType(TEXT_TYPE).setText(text).createChooserIntent().withoutXlo(this))
}

fun Context.copyArticleLink(id: ArticleId) {
    getSystemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText(getString(RCommon.string.xlo_article), id.link))
    // Newer versions of Android say it by themselves.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) showToast(RCommon.string.xlo_article_link_copied)
}
