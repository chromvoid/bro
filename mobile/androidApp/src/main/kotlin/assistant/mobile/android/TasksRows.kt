package assistant.mobile.android

import androidx.compose.runtime.Composable
import assistant.mobile.core.photos.PrivateConversationImages
import assistant.mobile.core.tasks.Task
import assistant.mobile.core.tasks.TasksState
import java.time.LocalDate

@Composable
internal fun TaskRow(
    task: Task,
    state: TasksState,
    onOpen: () -> Unit,
    onToggle: () -> Unit = {},
    onMove: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onDiscussion: (() -> Unit)? = null,
    onDeadline: (() -> Unit)? = null,
    today: String? = null,
    board: Boolean = false,
    canNavigate: Boolean = true,
    images: PrivateConversationImages? = null,
) {
    val referenceDay = today ?: (if (board) state.board.data?.today else state.page.data?.today)
        ?: state.children.data?.today ?: LocalDate.now().toString()
    assistant.mobile.ui.TaskRow(
        task, state, onOpen, onToggle, onMove, onMoveUp, onDiscussion, onDeadline,
        referenceDay, board, canNavigate,
        photo = if (images == null) null else { id, modifier ->
            TaskPrivatePhoto(task.id, id, images, onOpen, modifier, enabled = canNavigate)
        },
    )
}
