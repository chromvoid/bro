package assistant.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.GeneratedStrings.Widgets
import assistant.mobile.core.SessionLease
import assistant.mobile.core.food.FoodStatsDay
import assistant.mobile.core.personal.*
import assistant.mobile.core.today.*
import assistant.mobile.design.Lucide

@Composable
internal fun HealthWidget(
    controller: HealthController, lease: SessionLease, id: WidgetId, range: HealthRange,
    scopes: List<String>, open: (Destination) -> Unit, overview: TodayQuery<PersonalOverview>?,
    pinned: Boolean = false, pin: (() -> Unit)? = null, today: TodayState? = null,
) = key(lease, range, id, "personal.read" in scopes) {
    val includeDevices = id == WidgetId.Workouts && "personal.read" in scopes
    val result by remember { controller.series(lease, range, id, includeDevices) }
        .collectAsStateWithLifecycle(initialValue = TodayQuery(loading = true))
    val series = result.data
    val profile = overview?.data?.profile
    val units = profile?.displayUnits ?: today?.personal?.data?.units ?: PersonalDisplayUnits.Metric
    val kind = id.metricKey
    val snapshot = today?.personal?.data
    val current = when (id) {
        WidgetId.Steps -> snapshot?.steps
        WidgetId.Energy -> snapshot?.activeEnergy
        WidgetId.Weight -> snapshot?.weight
        else -> null
    }
    val metric = kind?.let { overview?.data?.metrics?.get(it) } ?: current?.let {
        PersonalMetric(requireNotNull(kind), it.status, it.value, it.unit, it.target, !it.partial)
    } ?: series?.metric
    val food = series?.nutrition
    val target = when (id) {
        WidgetId.Nutrition -> Destination.FoodDay(range.end)
        WidgetId.Workouts -> Destination.ActivityEntry(day = range.end, journalPeriod = range.days)
        WidgetId.Body -> Destination.PersonalHistory("body", period = range.days, endDay = range.end)
        else -> Destination.PersonalHistory(requireNotNull(kind), period = range.days, endDay = range.end)
    }
    val title = widgetCatalog.getValue(id).title.text
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val tone = when (id) {
        WidgetId.Nutrition, WidgetId.Weight -> colors.primary
        WidgetId.Sleep, WidgetId.Body -> colors.tertiary
        else -> colors.secondary
    }
    Card(onClick = { open(target) }, shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = typography.titleMedium, modifier = Modifier.weight(1f))
                if (id == WidgetId.Nutrition && "nutrition.write" in scopes) {
                    TextButton({ open(Destination.FoodDay(range.end, openAdd = true)) }) { Text(Widgets.food.text) }
                }
                Icon(Lucide.chevronRight, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            }
            val label = when {
                id == WidgetId.Nutrition && food?.logged == true -> statsTotalLabel(food.energy, 0, "ru") +
                    (food.target?.let { " / " + formatTodayAmount(it, 0) } ?: "") + " " + GeneratedStrings.Food.kcal.text
                id == WidgetId.Workouts -> series?.values?.lastOrNull()?.toInt()?.let { count ->
                    count.toString() + (series.minutes?.toDoubleOrNull()?.let { " · " + personalDuration(it) } ?: "")
                }
                kind != null && metric?.status == "available" -> {
                    val partial = metric.complete == false || metric.resolution?.coverage?.complete == false
                    val value = personalAmountText(kind, metric.value, units)
                    val goal = personalAmountText(kind, metric.target, units)
                    value?.let { (if (partial && id != WidgetId.Weight) "≥ " else "") + it + (goal?.let { g -> " / $g" } ?: "") }
                }
                else -> null
            }
            Text(label ?: if (result.loading) "…" else "—", style = typography.headlineSmall, color = tone)
            if (food?.logged == true) {
                val total = food.energy
                val goal = food.target?.toDoubleOrNull()
                if (goal != null && goal > 0 && total != null && total.complete) {
                    val ratio = (total.known.toDouble() / goal).toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                }
                MacroTotals(food)
            }
            if (id == WidgetId.Weight && metric?.status == "available") {
                val measured = (current?.measuredAt ?: metric.records.lastOrNull()?.startAt)?.let {
                    todayInstantDay(it, profile?.timezone ?: today?.timezone ?: "UTC")
                }
                val first = series?.values?.filterNotNull()?.firstOrNull()
                val last = series?.values?.lastOrNull()
                val subtitle = when {
                    measured != null && measured != range.end -> todayDayLabel(measured, range.end)
                    series != null && first != null && last != null && series.values.count { it != null } > 1 ->
                        (if (last > first) "+" else "") + personalMassText((last - first).toString(), units).orEmpty()
                    else -> null
                }
                if (subtitle != null) Text(subtitle, style = typography.bodySmall)
            }
            val values = series?.values
            if (values != null && values.any { it != null }) {
                val description = range.dates.zip(values).joinToString(", ") { (date, value) ->
                    val amount = if (kind == null) value?.let { formatTodayAmount(it.toString(), 0) }
                        else personalAmountText(kind, value?.toString(), units)
                    date + " " + (amount ?: Widgets.none.text)
                }
                Canvas(Modifier.fillMaxWidth().height(64.dp).padding(vertical = 6.dp)
                    .semantics { contentDescription = description }) {
                    val width = size.width / values.size
                    val high = values.filterNotNull().max().coerceAtLeast(1.0)
                    val low = if (id == WidgetId.Weight || id == WidgetId.Body)
                        (values.filterNotNull().min() - 1.0).coerceAtLeast(0.0) else 0.0
                    values.forEachIndexed { index, value ->
                        if (value != null) {
                            val height = (size.height * ((value - low) / (high - low))).toFloat().coerceIn(1f, size.height)
                            val bar = minOf(18.dp.toPx(), width * .7f)
                            drawRoundRect(if (index == values.lastIndex) tone else tone.copy(alpha = .46f),
                                Offset(width * (index + .5f) - bar / 2, size.height - height),
                                Size(bar, height), CornerRadius(minOf(bar / 2, height / 2)))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(range.start, range.end).forEach { day ->
                        Text(day.split('-').drop(1).reversed().joinToString("."),
                            style = typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            } else if (!result.loading && result.error == null) Text(Widgets.none.text, style = typography.bodySmall)
            if (result.error != null || kind != null && overview?.error != null) {
                TextButton({
                    if (result.error != null) controller.retry(id)
                    if (kind != null && overview?.error != null) controller.retryOverview()
                }) { Text(GeneratedStrings.Common.retry.text) }
            }
            if (pin != null) TextButton(pin, enabled = !pinned, modifier = Modifier.align(Alignment.End)) {
                Text(if (pinned) Widgets.pinned.text else Widgets.pin.text)
            }
        }
    }
}

@Composable
private fun MacroTotals(food: FoodStatsDay) {
    val macros = GeneratedStrings.Food.Macros
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("protein_g" to macros.protein_g, "fat_g" to macros.fat_g, "carbohydrate_g" to macros.carbohydrate_g)
            .forEach { (key, label) ->
                Column(Modifier.weight(1f)) {
                    Text(label.text, style = MaterialTheme.typography.labelSmall)
                    val total = food.macros[key]
                    Text(if (total == null || total.unknown) "—" else
                        GeneratedStrings.Food.grams(statsTotalLabel(total, 1, "ru")).text,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
    }
}
