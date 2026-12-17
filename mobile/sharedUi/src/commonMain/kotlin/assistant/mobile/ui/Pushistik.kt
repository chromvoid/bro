package assistant.mobile.ui

import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import assistant.mobile.core.assistant.AssistantPendingStatus
import assistant.mobile.core.assistant.AssistantState
import kotlin.random.Random
import kotlinx.coroutines.delay

// Row order in pushistik.webp. Each strip starts and ends at rest.
private enum class Gesture { Idle, Listening, Thinking, Sad, Happy }

@Composable
fun Pushistik(
    sheet: ImageBitmap,
    state: AssistantState,
    listening: Boolean,
    level: () -> Float,
    animationsEnabled: () -> Boolean,
) {
    val waiting = remember { mutableSetOf<String>() }
    var reaction by remember { mutableStateOf<Gesture?>(null) }
    // Watch admitted sends and in-flight rows only. Loading completed history must not play a result.
    LaunchedEffect(state.pending, state.messages) {
        state.pending.mapNotNullTo(waiting) { it.messageId }
        for (message in state.messages) {
            if (message.pending) {
                waiting.add(message.id)
            } else if (waiting.remove(message.id)) {
                reaction = when {
                    message.state == "failed" && message.controlState == null -> Gesture.Sad
                    message.state == "completed" && message.replies.any { it.committed } -> Gesture.Happy
                    else -> null
                }
            }
        }
    }
    val delivering = state.pending.any {
        it.status == AssistantPendingStatus.Sending || it.status == AssistantPendingStatus.Delivered
    }
    val pending = remember(state.messages) { state.messages.any { it.pending } }
    val gesture = when {
        listening -> Gesture.Listening
        state.sending || delivering || pending || (state.loading && state.messages.isEmpty()) -> Gesture.Thinking
        else -> reaction ?: Gesture.Idle
    }
    val modifier = Modifier.size(40.dp).graphicsLayer {
        if (listening && animationsEnabled()) {
            val pulse = level().coerceIn(0f, 1f)
            scaleX = 1f + pulse * 0.08f
            scaleY = 1f + pulse * 0.15f
        }
    }
    PushistikFrames(sheet, gesture, modifier, animationsEnabled) { reaction = null }
}

@Composable
internal fun IdlePushistik(sheet: ImageBitmap, modifier: Modifier, animationsEnabled: () -> Boolean) =
    PushistikFrames(sheet, Gesture.Idle, modifier, animationsEnabled) {}

@Composable
private fun PushistikFrames(
    sheet: ImageBitmap,
    gesture: Gesture,
    modifier: Modifier,
    animationsEnabled: () -> Boolean,
    onResultFinished: () -> Unit,
) {
    val side = sheet.height / Gesture.entries.size
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var frame by remember(gesture) { mutableIntStateOf(0) }
    val scene = LocalNavAnimatedContentScope.current.transition
    val stationary = scene.currentState == EnterExitState.Visible && scene.targetState == EnterExitState.Visible
    LaunchedEffect(lifecycle, gesture, stationary) {
        if (!stationary) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            do {
                val animated = animationsEnabled()
                if (animated) {
                    repeat(sheet.width / side) {
                        frame = it
                        delay(1000L / 12)
                    }
                    frame = 0
                } else {
                    // Frame 14 is the characteristic pose in each strip.
                    frame = if (gesture == Gesture.Idle) 0 else 14
                    if (gesture != Gesture.Sad && gesture != Gesture.Happy) {
                        kotlinx.coroutines.awaitCancellation()
                    }
                    delay(3_000)
                }
                when (gesture) {
                    Gesture.Idle -> delay(Random.nextLong(4_000, 9_001))
                    Gesture.Thinking -> Unit
                    Gesture.Listening -> break
                    Gesture.Happy, Gesture.Sad -> {
                        onResultFinished()
                        break
                    }
                }
            } while (true)
        }
    }
    Canvas(modifier) {
        drawImage(
            sheet,
            srcOffset = IntOffset(frame * side, gesture.ordinal * side),
            srcSize = IntSize(side, side),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
        )
    }
}
