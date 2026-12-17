package assistant.mobile.core.today

import assistant.mobile.core.NativeJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

fun decodeTodayFood(bytes: ByteArray): TodayFood {
    val row = objectOf(bytes)
    val energy = row.objectOrNull("totals")?.objectOrNull("energy_kcal")
    return TodayFood(
        row.text("date"), row.array("items").isEmpty() && row.array("drafts").isEmpty(),
        energy?.amount("known"), energy?.boolean("complete") ?: true,
        row.objectOrNull("goal")?.amount("calorie_target"), row.amount("remaining_kcal"),
        row.boolean("remaining_complete") == true,
    )
}

fun decodeTodayPersonal(bytes: ByteArray): TodayPersonal {
    val row = objectOf(bytes)
    val metrics = requireNotNull(row.objectOrNull("metrics"))
    return TodayPersonal(row.text("date"), decodeMetric(metrics.objectOrNull("weight"), useRecordDate = true),
        decodeMetric(metrics.objectOrNull("steps")), decodeMetric(metrics.objectOrNull("active_energy")),
        assistant.mobile.core.personal.PersonalDisplayUnits.fromWire(
            row.objectOrNull("profile")?.optionalText("display_units") ?: "metric"))
}

private fun decodeMetric(row: JsonObject?, useRecordDate: Boolean = false): TodayMetric {
    if (row == null) return TodayMetric("no_data", null, "", null, null, null, false)
    val status = row.text("status")
    require(status in setOf("available", "no_data", "conflict", "unavailable"))
    val resolution = row.objectOrNull("resolution")
    val record = (row["records"] as? JsonArray)?.lastOrNull() as? JsonObject
    val complete = row.boolean("complete")
    return TodayMetric(status, if (status == "available") row.amount("value") else null,
        row.optionalText("unit") ?: "", row.amount("target"), complete,
        if (useRecordDate) record?.optionalText("start_at")
        else resolution?.objectOrNull("freshness")?.optionalText("measured_at"),
        complete == false || resolution?.objectOrNull("coverage")?.boolean("complete") == false ||
            resolution?.optionalText("status") == "partial",
        (resolution?.get("contributions") as? JsonArray).orEmpty().map { it.jsonObject }
            .sortedWith(compareByDescending<JsonObject> { it.amount("value")?.toDoubleOrNull() ?: 0.0 }
                .thenByDescending { it.amount("count")?.toDoubleOrNull() ?: 0.0 })
            .map { TodayMetricSource(it.optionalText("source_id"), it.optionalText("source_name")) })
}

private fun objectOf(bytes: ByteArray): JsonObject =
    NativeJson.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true)).jsonObject
private fun JsonObject.array(key: String): JsonArray = requireNotNull(this[key] as? JsonArray)
private fun JsonObject.objectOrNull(key: String): JsonObject? {
    val element = this[key] ?: return null
    if (element == JsonNull) return null
    return element as? JsonObject ?: error("Expected object")
}
private fun JsonObject.text(key: String): String = requireNotNull(optionalText(key))
private fun JsonObject.optionalText(key: String): String? {
    val element = this[key] ?: return null
    if (element == JsonNull) return null
    val primitive = requireNotNull(element as? JsonPrimitive)
    require(primitive.isString)
    return primitive.content
}
private fun JsonObject.boolean(key: String): Boolean? {
    val value = this[key] ?: return null
    if (value == JsonNull) return null
    return requireNotNull((value as? JsonPrimitive)?.booleanOrNull)
}
private fun JsonObject.amount(key: String): String? {
    val element = this[key] ?: return null
    if (element == JsonNull) return null
    val raw = requireNotNull((element as? JsonPrimitive)?.contentOrNull)
    require(raw.isNotBlank() && raw.toDoubleOrNull()?.isFinite() == true)
    require(raw.removePrefix("-").removePrefix("+").split('.').let { parts ->
        parts.size in 1..2 && parts.all { part -> part.isNotEmpty() && part.all { it in '0'..'9' } }
    })
    return raw
}
