package assistant.mobile.core.today

import assistant.mobile.core.AccountNamespace
import assistant.mobile.core.GeneratedStrings.Widgets
import assistant.mobile.core.LocalizedString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WidgetSurface { Overview, Health }

enum class WidgetId(val key: String) {
    Summary("summary"), Tasks("tasks"), Nutrition("nutrition"), Steps("steps"), Energy("energy"),
    Weight("weight"), Sleep("sleep"), Workouts("workouts"), Body("body")
}

data class WidgetDefinition(
    val id: WidgetId, val title: LocalizedString, val scopes: Set<String>,
    val surfaces: Set<WidgetSurface> = WidgetSurface.entries.toSet(),
) {
    fun availableTo(grants: List<String>) = scopes.any { it in grants }
}

private val personal = setOf("personal.read")
val healthScopes = personal + setOf("nutrition.read", "activity.read")
private val overviewOnly = setOf(WidgetSurface.Overview)
val widgetCatalog = listOf(
    WidgetDefinition(WidgetId.Summary, Widgets.health, healthScopes, overviewOnly),
    WidgetDefinition(WidgetId.Tasks, Widgets.tasks, setOf("tasks.read"), overviewOnly),
    WidgetDefinition(WidgetId.Nutrition, Widgets.nutrition, setOf("nutrition.read")),
    WidgetDefinition(WidgetId.Steps, Widgets.steps, personal),
    WidgetDefinition(WidgetId.Energy, Widgets.energy, personal),
    WidgetDefinition(WidgetId.Weight, Widgets.weight, personal),
    WidgetDefinition(WidgetId.Sleep, Widgets.sleep, personal),
    WidgetDefinition(WidgetId.Workouts, Widgets.workouts, setOf("activity.read")),
    WidgetDefinition(WidgetId.Body, Widgets.body, personal),
).associateBy { it.id }

data class WidgetLayout(val ids: List<WidgetId>) {
    fun overviewReads(): Set<TodayCard> = buildSet {
        if (WidgetId.Summary in ids) {
            add(TodayCard.Food)
            add(TodayCard.Personal)
        }
        if (WidgetId.Tasks in ids) add(TodayCard.Tasks)
        if (ids.any { it.metricKey != null }) add(TodayCard.Personal)
    }


    fun add(id: WidgetId) = WidgetLayout((ids + id).distinct())
    fun hide(id: WidgetId) = WidgetLayout(ids - id)
    fun move(id: WidgetId, offset: Int): WidgetLayout {
        val from = ids.indexOf(id)
        val to = from + offset
        if (from < 0 || to !in ids.indices) return this
        return WidgetLayout(ids.toMutableList().apply {
            removeAt(from)
            add(to, id)
        })
    }

    companion object {
        fun defaults(surface: WidgetSurface) = WidgetLayout(when (surface) {
            WidgetSurface.Overview -> listOf(WidgetId.Summary, WidgetId.Tasks)
            WidgetSurface.Health -> listOf(WidgetId.Nutrition, WidgetId.Steps, WidgetId.Energy,
                WidgetId.Weight, WidgetId.Sleep, WidgetId.Workouts)
        })
    }
}

/** Only stable widget keys are persisted. An empty layout is an explicit choice. */
class WidgetLayoutStore(
    namespace: AccountNamespace, read: (String) -> String?, private val write: (String, String) -> Unit,
) {
    private val prefix = listOf(namespace.instance, namespace.origin, namespace.userId)
        .joinToString("") { it.length.toString() + ":" + it }
    private val layouts = MutableStateFlow(WidgetSurface.entries.associateWith { surface ->
        val raw = read(prefix + surface.name)
        if (raw == null) WidgetLayout.defaults(surface) else WidgetLayout(raw.split(',').mapNotNull { key ->
            widgetCatalog.values.find { it.id.key == key && surface in it.surfaces }?.id
        }.distinct())
    })
    val state = layouts.asStateFlow()

    fun save(surface: WidgetSurface, layout: WidgetLayout) {
        require(layout.ids.all { surface in widgetCatalog.getValue(it).surfaces })
        val clean = WidgetLayout(layout.ids.distinct())
        write(prefix + surface.name, clean.ids.joinToString(",") { it.key })
        layouts.value = layouts.value + (surface to clean)
    }
}
