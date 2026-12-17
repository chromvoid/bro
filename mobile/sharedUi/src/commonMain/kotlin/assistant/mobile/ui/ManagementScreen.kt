package assistant.mobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.LocalizedString
import assistant.mobile.core.ManagementPage
import assistant.mobile.core.ManagementResult
import assistant.mobile.core.Person
import assistant.mobile.core.ReportAction
import assistant.mobile.core.ReportDecision
import assistant.mobile.core.SessionLease
import assistant.mobile.core.SessionManager
import assistant.mobile.core.SystemManagement
import assistant.mobile.design.Lucide
import assistant.mobile.design.ui.AppCard
import assistant.mobile.design.ui.CardTitle
import assistant.mobile.design.ui.NavigationRow
import assistant.mobile.design.ui.Spacing
import kotlinx.coroutines.launch

@Composable
fun ManagementScreen(
    screen: FamilyScreen,
    management: SystemManagement,
    sessions: SessionManager,
    lease: SessionLease,
    navigate: (FamilyScreen) -> Unit,
    openBrowser: () -> Unit,
    topBar: @Composable () -> Unit,
) {
    val identity by sessions.identity.collectAsStateWithLifecycle()
    val current by sessions.leases.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        topBar()
        if (lease !== current || identity?.systemAdmin != true || identity?.id != lease.namespace.userId) {
            ErrorMessage(GeneratedStrings.Errors.forbidden)
            return@Column
        }
        when (screen) {
            FamilyScreen.Management -> {
                NavigationRow(rememberVectorPainter(Lucide.users), GeneratedStrings.Admin.users.text,
                    onClick = { navigate(FamilyScreen.ManagementUsers) })
                NavigationRow(rememberVectorPainter(Lucide.shieldCheck), GeneratedStrings.Moderation.title.text,
                    onClick = { navigate(FamilyScreen.Moderation) })
                NavigationRow(rememberVectorPainter(Lucide.clock3), GeneratedStrings.Admin.auditTitle.text,
                    onClick = { navigate(FamilyScreen.Audit) })
                NavigationRow(rememberVectorPainter(Lucide.externalLink), GeneratedStrings.NativeAccount.openManagement.text,
                    onClick = openBrowser)
            }
            FamilyScreen.ManagementUsers -> ManagementList(management, lease, ManagementPage.People)
            FamilyScreen.Moderation -> ManagementList(management, lease, ManagementPage.Reports)
            FamilyScreen.Audit -> ManagementList(management, lease, ManagementPage.Audit)
            else -> error("Unknown management screen")
        }
    }
}

@Composable
private fun ManagementList(management: SystemManagement, lease: SessionLease, page: ManagementPage) {
    val scope = rememberCoroutineScope()
    var refresh by remember(lease, page) { mutableIntStateOf(0) }
    var result by remember(lease, page, refresh) { mutableStateOf<ManagementResult?>(null) }
    var editing by remember(lease, page, refresh) { mutableStateOf<Person?>(null) }
    var decision by remember(lease, page, refresh) { mutableStateOf<ReportDecision?>(null) }
    var error by remember(lease, page) { mutableStateOf<LocalizedString?>(null) }
    var busy by remember(lease, page) { mutableStateOf(false) }
    LaunchedEffect(lease, page, refresh) { result = management.load(lease, page) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        error?.let { message -> item { ErrorMessage(message) } }
        if (result != null) item {
            TextButton(onClick = { error = null; refresh++ }, enabled = !busy) {
                Text(GeneratedStrings.Capabilities.refresh.text)
            }
        }
        when (val data = result) {
            null -> item { StatusMessage(GeneratedStrings.State.loading) }
            is ManagementResult.Error -> item { ErrorMessage(data.message) }
            is ManagementResult.People -> {
                item { Text(GeneratedStrings.Admin.privateText.text) }
                items(data.users, key = { it.id }) { person ->
                    AppCard {
                        CardTitle(person.name)
                        person.login?.let { Text(it) }
                        if (person.administrator) Text(GeneratedStrings.Admin.administrator.text)
                        Text((if (person.status == "active") GeneratedStrings.Admin.Status.active
                            else GeneratedStrings.Admin.Status.disabled).text)
                        TextButton(onClick = { editing = person }, enabled = !busy) {
                            Text(GeneratedStrings.Admin.rights.text)
                        }
                    }
                }
            }
            is ManagementResult.Audit -> items(data.events, key = { it.id }) { event ->
                AppCard {
                    CardTitle(event.label.text)
                    Text(event.createdAt, style = MaterialTheme.typography.bodySmall)
                }
            }
            is ManagementResult.Reports -> {
                if (data.reports.isEmpty()) item { StatusMessage(GeneratedStrings.Moderation.empty) }
                items(data.reports, key = { it.id }) { report ->
                    AppCard {
                        CardTitle(report.reason)
                        (report.evidence?.text ?: report.evidence?.name)?.let { Text(it) }
                        for (action in ReportAction.entries) {
                            TextButton(onClick = { decision = ReportDecision(report, action) },
                                modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                                Text(action.label.text)
                            }
                        }
                    }
                }
            }
        }
    }
    editing?.let { person ->
        val people = result as? ManagementResult.People ?: return@let
        AccessDialog(person, people.scopes, busy, onClose = { editing = null }) { selected, active ->
            if (!busy) {
                busy = true
                scope.launch {
                    try {
                        error = management.updateAccess(lease, person, selected, active)
                        editing = null
                        refresh++
                    } finally { busy = false }
                }
            }
        }
    }
    decision?.let { pending ->
        AlertDialog(
            onDismissRequest = { if (!busy) decision = null },
            title = { Text(pending.action.label.text) },
            text = { Text(pending.report.reason) },
            dismissButton = {
                TextButton(onClick = { decision = null }, enabled = !busy) {
                    Text(GeneratedStrings.Common.cancel.text)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    if (!busy) {
                        busy = true
                        scope.launch {
                            try {
                                error = management.resolve(lease, pending)
                                decision = null
                                refresh++
                            } finally { busy = false }
                        }
                    }
                }) { Text(pending.action.label.text) }
            },
        )
    }
}

@Composable
private fun AccessDialog(
    person: Person,
    scopes: List<String>,
    busy: Boolean,
    onClose: () -> Unit,
    onSave: (Set<String>, Boolean) -> Unit,
) {
    var selected by remember(person) { mutableStateOf(person.scopes.toSet()) }
    var active by remember(person) { mutableStateOf(person.status == "active") }
    val disabling = !active && person.status == "active"
    val modified = selected != person.scopes.toSet() || active != (person.status == "active")
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(person.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!person.administrator) {
                    PermissionRow(GeneratedStrings.Admin.Status.active.text, active, !busy) { active = it }
                    if (disabling) Text(GeneratedStrings.Admin.disableText(person.name).text,
                        color = MaterialTheme.colorScheme.error)
                }
                for (permission in scopes) {
                    val fixed = permission == "session.control"
                    val label = scopeLabel(permission)?.text ?: permission
                    PermissionRow(label, fixed || permission in selected, !busy && !fixed && active) {
                        selected = if (it) selected + permission else selected - permission
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onClose, enabled = !busy) { Text(GeneratedStrings.Common.cancel.text) }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selected, active) }, enabled = !busy && modified) {
                Text((if (disabling) GeneratedStrings.Admin.disable else GeneratedStrings.Admin.saveRights).text)
            }
        },
    )
}

@Composable
private fun PermissionRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun scopeLabel(scope: String): LocalizedString? = when (scope) {
    "session.control" -> GeneratedStrings.Admin.Scope.session_control
    "nutrition.read" -> GeneratedStrings.Admin.Scope.nutrition_read
    "nutrition.write" -> GeneratedStrings.Admin.Scope.nutrition_write
    "nutrition.profile" -> GeneratedStrings.Admin.Scope.nutrition_profile
    "personal.read" -> GeneratedStrings.Admin.Scope.personal_read
    "personal.write" -> GeneratedStrings.Admin.Scope.personal_write
    "tasks.read" -> GeneratedStrings.Admin.Scope.tasks_read
    "tasks.write" -> GeneratedStrings.Admin.Scope.tasks_write
    "timers.read" -> GeneratedStrings.Admin.Scope.timers_read
    "timers.write" -> GeneratedStrings.Admin.Scope.timers_write
    "challenges.read" -> GeneratedStrings.Admin.Scope.challenges_read
    "challenges.write" -> GeneratedStrings.Admin.Scope.challenges_write
    "research.read" -> GeneratedStrings.Admin.Scope.research_read
    "research.write" -> GeneratedStrings.Admin.Scope.research_write
    "calls.read" -> GeneratedStrings.Admin.Scope.calls_read
    "calls.write" -> GeneratedStrings.Admin.Scope.calls_write
    "activity.read" -> GeneratedStrings.Admin.Scope.activity_read
    "activity.write" -> GeneratedStrings.Admin.Scope.activity_write
    "weather.read" -> GeneratedStrings.Admin.Scope.weather_read
    "places.read" -> GeneratedStrings.Admin.Scope.places_read
    else -> null
}
