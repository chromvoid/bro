package assistant.mobile.android

import androidx.compose.runtime.Composable
import assistant.mobile.core.SessionLease
import assistant.mobile.core.SessionManager
import assistant.mobile.core.SystemManagement
import assistant.mobile.ui.FamilyScreen

@Composable
internal fun ManagementScreen(
    screen: FamilyScreen,
    management: SystemManagement,
    sessions: SessionManager,
    lease: SessionLease,
    navigate: (FamilyScreen) -> Unit,
    openBrowser: () -> Unit,
) {
    assistant.mobile.ui.ManagementScreen(screen, management, sessions, lease, navigate, openBrowser) {
        NativeTopBar(screen.title)
    }
}
