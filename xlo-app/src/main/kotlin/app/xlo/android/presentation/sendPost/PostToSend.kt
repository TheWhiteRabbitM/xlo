package app.xlo.android.presentation.sendPost

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.ShareCompat
import app.xlo.android.presentation.common.AuthorUiModel
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.withoutXlo
import java.text.DateFormat
import java.util.Date
import io.paritytech.polkadotapp.common.R as RCommon

private const val JPEG_TYPE = "image/jpeg"
private const val TEXT_TYPE = "text/plain"

class PostToSend(val post: PostUiModel, val images: List<Uri>, val hasMissingImages: Boolean)

/** The app that receives it knows nothing of XLo, so the text says by itself who wrote the post and when. */
fun PostToSend.toChooserIntent(context: Context): Intent {
    val builder = ShareCompat.IntentBuilder(context)
        .setType(if (images.isEmpty()) TEXT_TYPE else JPEG_TYPE)
        .setText(post.toPlainText(context))
    images.forEach(builder::addStream)

    return builder.createChooserIntent().withoutXlo(context)
}

private fun PostUiModel.toPlainText(context: Context): String {
    val replying = replyToHandle?.let { context.getString(RCommon.string.xlo_replying_to, it) }
    val quoted = quote?.let { quote ->
        val content = quote.content
        if (content == null) {
            context.getString(if (quote.isHidden) RCommon.string.xlo_quote_hidden else RCommon.string.xlo_quote_gone)
        } else {
            paragraphs(
                context.getString(RCommon.string.xlo_send_quoted, header(context, content.author, content.createdAtSeconds)),
                content.text,
            )
        }
    }

    return paragraphs(header(context, author, createdAtSeconds), replying, text, quoted)
}

private fun paragraphs(vararg parts: String?): String = parts.filterNot { it.isNullOrEmpty() }.joinToString("\n\n")

private fun header(context: Context, author: AuthorUiModel, createdAtSeconds: Long): String {
    val locale = context.resources.configuration.locales[0]
    val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(createdAtSeconds * 1000))
    // Without a username both are the same address.
    val names = if (author.name == author.handle) author.name else "${author.name} (${author.handle})"

    return "$names · $date"
}
