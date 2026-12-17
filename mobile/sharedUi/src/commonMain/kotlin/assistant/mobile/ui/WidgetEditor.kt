package assistant.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.GeneratedStrings.Common
import assistant.mobile.core.GeneratedStrings.Widgets
import assistant.mobile.core.today.*
import assistant.mobile.design.Lucide
import kotlin.math.abs

@Composable
internal fun WidgetList(
    store: WidgetLayoutStore, surface: WidgetSurface, scopes: List<String>,
    supported: Set<WidgetId>, content: @Composable (WidgetId) -> Unit,
) {
    val layouts by store.state.collectAsStateWithLifecycle()
    val available = widgetCatalog.values.filter {
        it.id in supported && surface in it.surfaces && it.availableTo(scopes)
    }.map { it.id }
    if (available.isEmpty()) return
    val stored = layouts.getValue(surface)
    val visible = WidgetLayout(stored.ids.filter { it in available })
    var editing by remember(store, surface, available) { mutableStateOf(false) }
    visible.ids.forEach { id ->
        key(id) {
            Box(Modifier.fillMaxWidth().pointerInput(id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (awaitLongPressOrCancellation(down.id) != null) {
                        editing = true
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }
            }) { content(id) }
        }
    }
    TextButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Lucide.plus, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(Widgets.edit.text)
    }
    if (editing) WidgetEditor(visible, available, surface, { editing = false }) { draft ->
        // Keep preferences temporarily hidden by permissions.
        store.save(surface, WidgetLayout(draft.ids + stored.ids.filterNot { it in available }))
        editing = false
    }
}

@Composable
private fun WidgetEditor(initial: WidgetLayout, available: List<WidgetId>, surface: WidgetSurface,
    dismiss: () -> Unit, save: (WidgetLayout) -> Unit) {
    var draft by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(Widgets.edit.text) },
        confirmButton = { Button({ save(draft) }) { Text(Common.save.text) } },
        dismissButton = { TextButton(dismiss) { Text(Common.cancel.text) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                draft.ids.forEachIndexed { index, id ->
                    key(id) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                            val title = widgetCatalog.getValue(id).title.text
                            Text(title, Modifier.weight(1f).semantics { contentDescription = Widgets.drag.text + " " + title }
                                .pointerInput(id) {
                                    var travel = 0f
                                    detectVerticalDragGestures(onDragStart = { travel = 0f }) { change, delta ->
                                        change.consume()
                                        travel += delta
                                        if (abs(travel) >= 40.dp.toPx()) {
                                            draft = draft.move(id, if (travel > 0) 1 else -1)
                                            travel = 0f
                                        }
                                    }
                                }.padding(vertical = 14.dp))
                            IconButton({ draft = draft.move(id, -1) }, enabled = index > 0) {
                                Icon(Lucide.arrowUp, Widgets.up.text + " " + title)
                            }
                            IconButton({ draft = draft.move(id, 1) }, enabled = index < draft.ids.lastIndex) {
                                Icon(Lucide.arrowUp, Widgets.down.text + " " + title, Modifier.rotate(180f))
                            }
                            IconButton({ draft = draft.hide(id) }) { Icon(Lucide.x, Widgets.hide.text + " " + title) }
                        }
                    }
                }
                val hidden = available - draft.ids.toSet()
                if (hidden.isNotEmpty()) Text(Widgets.catalog.text, style = MaterialTheme.typography.labelLarge)
                hidden.forEach { id ->
                    OutlinedCard(onClick = { draft = draft.add(id) }, modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            WidgetPreview(id)
                            Text(widgetCatalog.getValue(id).title.text, Modifier.weight(1f).padding(horizontal = 10.dp))
                            Icon(Lucide.plus, Widgets.add.text)
                        }
                    }
                }
                TextButton({ draft = WidgetLayout(WidgetLayout.defaults(surface).ids.filter { it in available }) }) {
                    Text(Widgets.reset.text)
                }
            }
        },
    )
}

@Composable
private fun WidgetPreview(id: WidgetId) {
    val ink = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(46.dp, 30.dp)) {
        fun block(x: Float, y: Float, w: Float, h: Float) = drawRoundRect(ink.copy(alpha = .7f),
            Offset(size.width * x, size.height * y), Size(size.width * w, size.height * h), CornerRadius(3f))
        when (id) {
            WidgetId.Summary -> repeat(4) { block(it % 2 * .53f, it / 2 * .54f, .46f, .43f) }
            WidgetId.Tasks -> repeat(3) { block(0f, it * .37f, 1f - .15f * it, .18f) }
            else -> listOf(.3f, .55f, .43f, .8f, .56f, 1f, .7f).forEachIndexed { i, h ->
                block(i / 7f, 1f - h, .1f, h)
            }
        }
    }
}
