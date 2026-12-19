package assistant.mobile.core.today

import assistant.mobile.core.AccountNamespace
import assistant.mobile.core.NativeJson
import assistant.mobile.core.fullTodayDayLabel
import assistant.mobile.core.tasks.decodeTaskPage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class TodayReducersTest {
    @Test
    fun rollingPeriodsKeepMissingDaysAndNeverCombineRawSources() {
        val week = HealthRange("2026-01-03", 7)
        assertEquals("2025-12-28", week.start)
        assertEquals("2024-02-01", HealthRange("2024-03-01", 30).start)
        val steps = assistant.mobile.core.personal.PersonalMetric("steps", "available", "1250", "steps")
        val series = week.personalSeries(listOf(
            assistant.mobile.core.personal.PersonalResolvedDay(week.start, steps.copy(status = "conflict")),
            assistant.mobile.core.personal.PersonalResolvedDay(week.end, steps.copy(complete = false)),
        ), "steps")
        assertEquals(listOf(null, null, null, null, null, null, 1250.0), series.values)
        assertEquals(setOf(week.end), series.partialDays)
    }

    @Test
    fun widgetOrderSurvivesRestartAndIsPrivateToEachAccountAndOrigin() {
        val disk = mutableMapOf<String, String>()
        val user = AccountNamespace("test", "https://one.example", "a")
        fun store(account: AccountNamespace) = WidgetLayoutStore(account, disk::get) { key, value -> disk[key] = value }
        val home = WidgetSurface.Overview
        val initial = WidgetLayout.defaults(home)
        store(user).save(home, initial.add(WidgetId.Tasks).move(WidgetId.Tasks, -1))
        assertEquals(listOf(WidgetId.Tasks, WidgetId.Summary), store(user).state.value.getValue(home).ids)
        assertEquals(initial, store(user.copy(userId = "b")).state.value.getValue(home))
        assertEquals(initial, store(user.copy(origin = "https://two.example")).state.value.getValue(home))
        assertEquals(1, disk.size)
        assertEquals(true, disk.keys.single().endsWith("Overview"))
        store(user).save(home, initial.hide(WidgetId.Tasks).hide(WidgetId.Summary))
        assertEquals(emptyList(), store(user).state.value.getValue(home).ids)
    }

    @Test
    fun dayUsesTheAccountsZoneAcrossMidnightAndDst() {
        val boundary = Instant.parse("2026-10-15T21:00:00Z").toEpochMilliseconds()
        assertEquals("2026-10-15", todayIn("Europe/Moscow", boundary - 1))
        assertEquals("2026-10-16", todayIn("Europe/Moscow", boundary))
        assertEquals("2026-10-16", todayInstantDay("2026-10-15T21:00:00Z", "Europe/Moscow"))
        assertEquals("пятница, 16 октября", fullTodayDayLabel("2026-10-16"))
        assertEquals("Вчера", todayDayLabel("2026-12-31", "2027-01-01"))
        assertEquals("5 октября 2025 г.", todayDayLabel("2025-10-05", "2026-10-16"))
        assertEquals("2026-10-15", todayIn("UTC", boundary))
        assertEquals("2026-10-15", todayIn("America/Los_Angeles", boundary))
        assertEquals("2026-11-01", todayIn("America/New_York",
            Instant.parse("2026-11-01T06:00:00Z").toEpochMilliseconds()))
    }

    @Test
    fun decimalDisplayMatchesRussianFixtureRoundingWithoutBinaryPrecisionLoss() {
        assertEquals("1\u00a0235", formatTodayAmount("1234.50", 0))
        assertEquals("72,5", formatTodayAmount("72.45"))
        assertEquals("-0,9", formatTodayAmount("-0.85"))
        assertEquals("10", formatTodayAmount("9.995", 2))
        assertEquals("9\u00a0007\u00a0199\u00a0254\u00a0740\u00a0993", formatTodayAmount("9007199254740993", 0))
        assertEquals("0", formatTodayAmount("0.00"))
        for (unknown in listOf(null, "", "NaN", "Infinity", "true")) assertEquals("—", formatTodayAmount(unknown))
    }

    @Test
    fun dashboardKeepsNewestFirstEvenWhenOlderTasksAreOverdue() {
        val tasks = decodeTaskPage(todayFixture("full", "tasks"))
        val overdue = tasks.items.single()
        val first = overdue.copy(id = "1", dueOn = null, overdue = false)
        val many = tasks.copy(items = listOf(first, overdue, first.copy(id = "4"), overdue.copy(id = "3")))
        assertEquals(listOf(first, overdue, first.copy(id = "4")), many.todayPreview)
        assertEquals(listOf(overdue), tasks.todayPreview)
        assertEquals(7, tasks.total)
    }

    @Test
    fun partialMealsAndMissingTargetsNeverImplyACalorieBalance() {
        val food = decodeTodayFood(todayFixture("full", "nutrition"))
        assertEquals("765.50", food.confirmedBalance)
        val partial = food.copy(energyComplete = false)
        assertEquals("≥ 1\u00a0235", partial.energyText)
        assertEquals(null, partial.confirmedBalance)
        assertEquals(null, food.copy(remainingComplete = false).confirmedBalance)
        for (goal in listOf(null, "0")) {
            val untargeted = food.copy(targetKcal = goal)
            assertEquals(null, untargeted.progress)
            assertEquals(null, untargeted.confirmedBalance)
            assertEquals(food.energyText, untargeted.energyText)
        }
    }

    @Test
    fun activeCaloriesComeOnlyFromTheResolvedDailyMetric() {
        fun read(metric: String) = decodeTodayPersonal(
            """{"date":"2026-10-16","metrics":{"active_energy":$metric,"steps":{"status":"available","value":"3200"}}}"""
                .encodeToByteArray()).activeEnergy
        val partial = read("""{"status":"available","unit":"kcal","value":"324.5","complete":false}""")
        assertEquals("324.5", partial.value)
        assertEquals(true, partial.partial)
        assertEquals("0", read("""{"status":"available","value":0}""").value)
        assertEquals(null, read("""{"status":"conflict","value":"999"}""").value)
        assertEquals(null, read("null").value)
    }
}

internal fun todayFixture(name: String, source: String): ByteArray = todayFixtureObject(name)
    .getValue(source).toString().encodeToByteArray()

internal fun todayFixtureObject(name: String): JsonObject {
    val bytes = requireNotNull(TodayReducersTest::class.java.getResourceAsStream("/today/$name.json")).use { it.readBytes() }
    return NativeJson.parseToJsonElement(bytes.decodeToString()).jsonObject
}
