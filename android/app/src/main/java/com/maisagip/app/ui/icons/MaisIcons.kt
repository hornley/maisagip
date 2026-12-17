package com.maisagip.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun icon(name: String, vararg paths: String, filled: Set<Int> = emptySet(), mirror: Boolean = false): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = mirror,
    )
    paths.forEachIndexed { index, data ->
        if (index in filled) {
            builder.addPath(pathData = addPathNodes(data), fill = SolidColor(Color.Black))
        } else {
            builder.addPath(
                pathData = addPathNodes(data),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }
    return builder.build()
}

private const val KERNEL = "M7.5 3.5h9a3.5 3.5 0 0 1 3.5 3.5v7.5a6 6 0 0 1-6 6h-4a6 6 0 0 1-6-6V7a3.5 3.5 0 0 1 3.5-3.5z"

object MaisIcons {
    val Harvest = icon(
        "Harvest",
        "M12 2.5c2.3 0 3.6 3.3 3.6 7.6s-1.4 7.4-3.6 8.9c-2.2-1.5-3.6-4.6-3.6-8.9S9.7 2.5 12 2.5z",
        "M10.4 7.2h3.2M10.1 10.2h3.8M10.4 13.2h3.2",
        "M12 21.5c-4.2-.3-6.8-3.6-6.8-9 2.8 1.8 5 4.6 6.8 9z",
        "M12 21.5c4.2-.3 6.8-3.6 6.8-9-2.8 1.8-5 4.6-6.8 9z",
    )
    val History = icon(
        "History",
        "M3.5 12a8.5 8.5 0 1 0 2.6-6.1L3.5 8.5",
        "M3.5 3.5v5h5",
        "M12 7.5V12l3 2",
    )
    val Settings = icon(
        "Settings",
        "M4 7h8M16 7h4M4 12h3M11 12h9M4 17h11M19 17h1",
        "M14 7m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
        "M9 12m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
        "M17 17m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
    )
    val Camera = icon(
        "Camera",
        "M4.5 7.5h2.8l1.8-2.5h5.8l1.8 2.5h2.8a1.5 1.5 0 0 1 1.5 1.5v9a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 18V9a1.5 1.5 0 0 1 1.5-1.5z",
        "M12 13m-3.5 0a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0-7 0",
    )
    val Gallery = icon(
        "Gallery",
        "M5.5 4h13A1.5 1.5 0 0 1 20 5.5v13a1.5 1.5 0 0 1-1.5 1.5h-13A1.5 1.5 0 0 1 4 18.5v-13A1.5 1.5 0 0 1 5.5 4z",
        "M4 16l4.5-4.5 4 4 2.5-2.5 5 5",
        "M15.5 8.5m-1.5 0a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0",
    )
    val FlipCamera = icon(
        "FlipCamera",
        "M20 12a8 8 0 0 0-13.5-5.8L4 8.5",
        "M4 4v4.5h4.5",
        "M4 12a8 8 0 0 0 13.5 5.8L20 15.5",
        "M20 20v-4.5h-4.5",
    )
    val Back = icon("Back", "M19 12H5", "M11 6l-6 6 6 6", mirror = true)
    val Close = icon("Close", "M6.5 6.5l11 11M17.5 6.5l-11 11")
    val Check = icon("Check", "M5 12.5l4.5 4.5L19 7.5")
    val CheckCircle = icon("CheckCircle", "M12 12m-9 0a9 9 0 1 0 18 0a9 9 0 1 0-18 0", "M8 12.3l2.8 2.8L16.2 9.5")
    val ChevronRight = icon("ChevronRight", "M9 5l7 7-7 7", mirror = true)
    val FlashOn = icon("FlashOn", "M13 3L5 14h6l-1 7 8-11h-6l1-7z")
    val FlashOff = icon("FlashOff", "M13 3L5 14h6l-1 7 8-11h-6l1-7z", "M3.5 3.5l17 17")
    val Info = icon("Info", "M12 12m-9 0a9 9 0 1 0 18 0a9 9 0 1 0-18 0", "M12 11v5.5", "M12 7.8v0.2")
    val Alert = icon("Alert", "M12 3.5l9.5 16.5h-19z", "M12 10v4.5", "M12 17.3v0.2")
    val Lock = icon("Lock", "M6.5 11h11a1 1 0 0 1 1 1v7.5a1 1 0 0 1-1 1h-11a1 1 0 0 1-1-1V12a1 1 0 0 1 1-1z", "M8.5 11V8a3.5 3.5 0 0 1 7 0v3")
    val Tray = icon("Tray", "M3 9h18l-2 9.5a1.5 1.5 0 0 1-1.5 1.2h-11A1.5 1.5 0 0 1 5 18.5z", "M8 6.5v-2M12 6.5v-3M16 6.5v-2")
    val Extra = icon("Extra", "M12 3l2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1-4.4-4.3 6.1-.9z")
    val ClassI = icon("ClassI", KERNEL, "M12 8v8")
    val ClassII = icon("ClassII", KERNEL, "M10 8v8M14 8v8")
    val Reject = icon("Reject", KERNEL, "M9.2 9.2l5.6 5.6M14.8 9.2l-5.6 5.6")
    val Review = icon("Review", "M2.5 12s3.5-6.5 9.5-6.5 9.5 6.5 9.5 6.5-3.5 6.5-9.5 6.5S2.5 12 2.5 12z", "M12 12m-2.8 0a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0-5.6 0")
    val Unknown = icon("Unknown", "M12 12m-8 0a8 8 0 1 0 16 0a8 8 0 1 0-16 0")
}
