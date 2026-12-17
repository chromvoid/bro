// Generated from @lucide/vue 1.48.0 by node mobile/assets/icons.mjs; do not edit.
// Lucide ISC and Feather MIT notices: androidApp/src/main/assets/licenses/Lucide-LICENSE.txt
package assistant.mobile.design

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object Lucide {
    private fun icon(name: String, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        val ink = SolidColor(GeneratedColors.light.getValue("foreground"))
        for (path in paths) builder.addPath(
            pathData = addPathNodes(path), stroke = ink, strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
        return builder.build()
    }

    val archive: ImageVector by lazy {
        icon("archive",
            "M3 3 H21 A1 1 0 0 1 22 4 V7 A1 1 0 0 1 21 8 H3 A1 1 0 0 1 2 7 V4 A1 1 0 0 1 3 3 Z",
            "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8",
            "M10 12h4",
        )
    }

    val arrowLeft: ImageVector by lazy {
        icon("arrow-left",
            "m12 19-7-7 7-7",
            "M19 12H5",
        )
    }

    val arrowUp: ImageVector by lazy {
        icon("arrow-up",
            "m5 12 7-7 7 7",
            "M12 19V5",
        )
    }

    val audioLines: ImageVector by lazy {
        icon("audio-lines",
            "M2 10v3",
            "M6 6v11",
            "M10 3v18",
            "M14 8v7",
            "M18 5v13",
            "M22 10v3",
        )
    }

    val bell: ImageVector by lazy {
        icon("bell",
            "M10.268 21a2 2 0 0 0 3.464 0",
            "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326",
        )
    }

    val bellRing: ImageVector by lazy {
        icon("bell-ring",
            "M10.268 21a2 2 0 0 0 3.464 0",
            "M22 8c0-2.3-.8-4.3-2-6",
            "M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326",
            "M4 2C2.8 3.7 2 5.7 2 8",
        )
    }

    val blocks: ImageVector by lazy {
        icon("blocks",
            "M10 22V7a1 1 0 0 0-1-1H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-5a1 1 0 0 0-1-1H2",
            "M15 2 H21 A1 1 0 0 1 22 3 V9 A1 1 0 0 1 21 10 H15 A1 1 0 0 1 14 9 V3 A1 1 0 0 1 15 2 Z",
        )
    }

    val calendarClock: ImageVector by lazy {
        icon("calendar-clock",
            "M16 14v2.2l1.6 1",
            "M16 2v3",
            "M21 7.338V5a2 2 0 00-2-2H5a2 2 0 00-2 2v14a2 2 0 002 2h2.338",
            "M3 9h5.859",
            "M8 2v3",
            "M22 16 A6 6 0 1 0 10 16 A6 6 0 1 0 22 16 Z",
        )
    }

    val calendarDays: ImageVector by lazy {
        icon("calendar-days",
            "M8 2v3",
            "M16 2v3",
            "M5 3 H19 A2 2 0 0 1 21 5 V19 A2 2 0 0 1 19 21 H5 A2 2 0 0 1 3 19 V5 A2 2 0 0 1 5 3 Z",
            "M3 9h18",
            "M8 13h.01",
            "M12 13h.01",
            "M16 13h.01",
            "M8 17h.01",
            "M12 17h.01",
            "M16 17h.01",
        )
    }

    val check: ImageVector by lazy {
        icon("check",
            "M20 6 9 17l-5-5",
        )
    }

    val chevronDown: ImageVector by lazy {
        icon("chevron-down",
            "m6 9 6 6 6-6",
        )
    }

    val chevronLeft: ImageVector by lazy {
        icon("chevron-left",
            "m15 18-6-6 6-6",
        )
    }

    val chevronRight: ImageVector by lazy {
        icon("chevron-right",
            "m9 18 6-6-6-6",
        )
    }

    val chevronUp: ImageVector by lazy {
        icon("chevron-up",
            "m18 15-6-6-6 6",
        )
    }

    val circleAlert: ImageVector by lazy {
        icon("circle-alert",
            "M22 12 A10 10 0 1 0 2 12 A10 10 0 1 0 22 12 Z",
            "M12 8 L12 12",
            "M12 16 L12.01 16",
        )
    }

    val clock3: ImageVector by lazy {
        icon("clock-3",
            "M22 12 A10 10 0 1 0 2 12 A10 10 0 1 0 22 12 Z",
            "M12 6v6h4",
        )
    }

    val columns3: ImageVector by lazy {
        icon("columns-3",
            "M5 3 H19 A2 2 0 0 1 21 5 V19 A2 2 0 0 1 19 21 H5 A2 2 0 0 1 3 19 V5 A2 2 0 0 1 5 3 Z",
            "M9 3v18",
            "M15 3v18",
        )
    }

    val copy: ImageVector by lazy {
        icon("copy",
            "M10 8 H20 A2 2 0 0 1 22 10 V20 A2 2 0 0 1 20 22 H10 A2 2 0 0 1 8 20 V10 A2 2 0 0 1 10 8 Z",
            "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
        )
    }

    val dumbbell: ImageVector by lazy {
        icon("dumbbell",
            "M17.596 12.768a2 2 0 1 0 2.829-2.829l-1.768-1.767a2 2 0 0 0 2.828-2.829l-2.828-2.828a2 2 0 0 0-2.829 2.828l-1.767-1.768a2 2 0 1 0-2.829 2.829z",
            "m2.5 21.5 1.4-1.4",
            "m20.1 3.9 1.4-1.4",
            "M5.343 21.485a2 2 0 1 0 2.829-2.828l1.767 1.768a2 2 0 1 0 2.829-2.829l-6.364-6.364a2 2 0 1 0-2.829 2.829l1.768 1.767a2 2 0 0 0-2.828 2.829z",
            "m9.6 14.4 4.8-4.8",
        )
    }

    val ellipsis: ImageVector by lazy {
        icon("ellipsis",
            "M13 12 A1 1 0 1 0 11 12 A1 1 0 1 0 13 12 Z",
            "M20 12 A1 1 0 1 0 18 12 A1 1 0 1 0 20 12 Z",
            "M6 12 A1 1 0 1 0 4 12 A1 1 0 1 0 6 12 Z",
        )
    }

    val externalLink: ImageVector by lazy {
        icon("external-link",
            "M15 3h6v6",
            "M10 14 21 3",
            "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
        )
    }

    val goal: ImageVector by lazy {
        icon("goal",
            "M12 13V2l8 4-8 4",
            "M20.561 10.222a9 9 0 1 1-12.55-5.29",
            "M8.002 9.997a5 5 0 1 0 8.9 2.02",
        )
    }

    val house: ImageVector by lazy {
        icon("house",
            "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
            "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
        )
    }

    val imagePlus: ImageVector by lazy {
        icon("image-plus",
            "M16 5h6",
            "M19 2v6",
            "M21 11.5V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h7.5",
            "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
            "M11 9 A2 2 0 1 0 7 9 A2 2 0 1 0 11 9 Z",
        )
    }

    val info: ImageVector by lazy {
        icon("info",
            "M22 12 A10 10 0 1 0 2 12 A10 10 0 1 0 22 12 Z",
            "M12 16v-4",
            "M12 8h.01",
        )
    }

    val layoutGrid: ImageVector by lazy {
        icon("layout-grid",
            "M4 3 H9 A1 1 0 0 1 10 4 V9 A1 1 0 0 1 9 10 H4 A1 1 0 0 1 3 9 V4 A1 1 0 0 1 4 3 Z",
            "M15 3 H20 A1 1 0 0 1 21 4 V9 A1 1 0 0 1 20 10 H15 A1 1 0 0 1 14 9 V4 A1 1 0 0 1 15 3 Z",
            "M15 14 H20 A1 1 0 0 1 21 15 V20 A1 1 0 0 1 20 21 H15 A1 1 0 0 1 14 20 V15 A1 1 0 0 1 15 14 Z",
            "M4 14 H9 A1 1 0 0 1 10 15 V20 A1 1 0 0 1 9 21 H4 A1 1 0 0 1 3 20 V15 A1 1 0 0 1 4 14 Z",
        )
    }

    val library: ImageVector by lazy {
        icon("library",
            "m16 6 4 14",
            "M12 6v14",
            "M8 8v12",
            "M4 4v16",
        )
    }

    val list: ImageVector by lazy {
        icon("list",
            "M3 5h.01",
            "M3 12h.01",
            "M3 19h.01",
            "M8 5h13",
            "M8 12h13",
            "M8 19h13",
        )
    }

    val listTodo: ImageVector by lazy {
        icon("list-todo",
            "M13 5h8",
            "M13 12h8",
            "M13 19h8",
            "m3 17 2 2 4-4",
            "M4 4 H8 A1 1 0 0 1 9 5 V9 A1 1 0 0 1 8 10 H4 A1 1 0 0 1 3 9 V5 A1 1 0 0 1 4 4 Z",
        )
    }

    val lock: ImageVector by lazy {
        icon("lock",
            "M5 11 H19 A2 2 0 0 1 21 13 V20 A2 2 0 0 1 19 22 H5 A2 2 0 0 1 3 20 V13 A2 2 0 0 1 5 11 Z",
            "M7 11V7a5 5 0 0 1 10 0v4",
        )
    }

    val logOut: ImageVector by lazy {
        icon("log-out",
            "m16 17 5-5-5-5",
            "M21 12H9",
            "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
        )
    }

    val mapPin: ImageVector by lazy {
        icon("map-pin",
            "M20 10c0 4.993-5.539 10.193-7.399 11.799a1 1 0 0 1-1.202 0C9.539 20.193 4 14.993 4 10a8 8 0 0 1 16 0",
            "M15 10 A3 3 0 1 0 9 10 A3 3 0 1 0 15 10 Z",
        )
    }

    val messageCircle: ImageVector by lazy {
        icon("message-circle",
            "M2.992 16.342a2 2 0 0 1 .094 1.167l-1.065 3.29a1 1 0 0 0 1.236 1.168l3.413-.998a2 2 0 0 1 1.099.092 10 10 0 1 0-4.777-4.719",
        )
    }

    val mic: ImageVector by lazy {
        icon("mic",
            "M12 19v3",
            "M19 10v2a7 7 0 0 1-14 0v-2",
            "M12 2 H12 A3 3 0 0 1 15 5 V12 A3 3 0 0 1 12 15 H12 A3 3 0 0 1 9 12 V5 A3 3 0 0 1 12 2 Z",
        )
    }

    val monitor: ImageVector by lazy {
        icon("monitor",
            "M4 3 H20 A2 2 0 0 1 22 5 V15 A2 2 0 0 1 20 17 H4 A2 2 0 0 1 2 15 V5 A2 2 0 0 1 4 3 Z",
            "M8 21 L16 21",
            "M12 17 L12 21",
        )
    }

    val monitorSmartphone: ImageVector by lazy {
        icon("monitor-smartphone",
            "M18 8V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v7a2 2 0 0 0 2 2h8",
            "M10 19v-3.96 3.15",
            "M7 19h5",
            "M18 12 H20 A2 2 0 0 1 22 14 V20 A2 2 0 0 1 20 22 H18 A2 2 0 0 1 16 20 V14 A2 2 0 0 1 18 12 Z",
        )
    }

    val moon: ImageVector by lazy {
        icon("moon",
            "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268c.344-.215.825-.004.803.401",
        )
    }

    val paperclip: ImageVector by lazy {
        icon("paperclip",
            "m16 6-8.414 8.586a2 2 0 0 0 2.829 2.829l8.414-8.586a4 4 0 1 0-5.657-5.657l-8.379 8.551a6 6 0 1 0 8.485 8.485l8.379-8.551",
        )
    }

    val plug: ImageVector by lazy {
        icon("plug",
            "M12 22v-5",
            "M15 8V2",
            "M17 8a1 1 0 0 1 1 1v4a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V9a1 1 0 0 1 1-1z",
            "M9 8V2",
        )
    }

    val plus: ImageVector by lazy {
        icon("plus",
            "M5 12h14",
            "M12 5v14",
        )
    }

    val refreshCw: ImageVector by lazy {
        icon("refresh-cw",
            "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
            "M21 3v5h-5",
            "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
            "M8 16H3v5",
        )
    }

    val reply: ImageVector by lazy {
        icon("reply",
            "M20 18v-2a4 4 0 0 0-4-4H4",
            "m9 17-5-5 5-5",
        )
    }

    val rotateCcwClock: ImageVector by lazy {
        icon("rotate-ccw-clock",
            "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
            "M3 3v5h5",
            "M12 7v5l4 2",
        )
    }

    val route: ImageVector by lazy {
        icon("route",
            "M9 19 A3 3 0 1 0 3 19 A3 3 0 1 0 9 19 Z",
            "M9 19h8.5a3.5 3.5 0 0 0 0-7h-11a3.5 3.5 0 0 1 0-7H15",
            "M21 5 A3 3 0 1 0 15 5 A3 3 0 1 0 21 5 Z",
        )
    }

    val scale: ImageVector by lazy {
        icon("scale",
            "M12 3v18",
            "m19 8 3 8a5 5 0 0 1-6 0zV7",
            "M3 7h1a17 17 0 0 0 8-2 17 17 0 0 0 8 2h1",
            "m5 8 3 8a5 5 0 0 1-6 0zV7",
            "M7 21h10",
        )
    }

    val search: ImageVector by lazy {
        icon("search",
            "m21 21-4.34-4.34",
            "M19 11 A8 8 0 1 0 3 11 A8 8 0 1 0 19 11 Z",
        )
    }

    val sendHorizontal: ImageVector by lazy {
        icon("send-horizontal",
            "M3.714 3.048a.498.498 0 0 0-.683.627l2.843 7.627a2 2 0 0 1 0 1.396l-2.842 7.627a.498.498 0 0 0 .682.627l18-8.5a.5.5 0 0 0 0-.904z",
            "M6 12h16",
        )
    }

    val settings: ImageVector by lazy {
        icon("settings",
            "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915",
            "M15 12 A3 3 0 1 0 9 12 A3 3 0 1 0 15 12 Z",
        )
    }

    val share2: ImageVector by lazy {
        icon("share-2",
            "M21 5 A3 3 0 1 0 15 5 A3 3 0 1 0 21 5 Z",
            "M9 12 A3 3 0 1 0 3 12 A3 3 0 1 0 9 12 Z",
            "M21 19 A3 3 0 1 0 15 19 A3 3 0 1 0 21 19 Z",
            "M8.59 13.51 L15.42 17.49",
            "M15.41 6.51 L8.59 10.49",
        )
    }

    val shieldCheck: ImageVector by lazy {
        icon("shield-check",
            "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z",
            "m9 12 2 2 4-4",
        )
    }

    val slidersHorizontal: ImageVector by lazy {
        icon("sliders-horizontal",
            "M10 5H3",
            "M12 19H3",
            "M14 3v4",
            "M16 17v4",
            "M21 12h-9",
            "M21 19h-5",
            "M21 5h-7",
            "M8 10v4",
            "M8 12H3",
        )
    }

    val sun: ImageVector by lazy {
        icon("sun",
            "M16 12 A4 4 0 1 0 8 12 A4 4 0 1 0 16 12 Z",
            "M12 2v2",
            "M12 20v2",
            "m4.93 4.93 1.41 1.41",
            "m17.66 17.66 1.41 1.41",
            "M2 12h2",
            "M20 12h2",
            "m6.34 17.66-1.41 1.41",
            "m19.07 4.93-1.41 1.41",
        )
    }

    val timer: ImageVector by lazy {
        icon("timer",
            "M10 2 L14 2",
            "M12 14 L15 11",
            "M20 14 A8 8 0 1 0 4 14 A8 8 0 1 0 20 14 Z",
        )
    }

    val user: ImageVector by lazy {
        icon("user",
            "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
            "M16 7 A4 4 0 1 0 8 7 A4 4 0 1 0 16 7 Z",
        )
    }

    val userRound: ImageVector by lazy {
        icon("user-round",
            "M17 8 A5 5 0 1 0 7 8 A5 5 0 1 0 17 8 Z",
            "M20 21a8 8 0 0 0-16 0",
        )
    }

    val users: ImageVector by lazy {
        icon("users",
            "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
            "M16 3.128a4 4 0 0 1 0 7.744",
            "M22 21v-2a4 4 0 0 0-3-3.87",
            "M13 7 A4 4 0 1 0 5 7 A4 4 0 1 0 13 7 Z",
        )
    }

    val utensils: ImageVector by lazy {
        icon("utensils",
            "M3 2v7c0 1.1.9 2 2 2h4a2 2 0 0 0 2-2V2",
            "M7 2v20",
            "M21 15V2a5 5 0 0 0-5 5v6c0 1.1.9 2 2 2h3Zm0 0v7",
        )
    }

    val volume2: ImageVector by lazy {
        icon("volume-2",
            "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z",
            "M16 9a5 5 0 0 1 0 6",
            "M19.364 18.364a9 9 0 0 0 0-12.728",
        )
    }

    val x: ImageVector by lazy {
        icon("x",
            "M18 6 6 18",
            "m6 6 12 12",
        )
    }
}
