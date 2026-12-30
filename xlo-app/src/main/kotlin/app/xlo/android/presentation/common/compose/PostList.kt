package app.xlo.android.presentation.common.compose

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.xlo.android.presentation.common.PostUiModel
import io.paritytech.polkadotapp.design.components.empty.EmptyScreenState
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import kotlinx.collections.immutable.ImmutableList
import io.paritytech.polkadotapp.common.R as RCommon

// Lets the last item scroll clear of the write button.
val WriteButtonClearance = PaddingValues(bottom = 88.dp)

@Composable
fun PostList(modifier: Modifier, state: LazyListState, posts: ImmutableList<PostUiModel>, emptyMessage: String, callbacks: PostCallbacks) {
    if (posts.isEmpty()) {
        EmptyTab(XloIcons.Reply, emptyMessage)
    } else {
        LazyColumn(modifier = modifier.fillMaxSize(), state = state, contentPadding = WriteButtonClearance) {
            items(posts, key = { it.ref.id.value }) { post -> PostItem(post, callbacks) }
        }
    }
}

@Composable
fun EmptyTab(icon: ImageVector, message: String) {
    EmptyScreenState(
        modifier = Modifier
            .fillMaxSize()
            .padding(PolkadotTheme.spacings.large),
        illustration = rememberVectorPainter(icon),
        title = stringResource(RCommon.string.xlo_empty_title),
        message = message,
    )
}
