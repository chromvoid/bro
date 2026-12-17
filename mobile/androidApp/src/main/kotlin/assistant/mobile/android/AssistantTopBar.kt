package assistant.mobile.android

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.assistant.AssistantState
import assistant.mobile.core.assistant.assistantPhaseLabel
import assistant.mobile.design.R as DesignR
import assistant.mobile.design.ui.ActionIconButton
import assistant.mobile.ui.Pushistik

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssistantTopBar(
    state: AssistantState,
    listening: Boolean,
    level: () -> Float,
    onSearch: () -> Unit,
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                key(state.namespace, state.navigationVersion) {
                    Pushistik(ImageBitmap.imageResource(R.drawable.pushistik), state, listening, level,
                        ValueAnimator::areAnimatorsEnabled)
                }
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
