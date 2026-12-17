package assistant.mobile.ui

import androidx.navigation3.runtime.NavKey
import assistant.mobile.core.notifications.NotificationDestination
import assistant.mobile.core.tasks.TaskState
import assistant.mobile.core.today.healthScopes
import kotlinx.serialization.Serializable

/** Only route arguments are saved. The session and pending commands stay in the host. */
@Serializable
sealed interface Destination : NavKey {
    @Serializable
    data object Glasses : Destination

    @Serializable
    data class Section(val screen: FamilyScreen) : Destination

    /** A user-initiated composer action; recovery carries only the durable journal key. */
    @Serializable
    data class AssistantEntry(val recoveryKey: String? = null) : Destination

    /** The card's account-local date survives navigation independently of the device clock. */
    @Serializable
    data class FoodDay(val date: String? = null, val openAdd: Boolean = false) : Destination

    /** Personal and shared lists use the same task workspace. */
    @Serializable
    data class TaskList(val id: String) : Destination

    @Serializable
    data class TaskNew(val listId: String? = null, val initialState: TaskState = TaskState.Todo) : Destination

    @Serializable
    data class SharedProjection(val id: String, val day: String? = null) : Destination

    @Serializable
    data object TimerNew : Destination

    @Serializable
    data class Timer(val id: String) : Destination

    @Serializable
    data class Reminder(val id: String) : Destination

    @Serializable
    data class PersonalEntry(val openWeight: Boolean = false, val recoveryKey: String? = null) : Destination

    @Serializable
    data class PersonalHistory(val metric: String? = null, val resultId: String? = null,
        val period: Int? = null, val endDay: String? = null) : Destination

    @Serializable
    data class Plugin(val installation: String, val screen: String = "home", val coin: String? = null) : Destination

    @Serializable
    data class ActivityEntry(val newSession: Boolean = false, val recoveryKey: String? = null,
        val day: String? = null, val journalPeriod: Int? = null) : Destination

    /** IDs only become reachable after their domain has data; no invented records in the scaffold. */
    @Serializable
    data class Detail(val screen: FamilyDetail, val id: String, val parentId: String? = null,
        val taskTab: String = "details") : Destination
}

@Serializable
enum class FamilyScreen {
    Today,
    Assistant,
    Health,
    Food,
    FoodStats,
    Tasks,
    Timers,
    Notifications,
    Circle,
    Friends,
    Shared,
    Spaces,
    SharedLists,
    Challenges,
    Activity,
    Places,
    Personal,
    BodyAtlas,
    Profile,
    PersonalHistory,
    Sources,
    Goals,
    Recordings,
    Settings,
    Management,
    ManagementUsers,
    Moderation,
    Audit,
    SpeechSettings,
    SharingSettings,
    Devices,
    NotificationSettings,
    LocationSettings,
    Capabilities,
    Login,
    Welcome,
    NoAccess,
    UnknownLink,
    AccountDeletion,
}

/** Every ID-bearing family route in plan §2.1 has a typed placeholder destination. */
@Serializable
enum class FamilyDetail {
    AssistantMessage,
    Task,
    Channel,
    Space,
    SpaceMembers,
    SpaceChallenges,
    SharedList,
    ListAccess,
    Challenge,
    ActivitySession,
    PlacesDay,
    PersonalSource,
    PersonalSourceRow,
    Device,
    PluginScreen,
}

fun FamilyScreen.children(): List<FamilyScreen> = when (this) {
    FamilyScreen.Food -> listOf(FamilyScreen.FoodStats)
    FamilyScreen.Circle -> listOf(FamilyScreen.Friends)
    FamilyScreen.Personal -> listOf(
        FamilyScreen.Profile, FamilyScreen.PersonalHistory, FamilyScreen.Sources,
        FamilyScreen.Goals, FamilyScreen.BodyAtlas,
    )
    FamilyScreen.Settings -> listOf(
        FamilyScreen.SpeechSettings, FamilyScreen.SharingSettings, FamilyScreen.Devices,
        FamilyScreen.NotificationSettings, FamilyScreen.LocationSettings, FamilyScreen.Capabilities,
    )
    else -> emptyList()
}

data class NavigationTarget(val screen: FamilyScreen, val scope: String? = null) {
    fun availableTo(scopes: List<String>) = if (screen == FamilyScreen.Health)
        healthScopes.any { it in scopes } else scope == null || scope in scopes
}

val primaryNavigation = listOf(
    NavigationTarget(FamilyScreen.Today),
    NavigationTarget(FamilyScreen.Tasks, "tasks.read"),
    NavigationTarget(FamilyScreen.Assistant),
)

val secondaryNavigation = listOf(
    NavigationTarget(FamilyScreen.Timers, "timers.read"),
    NavigationTarget(FamilyScreen.Recordings, "session.control"),
    NavigationTarget(FamilyScreen.Circle),
    NavigationTarget(FamilyScreen.Health),
    NavigationTarget(FamilyScreen.Places, "places.read"),
    NavigationTarget(FamilyScreen.Settings),
)

/** The current entry determines selection, including addressable children of each tab. */
fun Destination.primarySection(): FamilyScreen? = when (this) {
    is Destination.Section -> when (screen) {
        FamilyScreen.Today -> FamilyScreen.Today
        FamilyScreen.Food, FamilyScreen.FoodStats -> FamilyScreen.Today
        FamilyScreen.Tasks -> FamilyScreen.Tasks
        FamilyScreen.Assistant -> FamilyScreen.Assistant
        else -> null
    }
    is Destination.FoodDay -> FamilyScreen.Today
    is Destination.TaskList -> FamilyScreen.Tasks
    is Destination.TaskNew -> FamilyScreen.Tasks
    is Destination.AssistantEntry -> FamilyScreen.Assistant
    is Destination.Detail -> when (screen) {
        FamilyDetail.Task, FamilyDetail.SharedList, FamilyDetail.ListAccess -> FamilyScreen.Tasks
        FamilyDetail.AssistantMessage -> FamilyScreen.Assistant
        else -> null
    }
    else -> null
}

fun Destination.isTopLevel(): Boolean = when (this) {
    is Destination.Section -> primaryNavigation.any { it.screen == screen } || secondaryNavigation.any { it.screen == screen && screen != FamilyScreen.Health }
    is Destination.Plugin -> coin == null && screen in pluginTabScreens
    is Destination.AssistantEntry -> true
    is Destination.Detail -> screen == FamilyDetail.AssistantMessage ||
        (screen == FamilyDetail.PluginScreen && (parentId ?: "home") in pluginTabScreens)
    else -> false
}

fun Destination.pluginInstallation(): String? = when (this) {
    is Destination.Plugin -> installation
    is Destination.Detail -> id.takeIf { screen == FamilyDetail.PluginScreen }
    else -> null
}

internal val pluginTabScreens = setOf("home", "portfolio", "orders", "trades", "pnl", "cashflow", "settings", "sync", "connect")

// Route arguments can contain account data. Only enum names go into system traces.
fun Destination.traceLabel() = when (this) {
    is Destination.Section -> screen.name
    is Destination.Detail -> screen.name
    else -> primarySection()?.name ?: "Other"
}

fun Destination.availableTo(scopes: List<String>): Boolean {
    // Account permissions belong to the resource, independently of its owning tab.
    if (this is Destination.FoodDay) return "nutrition.read" in scopes && (!openAdd || "nutrition.write" in scopes)
    if (this is Destination.Section) when (screen) {
        FamilyScreen.Health -> return healthScopes.any { it in scopes }
        FamilyScreen.Food, FamilyScreen.FoodStats -> return "nutrition.read" in scopes
        FamilyScreen.Profile, FamilyScreen.PersonalHistory, FamilyScreen.BodyAtlas, FamilyScreen.Sources,
        FamilyScreen.Goals, FamilyScreen.Personal -> return "personal.read" in scopes
        FamilyScreen.Activity -> return "activity.read" in scopes
        else -> Unit
    }
    if (this is Destination.PersonalEntry && openWeight && "personal.write" !in scopes) return false
    if (this is Destination.ActivityEntry && newSession && "activity.write" !in scopes) return false
    val section = primarySection() ?: when (this) {
        is Destination.Section -> screen
        is Destination.PersonalEntry, is Destination.PersonalHistory -> FamilyScreen.Personal
        is Destination.ActivityEntry -> FamilyScreen.Activity
        Destination.TimerNew, is Destination.Timer, is Destination.Reminder -> FamilyScreen.Timers
        is Destination.Detail -> when (screen) {
            FamilyDetail.PersonalSource, FamilyDetail.PersonalSourceRow -> FamilyScreen.Personal
            FamilyDetail.ActivitySession -> FamilyScreen.Activity
            FamilyDetail.PlacesDay -> FamilyScreen.Places
            FamilyDetail.Challenge, FamilyDetail.SpaceChallenges -> return "challenges.read" in scopes
            else -> null
        }
        else -> null
    }
    if (section == FamilyScreen.Personal) return "personal.read" in scopes
    if (section == FamilyScreen.Activity) return "activity.read" in scopes
    val required = (primaryNavigation + secondaryNavigation).firstOrNull { it.screen == section }?.scope
    return required == null || required in scopes
}

/** Same-origin validation belongs to the platform host; this parser accepts only Circle routes. */
fun circleDestination(parts: List<String>): Destination? {
    fun validId(value: String) = value.isNotBlank() && value.length <= 128 &&
        value !in setOf(".", "..") && value.none { it.isISOControl() || it in "/?#\\" }
    return when {
        parts == listOf("settings", "sharing") || parts == listOf("settings", "access") ->
            Destination.Section(FamilyScreen.SharingSettings)
        parts == listOf("circle", "shared") || parts == listOf("settings", "shared") ->
            Destination.Section(FamilyScreen.Shared)
        parts == listOf("community") || parts == listOf("circle") -> Destination.Section(FamilyScreen.Circle)
        parts == listOf("circle", "friends") -> Destination.Section(FamilyScreen.Friends)
        parts.size == 3 && parts.take(2) == listOf("circle", "chat") && validId(parts[2]) ->
            Destination.Detail(FamilyDetail.Channel, parts[2])
        parts.size == 3 && parts.take(2) == listOf("circle", "spaces") && validId(parts[2]) ->
            Destination.Detail(FamilyDetail.Space, parts[2])
        parts.size == 4 && parts.take(2) == listOf("circle", "spaces") &&
            parts[3] == "members" && validId(parts[2]) -> Destination.Detail(FamilyDetail.SpaceMembers, parts[2])
        parts.size == 4 && parts.take(2) == listOf("circle", "spaces") &&
            parts[3] == "challenges" && validId(parts[2]) -> Destination.Detail(FamilyDetail.SpaceChallenges, parts[2])
        parts.size == 3 && parts.take(2) == listOf("circle", "challenges") && validId(parts[2]) ->
            Destination.Detail(FamilyDetail.Challenge, parts[2])
        else -> null
    }
}

/** Typed notification targets enter the same private navigation tree as in-app actions. */
fun NotificationDestination.nativeDestination(): Destination = when (this) {
    is NotificationDestination.Task -> Destination.Detail(FamilyDetail.Task, id)
    is NotificationDestination.Timer -> id?.let { Destination.Timer(it) } ?: Destination.Section(FamilyScreen.Timers)
    is NotificationDestination.Reminder -> id?.let { Destination.Reminder(it) } ?: Destination.Section(FamilyScreen.Timers)
    is NotificationDestination.Message -> Destination.Detail(FamilyDetail.AssistantMessage, id)
    NotificationDestination.Notifications -> Destination.Section(FamilyScreen.Notifications)
    is NotificationDestination.Screen -> {
        val direct = mapOf(
            "/today" to FamilyScreen.Today, "/assistant" to FamilyScreen.Assistant,
            "/tasks" to FamilyScreen.Tasks, "/health" to FamilyScreen.Health, "/food" to FamilyScreen.Food, "/food/stats" to FamilyScreen.FoodStats,
            "/personal" to FamilyScreen.Personal, "/personal/history" to FamilyScreen.PersonalHistory,
            "/personal/profile" to FamilyScreen.Profile, "/personal/goals" to FamilyScreen.Goals,
            "/personal/sources" to FamilyScreen.Sources, "/circle" to FamilyScreen.Circle,
            "/activity" to FamilyScreen.Activity, "/places" to FamilyScreen.Places,
            "/settings" to FamilyScreen.Settings, "/settings/notifications" to FamilyScreen.NotificationSettings,
            "/settings/devices" to FamilyScreen.Devices,
            "/settings/sharing" to FamilyScreen.SharingSettings, "/settings/access" to FamilyScreen.SharingSettings,
            "/settings/shared" to FamilyScreen.Shared, "/circle/shared" to FamilyScreen.Shared,
        )[path]
        if (direct != null) Destination.Section(direct)
        else {
            val parts = path.removePrefix("/").split('/')
            when {
                parts.size == 3 && parts[0] == "circle" && parts[1] == "lists" -> Destination.TaskList(parts[2])
                parts.size == 3 && parts[0] == "circle" && parts[1] == "channels" -> Destination.Detail(FamilyDetail.Channel, parts[2])
                parts.size == 3 && parts[0] == "circle" && parts[1] == "spaces" -> Destination.Detail(FamilyDetail.Space, parts[2])
                else -> circleDestination(parts) ?: Destination.Section(FamilyScreen.UnknownLink)
            }
        }
    }
}
