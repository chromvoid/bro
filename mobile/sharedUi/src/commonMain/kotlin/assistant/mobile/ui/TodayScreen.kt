package assistant.mobile.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.SessionLease
import assistant.mobile.core.fullTodayDayLabel
import assistant.mobile.core.tasks.Task
import assistant.mobile.core.tasks.TaskMetaTone
import assistant.mobile.core.tasks.TaskPage
import assistant.mobile.core.tasks.TaskState
import assistant.mobile.core.tasks.taskMetaDates
import assistant.mobile.core.tasks.taskProgress
import assistant.mobile.core.tasks.taskStateLabel
import assistant.mobile.core.today.TODAY_TASK_LIMIT
import assistant.mobile.core.today.WidgetId
import assistant.mobile.core.today.WidgetLayoutStore
import assistant.mobile.core.today.WidgetSurface
import assistant.mobile.core.today.TodayCard
import assistant.mobile.core.today.TodayController
import assistant.mobile.core.today.TodayMetric
import assistant.mobile.core.today.TodayQuery
import assistant.mobile.core.today.TodayState
import assistant.mobile.core.today.formatTodayAmount
import assistant.mobile.core.today.todayDayLabel
import assistant.mobile.core.today.todayInstantDay
import assistant.mobile.core.today.todayPreview
import assistant.mobile.design.Lucide
import assistant.mobile.design.ui.Spacing
import kotlinx.coroutines.launch

/** The cards share visibility and refresh, but retain the state of each independent read. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    controller: TodayController,
    lease: SessionLease,
    onNavigate: (FamilyScreen) -> Unit,
    onOpenFood: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    widgets: WidgetLayoutStore,
    open: (Destination) -> Unit,
    topBar: @Composable (String) -> Unit,
    consumeReselect: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    recordingsCard: @Composable () -> Unit = {},
) {
    val observed by controller.state.collectAsStateWithLifecycle()
    val state = observed?.takeIf { it.namespace == lease.namespace }
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var refreshing by remember(controller, lease.namespace) { mutableStateOf(false) }
    val layouts by widgets.state.collectAsStateWithLifecycle()
    val home = layouts.getValue(WidgetSurface.Overview)
    val cards = home.overviewReads()
    DisposableEffect(controller, lease, owner, cards) {
        val visibilityOwner = Any()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller.activate(visibilityOwner, cards)
                Lifecycle.Event.ON_STOP -> controller.deactivate(visibilityOwner)
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) controller.activate(visibilityOwner, cards)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            controller.deactivate(visibilityOwner)
        }
    }
    val refresh = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                try {
                    home.ids.forEach(controller.health::retry)
                    controller.refresh()
                } finally { refreshing = false }
            }
        }
    }
    Column(modifier.fillMaxSize()) {
        topBar(GeneratedStrings.Today.title.text)
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = refresh,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("today_pull_refresh"),
        ) {
            Box(Modifier.fillMaxSize().padding(horizontal = Spacing.l)) {
                val scroll = rememberScrollState()
                OnTabReselected(consumeReselect) { scroll.scrollTo(0) }
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = Spacing.xl).testTag("screen_Today"),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s)) content@{
                    if (state == null) {
                        StatusMessage(GeneratedStrings.State.loading, "today_loading")
                        return@content
                    }
                    val retry: (TodayCard) -> Unit = { card -> scope.launch { controller.refreshCard(card) } }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(fullTodayDayLabel(state.day), Modifier.weight(1f).testTag("today_date"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (state.refreshing) {
                            Icon(Lucide.refreshCw, GeneratedStrings.Today.updating.text,
                                Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        } else Spacer(Modifier.size(16.dp))
                    }
                    val range = remember(state.day) { assistant.mobile.core.today.HealthRange(state.day, 7) }
                    WidgetList(widgets, WidgetSurface.Overview, state.scopes, WidgetId.entries.toSet()) { id ->
                        when (id) {
                            WidgetId.Summary -> HealthSummary(state, { onNavigate(FamilyScreen.Health) },
                                { onOpenFood(state.day) }, retry)
                            WidgetId.Tasks -> state.tasks?.let { query ->
                                TaskPreview(query, onOpenTask, { onNavigate(FamilyScreen.Tasks) }, { retry(TodayCard.Tasks) })
                            }
                            else -> HealthWidget(controller.health, lease, id, range, state.scopes, open,
                                overview = null, today = state)
                        }
                    }
                    recordingsCard()
                }
            }
        }
    }
}

// Give the placeholder exactly the same line metrics as its final value, including font scaling.
@Composable
private fun TodayLine(
    value: String?,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    fit: Boolean = false,
) {
    val loading = GeneratedStrings.State.loading.text
    val opacity by animateFloatAsState(if (value == null) .45f else 1f, tween(140), label = "todayContent")
    val placeholder = if (value != null) Modifier.graphicsLayer { alpha = opacity }
    else Modifier.semantics { contentDescription = loading }.drawBehind {
        drawRoundRect(color.copy(alpha = .15f), Offset(0f, size.height * .2f),
            Size(size.width * .7f, size.height * .6f), CornerRadius(4.dp.toPx()))
    }
    if (fit) {
        // NativeTheme scales type once. Allow for independent rounding of ascent and descent
        // at fractional font scales without changing the slot between skeleton and text.
        BasicText(value.orEmpty(), modifier.fillMaxWidth().height(style.lineHeight.value.dp + 2.dp).then(placeholder),
            style = style.copy(color = color), maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * .65f, maxFontSize = style.fontSize))
    } else Text(value.orEmpty(), modifier.fillMaxWidth().then(placeholder), style = style, color = color,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun TodayCardHeader(
    title: String, icon: ImageVector, open: () -> Unit, modifier: Modifier = Modifier,
    featured: Boolean = false, hint: String? = null, retry: @Composable (Color) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val ink = if (featured) colors.onPrimary else colors.onSurface
    // Reserve both lines even before the balance arrives. The action never competes
    // with the hint for the remaining width on a narrow phone.
    val height = maxOf(48.dp, type.labelLarge.lineHeight.value.dp + type.labelSmall.lineHeight.value.dp + 10.dp)
    Row(modifier.fillMaxWidth().height(height).clickable(role = Role.Button, onClick = open)
        .padding(horizontal = Spacing.m), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Icon(icon, null, Modifier.size(16.dp), tint = if (featured) ink else colors.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            BasicText(title, style = type.labelLarge.copy(color = ink, fontWeight = FontWeight.SemiBold),
                maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = type.labelLarge.fontSize * .8f,
                    maxFontSize = type.labelLarge.fontSize))
            if (hint != null) BasicText(hint, if (featured) Modifier.testTag("today_food_balance") else Modifier,
                style = type.labelSmall.copy(color = ink), maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = type.labelSmall.fontSize * .75f,
                    maxFontSize = type.labelSmall.fontSize))
        }
        retry(ink)
        if (!featured) Icon(Lucide.chevronRight, null, Modifier.size(16.dp), tint = ink)
    }
}

// Reserve the same space for two metric rows and three task rows, including during loading.
@Composable
private fun SummaryCard(
    tag: String, title: String, icon: ImageVector, open: () -> Unit,
    featured: Boolean = false, hint: String? = null,
    retry: @Composable (Color) -> Unit,
    content: @Composable (Dp, Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val shape = RoundedCornerShape(14.dp)
    val metricHeight = type.labelSmall.lineHeight.value.dp + type.titleMedium.lineHeight.value.dp + 12.dp
    val taskHeight = type.bodySmall.lineHeight.value.dp + type.labelSmall.lineHeight.value.dp + 4.dp
    val rowHeight = maxOf(taskHeight, metricHeight * 2 / TODAY_TASK_LIMIT)
    val border = if (featured) Modifier else Modifier.border(1.dp, colors.outlineVariant, shape)
    Column(Modifier.fillMaxWidth().testTag(tag).clip(shape)
        .then(if (featured) Modifier.clickable(role = Role.Button, onClick = open) else Modifier)
        .background(if (featured) colors.primary else colors.surface).then(border)) {
        TodayCardHeader(title, icon, open, featured = featured, hint = hint, retry = retry)
        Box(Modifier.fillMaxWidth().height(rowHeight * TODAY_TASK_LIMIT)) {
            content(rowHeight, if (featured) colors.onPrimary else colors.onSurface)
        }
    }
}

@Composable
private fun TaskPreview(query: TodayQuery<TaskPage>, open: (String) -> Unit, all: () -> Unit, retry: () -> Unit) {
    val tasks = query.data
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    SummaryCard("today_card_tasks", GeneratedStrings.Today.Sections.tasks.text, Lucide.listTodo, all,
        hint = tasks?.let { GeneratedStrings.Tasks.Places.personal.text + " · " + it.total },
        retry = { RetryIcon(query, retry) }) { rowHeight, _ ->
        Column(Modifier.fillMaxSize()) {
            when {
                tasks == null && query.error == null -> repeat(TODAY_TASK_LIMIT) {
                    Box(Modifier.height(rowHeight).padding(horizontal = Spacing.m), contentAlignment = Alignment.CenterStart) {
                        TodayLine(null, type.bodySmall)
                    }
                }
                tasks == null || tasks.items.isEmpty() -> {
                    val failed = tasks == null
                    Column(Modifier.fillMaxSize().clickable(role = Role.Button, onClick = if (failed) retry else all),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (failed) GeneratedStrings.Today.cardError.text else GeneratedStrings.Tasks.Empty.all.text,
                            style = type.bodySmall, color = colors.onSurfaceVariant)
                        Text(if (failed) GeneratedStrings.Common.retry.text else GeneratedStrings.Today.allTasks.text,
                            style = type.labelMedium, color = colors.primary)
                    }
                }
                else -> tasks.todayPreview.forEach { task ->
                    key(task.id) {
                        TodayTaskRow(task, tasks.today, rowHeight) { open(task.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayTaskRow(task: Task, today: String, rowHeight: Dp, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    // Keep the deadline visible even when the rest of the metadata must be shortened.
    val date = taskMetaDates(task, today).lastOrNull()
    val overdue = date?.tone == TaskMetaTone.Destructive
    val details = buildList {
        if (task.state != TaskState.Todo) add(taskStateLabel(task.state))
        addAll(taskProgress(task).map { it.text })
        task.parent?.let { add(it.title) }
    }.joinToString(" · ")
    val hasDetails = details.isNotEmpty() || date != null
    Row(Modifier.fillMaxWidth().height(rowHeight).testTag("today_task_${task.id}")
        .clickable(role = Role.Button, onClick = open).padding(horizontal = Spacing.m)
        .drawBehind { drawLine(colors.outlineVariant, Offset.Zero, Offset(size.width, 0f)) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
            if (task.priority == 1) {
                Icon(Lucide.circleAlert, GeneratedStrings.Tasks.important.text,
                    Modifier.size(14.dp), tint = if (overdue) colors.error else colors.primary)
            } else {
                Box(Modifier.size(6.dp).background(if (overdue) colors.error else colors.primary, RoundedCornerShape(50)))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(task.title, style = type.bodySmall, fontWeight = FontWeight.Medium, color = colors.onSurface,
                maxLines = if (hasDetails) 1 else 2, overflow = TextOverflow.Ellipsis)
            if (hasDetails) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (details.isNotEmpty()) {
                    Text(details, Modifier.weight(1f), style = type.labelSmall, color = colors.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (date != null) Text(date.text, style = type.labelSmall, maxLines = 1,
                    color = if (overdue) colors.error else colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RetryIcon(query: TodayQuery<*>, retry: () -> Unit, modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.error) {
    val message = query.error ?: return
    val description = message.text + ". " + GeneratedStrings.Common.retry.text
    IconButton(onClick = retry, modifier = modifier.size(48.dp)) {
        Icon(Lucide.refreshCw, description, tint = tint)
    }
}

@Composable
private fun HealthSummary(
    state: TodayState, open: () -> Unit, add: () -> Unit, retry: (TodayCard) -> Unit,
) {
    val food = state.food
    val personal = state.personal
    val data = food?.data
    val metrics = personal?.data
    val weight = metrics?.weight
    val kcal = GeneratedStrings.Food.kcal.text
    val balance = data?.confirmedBalance
    val hint = when {
        food?.error != null || personal?.error != null -> null
        balance != null -> {
            val value = formatTodayAmount(balance.removePrefix("-"), 0)
            val label = if (data.over) GeneratedStrings.Food.over(value) else GeneratedStrings.Food.remaining(value)
            label.text.replace(" $kcal", "\u00a0$kcal")
        }
        else -> null
    }
    SummaryCard("today_card_food", GeneratedStrings.Widgets.health.text, Lucide.userRound,
        open, featured = true, hint = hint, retry = { ink ->
            if (food != null && "nutrition.write" in state.scopes) {
                Text(GeneratedStrings.Widgets.food.text, style = MaterialTheme.typography.labelLarge, color = ink,
                    modifier = Modifier.clickable(role = Role.Button, onClick = add).padding(horizontal = 6.dp, vertical = 10.dp))
            }
            val failed = food?.takeIf { it.error != null } ?: personal?.takeIf { it.error != null }
            if (failed != null) RetryIcon(failed, {
                if (food?.error != null) retry(TodayCard.Food)
                if (personal?.error != null) retry(TodayCard.Personal)
            }, tint = ink)
        }) { _, ink ->
        Column(Modifier.fillMaxSize()) {
            if (personal == null && food == null) Text(GeneratedStrings.Widgets.workouts.text,
                color = ink, modifier = Modifier.padding(Spacing.m))
            Row(Modifier.fillMaxWidth().weight(1f)) {
                if (food != null) {
                    val eaten = when {
                        data != null && !data.empty && data.energyKcal != null -> "${data.energyText} $kcal"
                        data != null || food.error != null -> "—"
                        else -> null
                    }
                    SummaryMetric(Modifier.weight(1f), "today_food_energy", GeneratedStrings.Food.eaten.text,
                        eaten, ink, food, open, { retry(TodayCard.Food) })
                }
                if (personal != null) {
                    val energy = metrics?.activeEnergy
                    SummaryMetric(Modifier.weight(1f), "today_active_energy", GeneratedStrings.Widgets.energy.text,
                        energy?.value?.let { formatTodayAmount(it, 0) + " " + kcal }, ink, personal,
                        open, { retry(TodayCard.Personal) }, energy)
                }
            }
            if (personal != null) {
                val measured = weight?.measuredAt?.let { todayInstantDay(it, state.timezone) }
                val weightLabel = GeneratedStrings.Today.weight.text +
                    if (measured != null && measured != state.day) " · " + todayDayLabel(measured, state.day) else ""
                Row(Modifier.fillMaxWidth().weight(1f).background(ink.copy(alpha = .08f))) {
                    SummaryMetric(Modifier.weight(1f), "today_steps_value", GeneratedStrings.Personal.Metric.steps.text,
                        metrics?.steps?.value?.let { formatTodayAmount(it, 0) }, ink, personal,
                        open,
                        { retry(TodayCard.Personal) }, metrics?.steps, Lucide.route)
                    SummaryMetric(Modifier.weight(1f), "today_weight_value", weightLabel,
                        metrics?.let { assistant.mobile.core.personal.personalMassText(it.weight.value, it.units) },
                        ink, personal, open, { retry(TodayCard.Personal) }, weight, Lucide.scale)
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    modifier: Modifier, tag: String, label: String, value: String?, ink: Color, query: TodayQuery<*>,
    open: () -> Unit, retry: () -> Unit, metric: TodayMetric? = null, icon: ImageVector? = null,
) {
    val type = MaterialTheme.typography
    val failed = query.error != null && query.data == null
    val text = when {
        failed -> GeneratedStrings.Common.retry.text
        query.data == null -> null
        value == null -> if (metric == null || metric.status == "no_data") "—" else metricStatus(metric)
        metric?.partial == true && metric.unit != "kg" -> "≥ $value"
        else -> value
    }
    Column(modifier.fillMaxHeight().clickable(role = Role.Button, onClick = if (failed) retry else open)
        .padding(start = Spacing.m, end = Spacing.s), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (icon != null) Icon(icon, null, Modifier.size(12.dp), tint = ink)
            TodayLine(label, type.labelSmall, color = ink, fit = true)
        }
        TodayLine(text, type.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            Modifier.testTag(tag), ink, fit = true)
    }
}

private fun metricStatus(metric: TodayMetric?): String = when (metric?.status) {
    null, "no_data", "available" -> GeneratedStrings.Resolution.Status.no_data.text
    "conflict" -> GeneratedStrings.Today.conflict.text
    "unavailable" -> GeneratedStrings.Personal.unavailable.text
    else -> GeneratedStrings.Resolution.Status.unknown.text
}
