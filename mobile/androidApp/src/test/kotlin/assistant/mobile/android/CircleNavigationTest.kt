package assistant.mobile.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CircleNavigationTest {
    @Test
    fun navigationChoosesMotionFromBothScenes() {
        val root = Destination.Section(FamilyScreen.Today).sceneMotion()
        val tasks = Destination.Section(FamilyScreen.Tasks).sceneMotion()
        val detail = Destination.Detail(FamilyDetail.Task, "sample").sceneMotion()
        assertEquals(SceneMotion.Detail, Destination.Section(FamilyScreen.Settings).sceneMotion())
        assertEquals(SceneMotion.Tab, transitionMotion(root, tasks, back = false))
        assertEquals(SceneMotion.Tab, transitionMotion(tasks, root, back = true))
        assertEquals(SceneMotion.Detail, transitionMotion(tasks, detail, back = false))
        assertEquals(SceneMotion.Detail, transitionMotion(detail, tasks, back = true))
        listOf(Destination.Section(FamilyScreen.Assistant), Destination.AssistantEntry(),
            Destination.Detail(FamilyDetail.AssistantMessage, "sample")).forEach { chat ->
            assertTrue(chat.isTopLevel())
            assertTrue(chat.hasTabBar())
            assertEquals(FamilyScreen.Assistant, chat.primarySection())
            assertEquals(SceneMotion.Tab, transitionMotion(tasks, chat.sceneMotion(), back = false))
            assertEquals(SceneMotion.Tab, transitionMotion(chat.sceneMotion(), root, back = true))
            assertEquals(SceneMotion.Detail, transitionMotion(chat.sceneMotion(), detail, back = false))
        }
    }

    @Test
    fun invalidOrOutOfScopeRoutesAreRejected() {
        listOf("", ".", "..", "a/b", "a\\b", "a?b", "a#b", "a\nb", "x".repeat(129)).forEach {
            assertNull(circleDestination(listOf("circle", "chat", it)))
            assertNull(circleDestination(listOf("circle", "spaces", it, "members")))
            assertNull(circleDestination(listOf("circle", "spaces", it, "challenges")))
            assertNull(circleDestination(listOf("circle", "challenges", it)))
            assertNull(sharedProjectionDestination(it, null))
        }
        listOf(listOf("circle", "shared", "extra"), listOf("circle", "challenges"),
            listOf("circle", "spaces", "one", "challenges", "extra"), listOf("circle", "chat", "one", "extra"),
            listOf("community", "extra")).forEach { assertNull(circleDestination(it)) }
    }
}
