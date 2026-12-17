package assistant.mobile.android

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import assistant.mobile.core.SessionLease
import assistant.mobile.core.food.FoodStatsController

@Composable
internal fun FoodStatsScreen(
    controller: FoodStatsController,
    lease: SessionLease,
    onBack: () -> Unit,
    initialDay: String? = null,
    modifier: Modifier = Modifier,
) {
    assistant.mobile.ui.FoodStatsScreen(
        controller, lease, topBar = { NativeTopBar(it, onBack = onBack) },
        initialDay = initialDay, modifier = modifier,
    )
}
