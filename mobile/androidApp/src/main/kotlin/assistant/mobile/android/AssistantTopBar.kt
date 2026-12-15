package assistant.mobile.android

import android.animation.ValueAnimator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.assistant.AssistantPendingStatus
import assistant.mobile.core.assistant.AssistantState
import assistant.mobile.core.assistant.assistantPhaseLabel
import assistant.mobile.design.ui.ActionIconButton
import assistant.mobile.design.R as DesignR
import kotlinx.coroutines.delay
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssistantTopBar(
    state: AssistantState,
    listening: Boolean,
    level: () -> Float,
    onSearch: () -> Unit,
) {
    val onBack = LocalNativeChrome.current.onBack
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
        navigationIcon = {
            onBack?.let { back ->
                ActionIconButton(
                    DesignR.drawable.lucide_arrow_left,
                    stringResource(DesignR.string.common_back),
                    back,
                    testTag = "back",
                )
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                key(state.namespace, state.navigationVersion) { Pushistik(state, listening, level) }
                Column {
                    Text(
                        stringResource(DesignR.string.nav_assistant),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }.testTag("screen_title"),
                    )
                    if (state.activityMessageId != null) {
                        Text(
                            localized(state.activity?.let(::assistantPhaseLabel) ?: GeneratedStrings.Assistant.processing),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("assistant_header_phase").semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        },
        actions = {
            ActionIconButton(
                DesignR.drawable.lucide_search,
                localized(GeneratedStrings.Assistant.search),
                onSearch,
                testTag = "assistant_search_open",
            )
        },
    )
}

// Row order in pushistik.webp. Each strip starts and ends at rest.
private enum class Gesture { Idle, Listening, Thinking, Sad, Happy }

@Composable
private fun Pushistik(state: AssistantState, listening: Boolean, level: () -> Float) {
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
        if (listening && ValueAnimator.areAnimatorsEnabled()) {
            val pulse = level().coerceIn(0f, 1f)
            scaleX = 1f + pulse * 0.08f
            scaleY = 1f + pulse * 0.15f
        }
    }
    PushistikFrames(gesture, modifier) { reaction = null }
}

@Composable
internal fun IdlePushistik(modifier: Modifier) = PushistikFrames(Gesture.Idle, modifier) {}

@Composable
private fun PushistikFrames(gesture: Gesture, modifier: Modifier, onResultFinished: () -> Unit) {
    val sheet = ImageBitmap.imageResource(R.drawable.pushistik)
    val side = sheet.height / Gesture.entries.size
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var frame by remember(gesture) { mutableIntStateOf(0) }
    LaunchedEffect(lifecycle, gesture) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                do {
                    val animated = ValueAnimator.areAnimatorsEnabled()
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
            } finally {
                frame = 0
            }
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
