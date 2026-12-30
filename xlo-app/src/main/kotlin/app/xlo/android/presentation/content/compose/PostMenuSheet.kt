package app.xlo.android.presentation.content.compose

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

/** What can be done with a post: delete the user's own, hide any other or block who wrote it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostMenuSheet(
    post: PostUiModel,
    onDelete: (PostUiModel) -> Unit,
    onHide: (PostUiModel) -> Unit,
    onBlock: (PostUiModel) -> Unit,
    onDismiss: () -> Unit,
) {
    NovaModalBottomSheet(isVisible = true, onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding().padding(vertical = PolkadotTheme.spacings.medium)) {
            if (post.isMine) {
                SheetAction(XloIcons.Delete, stringResource(RCommon.string.xlo_delete_post)) {
                    onDismiss()
                    onDelete(post)
                }
            } else {
                SheetAction(XloIcons.Hide, stringResource(RCommon.string.xlo_hide_post)) {
                    onDismiss()
                    onHide(post)
                }
                SheetAction(XloIcons.Block, stringResource(RCommon.string.xlo_block, post.author.handle)) {
                    onDismiss()
                    onBlock(post)
                }
            }
        }
    }
}
