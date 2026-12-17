package assistant.mobile.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import assistant.mobile.android.ambient.AmbientMessages
import assistant.mobile.android.ambient.AmbientState
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.design.ui.AppCardSurface
import assistant.mobile.design.Lucide
import assistant.mobile.ui.TodayCardHeader
import assistant.mobile.design.ui.Spacing

/** Playback and outstanding transfers from earlier installations only. */
@Composable
internal fun TodayRecordingsCard(state: AmbientState, onClearQueue: () -> Unit, onRecordings: () -> Unit) {
    AppCardSurface(modifier = Modifier.fillMaxWidth()) {
        TodayCardHeader(localized(GeneratedStrings.Recordings.title), Lucide.archive,
            onRecordings, Modifier.testTag("today_recordings"))
        if (state.queuedBatches > 0) {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(localized(GeneratedStrings.AmbientAudio.queue(state.queuedBatches.toString())))
                if (state.error == null) Text(localized(GeneratedStrings.NativeDictation.offline))
                else Text(stringResource(AmbientMessages.resource(state.error)))
                var confirming by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { confirming = true }, modifier = Modifier.testTag("ambient_clear_queue")) {
                    Text(stringResource(R.string.ambient_controls_clear))
                }
                if (confirming) AlertDialog(onDismissRequest = { confirming = false },
                    title = { Text(stringResource(R.string.ambient_controls_clear_title)) },
                    text = { Text(stringResource(R.string.ambient_controls_clear_text)) },
                    confirmButton = { TextButton(onClick = { confirming = false; onClearQueue() },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ambient_clear_confirm")) {
                        Text(localized(GeneratedStrings.Common.delete), color = MaterialTheme.colorScheme.error)
                    } },
                    dismissButton = { TextButton(onClick = { confirming = false }) { Text(localized(GeneratedStrings.Common.cancel)) } })
            }
        }
    }
}
