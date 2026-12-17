package assistant.mobile.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.SessionLease
import assistant.mobile.core.food.shiftFoodDay
import assistant.mobile.core.today.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import assistant.mobile.core.GeneratedStrings.Widgets
import assistant.mobile.design.Lucide

@Composable
fun HealthScreen(controller: HealthController, lease: SessionLease, widgets: WidgetLayoutStore, timezone: String,
    scopes: List<String>, open: (Destination) -> Unit, topBar: @Composable (String) -> Unit) {
    val today by remember(controller, timezone) { controller.days(timezone) }
        .collectAsStateWithLifecycle(initialValue = controller.today(timezone))
    var selected by rememberSaveable(lease.namespace) { mutableStateOf<String?>(null) }
    var days by rememberSaveable(lease.namespace) { mutableIntStateOf(7) }
    val day = minOf(selected ?: today, today)
    val range = remember(day, days) { HealthRange(day, days) }
    val layouts by widgets.state.collectAsStateWithLifecycle()
    val shown = layouts.getValue(WidgetSurface.Health).ids
    Column(Modifier.fillMaxSize().testTag("screen_Health")) {
        topBar(Widgets.health.text)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ selected = shiftFoodDay(day, -1) }) {
                    Icon(Lucide.chevronRight, Widgets.previous.text, Modifier.rotate(180f))
                }
                TextButton({ selected = null }, Modifier.weight(1f)) {
                    Text(if (day == today) Widgets.today.text else todayDayLabel(day, today))
                }
                IconButton({ selected = shiftFoodDay(day, 1).takeUnless { it == today } }, enabled = day < today) {
                    Icon(Lucide.chevronRight, Widgets.following.text)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7 to Widgets.week, 30 to Widgets.month).forEach { (period, label) ->
                    FilterChip(days == period, { days = period }, { Text(label.text) }, Modifier.weight(1f))
                }
            }
            val overview = if ("personal.read" in scopes && shown.any { it.metricKey != null }) key(lease, day) {
                remember { controller.overview(lease, day) }
                    .collectAsStateWithLifecycle(initialValue = TodayQuery(loading = true)).value
            } else null
            WidgetList(widgets, WidgetSurface.Health, scopes, WidgetId.entries.toSet()) { id ->
                val home = layouts.getValue(WidgetSurface.Overview)
                HealthWidget(controller, lease, id, range, scopes, open, overview,
                    pinned = id in home.ids, pin = { widgets.save(WidgetSurface.Overview, home.add(id)) })
            }
            Text(Widgets.all.text, style = MaterialTheme.typography.titleMedium)
            @Composable
            fun link(screen: FamilyScreen, title: String, destination: Destination = Destination.Section(screen)) {
                if (destination.availableTo(scopes)) HealthRow(title, "open_" + screen.name) { open(destination) }
            }
            link(FamilyScreen.Food, Widgets.nutrition.text, Destination.FoodDay(day))
            link(FamilyScreen.Activity, Widgets.activity.text, Destination.ActivityEntry(day = day))
            link(FamilyScreen.Personal, Widgets.measurements.text)
            link(FamilyScreen.PersonalHistory, Widgets.recovery.text, Destination.PersonalHistory("sleep", period = days, endDay = day))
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
