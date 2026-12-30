package app.xlo.android.presentation.common.compose

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.data.saylo.ConnectSayLo
import app.xlo.android.presentation.common.SayLoPublishing
import io.paritytech.polkadotapp.design.components.dialog.NovaAlertDialog
import io.paritytech.polkadotapp.design.utils.collectAsEffect
import io.paritytech.polkadotapp.feature_posts_api.domain.FeedQuestion
import io.paritytech.polkadotapp.common.R as RCommon

@Composable
fun AskSayLoEffect(publishing: SayLoPublishing) {
    val question by publishing.question.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ConnectSayLo(), publishing::onPermissionResult)

    publishing.permissionRequests.collectAsEffect { _, sayLoPackage ->
        try {
            permission.launch(sayLoPackage)
        } catch (_: ActivityNotFoundException) {
            publishing.onPermissionUnavailable()
        }
    }
    question?.let { FeedQuestionDialog(it, publishing::onQuestionAnswered) }
}

@Composable
private fun FeedQuestionDialog(question: FeedQuestion, onAnswer: (Boolean?) -> Unit) {
    val texts = when (question) {
        is FeedQuestion.Lost -> QuestionTexts(RCommon.string.xlo_lost_title, RCommon.plurals.xlo_lost_text, RCommon.string.xlo_lost_yes, RCommon.string.xlo_lost_no)
        is FeedQuestion.Leaving -> QuestionTexts(RCommon.string.xlo_leaving_title, RCommon.plurals.xlo_leaving_text, RCommon.string.xlo_leaving_yes, RCommon.string.common_cancel)
    }

    NovaAlertDialog(
        title = stringResource(texts.title),
        text = pluralStringResource(texts.text, question.posts, question.posts),
        positiveButtonTitle = stringResource(texts.yes),
        onPositiveButtonClick = { onAnswer(true) },
        negativeButtonTitle = stringResource(texts.no),
        onNegativeButtonClick = { onAnswer(false) },
        onDismissRequest = { onAnswer(null) },
    )
}

private class QuestionTexts(@param:StringRes val title: Int, @param:PluralsRes val text: Int, @param:StringRes val yes: Int, @param:StringRes val no: Int)
