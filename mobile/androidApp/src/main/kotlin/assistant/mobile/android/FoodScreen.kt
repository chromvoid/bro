package assistant.mobile.android

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import assistant.mobile.core.SessionLease
import assistant.mobile.core.food.FoodController

@Composable
internal fun FoodScreen(
    controller: FoodController,
    lease: SessionLease,
    onOpenAssistant: () -> Unit,
    onOpenStats: () -> Unit,
    initialDate: String? = null,
    openAdd: Boolean = false,
    onAddClosed: () -> Unit = {},
    scroll: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    assistant.mobile.ui.FoodScreen(
        controller, lease, onOpenAssistant, onOpenStats,
        topBar = { NativeTopBar(it) },
        addTopBar = { title, back -> FoodAddTopBar(title, back) },
        consumeReselect = LocalScreenChrome.current.consumeReselect,
        initialDate = initialDate, openAdd = openAdd, onAddClosed = onAddClosed, scroll = scroll, modifier = modifier,
    )
}
