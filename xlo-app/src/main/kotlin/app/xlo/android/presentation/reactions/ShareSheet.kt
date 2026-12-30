package app.xlo.android.presentation.reactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.compose.SheetAction
import app.xlo.android.presentation.common.compose.XloIcons
import io.paritytech.polkadotapp.design.components.bottomsheet.NovaModalBottomSheet
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.common.R as RCommon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(post: PostUiModel, onShareToggle: (PostUiModel) -> Unit, onQuote: (PostUiModel) -> Unit, onDismiss: () -> Unit) {
    NovaModalBottomSheet(isVisible = true, onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding().padding(vertical = PolkadotTheme.spacings.medium)) {
            SheetAction(XloIcons.Repost, stringResource(if (post.isShared) RCommon.string.xlo_unshare else RCommon.string.xlo_share)) {
                onDismiss()
                onShareToggle(post)
            }
            SheetAction(XloIcons.Quote, stringResource(RCommon.string.xlo_quote)) {
                onDismiss()
                onQuote(post)
            }
        }
    }
}
