package assistant.mobile.core.tasks

import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.relativeDayLabel
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

fun taskStateLabel(state: TaskState): String = when (state) {
    TaskState.Todo -> GeneratedStrings.Tasks.States.todo.text
    TaskState.InProgress -> GeneratedStrings.Tasks.States.in_progress.text
    TaskState.Waiting -> GeneratedStrings.Tasks.States.waiting.text
    TaskState.Done -> GeneratedStrings.Tasks.States.done.text
}

enum class TaskMetaTone { Neutral, Warning, Destructive }

data class TaskMetaPart(
    val text: String,
    val tone: TaskMetaTone = TaskMetaTone.Neutral,
    val calendar: Boolean = false,
)

fun taskMeta(
    task: Task,
    today: String,
    selection: TaskSelection,
    lists: List<TaskList>,
    showDeadline: Boolean = true,
): List<TaskMetaPart> = buildList {
    if (task.state == TaskState.InProgress || task.state == TaskState.Waiting) {
        add(TaskMetaPart(taskStateLabel(task.state)))
    }
    if (selection.listId == null && selection.scope != TaskScope.Personal) {
        lists.find { it.id == task.listId }?.let { list ->
            add(TaskMetaPart(if (list.personalUserId != null) GeneratedStrings.Tasks.Places.personal.text else list.name))
        }
    }
    addAll(taskProgress(task))
    if (task.parentId != null) {
        add(TaskMetaPart(task.parent?.let { GeneratedStrings.Tasks.parent(it.title).text }
            ?: GeneratedStrings.Tasks.subtask.text))
    }
    if (task.priority == 1) add(TaskMetaPart(GeneratedStrings.Tasks.Priorities.item1.text))
    addAll(taskMetaDates(task, today, showDeadline))
}

fun taskProgress(task: Task): List<TaskMetaPart> = buildList {
    if (task.checklist.isNotEmpty()) {
        val done = task.checklist.count { it.done }
        add(TaskMetaPart("${GeneratedStrings.Tasks.checklist.text} $done/${task.checklist.size}"))
    }
    task.subtasks?.takeIf { it.total > 0 }?.let {
        add(TaskMetaPart("${GeneratedStrings.Tasks.subtasks.text} ${it.done}/${it.total}"))
    }
}

fun taskMetaDates(task: Task, today: String, showDeadline: Boolean = true): List<TaskMetaPart> {
    if (task.status == "done") return emptyList()
    val current = LocalDate.parse(today)
    return buildList {
        task.plannedOn?.let { day ->
            val tone = if (LocalDate.parse(day) < current) TaskMetaTone.Warning else TaskMetaTone.Neutral
            add(TaskMetaPart(GeneratedStrings.Tasks.planned(taskMetaDayLabel(day, today)).text, tone,
                calendar = tone == TaskMetaTone.Warning))
        }
        if (showDeadline) task.dueOn?.let { day ->
            val date = LocalDate.parse(day)
            val overdue = task.overdue || date < current
            val tone = when {
                overdue -> TaskMetaTone.Destructive
                date <= current.plus(3, DateTimeUnit.DAY) -> TaskMetaTone.Warning
                else -> TaskMetaTone.Neutral
            }
            val caption = taskMetaDayLabel(day, today)
            val label = if (overdue) GeneratedStrings.Tasks.overdue(caption) else GeneratedStrings.Tasks.due(caption)
            add(TaskMetaPart(label.text, tone,
                calendar = tone == TaskMetaTone.Warning))
        }
    }
}

fun taskMetaDayLabel(day: String, today: String): String = relativeDayLabel(day, today, short = true)
