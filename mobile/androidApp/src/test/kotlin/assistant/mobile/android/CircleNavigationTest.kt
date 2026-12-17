package assistant.mobile.android

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import assistant.mobile.ui.Destination
import assistant.mobile.ui.FamilyDetail
import assistant.mobile.ui.FamilyScreen
import assistant.mobile.ui.NavigationController
import assistant.mobile.ui.NavigationState
import assistant.mobile.ui.SceneMotion
import assistant.mobile.ui.circleDestination
import assistant.mobile.ui.availableTo
import assistant.mobile.ui.isTopLevel
import assistant.mobile.ui.primaryNavigation
import assistant.mobile.ui.primarySection
import assistant.mobile.ui.sceneMotion
import assistant.mobile.ui.transitionMotion

class CircleNavigationTest {
    @Test
    fun tabHistoryPreservesEditorsAndExternalRoutesChooseTheirOwner() {
        var closed = 0
        val state = NavigationState(
            primaryNavigation.associate { it.screen to NavBackStack<NavKey>(Destination.Section(it.screen)) },
            mutableStateOf(FamilyScreen.Today),
        )
        val nav = NavigationController(state, { closed++ })
        val task = Destination.Detail(FamilyDetail.Task, "sample")
        val stats = Destination.Section(FamilyScreen.FoodStats)
        nav.push(task)
        nav.push(task)
        assertEquals(2, state.stack.size)
        nav.pop()
        assertEquals(Destination.Section(FamilyScreen.Today), nav.current)
        nav.openExternal(stats)
        assertEquals(4, state.stack.size)
        assertTrue(!stats.availableTo(listOf("personal.read")))
        assertTrue(!Destination.FoodDay(openAdd = true).availableTo(listOf("nutrition.read")))
        assertTrue(Destination.Section(FamilyScreen.Health).availableTo(listOf("activity.read")))
        assertTrue(!Destination.Section(FamilyScreen.Sources).availableTo(listOf("nutrition.read")))
        nav.openExternal(task)
        nav.openExternal(task)
        assertEquals(FamilyScreen.Tasks, nav.tab)
        assertEquals(2, state.stack.size)
        nav.openExternal(Destination.Detail(FamilyDetail.AssistantMessage, "message"))
        assertEquals(FamilyScreen.Assistant, nav.tab)
        assertEquals(1, state.stack.size)
        nav.selectTab(FamilyScreen.Today)
        assertEquals(stats, nav.current)
        nav.selectTab(FamilyScreen.Tasks)
        assertEquals(task, nav.current)
        assertEquals(1, closed)
        nav.selectTab(FamilyScreen.Tasks)
        assertEquals(2, closed)
        assertEquals(Destination.Section(FamilyScreen.Tasks), nav.current)
        nav.selectTab(FamilyScreen.Tasks)
        assertTrue(nav.wantsScroll(FamilyScreen.Tasks, nav.current))
        nav.consumeScroll()
        nav.pop()
        assertEquals(Destination.Section(FamilyScreen.Today), nav.current)
        val create = Destination.TaskNew()
        nav.push(create)
        nav.selectTab(FamilyScreen.Tasks)
        nav.push(Destination.TaskNew("other"))
        assertEquals(FamilyScreen.Today, nav.tab)
        assertEquals(create, nav.current)
    }

    @Test
    fun savedFoodTabResumesBelowHealthWithoutReplayingAdd() {
        val state = NavigationState(
            primaryNavigation.associate { it.screen to NavBackStack<NavKey>(Destination.Section(it.screen)) },
            mutableStateOf(FamilyScreen.Food),
        )
        assertEquals(FamilyScreen.Today, state.tab)
        assertEquals(Destination.FoodDay(), state.current)
        val nav = NavigationController(state, {})
        nav.pop()
        assertEquals(Destination.Section(FamilyScreen.Health), nav.current)
        assertEquals(SceneMotion.Detail, nav.current.sceneMotion())
    }

    @Test
    fun navigationChoosesMotionFromBothScenes() {
        val root = Destination.Section(FamilyScreen.Today).sceneMotion()
        val tasks = Destination.Section(FamilyScreen.Tasks).sceneMotion()
        val detail = Destination.Detail(FamilyDetail.Task, "sample").sceneMotion()
        assertEquals(SceneMotion.Detail, Destination.Section(FamilyScreen.Settings).sceneMotion())
        assertEquals(SceneMotion.Tab, transitionMotion(root, tasks, back = false))
        assertEquals(SceneMotion.Tab, transitionMotion(tasks, root, back = true))
        assertEquals(SceneMotion.Detail, transitionMotion(tasks, detail, back = false))
        assertEquals(SceneMotion.Tab, transitionMotion(tasks, detail, back = false, switchingTabs = true))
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
