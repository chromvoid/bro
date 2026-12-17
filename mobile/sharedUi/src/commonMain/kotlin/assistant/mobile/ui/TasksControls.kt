package assistant.mobile.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.tasks.TaskFilters
import assistant.mobile.core.tasks.TaskLayout
import assistant.mobile.core.tasks.TaskList
import assistant.mobile.core.tasks.TaskScope
import assistant.mobile.core.tasks.TaskSelection
import assistant.mobile.core.tasks.TaskSort
import assistant.mobile.core.tasks.TaskView
import assistant.mobile.core.tasks.TasksState
import assistant.mobile.design.Lucide
import assistant.mobile.design.ui.ActionIconButton
import assistant.mobile.design.ui.CardTitle
import assistant.mobile.design.ui.SegmentedChoice
import assistant.mobile.design.ui.Spacing

@Composable
fun TaskPlaces(
    state: TasksState,
    onSelect: (TaskSelection) -> Unit,
    onNewProject: () -> Unit,
    onEditProject: (TaskList) -> Unit,
    onListAccess: ((String) -> Unit)?,
) {
    val selection = state.selection
    val lists = state.lists.data.orEmpty()
    val currentList = lists.find { it.id == selection.listId }
    val scopes = if (lists.any { it.spaceId != null }) listOf(TaskScope.All, TaskScope.Assigned, TaskScope.Personal)
        else listOf(TaskScope.All, TaskScope.Personal)
    val own = lists.filter { it.personalUserId == null }
    val active = own.filter { it.isProject && it.projectState == "active" } + own.filter { !it.isProject }
    val finished = own.filter { it.isProject && it.projectState != "active" }
    var expanded by remember { mutableStateOf(false) }
    fun scopeLabel(scope: TaskScope) = when (scope) {
        TaskScope.All -> GeneratedStrings.Tasks.Places.all.text
        TaskScope.Assigned -> GeneratedStrings.Tasks.Places.assigned.text
        TaskScope.Personal -> GeneratedStrings.Tasks.Places.personal.text
    }
    fun selectList(list: TaskList) = onSelect(selection.copy(
        listId = list.id, scope = TaskScope.All, view = TaskView.Open, filters = TaskFilters(),
        sort = if (list.isProject) TaskSort.Manual else TaskSort.Due,
        layout = if (list.isProject) TaskLayout.Board else TaskLayout.List,
    ))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(start = Spacing.s)) {
            TextButton(onClick = { expanded = true }, modifier = Modifier.testTag("tasks_places")) {
                Text(currentList?.name ?: scopeLabel(selection.scope), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                TaskControlIcon(Lucide.chevronDown, Modifier.padding(start = Spacing.xs))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                scopes.forEach { scope ->
                    DropdownMenuItem(text = { Text(scopeLabel(scope)) },
                        onClick = {
                            expanded = false
                            onSelect(TaskSelection(scope = scope, view = TaskView.Open, sort = TaskSort.Due))
                        }, modifier = Modifier.testTag("tasks_scope_${scope.wire}")
                            .semantics { selected = selection.listId == null && selection.scope == scope })
                }
                for (group in listOf(active, finished)) {
                    if (group.isEmpty()) continue
                    HorizontalDivider()
                    if (group === finished) Text(GeneratedStrings.Tasks.Places.finished.text,
                        style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(Spacing.m))
                    group.forEach { list ->
                        DropdownMenuItem(text = { Text(list.name) }, onClick = { expanded = false; selectList(list) },
                            modifier = Modifier.testTag("tasks_list_${list.id}").semantics { selected = selection.listId == list.id })
                    }
                }
                if (state.canWrite) DropdownMenuItem(
                    text = { Text(GeneratedStrings.Tasks.newProject.text) },
                    leadingIcon = { TaskControlIcon(Lucide.plus) },
                    onClick = { expanded = false; onNewProject() }, modifier = Modifier.testTag("tasks_new_project"))
            }
        }
        currentList?.let { list ->
            Row(Modifier.padding(end = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                if (list.isProject) {
                    val board = selection.layout == TaskLayout.Board
                    ActionIconButton(
                        icon = if (board) Lucide.list else Lucide.columns3,
                        contentDescription = if (board) GeneratedStrings.Tasks.listView.text else GeneratedStrings.Tasks.boardView.text,
                        onClick = { onSelect(selection.copy(layout = if (board) TaskLayout.List else TaskLayout.Board, view = TaskView.Open)) },
                        testTag = if (board) "tasks_layout_list" else "tasks_layout_board",
                    )
                }
                TaskListActions(state, list, onSelect, onEditProject, onListAccess)
            }
        }
    }
}

@Composable
private fun TaskListActions(
    state: TasksState,
    list: TaskList,
    onSelect: (TaskSelection) -> Unit,
    onEditProject: (TaskList) -> Unit,
    onListAccess: ((String) -> Unit)?,
) {
    var expanded by remember(list.id) { mutableStateOf(false) }
    Box {
        ActionIconButton(
            icon = Lucide.ellipsis,
            contentDescription = GeneratedStrings.Tasks.listActions.text,
            onClick = { expanded = true },
            testTag = "tasks_list_actions",
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TaskSortMenu(state.selection) { expanded = false; onSelect(it) }
            if (list.effective == "manage" && list.personalUserId == null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                DropdownMenuItem(
                    text = { Text(GeneratedStrings.Tasks.projectSettings.text) },
                    onClick = { expanded = false; onEditProject(list) },
                    modifier = Modifier.testTag("tasks_project_settings"),
                )
            }
            if (list.spaceId != null && list.effective == "manage" && onListAccess != null) DropdownMenuItem(
                text = { Text(GeneratedStrings.Circle.listAccess.text) },
                onClick = { expanded = false; onListAccess(list.id) },
                modifier = Modifier.testTag("list_access"),
            )
        }
    }
}

@Composable
fun TaskViews(state: TasksState, onSelect: (TaskSelection) -> Unit) {
    val selection = state.selection
    val quickViews = listOf(TaskView.Open, TaskView.Today, TaskView.Done)
    val quickLabels = mapOf(
        TaskView.Today to GeneratedStrings.Tasks.QuickViews.today.text,
        TaskView.Done to GeneratedStrings.Tasks.States.done.text,
        TaskView.Open to GeneratedStrings.Tasks.QuickViews.open.text,
    )
    val otherView = selection.view.takeUnless { it in quickViews }
    var expanded by remember { mutableStateOf(false) }
    val choicesWidth = 244.dp * LocalDensity.current.fontScale
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            SegmentedChoice(
                options = quickViews,
                selected = selection.view.takeIf { it in quickViews },
                onSelect = { onSelect(selection.copy(view = it)) },
                label = { quickLabels.getValue(it) },
                optionTestTag = { "tasks_view_$it" },
                testTag = "tasks_views",
                modifier = Modifier.width(choicesWidth),
            )
        }
        Box {
            val label = otherView?.let(::taskViewLabel) ?: GeneratedStrings.Tasks.moreViews.text
            if (otherView != null) FilledTonalButton(
                onClick = { expanded = true }, modifier = Modifier.widthIn(max = 148.dp).testTag("tasks_more_views").semantics { selected = true },
            ) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                TaskControlIcon(Lucide.chevronDown)
            } else ActionIconButton(Lucide.ellipsis, label, onClick = { expanded = true },
                testTag = "tasks_more_views")
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                listOf(TaskView.Upcoming, TaskView.All, TaskView.Trash).forEach { view ->
                    DropdownMenuItem(
                        text = { Text(taskViewLabel(view)) },
                        onClick = { expanded = false; onSelect(selection.copy(view = view)) },
                        leadingIcon = { RadioButton(selected = selection.view == view, onClick = null) },
                        modifier = Modifier.testTag("tasks_view_$view").semantics { selected = selection.view == view },
                    )
                }
                if (selection.listId == null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TaskSortMenu(selection) { expanded = false; onSelect(it) }
                }
            }
        }
    }
}

@Composable
private fun TaskSortMenu(selection: TaskSelection, onSelect: (TaskSelection) -> Unit) {
    Text(GeneratedStrings.Tasks.sort.text, style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
    TaskSort.entries.filter { it != TaskSort.Manual || selection.listId != null }.forEach { sort ->
        DropdownMenuItem(
            text = { Text(taskSortLabel(sort)) },
            onClick = { onSelect(selection.copy(sort = sort)) },
            leadingIcon = { RadioButton(selected = selection.sort == sort, onClick = null) },
            modifier = Modifier.testTag("tasks_sort_$sort").semantics { selected = selection.sort == sort },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskFiltersSheet(state: TasksState, onDismiss: () -> Unit, onSelect: (TaskSelection) -> Unit) {
    val selection = state.selection
    val filters = selection.filters
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Spacing.xl).testTag("tasks_filters_sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            CardTitle(GeneratedStrings.Tasks.Filters.action.text)
            Text(GeneratedStrings.Tasks.Filters.combine.text, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column {
                TaskFilterCheck(filters.important, GeneratedStrings.Tasks.Filters.important.text, "tasks_filter_important") {
                    onSelect(selection.copy(filters = filters.copy(important = it)))
                }
                TaskFilterCheck(filters.overdue, GeneratedStrings.Tasks.Filters.overdue.text, "tasks_filter_overdue") {
                    onSelect(selection.copy(filters = filters.copy(overdue = it)))
                }
            }
            if (state.lists.data.orEmpty().any { it.id == selection.listId && it.spaceId != null }) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(GeneratedStrings.Tasks.Filters.assignee.text, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column {
                    listOf(null to GeneratedStrings.Tasks.Filters.Assignees.any.text, "me" to GeneratedStrings.Tasks.Filters.Assignees.me.text,
                        "unassigned" to GeneratedStrings.Tasks.Filters.Assignees.unassigned.text).forEach { (value, label) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                selected = filters.assignee == value, role = Role.RadioButton,
                                onClick = { onSelect(selection.copy(filters = filters.copy(assignee = value))) },
                            ).testTag("tasks_filter_assignee_${value ?: "any"}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                        ) {
                            RadioButton(selected = filters.assignee == value, onClick = null)
                            Text(label)
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(if (filters.completedScope == "all") GeneratedStrings.Tasks.Filters.completedAll.text
                else GeneratedStrings.Tasks.Filters.completedRecent.text, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(
                onClick = {
                    if (filters.completedScope == "all") onSelect(selection.copy(filters = filters.copy(completedScope = "recent")))
                    else { onSelect(wholeHistorySelection(selection)); onDismiss() }
                },
                modifier = Modifier.testTag("tasks_filter_history"),
            ) {
                Text(if (filters.completedScope == "all") GeneratedStrings.Tasks.Filters.recentOnly.text
                    else GeneratedStrings.Tasks.Filters.searchAllHistory.text)
            }
            if (filters.activeCount > 0) OutlinedButton(
                onClick = { onSelect(selection.copy(filters = TaskFilters())); onDismiss() },
                modifier = Modifier.testTag("tasks_filter_reset"),
            ) { Text(GeneratedStrings.Tasks.Filters.reset.text) }
        }
    }
}

@Composable
private fun TaskFilterCheck(checked: Boolean, label: String, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskFilterSummary(state: TasksState, onSelect: (TaskSelection) -> Unit) {
    val selection = state.selection
    val filters = selection.filters
    if (filters.activeCount == 0) return
    val project = state.lists.data.orEmpty().find { it.id == selection.listId }
    val board = selection.layout == TaskLayout.Board && project?.isProject == true
    val total = if (board) state.board.data?.total else state.page.data?.total
    val pending = if (board) state.board.loading else state.page.loading
    val chips = buildList {
        if (filters.q.isNotBlank()) add(TaskFilterSummaryChip("q", GeneratedStrings.Tasks.Filters.query(filters.q).text, filters.copy(q = "")))
        if (filters.important) add(TaskFilterSummaryChip("important", GeneratedStrings.Tasks.Filters.important.text, filters.copy(important = false)))
        if (filters.overdue) add(TaskFilterSummaryChip("overdue", GeneratedStrings.Tasks.Filters.overdue.text, filters.copy(overdue = false)))
        filters.assignee?.let {
            add(TaskFilterSummaryChip("assignee", if (it == "me") GeneratedStrings.Tasks.Filters.Assignees.me.text
                else GeneratedStrings.Tasks.Filters.Assignees.unassigned.text, filters.copy(assignee = null)))
        }
        if (filters.completedScope == "all") add(TaskFilterSummaryChip("completed_scope", GeneratedStrings.Tasks.Filters.allHistory.text,
            filters.copy(completedScope = "recent")))
    }
    val summaryLabel = GeneratedStrings.Tasks.Filters.active.text
    Column(Modifier.fillMaxWidth().testTag("tasks_filters_summary").semantics { contentDescription = summaryLabel },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            chips.forEach { chip ->
                val removeLabel = GeneratedStrings.Tasks.Filters.remove(chip.label).text
                InputChip(
                    selected = false,
                    onClick = { onSelect(selection.copy(filters = chip.filters)) },
                    label = { Text(chip.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = { TaskControlIcon(Lucide.x) },
                    modifier = Modifier.testTag("tasks_filter_remove_${chip.key}").semantics { contentDescription = removeLabel },
                )
            }
            TextButton(onClick = { onSelect(selection.copy(filters = TaskFilters())) },
                modifier = Modifier.testTag("tasks_filters_summary_reset")) { Text(GeneratedStrings.Tasks.Filters.reset.text) }
        }
        val result = if (pending || total == null) GeneratedStrings.Tasks.Filters.updating.text
            else GeneratedStrings.Tasks.Filters.results(total.toString()).text
        Text(result + (project?.let { " · " + GeneratedStrings.Tasks.Filters.projectScope(it.name).text } ?: ""),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (filters.narrowed && filters.completedScope == "recent") TextButton(
            onClick = { onSelect(wholeHistorySelection(selection)) },
            modifier = Modifier.testTag("tasks_filter_whole_history"),
        ) { Text(GeneratedStrings.Tasks.Filters.searchAllHistory.text) }
        if (!pending && total == 0 && filters.q.isBlank()) Text(if (project != null) GeneratedStrings.Tasks.Filters.noneInProject.text else GeneratedStrings.Tasks.Filters.none.text,
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class TaskFilterSummaryChip(val key: String, val label: String, val filters: TaskFilters)

private fun wholeHistorySelection(selection: TaskSelection) = selection.copy(
    filters = selection.filters.copy(completedScope = "all"),
    view = if (selection.layout == TaskLayout.List) TaskView.All else selection.view,
)

@Composable
private fun TaskControlIcon(drawable: ImageVector, modifier: Modifier = Modifier) {
    Icon(drawable, contentDescription = null, modifier = modifier.size(18.dp))
}

private fun taskViewLabel(view: TaskView): String = when (view) {
    TaskView.Today -> GeneratedStrings.Tasks.Views.today.text
    TaskView.Upcoming -> GeneratedStrings.Tasks.Views.upcoming.text
    TaskView.Open -> GeneratedStrings.Tasks.Views.open.text
    TaskView.Done -> GeneratedStrings.Tasks.Views.done.text
    TaskView.Trash -> GeneratedStrings.Tasks.Views.trash.text
    TaskView.All -> GeneratedStrings.Tasks.Views.all.text
}

private fun taskSortLabel(sort: TaskSort): String = when (sort) {
    TaskSort.Priority -> GeneratedStrings.Tasks.Sorts.priority.text
    TaskSort.Due -> GeneratedStrings.Tasks.Sorts.due.text
    TaskSort.Created -> GeneratedStrings.Tasks.Sorts.created.text
    TaskSort.Manual -> GeneratedStrings.Tasks.Sorts.manual.text
}
