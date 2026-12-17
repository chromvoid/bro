package assistant.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.design.ui.ProgressBar
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.SessionLease
import assistant.mobile.core.food.FoodController
import assistant.mobile.core.food.FoodDay
import assistant.mobile.core.food.FoodDish
import assistant.mobile.core.food.FoodEditDraft
import assistant.mobile.core.food.FoodEntry
import assistant.mobile.core.food.FoodItem
import assistant.mobile.core.food.FoodMealKind
import assistant.mobile.core.food.FoodQuery
import assistant.mobile.core.food.FoodState
import assistant.mobile.core.food.FoodTotal
import assistant.mobile.core.food.FoodWeekDay
import assistant.mobile.core.food.foodTime
import assistant.mobile.core.food.foodWeekStart
import assistant.mobile.core.food.validFoodDate
import assistant.mobile.core.food.formatFoodAmount
import assistant.mobile.core.food.parseFoodAmount
import assistant.mobile.core.food.sameFoodAmount
import assistant.mobile.core.food.shiftFoodDay
import assistant.mobile.core.journal.SubmissionState
import kotlinx.coroutines.launch

/** Day and receipt data come from the ledger; only form text and selection live in the UI. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodScreen(
    controller: FoodController,
    lease: SessionLease,
    onOpenAssistant: () -> Unit,
    onOpenStats: () -> Unit,
    topBar: @Composable (String) -> Unit,
    addTopBar: @Composable (String, (() -> Unit)?) -> Unit,
    consumeReselect: (() -> Unit)? = null,
    initialDate: String? = null,
    openAdd: Boolean = false,
    onAddClosed: () -> Unit = {},
    scroll: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    OnTabReselected(consumeReselect) { scroll.scrollToItem(0) }
    val observed by controller.state.collectAsStateWithLifecycle()
    val state = observed?.takeIf { it.namespace == lease.namespace }
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var selecting by remember(lease.namespace, state?.selectedDay) { mutableStateOf(false) }
    var selected by remember(lease.namespace, state?.selectedDay) { mutableStateOf(emptySet<String>()) }
    var grouping by remember(lease.namespace, state?.selectedDay) { mutableStateOf(false) }
    var entryDay by rememberSaveable(lease.namespace, initialDate) { mutableStateOf(initialDate) }
    val selectDay: (String) -> Unit = { day ->
        entryDay = day
        scope.launch { controller.selectDay(day) }
    }
    DisposableEffect(controller, lease, owner, initialDate) {
        val visibilityOwner = Any()
        var firstActivation = true
        fun activate() {
            controller.activate(if (firstActivation) entryDay else null, visibilityOwner)
            if (entryDay == null) entryDay = controller.state.value?.selectedDay
            firstActivation = false
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> activate()
                Lifecycle.Event.ON_STOP -> controller.deactivate(visibilityOwner)
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) activate()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            controller.deactivate(visibilityOwner)
        }
    }
    var addOpened by rememberSaveable(lease.namespace, initialDate, openAdd) { mutableStateOf(false) }
    if (openAdd) {
        val additions by controller.additions.collectAsStateWithLifecycle()
        var shown by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(addOpened, additions?.open) {
            if (addOpened && additions?.open == true) shown = true
            if (shown && additions?.open == false) onAddClosed()
        }
    }
    LaunchedEffect(state?.selectedDay, state?.canRead, state?.canWrite, state?.busy, openAdd) {
        if (!openAdd || addOpened) return@LaunchedEffect
        val current = state ?: return@LaunchedEffect
        if (current.canRead && current.canWrite && !current.busy && current.selectedDay == initialDate) {
            addOpened = true
            if (controller.additions.value?.open != true) controller.openAdd()
        }
    }
    Column(modifier.fillMaxSize()) {
        topBar(GeneratedStrings.Food.title.text)
        PullToRefreshBox(
            isRefreshing = state?.day?.let { it.loading && it.data != null } == true,
            onRefresh = { scope.launch { controller.refresh() } },
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("food_pull_refresh"),
        ) {
            LazyColumn(Modifier.fillMaxSize().testTag("screen_Food"), state = scroll, contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item(key = "summary", contentType = "summary") {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        TextButton(onClick = onOpenStats,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("open_FoodStats")) {
                            Text(GeneratedStrings.Stats.title.text)
                        }
                        if (state == null) StatusMessage(GeneratedStrings.State.loading, "food_loading")
                        state?.let { current ->
                            FoodDayNavigation(current, selectDay)
                            FoodQueryStatus(current.week, "week") { scope.launch { controller.refresh() } }
                            FoodWeekStrip(current.selectedDay, current.today, current.week.data.orEmpty(), selectDay)
                            if (current.draft == null) FoodPending(current, controller)
                            current.error?.let { ErrorMessage(it, "food_error") }
                            FoodQueryStatus(current.day, "day") { scope.launch { controller.refresh() } }
                            current.receipt?.let { receipt ->
                                OutlinedCard(Modifier.fillMaxWidth().testTag("food_receipt")) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusMessage(if (receipt.kind == "operation.undo") GeneratedStrings.Common.undone
                                            else GeneratedStrings.Food.receipt, "food_receipt_status")
                                        if (receipt.canUndo && current.canWrite) TextButton(
                                            onClick = { scope.launch { controller.undo() } }, enabled = !current.busy,
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("food_undo"),
                                        ) { Text(GeneratedStrings.Common.undo.text) }
                                    }
                                }
                            }
                            if (!current.canRead) UnavailableCard()
                            current.day.data?.let { day ->
                                FoodDaySummary(day)
                                if (current.canWrite) {
                                    Button(onClick = { scope.launch { controller.openAdd() } }, enabled = !current.busy,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("food_add")) {
                                        Text(GeneratedStrings.Food.add.text)
                                    }
                                    Button(onClick = onOpenAssistant, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .testTag("food_open_assistant")) { Text(GeneratedStrings.Food.askAssistant.text) }
                                }
                                if (day.drafts.isNotEmpty()) FoodSection(GeneratedStrings.Food.drafts.text, "food_drafts") {
                                    val missingQuantity = GeneratedStrings.Food.Missing.quantity.text
                                    val missingUnit = GeneratedStrings.Food.Missing.unit.text
                                    val missingSnapshot = GeneratedStrings.Food.Missing.snapshot_id.text
                                    day.drafts.forEach { draft ->
                                        Text(shownFoodName(draft.label), style = MaterialTheme.typography.bodyLarge)
                                        Text(GeneratedStrings.Food.draftText(draft.missingFields.joinToString(", ") {
                                            when (it) {
                                                "quantity" -> missingQuantity
                                                "unit" -> missingUnit
                                                "snapshot_id" -> missingSnapshot
                                                else -> it
                                            }
                                        }).text, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (day.items.isEmpty() && day.drafts.isEmpty()) Text(GeneratedStrings.Food.emptyTitle.text,
                                    modifier = Modifier.testTag("food_empty"), style = MaterialTheme.typography.titleMedium)
                                if (day.items.isNotEmpty()) {
                                    FoodHeading(GeneratedStrings.Food.entries.text)
                                    if (current.canWrite && day.items.filterIsInstance<FoodEntry>().count { it.dishId == null } >= 2) {
                                        TextButton(onClick = { selecting = !selecting; selected = emptySet() },
                                            enabled = !current.busy, modifier = Modifier.heightIn(min = 48.dp).testTag("food_select")) {
                                            Text(if (selecting) GeneratedStrings.Common.cancel.text else GeneratedStrings.Food.select.text)
                                        }
                                    }
                                    if (selecting && selected.size >= 2) Button(onClick = { grouping = true }, enabled = !current.busy,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("food_group")) {
                                        Text(GeneratedStrings.Food.group.text)
                                    }
                                }
                            }
                        }
                    }
                }
                state?.takeIf { it.canRead }?.let { current ->
                    current.day.data?.let { day ->
                        day.sections.forEach { section ->
                            val kind = section.kind?.wire ?: "none"
                            item(key = "kind:$kind", contentType = "kind") {
                                Text(foodMealKindLabel(section.kind), modifier = Modifier.semantics { heading() }
                                    .testTag("food_meal_kind_$kind"), style = MaterialTheme.typography.titleMedium)
                            }
                            section.meals.forEach { meal ->
                                item(key = "meal:$kind:${meal.key}", contentType = "time") {
                                    val time = meal.at?.let { foodTime(it, current.timezone) }
                                    Text(if (time == null) GeneratedStrings.Food.noTime.text
                                        else if (section.kind != null) GeneratedStrings.Food.mealLoggedAt(time).text
                                        else time, style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.testTag("food_meal_${meal.key}"))
                                }
                                items(meal.items, key = { "food:${it.kind}:${it.id}" }, contentType = { it.kind }) { item ->
                                    FoodItemCard(item, current.canWrite, selecting, item.id in selected,
                                        onToggle = { selected = if (item.id in selected) selected - item.id else selected + item.id },
                                        onRepeat = { if (item is FoodDish) scope.launch { controller.repeatDish(item) } },
                                        onOpen = { controller.beginEdit(item) })
                                }
                            }
                        }
                        item(key = "completion", contentType = "completion") {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                if (day.items.any { it.estimated }) Text(GeneratedStrings.Food.estimatedLegend.text,
                                    style = MaterialTheme.typography.bodySmall)
                                if (day.completed) StatusMessage(GeneratedStrings.Food.completed, "food_day_completed")
                                else if (current.canWrite && day.entries.isNotEmpty() && day.drafts.isEmpty() &&
                                    day.totals["energy_kcal"]?.complete == true) TextButton(
                                    onClick = { scope.launch { controller.completeDay() } }, enabled = !current.busy,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("food_complete_day"),
                                ) { Text(GeneratedStrings.Food.complete.text) }
                            }
                        }
                    }
                }
            }
        }
    }
    state?.draft?.let { draft -> FoodEditSheet(requireNotNull(state), draft, controller) }
    state?.let { FoodAddScreen(controller, it, onOpenAssistant, addTopBar) }
    if (grouping && state != null) FoodGroupSheet(requireNotNull(state), selected.toList(), controller) {
        grouping = false
        if (controller.state.value?.error == null) { selecting = false; selected = emptySet() }
    }
}

@Composable
private fun FoodDayNavigation(state: FoodState, onSelect: (String) -> Unit) {
    val previousLabel = GeneratedStrings.Day.previous.text
    val nextLabel = GeneratedStrings.Day.next.text
    Text(remember(state.selectedDay) { fullFoodDayLabel(state.selectedDay) }, modifier = Modifier.testTag("food_date").semantics { heading() },
        style = MaterialTheme.typography.titleLarge)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { onSelect(shiftFoodDay(state.selectedDay, -1)) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("food_previous_day")
                .semantics { contentDescription = previousLabel }) {
            Text("‹", style = MaterialTheme.typography.headlineMedium)
        }
        TextButton(onClick = { onSelect(state.today) }, enabled = state.selectedDay != state.today,
            modifier = Modifier.heightIn(min = 48.dp).testTag("food_today")) {
            Text(GeneratedStrings.Day.today.text)
        }
        TextButton(onClick = { onSelect(shiftFoodDay(state.selectedDay, 1)) }, enabled = state.selectedDay < state.today,
            modifier = Modifier.heightIn(min = 48.dp).testTag("food_next_day")
                .semantics { contentDescription = nextLabel }) {
            Text("›", style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun FoodWeekStrip(day: String, today: String, days: List<FoodWeekDay>, onSelect: (String) -> Unit) {
    val start = foodWeekStart(day)
    val largest = days.maxOfOrNull { it.energyKcal.toDoubleOrNull() ?: 0.0 } ?: 0.0
    val weekLabel = GeneratedStrings.Food.week.text
    // Seven days share the width; at 48 dp they no longer fit and the row scrolls instead.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = maxOf(48.dp, (maxWidth - 4.dp * 6) / 7)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("food_week")
            .semantics { contentDescription = weekLabel }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(7) { index ->
                val date = shiftFoodDay(start, index)
                val data = days.find { it.date == date }
                val energy = data?.energyKcal?.toDoubleOrNull()
                val target = data?.target?.toDoubleOrNull()?.takeIf { it > 0 }
                val over = energy != null && target != null && energy > target
                val share = if (energy == null || energy <= 0 || (target ?: largest) <= 0) 0f
                    else ((energy / (target ?: largest)) * if (target == null) 1.0 else .8).coerceIn(.06, 1.0).toFloat()
                val dayLabel = remember(date) { fullFoodDayLabel(date) }
                val label = when {
                    energy == null || energy == 0.0 -> GeneratedStrings.Food.weekEmpty(dayLabel).text
                    data?.target != null -> {
                        val kcal = formatFoodAmount(data.energyKcal, 0)
                        val goal = formatFoodAmount(data.target, 0)
                        if (over) GeneratedStrings.Food.weekOver(dayLabel, kcal, goal).text
                        else GeneratedStrings.Food.weekOf(dayLabel, kcal, goal).text
                    }
                    else -> GeneratedStrings.Food.weekKcal(dayLabel, formatFoodAmount(data?.energyKcal, 0)).text
                } + if (data?.completed == true) ", " + GeneratedStrings.Food.completed.text else ""
                Surface(shape = RoundedCornerShape(12.dp), color = if (date == day) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surface, modifier = Modifier.width(cell).heightIn(min = 120.dp)
                        .clickable(enabled = date <= today) { onSelect(date) }.testTag("food_day_$date")
                        .semantics { contentDescription = label; selected = date == day }) {
                    Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(remember(date) { foodWeekdayLabel(date) }, style = MaterialTheme.typography.labelSmall)
                        Box(Modifier.width(12.dp).height(40.dp).background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))) {
                            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(40.dp * share)
                                .background(if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)))
                            if (target != null) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 31.dp).fillMaxWidth()
                                .height(2.dp).background(MaterialTheme.colorScheme.surface))
                        }
                        Text(date.takeLast(2).toInt().toString(), style = MaterialTheme.typography.labelLarge)
                        Text(if (data?.completed == true) "✓" else "", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodDaySummary(day: FoodDay) {
    FoodSection(null, "food_summary") {
        FoodHeading(GeneratedStrings.Food.eaten.text)
        FoodTotalValue(day.totals["energy_kcal"], "food_total_energy_kcal", 0, MaterialTheme.typography.headlineLarge)
        Text(day.goal?.calorieTarget?.let { GeneratedStrings.Food.of(formatFoodAmount(it, 0)).text }
            ?: GeneratedStrings.Food.kcal.text)
        val energy = day.totals["energy_kcal"]?.known?.toDoubleOrNull()
        val target = day.goal?.calorieTarget?.toDoubleOrNull()?.takeIf { it > 0 }
        if (energy != null && target != null) ProgressBar(progress = { (energy / target).coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier.fillMaxWidth())
        day.remainingKcal?.takeIf { day.remainingComplete }?.let { remaining ->
            val value = formatFoodAmount(remaining.removePrefix("-"), 0)
            val label = if (remaining.startsWith("-")) GeneratedStrings.Food.over(value) else GeneratedStrings.Food.remaining(value)
            Text(label.text, modifier = Modifier.testTag("food_remaining"))
        }
        if (day.goal == null) Text(GeneratedStrings.Food.noGoal.text, style = MaterialTheme.typography.bodySmall)
        if (day.totals["energy_kcal"]?.complete == false) Text(GeneratedStrings.Food.incomplete.text,
            style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        foodMacroLabels.forEach { (key, label) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge)
                FoodTotalValue(day.totals[key], "food_total_$key")
                day.goal?.macroTargets?.get(key)?.let { macroTarget ->
                    Text(GeneratedStrings.Personal.target(GeneratedStrings.Food.grams(formatFoodAmount(macroTarget)).text).text,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun FoodTotalValue(total: FoodTotal?, tag: String, fraction: Int = 1,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge) {
    val visible = total?.takeUnless { it.unknown }
    val value = if (visible == null) "—" else (if (!visible.complete) "≥ " else "") + formatFoodAmount(visible.known, fraction)
    val accessible = if (visible == null) GeneratedStrings.Food.noData.text
        else (if (!visible.complete) GeneratedStrings.Food.atLeast.text + " " else "") + formatFoodAmount(visible.known, fraction)
    Text(value, modifier = Modifier.testTag(tag).semantics { contentDescription = accessible }, style = style)
}

@Composable
private fun FoodItemCard(item: FoodItem, canWrite: Boolean, selecting: Boolean, selected: Boolean,
    onToggle: () -> Unit, onRepeat: () -> Unit, onOpen: () -> Unit) {
    val selectable = item is FoodEntry && item.dishId == null
    OutlinedCard(onClick = { if (selecting && selectable) onToggle() else onOpen() },
        modifier = Modifier.fillMaxWidth().testTag("food_edit_${item.kind}_${item.id}")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (selecting && selectable && canWrite) Checkbox(checked = selected, onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("food_select_${item.id}"))
            Text(shownFoodName(item.name), style = MaterialTheme.typography.titleMedium)
            Text(foodQuantityLabel(item.quantity, item.unit), style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("food_quantity_${item.id}"))
            Text((if (item.estimated) "≈ " else "") + formatFoodAmount(item.nutrients["energy_kcal"], 0) +
                " " + GeneratedStrings.Food.kcal.text, modifier = Modifier.testTag("food_item_energy_${item.id}"))
            if (item is FoodDish) Text(GeneratedStrings.Food.dishOf(item.components.size.toDouble(),
                item.components.size.toString()).text, style = MaterialTheme.typography.bodySmall)
            if (item is FoodDish && canWrite && !selecting) TextButton(onClick = onRepeat,
                modifier = Modifier.heightIn(min = 48.dp).testTag("food_repeat_${item.id}")) {
                Text(GeneratedStrings.Food.repeatLast(shownFoodName(item.name)).text)
            }
        }
    }
}

@Composable
private fun FoodPending(state: FoodState, controller: FoodController) {
    if (state.pending.isEmpty()) return
    val scope = rememberCoroutineScope()
    FoodSection(GeneratedStrings.Outcome.unknownTitle.text, "food_pending") {
        Text(GeneratedStrings.Outcome.unknownText.text, style = MaterialTheme.typography.bodySmall)
        state.pending.forEach { pending ->
            TextButton(onClick = { scope.launch { controller.check(pending.key) } }, enabled = !state.busy,
                modifier = Modifier.heightIn(min = 48.dp).testTag("food_pending_check_${pending.key}")) {
                Text(GeneratedStrings.Outcome.check.text)
            }
            if ((pending.state == SubmissionState.PREPARED && !pending.mayHaveBeenAdmitted) ||
                (pending.state == SubmissionState.UNCERTAIN && pending.failureStatus == 404)) {
                TextButton(onClick = { scope.launch { controller.retry(pending.key) } }, enabled = !state.busy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("food_pending_retry_${pending.key}")) {
                    Text(GeneratedStrings.Common.retry.text)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodEditSheet(state: FoodState, draft: FoodEditDraft, controller: FoodController) {
    val scope = rememberCoroutineScope()
    var confirmingDelete by remember(draft.id) { mutableStateOf(false) }
    var editComponents by remember(draft.id) { mutableStateOf(draft.components != draft.originalComponents) }
    val editable = !state.busy && state.pending.isEmpty()
    var remembering by remember(draft.id) { mutableStateOf(false) }
    var compositionName by remember(draft.id) { mutableStateOf(draft.originalName) }
    val item = state.day.data?.items?.find { it.id == draft.id && it.kind == draft.kind }
    val partOfDish = item is FoodEntry && item.dishId != null
    val valid = parseFoodAmount(draft.quantity) != null && validFoodDate(draft.date) &&
        (!editComponents || draft.components.values.all { parseFoodAmount(it) != null }) && draft.name.isNotBlank()
    val changed = !sameFoodAmount(parseFoodAmount(draft.quantity), draft.originalQuantity) ||
        draft.date != draft.originalDate || draft.name != draft.originalName || draft.mealKind != draft.originalMealKind ||
        draft.components.any { (id, amount) -> !sameFoodAmount(parseFoodAmount(amount), draft.originalComponents[id]) }
    val close = { scope.launch { controller.dismissEdit() }; Unit }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(20.dp)
            .testTag("food_edit_sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(shownFoodName(draft.name), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            item?.let { FoodItemNutrients(it) }
            if (state.conflict) {
                StatusMessage(GeneratedStrings.Food.conflict, "food_edit_conflict")
                StatusMessage(GeneratedStrings.Food.draftPreserved, "food_edit_draft_preserved")
                item?.let { Text(foodQuantityLabel(it.quantity, it.unit), modifier = Modifier.testTag("food_edit_current_quantity")) }
            }
            state.error?.let { ErrorMessage(it, "food_edit_error") }
            FoodPending(state, controller)
            if (partOfDish) Text(GeneratedStrings.Food.ingredientHint.text)
            if (state.canWrite && !partOfDish) {
                if (draft.kind == "dish") OutlinedTextField(value = draft.name,
                    onValueChange = { controller.updateDraft(draft.copy(name = it)) },
                    enabled = editable, label = { Text(GeneratedStrings.Food.name.text) },
                    modifier = Modifier.fillMaxWidth().testTag("food_edit_name"))
                if (!editComponents) {
                    OutlinedTextField(value = draft.quantity, onValueChange = { controller.updateDraft(draft.copy(quantity = it)) },
                        enabled = editable, label = {
                            val quantity = if (draft.kind == "dish") GeneratedStrings.Food.dishQuantity
                                else GeneratedStrings.Food.quantity
                            Text(quantity.text + ", " + foodUnitLabel(draft.unit))
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                        isError = parseFoodAmount(draft.quantity) == null,
                        modifier = Modifier.fillMaxWidth().testTag("food_edit_quantity"))
                    if (parseFoodAmount(draft.quantity) == null) Text(GeneratedStrings.Food.invalidQuantity.text,
                        color = MaterialTheme.colorScheme.error)
                    if (draft.kind == "dish") Text(GeneratedStrings.Food.scaleHint.text, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = draft.date, onValueChange = { controller.updateDraft(draft.copy(date = it)) },
                    enabled = editable, label = { Text(GeneratedStrings.Food.date.text) }, singleLine = true,
                    isError = !validFoodDate(draft.date), modifier = Modifier.fillMaxWidth().testTag("food_edit_date"))
                FoodMealKindChoice(draft.mealKind, editable, "food_edit", GeneratedStrings.Food.changeMealKind.text,
                    allowNone = draft.originalMealKind == null) {
                    controller.updateDraft(draft.copy(mealKind = it))
                }
            }
            if (item is FoodDish) {
                FoodHeading(GeneratedStrings.Food.components.text)
                item.components.forEach { component ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(shownFoodName(component.name), style = MaterialTheme.typography.titleSmall)
                        if (editComponents && state.canWrite) OutlinedTextField(
                            value = draft.components[component.id].orEmpty(),
                            onValueChange = { controller.updateDraft(draft.copy(components = draft.components + (component.id to it))) },
                            enabled = editable,
                            label = { Text(GeneratedStrings.Food.quantity.text + ", " + foodUnitLabel(component.unit)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                            isError = parseFoodAmount(draft.components[component.id].orEmpty()) == null,
                            modifier = Modifier.fillMaxWidth().testTag("food_component_quantity_${component.id}"),
                        ) else Text(foodQuantityLabel(component.quantity, component.unit))
                        FoodItemNutrients(component)
                    }
                }
                if (!editComponents && state.canWrite) TextButton(onClick = {
                    editComponents = true
                    controller.updateDraft(draft.copy(quantity = draft.originalQuantity))
                }, enabled = editable, modifier = Modifier.heightIn(min = 48.dp).testTag("food_edit_components")) {
                    Text(GeneratedStrings.Food.editComponents.text)
                }
                if (state.canWrite && !changed) {
                    if (remembering) {
                        OutlinedTextField(value = compositionName, onValueChange = { compositionName = it },
                            enabled = editable, label = { Text(GeneratedStrings.Food.rememberName.text) },
                            modifier = Modifier.fillMaxWidth().testTag("food_composition_name"))
                        Button(onClick = { scope.launch {
                            val previousReceipt = controller.state.value?.receipt?.operationId
                            controller.saveComposition(item, compositionName.trim())
                            if (controller.state.value?.receipt?.operationId != previousReceipt &&
                                controller.state.value?.error == null && controller.state.value?.pending?.isEmpty() == true) {
                                controller.dismissEdit()
                            }
                        } }, enabled = editable && compositionName.isNotBlank(),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("food_composition_save")) {
                            Text(GeneratedStrings.Food.remember.text)
                        }
                    } else TextButton(onClick = { remembering = true }, enabled = editable,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("food_composition_remember")) {
                        Text(GeneratedStrings.Food.remember.text)
                    }
                }
            }
            if (state.canWrite && !partOfDish) {
                Button(onClick = { scope.launch { controller.submitEdit() } },
                    enabled = valid && changed && !state.busy && state.pending.isEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("food_edit_save")) {
                    Text(if (editComponents) GeneratedStrings.Food.saveComponents.text else GeneratedStrings.Food.save.text)
                }
                if (confirmingDelete) {
                    Text(GeneratedStrings.Food.deleteConfirm(shownFoodName(draft.name)).text)
                    Button(onClick = { item?.let { scope.launch {
                        val previousReceipt = controller.state.value?.receipt?.operationId
                        controller.deleteItem(it)
                        if (controller.state.value?.receipt?.operationId != previousReceipt &&
                            controller.state.value?.error == null && controller.state.value?.pending?.isEmpty() == true) {
                            controller.dismissEdit()
                        }
                    } } }, enabled = !state.busy && state.pending.isEmpty() && item != null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("food_delete_confirm")) {
                        Text(GeneratedStrings.Food.delete.text)
                    }
                } else TextButton(onClick = { confirmingDelete = true }, enabled = !state.busy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("food_delete")) {
                    Text(GeneratedStrings.Food.delete.text, color = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(onClick = close, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp).testTag("food_edit_close")) {
                Text(GeneratedStrings.Common.close.text)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodGroupSheet(state: FoodState, ids: List<String>, controller: FoodController, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember(ids) { mutableStateOf("") }
    var quantity by remember(ids) { mutableStateOf("") }
    var unit by remember(ids) { mutableStateOf(state.day.data?.entries?.firstOrNull { it.id in ids }?.unit.orEmpty()) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(20.dp)
            .testTag("food_group_sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FoodHeading(GeneratedStrings.Food.group.text)
            state.day.data?.entries?.filter { it.id in ids }?.forEach { Text(shownFoodName(it.name)) }
            OutlinedTextField(value = name, onValueChange = { name = it }, enabled = !state.busy,
                label = { Text(GeneratedStrings.Food.name.text) },
                modifier = Modifier.fillMaxWidth().testTag("food_group_name"))
            OutlinedTextField(value = quantity, onValueChange = { quantity = it }, enabled = !state.busy,
                label = { Text(GeneratedStrings.Food.dishQuantity.text) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("food_group_quantity"))
            Text(GeneratedStrings.Food.Missing.unit.text, style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("g", "ml", "serving").forEach { choice ->
                    OutlinedButton(onClick = { unit = choice }, enabled = !state.busy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("food_group_unit_$choice")
                            .semantics { selected = unit == choice }) {
                        Text(foodUnitLabel(choice))
                    }
                }
            }
            state.error?.let { ErrorMessage(it, "food_group_error") }
            Button(onClick = { scope.launch {
                controller.groupEntries(ids, name.trim(), requireNotNull(parseFoodAmount(quantity)), unit.trim())
                if (controller.state.value?.error == null && controller.state.value?.pending?.isEmpty() == true) onDismiss()
            } }, enabled = !state.busy && name.isNotBlank() && parseFoodAmount(quantity) != null && unit.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("food_group_save")) {
                Text(GeneratedStrings.Food.group.text)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(GeneratedStrings.Common.cancel.text)
            }
        }
    }
}

@Composable
private fun FoodItemNutrients(item: FoodItem) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(formatFoodAmount(item.nutrients["energy_kcal"], 0) + " " + GeneratedStrings.Food.kcal.text)
        foodMacroLabels.forEach { (key, label) ->
            val value = item.nutrients[key]
            Text(label + ": " + if (value == null) GeneratedStrings.Food.noData.text
                else GeneratedStrings.Food.grams(formatFoodAmount(value)).text,
                style = MaterialTheme.typography.bodySmall)
        }
        if (item.estimated) Text(GeneratedStrings.Food.estimated.text, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun FoodMealKindChoice(value: String?, enabled: Boolean, tag: String, label: String, allowNone: Boolean,
    onSelect: (String?) -> Unit) {
    var expanded by remember(tag) { mutableStateOf(false) }
    OutlinedButton(onClick = { expanded = !expanded }, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("${tag}_meal_kind")) {
        Text(label + ": " + foodMealKindLabel(value?.let(FoodMealKind::fromWire)))
    }
    if (expanded) Column(Modifier.fillMaxWidth()) {
        (FoodMealKind.entries.map { it } + if (allowNone) listOf(null) else emptyList()).forEach { kind ->
            TextButton(onClick = { onSelect(kind?.wire); expanded = false }, enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("${tag}_meal_kind_${kind?.wire ?: "none"}")) {
                Text(foodMealKindLabel(kind))
            }
        }
    }
}

@Composable
private fun <T> FoodQueryStatus(query: FoodQuery<T>, tag: String, retry: () -> Unit) {
    if (query.loading) {
        ProgressBar(modifier = Modifier.fillMaxWidth())
        StatusMessage(GeneratedStrings.State.loading, "food_loading_$tag")
    }
    query.error?.let {
        ErrorMessage(it, "food_error_$tag")
        TextButton(onClick = retry, enabled = !query.loading, modifier = Modifier.heightIn(min = 48.dp).testTag("food_retry_$tag")) {
            Text(GeneratedStrings.Common.retry.text)
        }
    }
    if (query.stale) StatusMessage(if (query.error == null) GeneratedStrings.State.stale
        else GeneratedStrings.State.refreshFailed, "food_stale_$tag")
}

@Composable
private fun FoodSection(title: String?, tag: String, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth().testTag(tag)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            title?.let { FoodHeading(it) }
            content()
        }
    }
}

@Composable
private fun FoodHeading(title: String) = Text(title, modifier = Modifier.semantics { heading() },
    style = MaterialTheme.typography.titleMedium)

internal fun foodMealKindLabel(kind: FoodMealKind?): String = when (kind) {
    FoodMealKind.Breakfast -> GeneratedStrings.Food.MealKinds.breakfast.text
    FoodMealKind.Lunch -> GeneratedStrings.Food.MealKinds.lunch.text
    FoodMealKind.Dinner -> GeneratedStrings.Food.MealKinds.dinner.text
    FoodMealKind.Snack -> GeneratedStrings.Food.MealKinds.snack.text
    null -> GeneratedStrings.Food.noMealKind.text
}

@Composable
private fun foodQuantityLabel(quantity: String, unit: String): String = if (unit == "g")
    GeneratedStrings.Food.grams(formatFoodAmount(quantity)).text
else formatFoodAmount(quantity) + " " + foodUnitLabel(unit)

internal fun foodUnitLabel(unit: String): String = when (unit) {
    "g" -> GeneratedStrings.Food.grams("").text.trim()
    "ml" -> GeneratedStrings.Food.millilitres("").text.trim()
    "serving" -> GeneratedStrings.Food.servings.text
    else -> unit
}

internal val foodMacroLabels = listOf(
    "protein_g" to GeneratedStrings.Food.Macros.protein_g.text,
    "fat_g" to GeneratedStrings.Food.Macros.fat_g.text,
    "carbohydrate_g" to GeneratedStrings.Food.Macros.carbohydrate_g.text,
    "fiber_g" to GeneratedStrings.Food.Macros.fiber_g.text,
)
private fun fullFoodDayLabel(day: String): String = runCatching {
    calendarLabel(day, "EEEE, d MMMM yyyy", "ru-RU")
}.getOrDefault(day)

private fun foodWeekdayLabel(day: String): String = runCatching {
    calendarLabel(day, "EE", "ru-RU")
}.getOrDefault(day)

private fun shownFoodName(value: String): String =
    value.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
