package app.xlo.android.presentation.common.compose

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/** What a screen reader says for a picture that opens something. */
fun Modifier.described(label: String): Modifier = semantics { contentDescription = label }

/** For a picture whose name is written right beside it. */
fun Modifier.silent(): Modifier = clearAndSetSemantics { }

/** Takes only this much room among its neighbors, while what it holds, usually an area to touch, can be larger. */
fun Modifier.reservingOnly(width: Dp, height: Dp): Modifier = layout { measurable, _ ->
    val content = measurable.measure(Constraints())
    layout(width.roundToPx(), height.roundToPx()) {
        content.place((width.roundToPx() - content.width) / 2, (height.roundToPx() - content.height) / 2)
    }
}
