package app.xlo.android.presentation.common.compose

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val HEART = "M12,20.5 C7,16.8 3,13.3 3,8.9 A4.7,4.7 0 0 1 12,6.8 A4.7,4.7 0 0 1 21,8.9 C21,13.3 17,16.8 12,20.5 Z"
private const val BOOKMARK = "M6,3.5 L18,3.5 L18,20.5 L12,16 L6,20.5 Z"
private const val HOME = "M3.5,10.5 L12,3.5 L20.5,10.5 L20.5,20.5 L14.5,20.5 L14.5,14.5 L9.5,14.5 L9.5,20.5 L3.5,20.5 Z"
private const val LOGO_BUBBLE =
    "M36,29 L72,29 A10,10 0 0 1 82,39 L82,57 A10,10 0 0 1 72,67 L46,67 L31,79 L33,66.77 A10,10 0 0 1 26,57 L26,39 A10,10 0 0 1 36,29 Z "
private const val LOGO_CROSS =
    "M54,43.76 L60.88,36.88 A3.0,3.0 0 0 1 65.12,41.12 L58.24,48 L65.12,54.88 A3.0,3.0 0 0 1 60.88,59.12 L54,52.24 L47.12,59.12 A3.0,3.0 0 0 1 42.88,54.88 " +
        "L49.76,48 L42.88,41.12 A3.0,3.0 0 0 1 47.12,36.88 Z"

object XloIcons {
    val Home = outlined("Home", HOME)
    val HomeFilled = filled("HomeFilled", HOME)
    val Search = outlined("Search", "M10.5,3.5 A7,7 0 1 1 10.5,17.5 A7,7 0 1 1 10.5,3.5 Z M15.6,15.6 L20.5,20.5")
    val Bell = outlined("Bell", "M5,17 L19,17 L17.5,14.5 L17.5,9.5 A5.5,5.5 0 0 0 6.5,9.5 L6.5,14.5 Z M9.5,20 A2.7,2.7 0 0 0 14.5,20")
    val Envelope = outlined("Envelope", "M3.5,5.5 L20.5,5.5 L20.5,18.5 L3.5,18.5 Z M3.5,7.5 L12,13.5 L20.5,7.5")
    val Reply = outlined("Reply", "M9.5,4 L14.5,4 A6.5,6.5 0 0 1 14.5,17 L12,17 L8,20.5 L8,16.8 A6.5,6.5 0 0 1 9.5,4 Z")
    val Repost = outlined("Repost", "M3.5,8.5 L7,5 L10.5,8.5 M7,5.5 L7,18 L13,18 M20.5,15.5 L17,19 L13.5,15.5 M17,18.5 L17,6 L11,6")
    val Quote = outlined("Quote", "M4.5,19.5 L5.5,15.5 L16.5,4.5 L19.5,7.5 L8.5,18.5 Z M14,7 L17,10")
    val Heart = outlined("Heart", HEART)
    val HeartFilled = filled("HeartFilled", HEART)
    val Views = outlined("Views", "M5,20 L5,14 M10,20 L10,9 M15,20 L15,12 M20,20 L20,4")
    val Bookmark = outlined("Bookmark", BOOKMARK)
    val BookmarkFilled = filled("BookmarkFilled", BOOKMARK)
    val Share = outlined("Share", "M12,15 L12,3.5 M7.5,8 L12,3.5 L16.5,8 M4.5,14 L4.5,20.5 L19.5,20.5 L19.5,14")
    val Photo = outlined("Photo", "M3.5,5 L20.5,5 L20.5,19 L3.5,19 Z M3.5,16 L9,11 L13,15 L16,12.5 L20.5,16 M15.5,8.5 L15.6,8.5")
    val SignIn = outlined("SignIn", "M14,4 L19.5,4 L19.5,20 L14,20 M3.5,12 L14,12 M10,8 L14,12 L10,16")
    val Plus = outlined("Plus", "M12,4.5 L12,19.5 M4.5,12 L19.5,12")
    val Gif = outlined("Gif", "M5,4.5 L19,4.5 A1.5,1.5 0 0 1 20.5,6 L20.5,18 A1.5,1.5 0 0 1 19,19.5 L5,19.5 A1.5,1.5 0 0 1 3.5,18 L3.5,6 A1.5,1.5 0 0 1 5,4.5 Z M10,10 A2.2,2.2 0 1 0 10,14 L10,12.3 L8.8,12.3 M12.8,9.5 L12.8,14.5 M15.5,14.5 L15.5,9.5 L18,9.5 M15.5,12 L17.6,12")
    val AddPost = outlined("AddPost", "M12,3.5 A8.5,8.5 0 1 1 12,20.5 A8.5,8.5 0 1 1 12,3.5 Z M12,8 L12,16 M8,12 L16,12")
    val Article = outlined("Article", "M5,3.5 L19,3.5 L19,20.5 L5,20.5 Z M8,8 L16,8 M8,12 L16,12 M8,16 L13,16")
    val Language = outlined("Language", "M12,3.5 A8.5,8.5 0 1 1 12,20.5 A8.5,8.5 0 1 1 12,3.5 Z M3.5,12 L20.5,12 M12,3.5 A12,12 0 0 1 12,20.5 A12,12 0 0 1 12,3.5 Z")
    val Computer = outlined("Computer", "M3.5,4.5 L20.5,4.5 L20.5,16 L3.5,16 Z M12,16 L12,20 M8,20 L16,20")
    val Check = outlined("Check", "M4.5,12.5 L9.5,17.5 L19.5,7")
    val More = filled(
        "More",
        "M5,10.4 A1.6,1.6 0 1 1 5,13.6 A1.6,1.6 0 1 1 5,10.4 Z M12,10.4 A1.6,1.6 0 1 1 12,13.6 A1.6,1.6 0 1 1 12,10.4 Z " +
            "M19,10.4 A1.6,1.6 0 1 1 19,13.6 A1.6,1.6 0 1 1 19,10.4 Z",
    )
    val Hide = outlined("Hide", "M3,12 C6,7 9,5.5 12,5.5 C15,5.5 18,7 21,12 C18,17 15,18.5 12,18.5 C9,18.5 6,17 3,12 Z M12,9.5 A2.5,2.5 0 1 1 12,14.5 A2.5,2.5 0 1 1 12,9.5 Z M4.5,20 L19.5,4")
    val Show = outlined("Show", "M3,12 C6,7 9,5.5 12,5.5 C15,5.5 18,7 21,12 C18,17 15,18.5 12,18.5 C9,18.5 6,17 3,12 Z M12,9.5 A2.5,2.5 0 1 1 12,14.5 A2.5,2.5 0 1 1 12,9.5 Z")
    val Block = outlined("Block", "M12,3.5 A8.5,8.5 0 1 1 12,20.5 A8.5,8.5 0 1 1 12,3.5 Z M6,6 L18,18")
    val Delete = outlined("Delete", "M4,6.5 L20,6.5 M9,6.5 L9,4 L15,4 L15,6.5 M6,6.5 L7,20 L17,20 L18,6.5 M10,10.5 L10,16 M14,10.5 L14,16")
    val Star = outlined("Star", "M12,3.5 L14,10 L20.5,12 L14,14 L12,20.5 L10,14 L3.5,12 L10,10 Z")
    val Person = outlined("Person", "M12,3.5 A4,4 0 1 1 12,11.5 A4,4 0 1 1 12,3.5 Z M4.5,20.5 C4.5,16.5 8,14.5 12,14.5 C16,14.5 19.5,16.5 19.5,20.5 Z")

    // Same geometry as ic_launcher_foreground.
    val Logo = ImageVector.Builder("XloLogo", 32.dp, 32.dp, 56f, 56f)
        .addGroup(translationX = -26f, translationY = -26f)
        .addPath(
            pathData = addPathNodes(LOGO_BUBBLE + LOGO_CROSS),
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        )
        .clearGroup()
        .build()
}

private fun outlined(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(
        pathData = addPathNodes(path),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
    .build()

private fun filled(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
    .build()
