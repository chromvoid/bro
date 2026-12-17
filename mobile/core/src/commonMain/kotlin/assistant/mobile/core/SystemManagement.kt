package assistant.mobile.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

enum class ManagementPage(val title: LocalizedString, internal val path: String) {
    People(GeneratedStrings.Admin.users, "users"),
    Reports(GeneratedStrings.Moderation.title, "moderation/reports?status=open"),
    Audit(GeneratedStrings.Admin.auditTitle, "audit"),
}

sealed interface ManagementResult {
    class Error(val message: LocalizedString) : ManagementResult
    @Serializable class People(
        val users: List<Person>,
        @SerialName("available_scopes") val scopes: List<String>,
    ) : ManagementResult
    @Serializable class Reports(val reports: List<Report>) : ManagementResult
    @Serializable class Audit(val events: List<AuditEvent>) : ManagementResult
}

@Serializable
class Person(
    val id: String,
    val name: String,
    val login: String? = null,
    val status: String,
    val revision: Long,
    @SerialName("system_admin") val administrator: Boolean,
    val scopes: List<String>,
)

@Serializable
class AuditEvent(
    val id: Long,
    val action: String,
    @SerialName("actor_user_id") val actorId: String?,
    @SerialName("created_at") val createdAt: String,
) {
    val label: LocalizedString get() = when (action) {
        "access.share" -> GeneratedStrings.Admin.Audit.access_share
        "access.update" -> GeneratedStrings.Admin.Audit.access_update
        "agent.connect" -> GeneratedStrings.Admin.Audit.agent_connect
        "agent.db_query" -> GeneratedStrings.Admin.Audit.agent_db_query
        "chat.settings" -> GeneratedStrings.Admin.Audit.chat_settings
        "community.report.resolve" -> GeneratedStrings.Admin.Audit.community_report_resolve
        "device.pair" -> GeneratedStrings.Admin.Audit.device_pair
        "device.revoke" -> GeneratedStrings.Admin.Audit.device_revoke
        "identity.access.update" -> GeneratedStrings.Admin.Audit.identity_access_update
        "identity.bootstrap" -> GeneratedStrings.Admin.Audit.identity_bootstrap
        "identity.invite" -> GeneratedStrings.Admin.Audit.identity_invite
        "identity.invite.redeem" -> GeneratedStrings.Admin.Audit.identity_invite_redeem
        "identity.reset.issue" -> GeneratedStrings.Admin.Audit.identity_reset_issue
        "identity.reset.redeem" -> GeneratedStrings.Admin.Audit.identity_reset_redeem
        "location.collector.disable" -> GeneratedStrings.Admin.Audit.location_collector_disable
        "location.collector.enroll" -> GeneratedStrings.Admin.Audit.location_collector_enroll
        "nutrition.catalog.activate" -> GeneratedStrings.Admin.Audit.nutrition_catalog_activate
        "nutrition.catalog.cancel" -> GeneratedStrings.Admin.Audit.nutrition_catalog_cancel
        "nutrition.catalog.refresh" -> GeneratedStrings.Admin.Audit.nutrition_catalog_refresh
        "personal.ring.enroll" -> GeneratedStrings.Admin.Audit.personal_ring_enroll
        "resource.grant" -> GeneratedStrings.Admin.Audit.resource_grant
        "resource.members" -> GeneratedStrings.Admin.Audit.resource_members
        "space.archive" -> GeneratedStrings.Admin.Audit.space_archive
        "space.membership" -> GeneratedStrings.Admin.Audit.space_membership
        "speech.connection.delete" -> GeneratedStrings.Admin.Audit.speech_connection_delete
        "speech.connection.save" -> GeneratedStrings.Admin.Audit.speech_connection_save
        "speech.preferences.save" -> GeneratedStrings.Admin.Audit.speech_preferences_save
        "usage.limits.update" -> GeneratedStrings.Admin.Audit.usage_limits_update
        else -> GeneratedStrings.Admin.Audit.other
    }
}

@Serializable
class Report(val id: String, val reason: String, val revision: Long, val evidence: Evidence? = null) {
    @Serializable class Evidence(val name: String? = null, val text: String? = null)
}

enum class ReportAction(val label: LocalizedString) {
    Dismiss(GeneratedStrings.Moderation.dismiss),
    Hide(GeneratedStrings.Moderation.hide),
    Disable(GeneratedStrings.Moderation.disable),
}

/** An explicit confirmation owns one key. Losing the response must never trigger a new POST. */
@OptIn(ExperimentalUuidApi::class)
class ReportDecision(val report: Report, val action: ReportAction) {
    internal val key = Uuid.random().toString()
}

@Serializable
private class Resolution(val resolved: Boolean)

@Serializable
private class AccessReceipt(val updated: Boolean)

/** Results belong only to the requesting screen and are never cached across account changes. */
class SystemManagement(private val sessions: SessionManager, private val http: NativeHttpClient) {
    private fun authorized(lease: SessionLease): Boolean {
        val user = sessions.identity.value
        return sessions.isCurrent(lease) && user?.id == lease.namespace.userId && user.systemAdmin
    }

    suspend fun load(lease: SessionLease, page: ManagementPage): ManagementResult {
        if (!authorized(lease)) return ManagementResult.Error(GeneratedStrings.Errors.forbidden)
        val response = http.request("GET", "/v1/admin/" + page.path, lease = lease)
        if (!authorized(lease)) return ManagementResult.Error(GeneratedStrings.Errors.forbidden)
        if (response !is HttpOutcome.Success) return ManagementResult.Error(nativeError(response))
        return try {
            val text = response.body.decodeToString()
            when (page) {
                ManagementPage.People -> NativeJson.decodeFromString<ManagementResult.People>(text).also {
                    require(it.users.all { user ->
                        validId(user.id) && user.revision >= 0 && user.status in setOf("active", "disabled")
                    })
                }
                ManagementPage.Audit -> NativeJson.decodeFromString<ManagementResult.Audit>(text)
                ManagementPage.Reports -> NativeJson.decodeFromString<ManagementResult.Reports>(text).also {
                    require(it.reports.all { report -> validId(report.id) && report.revision >= 0 })
                }
            }
        } catch (_: IllegalArgumentException) {
            ManagementResult.Error(GeneratedStrings.Errors.server)
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun validId(id: String) = Uuid.parse(id).toString() == id

    /** The server consumes each revision once. Reload on conflict or an unknown outcome. */
    suspend fun updateAccess(
        lease: SessionLease,
        person: Person,
        scopes: Set<String>,
        active: Boolean,
    ): LocalizedString? {
        if (!authorized(lease)) return GeneratedStrings.Errors.forbidden
        if (!runCatching { validId(person.id) }.getOrDefault(false) || person.revision < 0 ||
            (!active && person.administrator)) return GeneratedStrings.Errors.invalid
        val body = buildJsonObject {
            put("status", if (active) "active" else "disabled")
            put("revision", person.revision)
            put("scopes", JsonArray((scopes + "session.control").sorted().map { JsonPrimitive(it) }))
        }
        val response = http.request("POST", "/v1/admin/users/${person.id}",
            body.toString().encodeToByteArray(), lease = lease)
        if (!authorized(lease)) return GeneratedStrings.Errors.forbidden
        if (response !is HttpOutcome.Success) return nativeError(response)
        if (runCatching { NativeJson.decodeFromString<AccessReceipt>(response.body.decodeToString()).updated }
                .getOrNull() != true) return GeneratedStrings.Errors.server
        if (person.id == lease.namespace.userId) {
            val refresh = sessions.refreshIdentity(lease)
            if (refresh !is HttpOutcome.Success) return nativeError(refresh)
        }
        return null
    }

    suspend fun resolve(lease: SessionLease, decision: ReportDecision): LocalizedString? {
        if (!authorized(lease)) return GeneratedStrings.Errors.forbidden
        val report = decision.report
        if (!runCatching { validId(report.id) }.getOrDefault(false) || report.revision < 0)
            return GeneratedStrings.Errors.invalid
        val response = http.request("POST", "/v1/admin/moderation/reports/${report.id}/resolve",
            buildJsonObject {
                put("action", decision.action.name.lowercase())
                put("revision", report.revision)
            }.toString().encodeToByteArray(), lease = lease, idempotencyKey = decision.key)
        if (!authorized(lease)) return GeneratedStrings.Errors.forbidden
        if (response is HttpOutcome.Success) {
            return if (runCatching { NativeJson.decodeFromString<Resolution>(response.body.decodeToString()).resolved }
                    .getOrDefault(false)) null else GeneratedStrings.Outcome.unknownTitle
        }
        return if (response == HttpOutcome.NetworkFailure) GeneratedStrings.Outcome.unknownTitle else nativeError(response)
    }
}
