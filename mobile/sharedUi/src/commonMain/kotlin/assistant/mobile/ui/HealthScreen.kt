package assistant.mobile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import assistant.mobile.core.GeneratedStrings.Widgets
import assistant.mobile.design.Lucide

@Composable
fun HealthScreen(scopes: List<String>, open: (Destination) -> Unit, topBar: @Composable (String) -> Unit) {
    Column(Modifier.fillMaxSize().testTag("screen_Health")) {
        topBar(Widgets.health.text)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(Widgets.all.text, style = MaterialTheme.typography.titleMedium)
            @Composable
            fun link(screen: FamilyScreen, title: String, destination: Destination = Destination.Section(screen)) {
                if (destination.availableTo(scopes)) HealthRow(title, "open_" + screen.name) { open(destination) }
            }
            link(FamilyScreen.Food, Widgets.nutrition.text)
            link(FamilyScreen.Activity, Widgets.activity.text)
            link(FamilyScreen.Personal, Widgets.measurements.text)
            link(FamilyScreen.PersonalHistory, Widgets.recovery.text, Destination.PersonalHistory("sleep", period = 30))
            link(FamilyScreen.Sources, Widgets.sources.text)
            link(FamilyScreen.Goals, Widgets.goals.text)
        }
    }
}

@Composable
private fun HealthRow(title: String, tag: String, open: () -> Unit) {
    Surface(onClick = open, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(Lucide.chevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
