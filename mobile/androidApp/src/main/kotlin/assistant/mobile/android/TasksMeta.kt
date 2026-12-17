package assistant.mobile.android

import assistant.mobile.core.tasks.Task
import assistant.mobile.core.tasks.TaskSelection
import assistant.mobile.core.tasks.TaskSort
import assistant.mobile.core.tasks.TaskView
import assistant.mobile.design.R as DesignR

private val groupedViews = setOf(TaskView.Open, TaskView.Today, TaskView.Upcoming)

// The server places undated tasks last. Keep the cursor order, including at page boundaries.
internal fun taskGroup(selection: TaskSelection, task: Task, today: String): Int? {
    if (selection.sort != TaskSort.Due || selection.view !in groupedViews) return null
    val due = task.dueOn ?: return DesignR.string.tasks_no_date
    return when {
        due < today -> DesignR.string.tasks_filters_overdue
        due == today -> DesignR.string.day_today
        else -> DesignR.string.tasks_views_upcoming
    }
}
