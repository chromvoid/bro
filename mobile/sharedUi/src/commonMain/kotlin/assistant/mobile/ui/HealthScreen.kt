package assistant.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.GeneratedStrings.Widgets
import assistant.mobile.core.SessionLease
import assistant.mobile.core.food.shiftFoodDay
import assistant.mobile.core.personal.*
import assistant.mobile.core.today.*
import assistant.mobile.design.Lucide
import assistant.mobile.design.ui.SegmentedChoice
import kotlin.math.roundToInt

private val healthMetrics = listOf(WidgetId.Steps, WidgetId.Energy, WidgetId.Nutrition,
    WidgetId.Sleep, WidgetId.Weight, WidgetId.Body, WidgetId.Workouts)

@Composable
fun HealthScreen(
    controller: HealthController, lease: SessionLease, timezone: String,
    scopes: List<String>, open: (Destination) -> Unit, topBar: @Composable (String) -> Unit,
    connections: @Composable (close: () -> Unit) -> Unit,
) {
    val today by remember(controller, timezone) { controller.days(timezone) }
        .collectAsStateWithLifecycle(initialValue = controller.today(timezone))
    var selected by rememberSaveable(lease.namespace) { mutableStateOf<String?>(null) }
    var days by rememberSaveable(lease.namespace) { mutableIntStateOf(7) }
    var choice by rememberSaveable(lease.namespace) { mutableStateOf<String?>(null) }
    val day = minOf(selected ?: today, today)
    val range = remember(day, days) { HealthRange(day, days) }
    val available = healthMetrics.filter { widgetCatalog.getValue(it).availableTo(scopes) }
    val active = available.find { it.key == choice } ?: available.firstOrNull() ?: return
    val personal = "personal.read" in scopes
    val overview = if (personal) key(lease, day) {
        remember { controller.overview(lease, day) }
            .collectAsStateWithLifecycle(initialValue = TodayQuery(loading = true)).value
    } else null

    // Food and workouts supply both the day total and its history. Personal totals share one snapshot.
    @Composable
    fun series(id: WidgetId) = key(lease, range, id, personal) {
        remember { controller.series(lease, range, id, includeDevices = id == WidgetId.Workouts && personal) }
            .collectAsStateWithLifecycle(initialValue = TodayQuery(loading = true)).value
    }
    val food = if (WidgetId.Nutrition in available) series(WidgetId.Nutrition) else null
    val workouts = if (WidgetId.Workouts in available) series(WidgetId.Workouts) else null
    val trend = when (active) {
        WidgetId.Nutrition -> requireNotNull(food)
        WidgetId.Workouts -> requireNotNull(workouts)
        else -> series(active)
    }
    val units = overview?.data?.profile?.displayUnits ?: PersonalDisplayUnits.Metric
    Column(Modifier.fillMaxSize().testTag("screen_Health")) {
        topBar(Widgets.health.text)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ selected = shiftFoodDay(day, -1) }) {
                    Icon(Lucide.chevronLeft, Widgets.previous.text)
                }
                TextButton({ selected = null }, Modifier.weight(1f)) {
                    Text(if (day == today) Widgets.today.text else todayDayLabel(day, today))
                }
                IconButton({ selected = shiftFoodDay(day, 1).takeUnless { it == today } }, enabled = day < today) {
                    Icon(Lucide.chevronRight, Widgets.following.text)
                }
                val add = Destination.FoodDay(day, openAdd = true)
                if (add.availableTo(scopes)) TextButton({ open(add) }) { Text(Widgets.food.text) }
            }
            HealthSummary(available, active, { choice = it.key }, overview, food, workouts, units, day)
            val failures = listOfNotNull(overview, food, workouts, trend.takeIf { active.metricKey != null })
                .filter { it.error != null }
            if (failures.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (failures.any { it.stale }) GeneratedStrings.State.refreshFailed.text
                        else requireNotNull(failures.first().error).text, Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    TextButton({
                        if (overview?.error != null) controller.retryOverview()
                        if (food?.error != null) controller.retry(WidgetId.Nutrition)
                        if (workouts?.error != null) controller.retry(WidgetId.Workouts)
                        if (active.metricKey != null && trend.error != null) controller.retry(active)
                    }) { Text(GeneratedStrings.Common.retry.text) }
                }
            }
            HealthTrend(active, range, trend, units, { days = it }, open)
            HealthLinks(scopes, day, open, connections)
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun metricTitle(id: WidgetId) = when (id) {
    WidgetId.Body -> GeneratedStrings.Personal.Metric.body_fat_percent.text
    WidgetId.Nutrition -> GeneratedStrings.Food.eaten.text
    else -> widgetCatalog.getValue(id).title.text
}

private fun amount(id: WidgetId, value: String?, units: PersonalDisplayUnits, partial: Boolean = false): String {
    if (value == null) return "—"
    val text = when (id) {
        WidgetId.Steps, WidgetId.Workouts -> formatTodayAmount(value, 0)
        WidgetId.Nutrition, WidgetId.Energy -> formatTodayAmount(value, 0) + " " + GeneratedStrings.Food.kcal.text
        else -> personalAmountText(requireNotNull(id.metricKey), value, units) ?: return "—"
    }
    return if (partial) "≥ $text" else text
}

@Composable
private fun HealthSummary(
    available: List<WidgetId>, active: WidgetId, select: (WidgetId) -> Unit,
    overview: TodayQuery<PersonalOverview>?, food: TodayQuery<HealthSeries>?,
    workouts: TodayQuery<HealthSeries>?, units: PersonalDisplayUnits, day: String,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val shape = MaterialTheme.shapes.medium
    fun Modifier.option(id: WidgetId) = clip(shape)
        .background(if (id == active) colors.primary else colors.surfaceContainerLow)
        .selectable(id == active, role = Role.Tab) { select(id) }
        .heightIn(min = 48.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
        .background(colors.surfaceContainerLow).padding(4.dp)) {
        val cellWidth = with(LocalDensity.current) { type.titleMedium.fontSize.toDp() * 6.5f }
        val columns = (maxWidth / cellWidth).toInt().coerceIn(1, 3)
        Column(Modifier.selectableGroup()) {
            (available - WidgetId.Workouts).chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    row.forEach { id ->
                        val metric = id.metricKey?.let { overview?.data?.metrics?.get(it) }
                            ?.takeIf { it.status == "available" }
                        val meal = food?.data?.nutrition
                        val value = if (id == WidgetId.Nutrition)
                            meal?.energy?.takeIf { meal.logged && !it.unknown }?.known else metric?.value
                        val loading = if (id == WidgetId.Nutrition) food?.loading else overview?.loading
                        val partial = if (id == WidgetId.Nutrition) meal?.energy?.complete == false else metric?.isPartialTotal == true
                        val measured = if (id == WidgetId.Weight || id == WidgetId.Body) {
                            (metric?.resolution?.measuredAt ?: metric?.records?.lastOrNull()?.startAt)?.let {
                                todayInstantDay(it, overview?.data?.timezone ?: "UTC")
                            }
                        } else null
                        val ink = if (id == active) colors.onPrimary else colors.onSurface
                        Column(Modifier.weight(1f).fillMaxHeight().option(id).padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(if (id == WidgetId.Energy) Widgets.activeKcal.text else metricTitle(id),
                                style = type.labelMedium, color = if (id == active) ink else colors.onSurfaceVariant)
                            Text(when {
                                value == null && loading == true -> "…"
                                id == WidgetId.Energy && value != null -> (if (partial) "≥ " else "") + formatTodayAmount(value, 0)
                                else -> amount(id, value, units, partial)
                            }, style = type.titleMedium, color = ink)
                            if (measured != null && measured != day) {
                                Text(calendarLabel(measured, "dd.MM.yy", "ru"), style = type.labelSmall, color = ink)
                            }
                        }
                    }
                }
            }
            if (workouts != null) {
                val count = workouts.data?.values?.lastOrNull()?.toInt()
                val duration = workouts.data?.minutes?.toDoubleOrNull()
                val ink = if (active == WidgetId.Workouts) colors.onPrimary else colors.onSurface
                Row(Modifier.fillMaxWidth().option(WidgetId.Workouts).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Lucide.dumbbell, null, Modifier.size(18.dp), tint = ink)
                    Text(Widgets.workouts.text, Modifier.weight(1f), style = type.labelLarge, color = ink)
                    Text(when {
                        count == null -> if (workouts.loading) "…" else "—"
                        duration == null -> count.toString()
                        else -> "$count · " + personalDuration(duration)
                    }, style = type.titleSmall, color = ink)
                }
            }
        }
    }
}

@Composable
private fun HealthTrend(
    id: WidgetId, range: HealthRange, query: TodayQuery<HealthSeries>, units: PersonalDisplayUnits,
    selectPeriod: (Int) -> Unit, open: (Destination) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val series = query.data
    var focusIndex by remember(id, range) { mutableStateOf<Int?>(null) }
    val index = focusIndex ?: series?.values?.indexOfLast { it != null }?.takeIf { it >= 0 } ?: range.dates.lastIndex
    val meal = series?.nutritionDays?.getOrNull(index)
    val target = when (id) {
        WidgetId.Nutrition -> Destination.FoodDay(range.dates[index])
        WidgetId.Workouts -> Destination.ActivityEntry(day = range.end, journalPeriod = range.days)
        WidgetId.Body -> Destination.PersonalHistory("body", period = range.days, endDay = range.end)
        else -> Destination.PersonalHistory(requireNotNull(id.metricKey), period = range.days, endDay = range.end)
    }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surfaceContainerLow)
        .padding(horizontal = 12.dp, vertical = 6.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val periodsWidth = with(LocalDensity.current) { type.labelLarge.fontSize.toDp() * 9f + 36.dp }
            @Composable
            fun Heading(modifier: Modifier) {
                Row(modifier.clickable { open(target) }.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(metricTitle(id), style = type.titleMedium, modifier = Modifier.weight(1f, fill = false))
                    Icon(Lucide.chevronRight, GeneratedStrings.Sources.details.text, Modifier.size(18.dp), tint = colors.primary)
                }
            }
            @Composable
            fun Periods(modifier: Modifier) {
                SegmentedChoice(listOf(7, 30), range.days, selectPeriod,
                    label = { if (it == 7) Widgets.week.text else Widgets.month.text }, modifier = modifier)
            }
            if (maxWidth < periodsWidth * 1.7f) {
                Column {
                    Heading(Modifier.fillMaxWidth())
                    Periods(Modifier.fillMaxWidth())
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(Modifier.weight(1f))
                    Periods(Modifier.width(periodsWidth))
                }
            }
        }
        if (series != null && series.values.any { it != null }) {
            TrendPlot(id, range, series, units, index) { focusIndex = it }
        } else if (query.error == null) {
            Box(Modifier.fillMaxWidth().height(if (query.loading) 140.dp else 56.dp),
                contentAlignment = Alignment.Center) {
                Text(if (query.loading) GeneratedStrings.State.loading.text else Widgets.none.text,
                    style = type.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        if (meal?.logged == true) {
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            MacroTotals(meal)
        }
    }
}

@Composable
private fun TrendPlot(
    id: WidgetId, range: HealthRange, series: HealthSeries, units: PersonalDisplayUnits,
    index: Int, select: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val values = series.values
    val known = values.filterNotNull()
    val line = id == WidgetId.Weight || id == WidgetId.Body
    val low = if (line) (known.min() - .5).coerceAtLeast(0.0) else 0.0
    val high = if (line) known.max() + .5 else known.max().coerceAtLeast(1.0)
    val date = range.dates[index]
    val meal = series.nutritionDays.getOrNull(index)
    val goal = meal?.target ?: series.metric?.target?.takeIf { date == range.end }
    val label = calendarLabel(date, "d MMM", "ru") + " · " + if (values[index] == null) Widgets.none.text else {
        amount(id, meal?.energy?.known ?: values[index].toString(), units, date in series.partialDays) +
            (goal?.takeIf { (it.toDoubleOrNull() ?: 0.0) > 0 }?.let { " / " + amount(id, it, units) } ?: "")
    }
    Text(label, style = type.bodyMedium, color = colors.onSurface)
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.height(100.dp), verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End) {
            listOf(high, low).forEach { tick ->
                val text = if (line || id == WidgetId.Sleep) amount(id, tick.toString(), units)
                    else formatTodayAmount(tick.toString(), 0)
                Text(text, style = type.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(100.dp).padding(vertical = 8.dp)
                .semantics {
                    contentDescription = metricTitle(id)
                    stateDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..values.lastIndex.toFloat(), values.size - 2)
                    setProgress { select(it.roundToInt().coerceIn(values.indices)); true }
                }.focusable().pointerInput(id, range) {
                    detectTapGestures { point ->
                        select((point.x / size.width * values.size).toInt().coerceIn(values.indices))
                    }
                }) {
                val step = size.width / values.size
                fun x(i: Int) = (i + .5f) * step
                fun y(v: Double) = size.height * ((high - v) / (high - low)).toFloat()
                for (i in 0..2) {
                    val top = size.height * i / 2
                    drawLine(colors.outlineVariant, Offset(0f, top), Offset(size.width, top))
                }
                drawLine(colors.primary.copy(alpha = .35f), Offset(x(index), 0f), Offset(x(index), size.height),
                    strokeWidth = 1.dp.toPx())
                values.forEachIndexed { i, point ->
                    if (point == null) return@forEachIndexed
                    val center = Offset(x(i), y(point))
                    if (line) {
                        values.getOrNull(i - 1)?.let { previous ->
                            drawLine(colors.primary, Offset(x(i - 1), y(previous)), center, 2.dp.toPx())
                        }
                        drawCircle(colors.primary, (if (i == index) 5.dp else 2.5.dp).toPx(), center)
                    } else {
                        val width = minOf(step * .66f, 24.dp.toPx())
                        val height = (size.height - center.y).coerceIn(2.dp.toPx(), size.height)
                        drawRoundRect(if (i == index) colors.primary else colors.primary.copy(alpha = .55f),
                            Offset(center.x - width / 2, size.height - height), Size(width, height),
                            CornerRadius(minOf(width, height) / 3))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(range.start, range.end).forEach {
                    Text(calendarLabel(it, "d MMM", "ru"), style = type.labelSmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun HealthLinks(
    scopes: List<String>, day: String, open: (Destination) -> Unit, connections: @Composable (close: () -> Unit) -> Unit,
) {
    Row(Modifier.fillMaxWidth()) {
        @Composable
        fun link(screen: FamilyScreen, title: String, icon: ImageVector, target: Destination = Destination.Section(screen)) {
            if (!target.availableTo(scopes)) return
            Column(Modifier.weight(1f).testTag("open_" + screen.name).clickable { open(target) }.heightIn(min = 52.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.labelMedium)
            }
        }
        link(FamilyScreen.Food, Widgets.nutrition.text, Lucide.utensils, Destination.FoodDay(day))
        link(FamilyScreen.Activity, Widgets.activity.text, Lucide.dumbbell, Destination.ActivityEntry(day = day))
        link(FamilyScreen.Personal, Widgets.measurements.text, Lucide.userRound)
        link(FamilyScreen.Goals, Widgets.goals.text, Lucide.goal)
    }
    if ("personal.read" in scopes) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).testTag("open_Sources").clickable { open(Destination.Section(FamilyScreen.Sources)) }
                .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.plug, null, Modifier.size(20.dp))
                Text(Widgets.sources.text, Modifier.weight(1f, fill = false).padding(start = 8.dp),
                    style = MaterialTheme.typography.titleSmall)
                Icon(Lucide.chevronRight, null, Modifier.size(18.dp))
            }
            if ("personal.write" in scopes) {
                var connecting by remember { mutableStateOf(false) }
                TextButton({ connecting = true }) { Text(GeneratedStrings.Sources.connectTitle.text) }
                if (connecting) connections { connecting = false }
            }
        }
    }
}
