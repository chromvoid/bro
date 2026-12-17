package assistant.mobile.android

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import assistant.mobile.core.SessionLease
import assistant.mobile.core.today.TodayController
import assistant.mobile.ui.FamilyScreen

@Composable
internal fun TodayScreen(
    controller: TodayController,
    lease: SessionLease,
    onNavigate: (FamilyScreen) -> Unit,
    onOpenFood: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenHistory: (String, Int) -> Unit,
    onAddWeight: () -> Unit,
    modifier: Modifier = Modifier,
    recordingsCard: @Composable () -> Unit = {},
) {
    assistant.mobile.ui.TodayScreen(
        controller, lease, onNavigate, onOpenFood, onOpenTask, onOpenHistory, onAddWeight,
        widgets = rememberWidgets(lease.namespace),
        topBar = { NativeTopBar(it) },
        consumeReselect = LocalScreenChrome.current.consumeReselect,
        modifier = modifier,
        recordingsCard = recordingsCard,
    )
}
