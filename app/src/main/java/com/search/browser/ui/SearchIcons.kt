package com.search.browser.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight, crisp stroked vector icons matching Search-iOS's clean SF-Symbol look
 * (avoids shipping the 15 MB material-icons-extended library so the APK stays tiny).
 */
object SearchIcons {
    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block
            )
        }.build()

    val ChevronLeft: ImageVector by lazy {
        strokeIcon("ChevronLeft") {
            moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f)
        }
    }

    val Tabs: ImageVector by lazy {
        strokeIcon("Tabs") {
            moveTo(8f, 4f); lineTo(18f, 4f); quadTo(20f, 4f, 20f, 6f)
            lineTo(20f, 16f); quadTo(20f, 18f, 18f, 18f)
            lineTo(8f, 18f); quadTo(6f, 18f, 6f, 16f)
            lineTo(6f, 6f); quadTo(6f, 4f, 8f, 4f); close()
            moveTo(16f, 20f); lineTo(6f, 20f); quadTo(4f, 20f, 4f, 18f); lineTo(4f, 8f)
        }
    }

    val PrivateEye: ImageVector by lazy {
        strokeIcon("PrivateEye") {
            moveTo(3f, 3f); lineTo(21f, 21f)
            moveTo(10.6f, 10.6f); arcTo(2f, 2f, 0f, false, false, 13.4f, 13.4f)
            moveTo(4f, 12f); quadTo(8f, 6f, 12f, 6f); quadTo(16f, 6f, 20f, 12f)
            quadTo(16f, 18f, 12f, 18f); quadTo(8f, 18f, 4f, 12f)
        }
    }

    val Eye: ImageVector by lazy {
        strokeIcon("Eye") {
            moveTo(3f, 12f); quadTo(8f, 6f, 12f, 6f); quadTo(16f, 6f, 21f, 12f)
            quadTo(16f, 18f, 12f, 18f); quadTo(8f, 18f, 3f, 12f); close()
            moveTo(12f, 9.5f); arcTo(2.5f, 2.5f, 0f, true, false, 12f, 14.5f)
            arcTo(2.5f, 2.5f, 0f, true, false, 12f, 9.5f)
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            moveTo(9f, 9f); lineTo(19f, 9f); lineTo(19f, 19f); lineTo(9f, 19f); close()
            moveTo(15f, 9f); lineTo(15f, 5f); lineTo(5f, 5f); lineTo(5f, 15f); lineTo(9f, 15f)
        }
    }

    val Paste: ImageVector by lazy {
        strokeIcon("Paste") {
            moveTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f); lineTo(9f, 7f); close()
            moveTo(9f, 5.5f); lineTo(6f, 5.5f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 5.5f); lineTo(15f, 5.5f)
            moveTo(10f, 13f); lineTo(14f, 13f); moveTo(12f, 11f); lineTo(14f, 13f); lineTo(12f, 15f)
        }
    }

    val Reader: ImageVector by lazy {
        strokeIcon("Reader") {
            moveTo(6f, 4f); lineTo(18f, 4f); lineTo(18f, 20f); lineTo(6f, 20f); close()
            moveTo(9f, 9f); lineTo(15f, 9f)
            moveTo(9f, 13f); lineTo(15f, 13f)
            moveTo(9f, 17f); lineTo(13f, 17f)
        }
    }

    val Sliders: ImageVector by lazy {
        strokeIcon("Sliders") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 17f); lineTo(20f, 17f)
            moveTo(9f, 5f); lineTo(9f, 9f)
            moveTo(15f, 10f); lineTo(15f, 14f)
            moveTo(10f, 15f); lineTo(10f, 19f)
        }
    }

    val Pin: ImageVector by lazy {
        strokeIcon("Pin") {
            moveTo(9f, 4f); lineTo(15f, 4f); lineTo(14f, 10f); lineTo(17f, 13f)
            lineTo(7f, 13f); lineTo(10f, 10f); close()
            moveTo(12f, 13f); lineTo(12f, 20f)
        }
    }

    val Bookmark: ImageVector by lazy {
        strokeIcon("Bookmark") {
            moveTo(6f, 4f); lineTo(18f, 4f); lineTo(18f, 20f)
            lineTo(12f, 16f); lineTo(6f, 20f); close()
        }
    }

    val Sidebar: ImageVector by lazy {
        strokeIcon("Sidebar") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
            moveTo(9.5f, 5f); lineTo(9.5f, 19f)
        }
    }

    val Link: ImageVector by lazy {
        strokeIcon("Link") {
            moveTo(10f, 14f); lineTo(14f, 10f)
            moveTo(8f, 16f); lineTo(6f, 18f); quadTo(4f, 16f, 6f, 14f); lineTo(9f, 11f)
            moveTo(16f, 8f); lineTo(18f, 6f); quadTo(20f, 8f, 18f, 10f); lineTo(15f, 13f)
        }
    }

    val Grid: ImageVector by lazy {
        strokeIcon("Grid") {
            moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
            moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
            moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
            moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
        }
    }

    val Deck: ImageVector by lazy {
        strokeIcon("Deck") {
            moveTo(7f, 4f); lineTo(17f, 4f); lineTo(17f, 20f); lineTo(7f, 20f); close()
            moveTo(4f, 7f); lineTo(4f, 17f)
            moveTo(20f, 7f); lineTo(20f, 17f)
        }
    }

    val ListLines: ImageVector by lazy {
        strokeIcon("ListLines") {
            moveTo(5f, 7f); lineTo(19f, 7f)
            moveTo(5f, 12f); lineTo(19f, 12f)
            moveTo(5f, 17f); lineTo(19f, 17f)
        }
    }

    val MoreDots: ImageVector by lazy {
        strokeIcon("MoreDots") {
            moveTo(6f, 12f); lineTo(6.1f, 12f)
            moveTo(12f, 12f); lineTo(12.1f, 12f)
            moveTo(18f, 12f); lineTo(18.1f, 12f)
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 12f)
            quadTo(19f, 17.5f, 12f, 21f); quadTo(5f, 17.5f, 5f, 12f)
            lineTo(5f, 6f); close()
        }
    }

    val SwipeArrows: ImageVector by lazy {
        strokeIcon("SwipeArrows") {
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(8f, 8f); lineTo(4f, 12f); lineTo(8f, 16f)
            moveTo(16f, 8f); lineTo(20f, 12f); lineTo(16f, 16f)
        }
    }

    val PillIcon: ImageVector by lazy {
        strokeIcon("PillIcon") {
            moveTo(7f, 7f); lineTo(17f, 7f); arcTo(5f, 5f, 0f, false, true, 17f, 17f)
            lineTo(7f, 17f); arcTo(5f, 5f, 0f, false, true, 7f, 7f); close()
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("Download") {
            moveTo(12f, 4f); lineTo(12f, 15f)
            moveTo(8f, 11f); lineTo(12f, 15f); lineTo(16f, 11f)
            moveTo(5f, 19f); lineTo(19f, 19f)
        }
    }

    val Magnifier: ImageVector by lazy {
        strokeIcon("Magnifier") {
            moveTo(10.5f, 4.5f)
            arcTo(6f, 6f, 0f, true, true, 10.49f, 4.5f)
            close()
            moveTo(15f, 15f); lineTo(19.5f, 19.5f)
        }
    }

    val Sun: ImageVector by lazy {
        strokeIcon("Sun") {
            moveTo(12f, 8.2f)
            arcTo(3.8f, 3.8f, 0f, true, true, 11.99f, 8.2f)
            close()
            moveTo(12f, 3f); lineTo(12f, 5.2f)
            moveTo(12f, 18.8f); lineTo(12f, 21f)
            moveTo(3f, 12f); lineTo(5.2f, 12f)
            moveTo(18.8f, 12f); lineTo(21f, 12f)
            moveTo(5.6f, 5.6f); lineTo(7.2f, 7.2f)
            moveTo(16.8f, 16.8f); lineTo(18.4f, 18.4f)
            moveTo(18.4f, 5.6f); lineTo(16.8f, 7.2f)
            moveTo(7.2f, 16.8f); lineTo(5.6f, 18.4f)
        }
    }

    val Moon: ImageVector by lazy {
        strokeIcon("Moon") {
            moveTo(19f, 14.5f)
            arcTo(7f, 7f, 0f, true, true, 9.5f, 5f)
            arcTo(5.5f, 5.5f, 0f, false, false, 19f, 14.5f)
            close()
        }
    }

    val Ghost: ImageVector by lazy {
        strokeIcon("Ghost") {
            moveTo(6f, 19f)
            lineTo(6f, 10.5f)
            arcTo(6f, 6f, 0f, true, true, 18f, 10.5f)
            lineTo(18f, 19f)
            lineTo(15.5f, 17f)
            lineTo(13.5f, 19f)
            lineTo(12f, 17f)
            lineTo(10.5f, 19f)
            lineTo(8.5f, 17f)
            close()
            moveTo(9.5f, 10.5f); lineTo(9.5f, 11.2f)
            moveTo(14.5f, 10.5f); lineTo(14.5f, 11.2f)
        }
    }
}
