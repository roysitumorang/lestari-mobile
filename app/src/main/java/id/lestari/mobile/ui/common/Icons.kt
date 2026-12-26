package id.lestari.mobile.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** The icons that Material's small icon set doesn't have. */
object LestariIcons {
    /** Bars inside the corners of a viewfinder. */
    val Scan: ImageVector by lazy {
        icon("Scan") {
            box(2f, 4f, 7f, 6f); box(2f, 4f, 4f, 9f); box(17f, 4f, 22f, 6f); box(20f, 4f, 22f, 9f)
            box(2f, 18f, 7f, 20f); box(2f, 15f, 4f, 20f); box(17f, 18f, 22f, 20f); box(20f, 15f, 22f, 20f)
            box(6f, 8f, 7.5f, 16f); box(9f, 8f, 10f, 16f); box(11.5f, 8f, 13.5f, 16f); box(15f, 8f, 16f, 16f); box(17f, 8f, 18f, 16f)
        }
    }

    /** A receipt with a torn edge. */
    val Receipt: ImageVector by lazy {
        icon("Receipt") {
            moveTo(5f, 3f); horizontalLineTo(19f); verticalLineTo(21f); lineTo(16.7f, 19f); lineTo(14.3f, 21f); lineTo(12f, 19f); lineTo(9.7f, 21f); lineTo(7.3f, 19f); lineTo(5f, 21f); close()
            box(8f, 7f, 16f, 8.6f); box(8f, 10.5f, 16f, 12.1f); box(8f, 14f, 13f, 15.6f)
        }
    }

    /** A drawer with a coin slot. */
    val Drawer: ImageVector by lazy {
        icon("Drawer") {
            box(3f, 4f, 21f, 12f); box(5f, 6f, 19f, 10f)
            box(3f, 13f, 21f, 20f); box(10f, 15.5f, 14f, 17f)
        }
    }

    /** A box, for products. */
    val Box: ImageVector by lazy {
        icon("Box") { box(3f, 4f, 21f, 8f); box(4f, 9f, 20f, 21f); box(9f, 11f, 15f, 13f) }
    }

    val Print: ImageVector by lazy {
        icon("Print") { box(6f, 3f, 18f, 7f); box(3f, 8f, 21f, 17f); box(6f, 13f, 18f, 21f); box(8f, 15f, 16f, 16.5f); box(8f, 17.5f, 14f, 19f) }
    }

    val Minus: ImageVector by lazy { icon("Minus") { box(5f, 11f, 19f, 13f) } }

    private fun icon(name: String, draw: PathBuilder.() -> Unit) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd, pathBuilder = draw).build()

    private fun PathBuilder.box(left: Float, top: Float, right: Float, bottom: Float) {
        moveTo(left, top); horizontalLineTo(right); verticalLineTo(bottom); horizontalLineTo(left); close()
    }
}
