package assistant.mobile.android

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
internal fun FoodAddTopBar(title: String, back: (() -> Unit)?) {
    BackHandler(enabled = back != null) { back?.invoke() }
    NativeTopBar(title, onBack = back, includeSharedActions = false)
}
