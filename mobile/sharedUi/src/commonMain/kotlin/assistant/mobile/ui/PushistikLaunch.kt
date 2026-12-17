package assistant.mobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class PushistikLaunch {
    var active by mutableStateOf(true)
    var destination by mutableStateOf<Rect?>(null)
}

@Composable
fun TodayPushistik(
    launch: PushistikLaunch?,
    open: () -> Unit,
    label: String,
    sheet: @Composable () -> ImageBitmap,
    animationsEnabled: () -> Boolean,
) {
    IconButton(onClick = open, modifier = Modifier.semantics { contentDescription = label }) {
        val size = Modifier.size(48.dp)
        // The Today entry can outlive the splash. Observe the handoff in the toolbar itself.
        if (launch?.active == true) {
            Box(size.onGloballyPositioned { launch.destination = it.boundsInRoot() })
        } else {
            IdlePushistik(sheet(), size, animationsEnabled)
        }
    }
}

private fun ramp(t: Float, from: Float, to: Float): Float {
    val x = ((t - from) / (to - from)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

@Composable
fun PushistikAwakening(
    launch: PushistikLaunch,
    plum: Color,
    ember: Color,
    lids: Painter,
    sheet: ImageBitmap,
    hour: Int,
    light: ((Offset, Float, Float) -> Brush)? = null,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) launch.active = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val morning = hour in 5..10
    val evening = hour >= 21 || hour < 5
    val progress = remember { Animatable(0f) }
    LaunchedEffect(launch) {
        progress.animateTo(1f, tween(if (evening) 1500 else 1380, easing = LinearEasing))
        launch.active = false
    }

    Canvas(Modifier.fillMaxSize().pointerInput(launch) { detectTapGestures { launch.active = false } }) {
        val t = progress.value
        val target = launch.destination
        val flight = ramp(t, 0.62f, 1f)
        val fade = 1f - ramp(t, 0.60f, 0.95f)
        val reveal = ramp(t, 0.04f, 0.32f)
        val origin = center
        val radius = min(120.dp.toPx(), size.minDimension * 0.43f)
        drawRect(plum, alpha = fade)
        val glow = ramp(t, 0f, 0.28f) * fade
        if (glow > 0f) {
            val brush = light?.invoke(origin, radius, t)
                ?: Brush.radialGradient(listOf(ember.copy(alpha = 0.62f), Color.Transparent), origin, radius * 1.65f)
            drawRect(brush, alpha = glow)
        }

        // The same eyelids occupy the system starting window and the first Compose frame.
        val eyelids = 288.dp.toPx()
        translate(origin.x - eyelids / 2, origin.y - eyelids / 2) {
            with(lids) { draw(Size(eyelids, eyelids), alpha = 1f - reveal) }
        }
        val burst = ((t - 0.34f) / 0.51f).coerceIn(0f, 1f)
        if (burst > 0f && burst < 1f) {
            repeat(26) { i ->
                val angle = i * 2.39996f
                val direction = Offset(cos(angle), sin(angle))
                val spread = 0.68f + (1f - (1f - burst) * (1f - burst)) * (0.45f + i % 7 * 0.12f)
                val p = origin + direction * (radius * spread) + Offset(0f, radius * burst * burst * 0.32f)
                drawLine(ember, p, p + direction * (1 + i % 4).dp.toPx(), (0.8f + i % 3 * 0.45f).dp.toPx(),
                    alpha = sin(burst * 3.14159f) * 0.88f)
            }
        }

        val awake = ((t - 0.16f) / (if (evening) 0.51f else 0.39f)).coerceIn(0f, 1f)
        val frame = (awake * 15).roundToInt()
        val cell = sheet.width / 4
        val end = target?.center ?: origin
        val lift = ((t - 0.33f) / 0.30f).coerceIn(0f, 1f)
        val hop = if (!morning && !evening) 4f * lift * (1f - lift) * radius * 0.2f else 0f
        val arc = sin(flight * 3.14159f)
        val position = origin + (end - origin) * flight + Offset((end.x - origin.x) * 0.22f * arc, -hop)
        val stretch = if (morning) 0.10f * sin(lift * 3.14159f) else 0f
        val tilt = if (evening) -8f * sin(awake * 3.14159f) else 0f
        val extent = (radius * 2 * (1f - flight) + (target?.width ?: 0f) * flight).roundToInt().coerceAtLeast(1)
        rotate(tilt, position) {
            scale(1f - stretch * 0.55f, 1f + stretch, position) {
                drawImage(sheet, srcOffset = IntOffset(frame % 4 * cell, frame / 4 * cell),
                    srcSize = IntSize(cell, cell),
                    dstOffset = IntOffset((position.x - extent / 2f).roundToInt(), (position.y - extent / 2f).roundToInt()),
                    dstSize = IntSize(extent, extent), alpha = reveal, filterQuality = FilterQuality.Medium)
            }
        }
    }
}
