package assistant.mobile.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.LocalizedString

@Composable
fun OnTabReselected(consume: (() -> Unit)?, scroll: suspend () -> Unit) {
    LaunchedEffect(consume != null) {
        if (consume != null) {
            scroll()
            consume()
        }
    }
}

@Composable
fun ErrorMessage(message: LocalizedString, tag: String = "auth_error") {
    Text(message.text, color = MaterialTheme.colorScheme.error,
        modifier = Modifier.testTag(tag).semantics { liveRegion = LiveRegionMode.Assertive })
}

@Composable
fun StatusMessage(message: LocalizedString, tag: String = "status_message") {
    Text(message.text, modifier = Modifier.testTag(tag).semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
fun UnavailableCard() {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Text(GeneratedStrings.State.noAccessTitle.text,
            modifier = Modifier.padding(20.dp).testTag("placeholder_text"),
            style = MaterialTheme.typography.bodyLarge)
    }
}
