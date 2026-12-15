package assistant.mobile.android

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.LocalizedString
import assistant.mobile.core.SessionLease
import assistant.mobile.core.today.TodayAttentionState
import assistant.mobile.core.today.TodayCard
import assistant.mobile.core.today.TodayController
import assistant.mobile.core.today.TodayFood
import assistant.mobile.core.today.TodayMetric
import assistant.mobile.core.today.TodayNotifications
import assistant.mobile.core.today.TodayQuery
import assistant.mobile.core.today.TodayState
import assistant.mobile.core.today.TodayTasks
import assistant.mobile.core.today.TodayTimer
import assistant.mobile.core.today.TodayTimers
import assistant.mobile.core.today.formatTodayAmount
import assistant.mobile.core.today.formatTodayWeightChange
import assistant.mobile.design.R as DesignR
import assistant.mobile.design.ui.AppCardSurface
import assistant.mobile.design.ui.CardTitle
import assistant.mobile.design.ui.NavigationRow
import assistant.mobile.design.ui.ProgressBar
import assistant.mobile.design.ui.QuickActionRow
import assistant.mobile.design.ui.QuickActionTile
import assistant.mobile.design.ui.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** The cards share visibility and refresh, but retain the state of each independent read. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodayScreen(
    controller: TodayController,
    lease: SessionLease,
    attention: TodayAttentionState,
    onNavigate: (FamilyScreen) -> Unit,
    onRecover: (String) -> Unit,
    onOpenFood: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenWeight: () -> Unit,
    onAddFood: (String) -> Unit,
    onAddTask: () -> Unit,
    onAddWeight: () -> Unit,
    onAddTimer: () -> Unit,
    onRefreshAttention: () -> Unit = {},
    modifier: Modifier = Modifier,
    recordingsCard: @Composable () -> Unit = {},
) {
    val observed by controller.state.collectAsStateWithLifecycle()
    val state = observed?.takeIf { it.namespace == lease.namespace }
    val ownAttention = attention.takeIf { it.namespace == lease.namespace }
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var refreshing by remember(controller, lease.namespace) { mutableStateOf(false) }
    DisposableEffect(controller, lease, owner) {
        val visibilityOwner = Any()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller.activate(visibilityOwner)
                Lifecycle.Event.ON_STOP -> controller.deactivate(visibilityOwner)
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) controller.activate(visibilityOwner)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            controller.deactivate(visibilityOwner)
        }
    }
    val refresh = {
        if (!refreshing) {
            refreshing = true
            onRefreshAttention()
            scope.launch {
                try { controller.refresh() } finally { refreshing = false }
            }
        }
    }
    Column(modifier.fillMaxSize()) {
        NativeTopBar(stringResource(DesignR.string.today_title))
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = refresh,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("today_pull_refresh"),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = Spacing.l)) {
                val fontScale = LocalConfiguration.current.fontScale.coerceAtLeast(1f)
                val narrow = maxWidth < 320.dp * fontScale
                val stack = maxWidth < 284.dp || fontScale > 1.25f
                val scroll = rememberScrollState()
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = Spacing.xl).testTag("screen_Today"),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s)) content@{
                    if (state == null) {
                        StatusMessage(GeneratedStrings.State.loading, "today_loading")
                        return@content
                    }
                    val retry: (TodayCard) -> Unit = { card -> scope.launch { controller.refreshCard(card) } }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(fullTodayDayLabel(state.day), Modifier.weight(1f).testTag("today_date"),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (state.refreshing || ownAttention?.loading == true) {
                            Icon(painterResource(DesignR.drawable.lucide_refresh_cw), stringResource(DesignR.string.today_updating),
                                Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        } else Spacer(Modifier.size(16.dp))
                    }
                    recordingsCard()
                    state.food?.let { query ->
                        NutritionCard(query, stack, { onOpenFood(state.day) }, { retry(TodayCard.Food) })
                    }
                    if (state.personal != null) {
                        PersonalSummary(state, stack, onOpenWeight, onAddWeight, onNavigate, retry)
                    }
                    TodayQuickActions(state, narrow, { onAddFood(state.day) }, onAddTask, onAddWeight, onAddTimer)
                    val timers = state.timers
                    val showImportant = state.notifications != null || state.food != null || state.tasks != null ||
                        timers != null || state.personal != null || "activity.read" in state.scopes
                    val important: @Composable (Modifier) -> Unit = { panel ->
                        ImportantPanel(panel, state.notifications, ownAttention, onRecover,
                            { onNavigate(FamilyScreen.Notifications) }, onRefreshAttention, { retry(TodayCard.Notifications) })
                    }
                    val countdown: @Composable (Modifier) -> Unit = { panel ->
                        if (timers != null) TimerPanel(panel, controller, timers,
                            { onNavigate(FamilyScreen.Timers) }, { retry(TodayCard.Timers) })
                    }
                    if (!stack && timers != null && showImportant) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            countdown(Modifier.weight(1f))
                            important(Modifier.weight(1f))
                        }
                    } else {
                        if (timers != null) countdown(Modifier.fillMaxWidth())
                        if (showImportant) important(Modifier.fillMaxWidth())
                    }
                    state.tasks?.let { query ->
                        TaskPreview(query, "tasks.write" in state.scopes, onOpenTask, onAddTask,
                            { onNavigate(FamilyScreen.Tasks) }, { retry(TodayCard.Tasks) })
                    }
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
    lines: Int = 1,
    fit: Boolean = false,
) {
    val loading = stringResource(DesignR.string.state_loading)
    val opacity by animateFloatAsState(if (value == null) .45f else 1f, tween(140), label = "todayContent")
    val placeholder = if (value != null) Modifier.graphicsLayer { alpha = opacity }
    else Modifier.semantics { contentDescription = loading }.drawBehind {
        val line = size.height / lines
        repeat(lines) { index ->
            drawRoundRect(color.copy(alpha = .15f), Offset(0f, line * (index + .2f)),
                Size(size.width * (if (index == 0) .7f else .46f), line * .6f), CornerRadius(4.dp.toPx()))
        }
    }
    if (fit) {
        // NativeTheme scales type once. Allow for independent rounding of ascent and descent
        // at fractional font scales without changing the slot between skeleton and text.
        BasicText(value.orEmpty(), modifier.fillMaxWidth().height(style.lineHeight.value.dp + 2.dp).then(placeholder),
            style = style.copy(color = color), maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * .65f, maxFontSize = style.fontSize))
    } else Text(value.orEmpty(), modifier.fillMaxWidth().then(placeholder), style = style, color = color,
        minLines = lines, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TaskPreview(
    query: TodayQuery<TodayTasks>, writable: Boolean, open: (String) -> Unit, create: () -> Unit,
    all: () -> Unit, retry: () -> Unit,
) {
    val tasks = query.data
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().testTag("today_card_tasks")) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            CardTitle(stringResource(DesignR.string.today_tasks), Modifier.weight(1f))
            RetryIcon(query, retry)
            Row(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = all),
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(DesignR.string.today_all_tasks), style = MaterialTheme.typography.labelLarge,
                    color = colors.primary)
                Icon(painterResource(DesignR.drawable.lucide_chevron_right), null, Modifier.size(18.dp), tint = colors.primary)
            }
        }
        AppCardSurface(Modifier.fillMaxWidth()) {
            when {
                tasks == null && query.error == null -> TodayLine(null, MaterialTheme.typography.bodyLarge,
                    Modifier.padding(Spacing.l), lines = 3)
                tasks == null -> NavigationRow(title = stringResource(DesignR.string.today_card_error),
                    supporting = stringResource(DesignR.string.common_retry), onClick = retry)
                tasks.items.isEmpty() -> NavigationRow(title = stringResource(DesignR.string.today_tasks_empty),
                    supporting = if (writable) stringResource(DesignR.string.today_create_task) else null,
                    onClick = if (writable) create else all)
                else -> tasks.preview.forEach { task ->
                    key(task.id) {
                        val due = task.dueOn?.let { todayDayLabel(it, tasks.today) }
                        NavigationRow(title = task.title, onClick = { open(task.id) },
                            supporting = if (task.overdue && due != null) stringResource(DesignR.string.tasks_overdue, due) else due,
                            supportingColor = if (task.overdue) colors.error else colors.onSurfaceVariant,
                            testTag = "today_task_${task.id}")
                    }
                }
            }
        }
    }
}

@Composable
private fun RetryIcon(query: TodayQuery<*>, retry: () -> Unit, modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.error) {
    val message = query.error ?: return
    val description = localized(message) + ". " + stringResource(DesignR.string.common_retry)
    IconButton(onClick = retry, modifier = modifier.size(48.dp)) {
        Icon(painterResource(DesignR.drawable.lucide_refresh_cw), description, tint = tint)
    }
}

@Composable
private fun PanelHeading(title: Int, icon: Int, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, Modifier.size(16.dp), tint = tint)
        Text(stringResource(title), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TimerPanel(
    modifier: Modifier, controller: TodayController, query: TodayQuery<TodayTimers>,
    open: () -> Unit, retry: () -> Unit,
) {
    val timers = query.data
    val timer = timers?.nearest
    val failed = query.error != null
    AppCardSurface(modifier.testTag("today_card_timers"), onClick = if (failed && timers == null) retry else open) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                PanelHeading(DesignR.string.today_timers, DesignR.drawable.lucide_timer, MaterialTheme.colorScheme.primary)
                if (timer != null) {
                    TimerClock(controller, timer, timers)
                } else TodayLine(when {
                    timers != null -> stringResource(DesignR.string.today_no_timers)
                    failed -> stringResource(DesignR.string.common_retry)
                    else -> null
                }, MaterialTheme.typography.titleMedium, fit = true)
                TodayLine(when {
                    failed -> stringResource(if (timers == null) DesignR.string.today_card_error else DesignR.string.today_stale)
                    timers == null -> null
                    else -> timer?.label.orEmpty()
                }, MaterialTheme.typography.bodySmall,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RetryIcon(query, retry, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun TimerClock(controller: TodayController, timer: TodayTimer, timers: TodayTimers) {
    val now by controller.timerNowMillis.collectAsStateWithLifecycle()
    val more = timers.items.size - 1
    TodayLine(timer.clock(timers.readAtMillis, now) + if (more > 0) "  +$more" else "",
        MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
        Modifier.testTag("today_timer_${timer.id}"), fit = true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportantPanel(
    modifier: Modifier,
    notifications: TodayQuery<TodayNotifications>?,
    attention: TodayAttentionState?,
    recover: (String) -> Unit,
    openNotifications: () -> Unit,
    refreshAttention: () -> Unit,
    refreshNotifications: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val entries = attention?.entries.orEmpty()
    val alerts = notifications?.data?.items.orEmpty()
    val count = entries.size + alerts.size
    val urgent = alerts.any { it.urgent }
    val failed = attention?.error != null || notifications?.error != null
    val waiting = attention?.loaded != true || (notifications != null && notifications.data == null)
    val summary = when {
        count > 0 -> stringResource(if (urgent) DesignR.string.today_urgent else DesignR.string.today_review) + " · $count"
        failed -> stringResource(DesignR.string.common_retry)
        waiting -> null
        else -> stringResource(DesignR.string.today_quiet)
    }
    val detail = when {
        failed -> stringResource(if (count == 0) DesignR.string.today_card_error else DesignR.string.today_stale)
        urgent -> alerts.first { it.urgent }.title
        entries.isNotEmpty() -> localized(entries.first().label)
        alerts.isNotEmpty() -> alerts.first().title
        waiting -> null
        else -> ""
    }
    val colors = MaterialTheme.colorScheme
    val tint = when {
        failed || urgent -> colors.error
        count > 0 -> colors.primary
        else -> colors.onSurfaceVariant
    }
    AppCardSurface(modifier.testTag("today_card_attention"), onClick = { expanded = true }) {
        Column(Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            PanelHeading(DesignR.string.today_important, when {
                failed || count > 0 -> DesignR.drawable.lucide_circle_alert
                waiting -> DesignR.drawable.lucide_bell
                else -> DesignR.drawable.lucide_check
            }, tint)
            TodayLine(summary, MaterialTheme.typography.titleMedium, color = if (failed || count > 0) tint else colors.onSurface)
            TodayLine(detail, MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
    if (!expanded) return
    ModalBottomSheet(onDismissRequest = { expanded = false }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            CardTitle(stringResource(DesignR.string.today_important), Modifier.padding(horizontal = Spacing.l))
            if (count == 0 && !failed) Text(stringResource(if (waiting) DesignR.string.state_loading else DesignR.string.today_quiet),
                Modifier.padding(horizontal = Spacing.l))
            val showNotifications = { expanded = false; openNotifications() }
            alerts.filter { it.urgent }.forEach {
                NavigationRow(title = it.title, supporting = stringResource(DesignR.string.today_urgent),
                    supportingColor = colors.error, onClick = showNotifications)
            }
            if (entries.isNotEmpty()) {
                Text(localized(GeneratedStrings.Today.attentionText(entries.size.toDouble(), entries.size.toString())),
                    Modifier.padding(horizontal = Spacing.l), style = MaterialTheme.typography.bodyMedium)
                entries.forEach { entry ->
                    NavigationRow(title = localized(entry.label), supporting = stringResource(DesignR.string.outcome_check),
                        onClick = { expanded = false; recover(entry.key) }, testTag = "today_attention_${entry.key}")
                }
            }
            attention?.error?.let { SheetError(it, "attention", refreshAttention) }
            alerts.filterNot { it.urgent }.forEach {
                NavigationRow(title = it.title, supporting = stringResource(DesignR.string.notifications_title),
                    onClick = showNotifications)
            }
            notifications?.error?.let { SheetError(it, "notifications", refreshNotifications) }
            if (notifications != null) NavigationRow(title = stringResource(DesignR.string.notifications_title),
                icon = DesignR.drawable.lucide_bell, onClick = showNotifications, testTag = "today_card_notifications")
        }
    }
}

@Composable
private fun SheetError(error: LocalizedString, tag: String, retry: () -> Unit) {
    Column(Modifier.padding(horizontal = Spacing.l)) {
        ErrorMessage(error, "today_error_$tag")
        FilledTonalButton(onClick = retry, modifier = Modifier.heightIn(min = 48.dp).testTag("today_retry_$tag")) {
            Text(stringResource(DesignR.string.common_retry))
        }
    }
}

@Composable
private fun TodayQuickActions(
    state: TodayState, narrow: Boolean, food: () -> Unit, task: () -> Unit, weight: () -> Unit, timer: () -> Unit,
) {
    val scopes = state.scopes
    val canEat = "nutrition.write" in scopes && "nutrition.read" in scopes
    val canPlan = "tasks.write" in scopes && "tasks.read" in scopes
    val canWeigh = "personal.write" in scopes && "personal.read" in scopes
    val canTime = "timers.write" in scopes && "timers.read" in scopes
    val count = listOf(canEat, canPlan, canWeigh, canTime).count { it }
    if (count == 0) return
    CardTitle(stringResource(DesignR.string.today_add))
    QuickActionRow(columns = if (narrow) minOf(count, 2) else count, testTag = "today_quick") {
        if (canEat) QuickAdd(DesignR.drawable.lucide_utensils, DesignR.string.today_add_food,
            DesignR.string.food_add, FamilyScreen.Food, food)
        if (canPlan) QuickAdd(DesignR.drawable.lucide_list_todo, DesignR.string.today_add_task,
            DesignR.string.today_create_task, FamilyScreen.Tasks, task)
        if (canWeigh) QuickAdd(DesignR.drawable.lucide_scale, DesignR.string.today_quick_weight,
            DesignR.string.today_start_weight, FamilyScreen.Personal, weight)
        if (canTime) QuickAdd(DesignR.drawable.lucide_timer, DesignR.string.today_quick_timer,
            DesignR.string.today_create_timer, FamilyScreen.Timers, timer)
    }
}

@Composable
private fun QuickAdd(icon: Int, label: Int, action: Int, destination: FamilyScreen, open: () -> Unit) {
    val description = stringResource(action)
    QuickActionTile(icon, stringResource(label), open, testTag = "today_quick_${destination.name}",
        modifier = Modifier.semantics { contentDescription = description })
}

@Composable
private fun NutritionCard(query: TodayQuery<TodayFood>, stacked: Boolean, open: () -> Unit, retry: () -> Unit) {
    val data = query.data
    val failed = query.error != null
    val colors = MaterialTheme.colorScheme
    val ink = colors.onPrimary
    val type = MaterialTheme.typography
    val balance = data?.confirmedBalance
    val goal = data?.goal
    val caption = when {
        failed && data == null -> stringResource(DesignR.string.today_card_error)
        data == null -> null
        data.empty -> stringResource(DesignR.string.today_no_entries)
        goal != null -> stringResource(DesignR.string.food_of, formatTodayAmount(goal, 0))
        else -> stringResource(DesignR.string.food_kcal)
    }
    val note = when {
        failed -> stringResource(if (data == null) DesignR.string.common_retry else DesignR.string.today_stale)
        data == null -> null
        data.empty -> ""
        balance != null -> stringResource(if (data.over) DesignR.string.food_over else DesignR.string.food_remaining,
            formatTodayAmount(balance.removePrefix("-"), 0))
        !data.energyComplete -> stringResource(DesignR.string.activity_day_partial)
        else -> ""
    }
    val value = when {
        data != null && !data.empty -> data.energyText
        failed || data != null -> "—"
        else -> null
    }
    val spoken = if (data != null && !data.energyComplete && !data.empty && data.energyKcal != null)
        stringResource(DesignR.string.food_at_least) + " " + formatTodayAmount(data.energyKcal, 0) else null
    Box(Modifier.fillMaxWidth().testTag("today_card_food").clip(RoundedCornerShape(24.dp))
        .background(colors.primary).drawBehind {
            for (factor in listOf(.67f, .91f)) {
                val radius = size.height * factor
                drawArc(ink.copy(alpha = .08f), 110f, 140f, false,
                    Offset(size.width - radius - 8.dp.toPx(), size.height * .68f - radius),
                    Size(radius * 2, radius * 2), style = Stroke(9.dp.toPx()))
            }
        }.clickable(role = Role.Button, onClick = if (failed && data == null) retry else open)) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(Modifier.fillMaxWidth().padding(end = 36.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(painterResource(DesignR.drawable.lucide_utensils), null, Modifier.size(18.dp), tint = ink)
                Text(stringResource(DesignR.string.today_food), style = type.titleMedium, color = ink)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                val numberStyle = if (stacked) type.headlineMedium else type.displaySmall
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    TodayLine(value, numberStyle.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        Modifier.testTag("today_food_energy").semantics { if (spoken != null) contentDescription = spoken },
                        ink, fit = true)
                    TodayLine(caption, type.bodyMedium, color = ink, fit = true)
                }
                NutritionRing(data, ink, stacked)
            }
            TodayLine(note, type.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = ink, fit = true)
        }
        if (failed) RetryIcon(query, retry, Modifier.align(Alignment.TopEnd), ink)
        else Icon(painterResource(DesignR.drawable.lucide_chevron_right), null,
            Modifier.align(Alignment.TopEnd).padding(Spacing.l).size(18.dp), tint = ink)
    }
}

@Composable
private fun NutritionRing(food: TodayFood?, ink: Color, stacked: Boolean) {
    val progress = food?.takeUnless { it.empty }?.progress
    val diameter = if (stacked) 72.dp else 80.dp
    Box(Modifier.size(diameter).drawBehind {
        if (progress != null) {
            val stroke = 7.dp.toPx()
            val radius = (size.minDimension - stroke) / 2
            drawCircle(ink.copy(alpha = .22f), radius, style = Stroke(stroke))
            drawArc(ink, -90f, 360f * progress, false, Offset(stroke / 2, stroke / 2),
                Size(radius * 2, radius * 2), style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }, contentAlignment = Alignment.Center) {
        if (food != null && progress != null) {
            val percent = (progress * 100).roundToInt()
            val label = when {
                food.over -> ">100%"
                !food.energyComplete -> "≥$percent%"
                else -> "$percent%"
            }
            TodayLine(label, MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.Center),
                Modifier.padding(horizontal = 10.dp), ink, fit = true)
        }
    }
}

@Composable
private fun PersonalSummary(
    state: TodayState, stack: Boolean, history: () -> Unit, add: () -> Unit,
    navigate: (FamilyScreen) -> Unit, retry: (TodayCard) -> Unit,
) {
    val personal = state.personal ?: return
    val metrics = personal.data?.takeIf { it.date == state.day }
    val steps = metrics?.steps
    val weight = metrics?.weight
    val target = steps?.target?.takeIf { (it.toDoubleOrNull() ?: 0.0) > 0 }
    val progress = if (target != null) steps.value?.toDoubleOrNull()?.let {
        (it / target.toDouble()).coerceIn(0.0, 1.0).toFloat()
    } else null
    val stepQuery = state.steps?.takeIf { it.error != null && personal.error == null }
    val movement: @Composable (Modifier) -> Unit = { modifier ->
        MetricCard(modifier, "steps", DesignR.string.personal_metric_steps, DesignR.drawable.lucide_route,
            steps?.let { formatTodayAmount(it.value, 0) },
            when {
                steps == null -> null
                steps.value == null -> stringResource(metricStatus(steps))
                target != null -> stringResource(DesignR.string.today_of_steps, formatTodayAmount(target, 0))
                else -> ""
            },
            if (steps?.partial == true && steps.value != null) stringResource(DesignR.string.activity_day_partial) else "",
            progress, MaterialTheme.colorScheme.tertiary, stepQuery ?: personal,
            { navigate(if ("activity.read" in state.scopes) FamilyScreen.Activity else FamilyScreen.Personal) },
            { retry(if (stepQuery != null) TodayCard.Steps else TodayCard.Personal) })
    }
    val scales: @Composable (Modifier) -> Unit = { modifier ->
        val weightHistory = state.weightHistory
        val change = weightHistory?.data?.changeKg
        val measured = weight?.measuredAt?.let { todayInstantDay(it, state.timezone) }
        val offerAdd = weight?.status == "no_data" && personal.error == null && "personal.write" in state.scopes
        val historyFailed = personal.error == null && weightHistory?.error != null
        MetricCard(modifier, "personal", DesignR.string.today_weight, DesignR.drawable.lucide_scale,
            weight?.let { if (it.value == null) "—" else stringResource(DesignR.string.today_weight_value, formatTodayAmount(it.value)) },
            when {
                weight == null -> null
                offerAdd -> stringResource(DesignR.string.today_start_weight)
                weight.value == null -> stringResource(metricStatus(weight))
                change != null -> stringResource(DesignR.string.personal_weight_change,
                    stringResource(DesignR.string.today_weight_value, formatTodayWeightChange(change)))
                weightHistory?.loading == true && weightHistory.data == null -> null
                else -> ""
            },
            if (measured != null && measured != state.day) todayDayLabel(measured, state.day) else "",
            null, MaterialTheme.colorScheme.primary,
            if (historyFailed) requireNotNull(weightHistory) else personal,
            if (offerAdd) add else history, { retry(if (historyFailed) TodayCard.WeightHistory else TodayCard.Personal) })
    }
    if (stack) {
        movement(Modifier.fillMaxWidth())
        scales(Modifier.fillMaxWidth())
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            movement(Modifier.weight(1f))
            scales(Modifier.weight(1f))
        }
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier, tag: String, title: Int, icon: Int,
    value: String?, caption: String?, note: String, progress: Float?, tint: Color,
    query: TodayQuery<*>, open: () -> Unit, retry: () -> Unit,
) {
    val failed = query.error != null
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    AppCardSurface(modifier.testTag("today_card_$tag"), onClick = if (failed && value == null) retry else open) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                PanelHeading(title, icon, tint)
                TodayLine(value ?: if (failed) "—" else null, type.headlineSmall,
                    Modifier.testTag(if (tag == "steps") "today_steps_value" else "today_weight_value"), fit = true)
                TodayLine(caption ?: if (failed) stringResource(DesignR.string.today_card_error) else null,
                    type.bodySmall, color = colors.onSurfaceVariant, fit = true)
                val bar = Modifier.fillMaxWidth().height(4.dp)
                if (progress == null) Spacer(bar)
                else ProgressBar(progress = { progress }, modifier = bar, color = tint, contentDescription = stringResource(title))
                TodayLine(when {
                    failed && value == null -> stringResource(DesignR.string.common_retry)
                    failed -> stringResource(DesignR.string.today_stale)
                    value == null -> null
                    else -> note
                }, type.bodySmall, color = if (failed) colors.error else colors.onSurfaceVariant, fit = true)
            }
            RetryIcon(query, retry, Modifier.align(Alignment.TopEnd))
        }
    }
}

private fun metricStatus(metric: TodayMetric?): Int = when (metric?.status) {
    null, "no_data", "available" -> DesignR.string.resolution_status_no_data
    "conflict" -> DesignR.string.today_conflict
    "unavailable" -> DesignR.string.personal_unavailable
    else -> DesignR.string.resolution_status_unknown
}

private val todayDateLocale = Locale.forLanguageTag("ru-RU")

private fun fullTodayDayLabel(day: String): String = runCatching {
    LocalDate.parse(day).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", todayDateLocale))
}.getOrDefault(day)

private fun todayDayLabel(day: String, today: String): String = runCatching {
    val date = LocalDate.parse(day)
    val current = LocalDate.parse(today)
    when (date) {
        current -> "Сегодня"
        current.minusDays(1) -> "Вчера"
        current.plusDays(1) -> "Завтра"
        else -> date.format(DateTimeFormatter.ofPattern(if (date.year == current.year) "d MMMM" else "d MMMM yyyy 'г'.", todayDateLocale))
    }
}.getOrDefault(day)

private fun todayInstantDay(at: String, timezone: String): String? = runCatching {
    Instant.parse(at).atZone(ZoneId.of(timezone)).toLocalDate().toString()
}.getOrNull()
