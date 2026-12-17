package assistant.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay

class NavigationState(
    val stacks: Map<FamilyScreen, NavBackStack<NavKey>>,
    selected: MutableState<FamilyScreen>,
) {
    var tab by selected
    init {
        // A saved pre-upgrade selection may still refer to the removed Food root.
        if (tab == FamilyScreen.Food && tab !in stacks) {
            tab = FamilyScreen.Today
            val home = stacks.getValue(tab)
            if (home.last() != Destination.Section(FamilyScreen.Health)) home.add(Destination.Section(FamilyScreen.Health))
            home.add(Destination.FoodDay())
        }
    }
    val stack get() = stacks.getValue(tab)
    val current get() = stack.last() as Destination

    @Composable
    internal fun entries(provider: (FamilyScreen, Destination) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
        // Keep each decorator alive when its tab leaves the display, including on predictive back.
        val visible = mutableListOf<NavEntry<NavKey>>()
        for ((owner, history) in stacks) key(owner) {
            val entries = rememberDecoratedNavEntries(
                backStack = history,
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                entryProvider = { provider(owner, it as Destination) },
            )
            if (owner == tab) visible.addAll(entries)
            else if (owner == FamilyScreen.Today) visible.add(entries.first())
        }
        return visible
    }
}

internal fun Destination.isEditor() = this is Destination.TaskNew ||
    (this is Destination.Detail && screen == FamilyDetail.Task)

class NavigationController(
    val state: NavigationState,
    private val closeEditor: (String?) -> Unit,
    private val trace: (String, () -> Unit) -> Unit = { _, change -> change() },
) {
    val current get() = state.current
    val tab get() = state.tab
    private val stack get() = state.stack
    private var scrollRequest by mutableStateOf<FamilyScreen?>(null)

    fun wantsScroll(owner: FamilyScreen, route: Destination) =
        scrollRequest == owner && owner == tab && current == route

    fun consumeScroll() { scrollRequest = null }

    fun selectTab(target: FamilyScreen) {
        require(target in state.stacks)
        if (tab != target) {
            trace("Bro.root." + target.name) {
                scrollRequest = null
                state.tab = target
            }
        } else if (stack.size > 1) popToRoot()
        else scrollRequest = target
    }

    fun popToRoot() {
        trace("Bro.root." + tab.name) { trim(1) }
    }

    private fun trim(size: Int) {
        scrollRequest = null
        while (stack.size > size) {
            if (current.isEditor()) closeEditor((current as? Destination.Detail)?.id)
            stack.removeAt(stack.lastIndex)
        }
    }

    fun pop() {
        trace("Bro.back") {
            if (stack.size > 1) trim(stack.lastIndex)
            else if (tab != FamilyScreen.Today) {
                state.tab = FamilyScreen.Today
                trim(1)
            }
        }
    }

    fun push(destination: Destination) {
        if (destination == current) return
        if (destination is Destination.Section && destination.screen in state.stacks) {
            if (tab != destination.screen) selectTab(destination.screen)
            else popToRoot()
            return
        }
        if (destination is Destination.TaskNew) {
            // The task store has one create draft per account.
            val existing = state.stacks.entries.firstOrNull { (_, entries) -> entries.any { it is Destination.TaskNew } }
            if (existing != null) {
                state.tab = existing.key
                trim(stack.indexOfFirst { it is Destination.TaskNew } + 1)
                return
            }
        }
        trace("Bro.push." + destination.traceLabel()) {
            scrollRequest = null
            val existing = stack.indexOf(destination)
            if (existing >= 0) trim(existing + 1) else stack.add(destination)
        }
    }

    fun replace(destination: Destination) {
        if (current == destination) return
        if (stack.size == 1) {
            require(destination.primarySection() == tab)
            stack[0] = destination
        } else {
            trim(stack.lastIndex)
            push(destination)
        }
    }

    fun welcome(show: Boolean) {
        val home = state.stacks.getValue(FamilyScreen.Today)
        val welcome = Destination.Section(FamilyScreen.Welcome)
        if (show && home.first() != welcome) {
            state.tab = FamilyScreen.Today
            trim(1)
            home[0] = welcome
        } else if (!show && home.first() == welcome) {
            home[0] = Destination.Section(FamilyScreen.Today)
        }
    }

    fun openExternal(destination: Destination) {
        val owner = destination.primarySection()
        if (owner != null && owner != tab) selectTab(owner)
        if (destination == current) return
        if (owner != null) {
            popToRoot()
            if (owner == FamilyScreen.Assistant) {
                replace(destination)
                return
            }
            if (destination == Destination.Section(owner)) return
        }
        if (destination is Destination.FoodDay || destination is Destination.Section &&
            destination.screen in setOf(FamilyScreen.Food, FamilyScreen.FoodStats)) {
            push(Destination.Section(FamilyScreen.Health))
            if (destination == Destination.Section(FamilyScreen.FoodStats)) push(Destination.Section(FamilyScreen.Food))
        }
        if (destination is Destination.Detail && destination.screen == FamilyDetail.Device) {
            push(Destination.Section(FamilyScreen.Devices))
        }
        push(destination)
    }

    fun plugin(installation: String, screen: String, coin: String?) {
        val target = Destination.Plugin(installation, screen, coin)
        if (current == target) return
        if (coin == null && screen in pluginTabScreens) {
            while (stack.size > 1 && current.pluginInstallation() == installation) trim(stack.lastIndex)
        }
        push(target)
    }
}

@Composable
fun TabDisplay(navigation: NavigationController, screen: @Composable (FamilyScreen, Destination) -> Unit) {
    // Entry providers are cached by stack keys. Read changing UI state in the entry composition.
    val render = rememberUpdatedState(screen)
    val entries = navigation.state.entries { owner, destination ->
        NavEntry<NavKey>(destination, contentKey = "${owner.name}:$destination", metadata = destination.sceneMotion().metadata(owner)) {
            render.value(owner, destination)
        }
    }
    NavDisplay(
        entries = entries,
        onBack = navigation::pop,
        transitionSpec = { sceneTransition(initialState, targetState, back = false) },
        popTransitionSpec = { sceneTransition(initialState, targetState, back = true) },
        predictivePopTransitionSpec = { sceneTransition(initialState, targetState, back = true, predictive = true) },
    )
}
