package assistant.mobile.android

import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.design.ui.ActionIconButton
import assistant.mobile.design.ui.AppCardSurface
import assistant.mobile.design.ui.ProgressBar
import assistant.mobile.design.ui.Spacing
import assistant.mobile.core.SessionLease
import assistant.mobile.core.photos.ImageAcquisition
import assistant.mobile.core.photos.PhotoNormalizer
import assistant.mobile.core.photos.PrivateConversationImages
import assistant.mobile.core.tasks.*
import assistant.mobile.core.timers.TimersController
import assistant.mobile.design.R as DesignR
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

internal fun TasksState.forEditor(taskId: String?): TasksState? = takeIf {
    (task.data == null || task.data?.id == taskId) && (draft == null || draft?.taskId == taskId)
}

internal fun departingTaskState(live: TasksState?, rendered: TasksState?): TasksState? =
    if (live?.canRead == true && rendered?.namespace == live.namespace) rendered else live

/** Only form fields live in the journal draft; server task data remains the revision authority. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TaskDetailScreen(
    controller: TasksController,
    assistantController: TaskAssistantController,
    timersController: TimersController,
    lease: SessionLease,
    images: PrivateConversationImages,
    normalizer: PhotoNormalizer,
    acquisition: ImageAcquisition?,
    export: FileExportBridge,
    isCurrent: Boolean,
    taskId: String? = null,
    initialListId: String? = null,
    initialState: TaskState = TaskState.Todo,
    initialTab: String = "details",
    onOpenTask: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val observed by controller.state.collectAsStateWithLifecycle()
    val live = observed?.takeIf { it.namespace == lease.namespace }
    // closeTask saves the draft and clears shared state at commit. Keep the last
    // rendered editor only in this entry, until Navigation disposes the outgoing scene.
    var rendered by remember(lease, taskId) { mutableStateOf<TasksState?>(null) }
    val matching = live?.forEditor(taskId)
    val state = if (isCurrent) matching else departingTaskState(live, rendered)?.forEditor(taskId)
    SideEffect {
        if (live?.canRead != true) rendered = null
        else if (isCurrent && matching != null && (live.task.data != null || live.draft != null)) rendered = live
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(controller, lease, taskId, initialListId, initialState, isCurrent) {
        if (!isCurrent) return@LaunchedEffect
        controller.activate()
        val draft = controller.state.value?.draft
        if (draft != null && draft.taskId == taskId) return@LaunchedEffect
        if (draft != null) controller.closeTask()
        if (taskId != null) controller.openTask(taskId)
        else if (controller.state.value?.draft?.let { it.taskId == null } != true) {
            controller.beginCreate(initialListId)
            if (initialState != TaskState.Todo) controller.state.value?.draft?.let {
                controller.updateDraft(it.copy(fields = it.fields.copy(state = initialState)))
            }
        }
    }
    val task = state?.task?.data?.takeIf { it.id == taskId }
    val draft = state?.draft?.takeIf { it.taskId == taskId }
    val taskList = state?.lists?.data.orEmpty().find { it.id == (task?.listId ?: draft?.listId) }
    val taskKey = task?.id ?: taskId ?: "new"
    val fields = draft?.fields ?: task?.let(::fieldsOf) ?: TaskFields()
    val canWrite = state?.canWrite == true && (task?.let(controller::canWrite) ?:
        (state.lists.data.orEmpty().find { it.id == draft?.listId }?.writable ?: (draft?.listId == null)))
    val trashed = task?.deletedAt != null
    val editable = canWrite && draft != null && !trashed && !state.busy && state.pending.isEmpty()
    val dirty = draft != null && draft.fields != draft.base
    var waitingAsk by remember(taskKey) { mutableStateOf(false) }
    var waitingReason by remember(taskKey) { mutableStateOf(task?.waitingReason.orEmpty()) }
    val tabs = if (task == null) listOf("details") else if (trashed) listOf("details", "history")
        else listOf("details", "assistant", "discussion", "history")
    var selectedTab by rememberSaveable(taskId, initialListId, initialTab) { mutableStateOf(initialTab) }
    val tab = selectedTab.takeIf { it in tabs } ?: "details"
    var menu by remember(taskKey) { mutableStateOf(false) }
    var transfer by remember(taskKey) { mutableStateOf(false) }
    var destination by remember(taskKey) { mutableStateOf("") }
    var transferHistory by remember(taskKey) { mutableStateOf(false) }
    var imageGeneration by remember(taskKey) { mutableStateOf(0L) }
    var imageField by remember(taskKey) { mutableStateOf<String?>(null) }
    var photoUploading by remember(taskKey) { mutableStateOf(false) }
    var photoError by remember(taskKey) { mutableStateOf(false) }
    var preview by remember(taskKey) { mutableStateOf<String?>(null) }
    val neighbours = if (state?.selection?.layout == TaskLayout.Board) task?.let { state.board.data?.columns?.get(it.state)?.items }.orEmpty()
        else state?.page?.data?.items.orEmpty()
    val position = neighbours.indexOfFirst { it.id == task?.id }
    val previous = neighbours.getOrNull(position - 1).takeIf { position > 0 }
    val next = neighbours.getOrNull(position + 1).takeIf { position >= 0 }
    val detailScroll = rememberScrollState()
    val sectionScroll = androidx.compose.runtime.key(tab) { rememberScrollState() }
    val scroll = if (tab == "details") detailScroll else sectionScroll
    val focus = LocalFocusManager.current
    fun showSection(name: String) {
        focus.clearFocus()
        selectedTab = name
    }
    fun back() {
        if (tab == "details") onClose() else showSection("details")
    }
    BackHandler(enabled = isCurrent && tab != "details") { back() }
    val editing = tab == "details" && canWrite && !trashed && draft != null &&
        !state.conflict && (dirty || task == null)
    val canSubmit = editable && !photoUploading && fields.title.isNotBlank()
    val canNavigate = !dirty && state?.busy == false && !photoUploading
    val canAct = editable && !dirty && !photoUploading && !state.conflict
    var showDetails by rememberSaveable(taskKey) { mutableStateOf(false) }
    val titleFocus = remember(taskKey) { FocusRequester() }
    LaunchedEffect(taskKey, draft != null) {
        if (isCurrent && taskId == null && draft != null && fields.title.isBlank() && editable) titleFocus.requestFocus()
    }
    val destinations = state?.lists?.data.orEmpty().filter { it.id != task?.listId && it.writable }
    fun update(next: TaskFields) { draft?.let { controller.updateDraft(it.copy(fields = next)) } }
    fun save() { focus.clearFocus(); scope.launch {
        val receipt = controller.submitEdit()
        if (receipt != null && controller.state.value?.let { it.task.data == null && it.draft == null } == true) onClose()
    } }
    CompositionLocalProvider(LocalTaskActionScope provides scope) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("tasks_detail_" + taskKey)) {
            val toolbarTitle = when {
                tab == "history" -> stringResource(DesignR.string.tasks_tabs_history)
                tab == "discussion" -> stringResource(DesignR.string.tasks_tabs_discussion)
                tab == "assistant" -> stringResource(DesignR.string.tasks_tabs_assistant)
                taskId == null -> stringResource(DesignR.string.tasks_quick_add)
                taskList?.personalUserId != null -> stringResource(DesignR.string.tasks_places_personal)
                else -> taskList?.name ?: stringResource(DesignR.string.tasks_title)
            }
            TopAppBar(
                title = { Text(toolbarTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() }.testTag("screen_title")) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { ActionIconButton(DesignR.drawable.lucide_arrow_left, stringResource(DesignR.string.common_back),
                    onClick = ::back, testTag = "task_close") },
                actions = {
                    if (editing) {
                        ActionIconButton(DesignR.drawable.lucide_x, stringResource(DesignR.string.common_cancel),
                            onClick = { scope.launch { controller.dismissEdit(); if (task == null) onClose() } },
                            enabled = editable && !photoUploading, testTag = "task_discard")
                        FilledTonalButton(onClick = ::save, enabled = canSubmit,
                            modifier = Modifier.testTag("task_save").padding(end = Spacing.s)) {
                            Text(stringResource(if (task == null) DesignR.string.tasks_add else DesignR.string.tasks_save))
                        }
                    } else if (task != null && tab == "details") {
                        if (canWrite && trashed) ActionIconButton(DesignR.drawable.lucide_rotate_ccw_clock,
                            stringResource(DesignR.string.tasks_restore), onClick = { scope.launch { controller.transition(task, "task.restore") } },
                            enabled = !state.busy, testTag = "task_restore")
                        Box {
                            ActionIconButton(DesignR.drawable.lucide_ellipsis, stringResource(DesignR.string.tasks_more_actions),
                                onClick = { menu = true }, testTag = "task_more")
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text(stringResource(DesignR.string.tasks_tabs_history)) },
                                    onClick = { menu = false; showSection("history") }, modifier = Modifier.testTag("task_tab_history"))
                                if (previous != null) DropdownMenuItem(text = { Text(stringResource(DesignR.string.tasks_previous_task)) },
                                    enabled = canNavigate, onClick = { menu = false; onOpenTask(previous.id, tab) },
                                    modifier = Modifier.testTag("task_previous"))
                                if (next != null) DropdownMenuItem(text = { Text(stringResource(DesignR.string.tasks_next_task)) },
                                    enabled = canNavigate, onClick = { menu = false; onOpenTask(next.id, tab) },
                                    modifier = Modifier.testTag("task_next"))
                                if (canWrite && !trashed) {
                                    if (task.parentId != null) DropdownMenuItem(text = { Text(stringResource(DesignR.string.tasks_detach)) },
                                        enabled = canAct, onClick = { menu = false; scope.launch { controller.detachTask(task) } },
                                        modifier = Modifier.testTag("task_detach"))
                                    if (destinations.isNotEmpty()) DropdownMenuItem(
                                        text = { Text(stringResource(DesignR.string.tasks_move_to_project)) }, enabled = canAct,
                                        onClick = { menu = false; transfer = true }, modifier = Modifier.testTag("task_transfer"))
                                    DropdownMenuItem(text = { Text(stringResource(DesignR.string.tasks_to_trash), color = MaterialTheme.colorScheme.error) },
                                        enabled = canAct, onClick = { menu = false; scope.launch { controller.transition(task, "task.delete") } },
                                        modifier = Modifier.testTag("task_delete"))
                                }
                            }
                        }
                    }
                },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().imePadding().verticalScroll(scroll).padding(horizontal = Spacing.l)
                    .padding(bottom = 64.dp), verticalArrangement = Arrangement.spacedBy(Spacing.s)) content@{
                    if (state == null) StatusMessage(GeneratedStrings.State.loading, "tasks_loading_detail")
                    else {
                        TaskQueryStatus(state.task, "detail") { scope.launch { controller.refreshSelected() } }
                        state.error?.let { ErrorMessage(it, "task_error") }
                        TasksPending(state, controller, onChecked = {
                            if (controller.state.value?.let { it.task.data == null && it.draft == null } == true) onClose()
                        })
                        if (tab != "details" && task != null) Text(task.title, style = MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        when (tab) {
                            "assistant" -> task?.let { TaskAssistantSection(it.id, assistantController) }
                            "discussion" -> task?.let { TaskDiscussionSection(state, controller, lease) }
                            "history" -> task?.let { TaskHistorySection(state, controller) }
                            else -> {
                                if (state.conflict) TaskSection("task_conflict") {
                                    TaskHeading(stringResource(DesignR.string.tasks_conflict_title))
                                    Text(stringResource(DesignR.string.tasks_conflict_text))
                                    task?.let { TaskConflictComparison(draft, it, state) }
                                    Button(onClick = ::save, enabled = canSubmit,
                                        modifier = Modifier.fillMaxWidth().testTag("task_conflict_apply")) { Text(stringResource(DesignR.string.tasks_apply)) }
                                    OutlinedButton(onClick = { scope.launch { controller.dismissEdit() } }, enabled = !state.busy,
                                        modifier = Modifier.testTag("task_conflict_discard")) { Text(stringResource(DesignR.string.tasks_discard)) }
                                }
                                if (draft != null || task != null) {
                                    val done = fields.state == TaskState.Done
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        if (task != null && !trashed) Checkbox(
                                            checked = done, enabled = canAct,
                                            onCheckedChange = { checked -> scope.launch {
                                                controller.transition(task, if (checked) "task.complete" else "task.reopen")
                                            } },
                                            modifier = Modifier.testTag("task_toggle").semantics {
                                                contentDescription = fields.title
                                            })
                                        TaskText(fields.title, DesignR.string.tasks_name, "task_title",
                                            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold,
                                                textDecoration = if (done) TextDecoration.LineThrough else null),
                                            editable, Modifier.weight(1f).focusRequester(titleFocus),
                                            onChange = { update(fields.copy(title = it.take(300))) },
                                            onSubmit = { if (canSubmit && editing) save() else focus.clearFocus() },
                                            photo = {
                                                TaskImageButton("title", editable && !photoUploading && fields.titleImages.size < 4) {
                                                    imageGeneration = controller.draftGeneration; imageField = "title_images"
                                                }
                                            })
                                    }
                                    TaskFieldPhotos(task?.id, fields.titleImages, images, editable && !photoUploading,
                                        "title", { controller.removeImage(it, "title_images") }, { preview = it })
                                    if (photoUploading) {
                                        ProgressBar(modifier = Modifier.fillMaxWidth().testTag("task_photo_uploading"))
                                        Text(stringResource(DesignR.string.tasks_images_uploading))
                                    }
                                    if (photoError) Text(stringResource(DesignR.string.tasks_images_unavailable), color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.testTag("task_photo_error"))
                                    // A restored draft or a prefilled plan must expose its existing values.
                                    if (taskId == null && !showDetails &&
                                        fields.copy(title = "", titleImages = emptyList()) == TaskFields()) {
                                        TextButton(onClick = { showDetails = true }, modifier = Modifier.testTag("task_expand")) {
                                            Icon(painterResource(DesignR.drawable.lucide_chevron_down), null, Modifier.size(16.dp))
                                            Text(stringResource(DesignR.string.tasks_description), Modifier.padding(start = Spacing.xs))
                                        }
                                        return@content
                                    }
                                    val today = state.page.data?.today ?: state.board.data?.today ?: state.children.data?.today
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                                        if (trashed) Text(stringResource(DesignR.string.tasks_status_trash))
                                        else if (task != null) TaskMenuChoice(
                                            DesignR.drawable.lucide_clock_3, stringResource(DesignR.string.tasks_state),
                                            task.state.wire, canAct, "task_state",
                                            TaskState.entries.map { it.wire to taskStateLabel(it) },
                                        ) { wire ->
                                            val value = TaskState.fromWire(wire)
                                            if (value == TaskState.Waiting) {
                                                waitingReason = task.waitingReason.orEmpty()
                                                waitingAsk = true
                                            } else scope.launch { controller.setTaskState(task, value) }
                                        }
                                        TaskDateField(DesignR.string.tasks_due_on, fields.dueOn, today, editable, "task_due_on") {
                                            update(fields.copy(dueOn = it))
                                        }
                                        TaskMenuChoice(DesignR.drawable.lucide_circle_alert, stringResource(DesignR.string.tasks_priority),
                                            fields.priority.toString(), editable, "task_priority",
                                            (1..3).map { it.toString() to taskPriorityLabel(it) }) {
                                            update(fields.copy(priority = it.toInt()))
                                        }
                                    }
                                    if (fields.state == TaskState.Waiting) TaskText(fields.waitingReason,
                                        DesignR.string.tasks_waiting_reason, "task_waiting_reason", MaterialTheme.typography.bodyMedium,
                                        editable, Modifier.fillMaxWidth(), onChange = { update(fields.copy(waitingReason = it.take(2000))) })
                                    if (canWrite && !trashed || fields.description.isNotBlank() || fields.descriptionImages.isNotEmpty()) {
                                        TaskText(fields.description, DesignR.string.tasks_description, "task_description",
                                            MaterialTheme.typography.bodyMedium, editable, Modifier.fillMaxWidth(),
                                            onChange = { update(fields.copy(description = it.take(10000))) },
                                            photo = {
                                                TaskImageButton("description", editable && !photoUploading && fields.descriptionImages.size < 20) {
                                                    imageGeneration = controller.draftGeneration; imageField = "description_images"
                                                }
                                            })
                                    }
                                    TaskFieldPhotos(task?.id, fields.descriptionImages, images, editable && !photoUploading,
                                        "description", { controller.removeImage(it, "description_images") }, { preview = it })
                                    if (task != null && !trashed) {
                                        if (dirty) Text(stringResource(DesignR.string.tasks_save_before_state),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        task.parentId?.let { parent ->
                                            TextButton(onClick = { onOpenTask(parent, "details") }, enabled = canNavigate,
                                                modifier = Modifier.testTag("task_parent")) {
                                                Text(stringResource(DesignR.string.tasks_parent, task.parent?.title ?: stringResource(DesignR.string.tasks_detail)))
                                            }
                                            if (!done && task.parent?.deletedAt != null) Text(stringResource(DesignR.string.tasks_parent_deleted))
                                            else if (!done && task.parent?.state == TaskState.Done) Text(stringResource(DesignR.string.tasks_parent_completed))
                                        }
                                        TaskStepsSection(state, controller, task, canAct, canNavigate, images) { id, discussion ->
                                            onOpenTask(id, if (discussion) "discussion" else "details")
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    if (taskList?.spaceId != null) {
                                        TaskQueryStatus(state.members, "members") { scope.launch { controller.refreshSelected() } }
                                        TaskOptionPicker(stringResource(DesignR.string.circle_assignee), fields.assignedTo,
                                            listOf("" to stringResource(DesignR.string.circle_no_assignee)) + state.members.data.orEmpty().map { it.userId to it.name },
                                            editable, "task_assignee") { update(fields.copy(assignedTo = it)) }
                                    }
                                    TaskDateField(DesignR.string.tasks_planned_on, fields.plannedOn, today, editable, "task_planned_on") {
                                        update(fields.copy(plannedOn = it))
                                    }
                                    if (fields.plannedOn.isNotBlank() && fields.dueOn.isNotBlank() && fields.plannedOn > fields.dueOn)
                                        Text(stringResource(DesignR.string.tasks_planned_after_due), color = MaterialTheme.colorScheme.error)
                                    if (trashed) Text(stringResource(DesignR.string.tasks_trash_hint))
                                    if (task != null) {
                                        TaskRemindersSection(task, timersController, lease)
                                        if (!trashed) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                                            FilledTonalButton(onClick = { showSection("discussion") },
                                                modifier = Modifier.testTag("task_tab_discussion")) {
                                                Icon(painterResource(DesignR.drawable.lucide_message_circle), null, Modifier.size(16.dp))
                                                val count = task.discussion?.total ?: 0
                                                Text(stringResource(DesignR.string.tasks_tabs_discussion) + if (count > 0) " · $count" else "",
                                                    modifier = Modifier.padding(start = Spacing.xs))
                                            }
                                            FilledTonalButton(onClick = { showSection("assistant") },
                                                modifier = Modifier.testTag("task_tab_assistant")) {
                                                Text(stringResource(DesignR.string.nav_assistant))
                                            }
                                        }
                                        task.updatedAt?.let { Text(stringResource(DesignR.string.tasks_updated, taskTimestamp(it,
                                            state.page.data?.timezone ?: state.board.data?.timezone ?: "UTC")),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    }
                                }
                            }
                        }
                    }
                }
                if (state?.busy == true) ProgressBar(modifier = Modifier.fillMaxWidth().testTag("task_busy"))
                TaskUndoSnackbar(state, controller, lease, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(Spacing.l))
            }
        }
        state?.let { TaskCompletionPrompt(it, controller) { id -> onOpenTask(id, tab) } }
    }
    if (transfer && task != null) AlertDialog(onDismissRequest = { transfer = false },
        title = { Text(stringResource(DesignR.string.tasks_move_to_project)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            TaskOptionPicker(stringResource(DesignR.string.tasks_project), destination,
                listOf("" to stringResource(DesignR.string.tasks_choose_project)) + destinations.map { it.id to it.name },
                editable && !dirty, "task_destination") { destination = it }
            TaskCheck(transferHistory, DesignR.string.tasks_move_history_warning, "task_transfer_history") { transferHistory = it }
        } },
        confirmButton = { OutlinedButton(onClick = { scope.launch {
            if (controller.moveTask(task, destination) != null) transfer = false
        } }, enabled = editable && !dirty && destination.isNotBlank() && transferHistory,
            modifier = Modifier.testTag("task_transfer_save")) { Text(stringResource(DesignR.string.tasks_move_to_project)) } },
        dismissButton = { TextButton(onClick = { transfer = false }) { Text(stringResource(DesignR.string.common_cancel)) } })
    if (waitingAsk && task != null) AlertDialog(onDismissRequest = { waitingAsk = false },
        title = { Text(stringResource(DesignR.string.tasks_board_waiting_title)) }, text = {
            OutlinedTextField(value = waitingReason, onValueChange = { waitingReason = it.take(2000) },
                label = { Text(stringResource(DesignR.string.tasks_waiting_reason)) }, modifier = Modifier.testTag("task_waiting_dialog_reason"))
        }, confirmButton = { TextButton(onClick = { waitingAsk = false; scope.launch { controller.setTaskState(task, TaskState.Waiting, waitingReason) } },
            modifier = Modifier.heightIn(min = 48.dp).testTag("task_waiting_dialog_save")) { Text(stringResource(DesignR.string.tasks_board_move_waiting)) } },
        dismissButton = { TextButton(onClick = { waitingAsk = false }) { Text(stringResource(DesignR.string.common_cancel)) } })
    if (imageField != null) {
        val capturedField = imageField!!
        val capturedGeneration = imageGeneration
        PhotoAcquisitionSheet(acquisition = acquisition, onDismiss = { imageField = null }, onChosen = { source ->
            imageField = null
            scope.launch {
                photoUploading = true; photoError = false
                try {
                    val photo = normalizer.normalize(source)
                    val id = images.upload(photo, lease) { _, _ -> }
                    // A late picker from a closed or different task has no authority over its draft.
                    if (controller.draftGeneration == capturedGeneration && controller.state.value?.draft != null) {
                        controller.appendImage(TaskImage(id, photo.width, photo.height), capturedField)
                    }
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled
                } catch (_: Exception) { photoError = true
                } finally { photoUploading = false }
            }
        })
    }
    if (preview != null) TaskPhotoViewer(task?.id, preview!!, images, export) { preview = null }
}

@Composable
private fun TaskText(value: String, label: Int, tag: String, style: TextStyle, enabled: Boolean,
    modifier: Modifier, onChange: (String) -> Unit, onSubmit: (() -> Unit)? = null,
    photo: (@Composable () -> Unit)? = null) {
    val hint = stringResource(label)
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    BasicTextField(value, onValueChange = onChange, readOnly = !enabled,
        textStyle = style.copy(color = colors.onSurface), cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = if (onSubmit != null) ImeAction.Done else ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }),
        modifier = modifier.testTag(tag).onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = hint },
        decorationBox = { field ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(hint, style = style, color = colors.onSurfaceVariant)
                    field()
                }
                if (focused && enabled) photo?.invoke()
            }
        })
}

@Composable
private fun TaskMenuChoice(icon: Int, label: String, value: String, enabled: Boolean, tag: String,
    options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.heightIn(min = 48.dp).testTag(tag).clickable(enabled = enabled) { open = true }
            .semantics { contentDescription = label }.padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            val ink = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            Icon(painterResource(icon), null, Modifier.size(16.dp), tint = ink)
            Text(options.first { it.first == value }.second, style = MaterialTheme.typography.labelLarge, color = ink)
            if (enabled) Icon(painterResource(DesignR.drawable.lucide_chevron_down), null, Modifier.size(14.dp), tint = ink)
        }
        DropdownMenu(expanded = open && enabled, onDismissRequest = { open = false }) {
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, enabled = id != value,
                    onClick = { open = false; onSelect(id) }, modifier = Modifier.testTag("${tag}_$id"))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskStepsSection(state: TasksState, controller: TasksController, task: Task, enabled: Boolean,
    canNavigate: Boolean, images: PrivateConversationImages, onOpen: (String, Boolean) -> Unit) {
    val writable = controller.canWrite(task)
    val scope = LocalTaskActionScope.current
    var adding by rememberSaveable(task.id) { mutableStateOf<String?>(null) }
    var step by rememberSaveable(task.id) { mutableStateOf("") }
    var child by rememberSaveable(task.id) { mutableStateOf("") }
    if (task.checklist.isNotEmpty()) {
        val done = task.checklist.count { it.done }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(DesignR.string.tasks_checklist), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(DesignR.string.tasks_project_progress_short, done.toString(), task.checklist.size.toString()),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppCardSurface(Modifier.fillMaxWidth()) {
            ProgressBar(progress = { done.toFloat() / task.checklist.size }, modifier = Modifier.fillMaxWidth())
            task.checklist.forEach { item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = item.done, onCheckedChange = { checked ->
                        scope.launch { controller.toggleStep(task, item.id, checked) }
                    }, enabled = enabled, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("task_step_${item.id}").semantics { contentDescription = item.text })
                    Text(item.text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null)
                    if (writable) ActionIconButton(DesignR.drawable.lucide_x, stringResource(DesignR.string.tasks_remove_step),
                        enabled = enabled,
                        onClick = { scope.launch { controller.removeStep(task, item.id) } }, testTag = "task_remove_step_${item.id}")
                }
            }
        }
    }
    if (task.parentId == null) {
        TaskQueryStatus(state.children, "children") { scope.launch { controller.refreshSelected() } }
        val children = state.children.data?.items.orEmpty()
        if (children.isNotEmpty()) {
            Text(stringResource(DesignR.string.tasks_subtasks), style = MaterialTheme.typography.labelLarge)
            AppCardSurface(Modifier.fillMaxWidth()) {
                children.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TaskRow(item, state.copy(canWrite = controller.canWrite(item), busy = !enabled),
                        canNavigate = canNavigate, onOpen = { onOpen(item.id, false) },
                        onDiscussion = { onOpen(item.id, true) },
                        onToggle = { scope.launch { controller.transition(item, if (item.state == TaskState.Done) "task.reopen" else "task.complete") } },
                        today = state.children.data?.today, images = images)
                }
            }
        }
        if (state.children.data?.nextCursor != null) OutlinedButton(onClick = { scope.launch { controller.loadMoreChildren() } },
            enabled = !state.children.loading, modifier = Modifier.heightIn(min = 48.dp).testTag("task_subtasks_more")) {
            Text(stringResource(DesignR.string.tasks_more))
        }
    }
    if (writable && adding == null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            TextButton(enabled = enabled, onClick = { adding = "step" }) {
                Icon(painterResource(DesignR.drawable.lucide_plus), null, Modifier.size(16.dp))
                Text(stringResource(DesignR.string.tasks_new_step))
            }
            if (task.parentId == null && task.status != "done") TextButton(enabled = enabled, onClick = { adding = "subtask" }) {
                Icon(painterResource(DesignR.drawable.lucide_plus), null, Modifier.size(16.dp))
                Text(stringResource(DesignR.string.tasks_subtask))
            }
        }
    } else if (adding != null) {
        val isStep = adding == "step"
        val value = if (isStep) step else child
        val requester = remember { FocusRequester() }
        fun submit() {
            if (value.isBlank() || !enabled) return
            scope.launch {
                val result = if (isStep) controller.addStep(task, value.trim()) else controller.createSubtask(task, value.trim())
                if (result != null) {
                    if (isStep) step = "" else child = ""
                    adding = null
                }
            }
        }
        LaunchedEffect(adding) { requester.requestFocus() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TaskText(value, if (isStep) DesignR.string.tasks_new_step else DesignR.string.tasks_new_subtask,
                if (isStep) "task_new_step" else "task_new_subtask", MaterialTheme.typography.bodyMedium,
                enabled, Modifier.weight(1f).focusRequester(requester),
                onChange = { if (isStep) step = it.take(1000) else child = it.take(300) }, onSubmit = ::submit)
            ActionIconButton(DesignR.drawable.lucide_check, stringResource(DesignR.string.tasks_add),
                onClick = ::submit, enabled = value.isNotBlank() && enabled,
                testTag = if (isStep) "task_add_step" else "task_add_subtask")
            ActionIconButton(DesignR.drawable.lucide_x, stringResource(DesignR.string.common_cancel),
                onClick = { adding = null }, enabled = !state.busy)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskOptionPicker(label: String, value: String, choices: List<Pair<String, String>>, enabled: Boolean,
    tag: String, onSelect: (String) -> Unit) {
    var open by remember(tag) { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open && enabled, onExpandedChange = { if (enabled) open = it }) {
        OutlinedTextField(value = choices.find { it.first == value }?.second.orEmpty(), onValueChange = {},
            readOnly = true, enabled = enabled, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open && enabled) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled).testTag(tag))
        ExposedDropdownMenu(expanded = open && enabled, onDismissRequest = { open = false }) {
            choices.forEach { (id, name) -> DropdownMenuItem(text = { Text(name) },
                onClick = { onSelect(id); open = false }, modifier = Modifier.testTag(tag + "_" + id)) }
        }
    }
}

@Composable
private fun TaskDateField(label: Int, value: String, today: String?, enabled: Boolean, tag: String, onChange: (String) -> Unit) {
    var open by rememberSaveable(tag) { mutableStateOf(false) }
    val caption = stringResource(label)
    val resources = LocalContext.current.resources
    val day = when {
        value.isBlank() -> caption
        today == null -> taskDayLabel(value)
        else -> taskMetaDayLabel(value, today) { id, _ -> resources.getString(id) }
    }
    val ink = when {
        label == DesignR.string.tasks_due_on && today != null && value.isNotBlank() && value < today -> MaterialTheme.colorScheme.error
        enabled -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(Modifier.heightIn(min = 48.dp).testTag(tag).clickable(enabled = enabled) { open = true }
        .padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(painterResource(DesignR.drawable.lucide_calendar_days), caption, Modifier.size(16.dp), tint = ink)
        Text(if (value.isNotBlank() && label == DesignR.string.tasks_planned_on) stringResource(DesignR.string.tasks_planned, day)
            else day, style = MaterialTheme.typography.labelLarge, color = ink)
    }
    if (open && enabled) TaskDateDialog(value, { open = false }, onChange)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TaskDateDialog(value: String, dismiss: () -> Unit, onChange: (String) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = runCatching {
        LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }.getOrNull())
    DatePickerDialog(onDismissRequest = dismiss, confirmButton = {
        TextButton(enabled = picker.selectedDateMillis != null, onClick = {
            picker.selectedDateMillis?.let {
                onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString())
            }
            dismiss()
        }) { Text(stringResource(DesignR.string.common_save)) }
    }, dismissButton = {
        Row {
            if (value.isNotBlank()) TextButton(onClick = { onChange(""); dismiss() }) { Text(stringResource(DesignR.string.tasks_no_date)) }
            TextButton(onClick = dismiss) { Text(stringResource(DesignR.string.common_cancel)) }
        }
    }) { DatePicker(picker) }
}

@Composable
private fun TaskConflictComparison(draft: TaskEditDraft?, task: Task, state: TasksState) {
    if (draft == null) return
    val latest = fieldsOf(task)
    val fields = draft.fields
    val base = draft.base
    val changed = buildList {
        if (fields.title != base.title) add(Triple(DesignR.string.tasks_name, latest.title, fields.title))
        if (fields.description != base.description) add(Triple(DesignR.string.tasks_description, latest.description, fields.description))
        if (fields.plannedOn != base.plannedOn) add(Triple(DesignR.string.tasks_planned_on, latest.plannedOn, fields.plannedOn))
        if (fields.dueOn != base.dueOn) add(Triple(DesignR.string.tasks_due_on, latest.dueOn, fields.dueOn))
        if (fields.waitingReason != base.waitingReason) add(Triple(DesignR.string.tasks_waiting_reason, latest.waitingReason, fields.waitingReason))
    }
    changed.forEach { (label, server, yours) ->
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        Text(stringResource(DesignR.string.tasks_on_server) + ": " + server.ifBlank { "—" })
        Text(stringResource(DesignR.string.tasks_yours) + ": " + yours.ifBlank { "—" })
    }
    if (fields.state != base.state) {
        Text(stringResource(DesignR.string.tasks_state))
        Text(stringResource(DesignR.string.tasks_on_server) + ": " + taskStateLabel(latest.state))
        Text(stringResource(DesignR.string.tasks_yours) + ": " + taskStateLabel(fields.state))
    }
    if (fields.priority != base.priority) {
        Text(stringResource(DesignR.string.tasks_priority))
        Text(stringResource(DesignR.string.tasks_on_server) + ": " + taskPriorityLabel(latest.priority))
        Text(stringResource(DesignR.string.tasks_yours) + ": " + taskPriorityLabel(fields.priority))
    }
    if (fields.assignedTo != base.assignedTo) {
        fun name(id: String) = state.members.data.orEmpty().find { it.userId == id }?.name
        Text(stringResource(DesignR.string.circle_assignee))
        Text(stringResource(DesignR.string.tasks_on_server) + ": " + (name(latest.assignedTo) ?: stringResource(DesignR.string.circle_no_assignee)))
        Text(stringResource(DesignR.string.tasks_yours) + ": " + (name(fields.assignedTo) ?: stringResource(DesignR.string.circle_no_assignee)))
    }
    if (fields.titleImages != base.titleImages || fields.descriptionImages != base.descriptionImages) {
        Text(stringResource(DesignR.string.tasks_on_server) + ": " + (latest.titleImages.size + latest.descriptionImages.size))
        Text(stringResource(DesignR.string.tasks_yours) + ": " + (fields.titleImages.size + fields.descriptionImages.size))
    }
}

@Composable
private fun taskPriorityLabel(priority: Int) = stringResource(when (priority) {
    1 -> DesignR.string.tasks_priorities_1
    3 -> DesignR.string.tasks_priorities_3
    else -> DesignR.string.tasks_priorities_2
})

@Composable
internal fun TaskCompletionPrompt(state: TasksState, controller: TasksController, onOpenTask: (String) -> Unit) {
    val completion = state.completion ?: return
    val scope = LocalTaskActionScope.current
    AlertDialog(onDismissRequest = controller::cancelCompletion,
        title = { Text(stringResource(DesignR.string.tasks_completion_title)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(when (completion.reason) {
                "open_subtasks" -> stringResource(DesignR.string.tasks_completion_open_subtasks, completion.openSubtasks.toString())
                "incomplete_checklist" -> stringResource(DesignR.string.tasks_completion_incomplete_checklist, completion.incompleteChecklist.toString())
                else -> stringResource(DesignR.string.tasks_completion_parent_closed)
            })
            if (completion.reason == "incomplete_checklist" && !completion.canConfirm) Text(stringResource(DesignR.string.tasks_completion_changed))
        } }, confirmButton = {
            TextButton(onClick = {
                if (completion.canConfirm) scope.launch { controller.confirmCompletion() }
                else onOpenTask(completion.parentId ?: completion.taskId)
            }, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp).testTag("task_completion_confirm")) {
                Text(stringResource(if (completion.canConfirm) DesignR.string.tasks_completion_confirm else DesignR.string.tasks_completion_inspect))
            }
        }, dismissButton = { TextButton(onClick = controller::cancelCompletion, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(DesignR.string.tasks_completion_return))
        } }, modifier = Modifier.testTag("task_completion"))
}

internal fun taskDayLabel(day: String): String = runCatching {
    LocalDate.parse(day).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru-RU")))
}.getOrDefault(day)
internal fun taskTimestamp(stamp: String, zone: String): String = runCatching {
    Instant.parse(stamp).atZone(ZoneId.of(zone)).format(DateTimeFormatter.ofPattern("d MMMM yyyy HH:mm", Locale.forLanguageTag("ru-RU")))
}.getOrDefault(stamp)
