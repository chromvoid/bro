package assistant.mobile.android

import android.os.Trace
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import assistant.mobile.core.SessionLease
import assistant.mobile.ui.Destination
import assistant.mobile.ui.FamilyScreen
import assistant.mobile.ui.NavigationController
import assistant.mobile.ui.NavigationState
import assistant.mobile.ui.primaryNavigation

/** Commands and session ownership are transient. Neither credentials nor microphone requests are saved. */
internal data class NavigationCommand(val sequence: Long, val destination: Destination?, val owner: SessionLease?)

@Composable
internal fun rememberNavigationController(welcome: Boolean, closeEditor: (String?) -> Unit): NavigationController {
    val selected = rememberSaveable { mutableStateOf(FamilyScreen.Today) }
    val histories = linkedMapOf<FamilyScreen, NavBackStack<NavKey>>()
    for (item in primaryNavigation) key(item.screen) {
        val root = if (welcome && item.screen == FamilyScreen.Today) FamilyScreen.Welcome else item.screen
        histories[item.screen] = rememberNavBackStack(Destination.Section(root))
    }
    return remember {
        NavigationController(NavigationState(histories, selected), closeEditor) { label, change ->
            Trace.beginSection(label)
            try { change() } finally { Trace.endSection() }
        }
    }
}
