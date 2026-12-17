package assistant.mobile.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import assistant.mobile.core.AuthController
import assistant.mobile.core.AuthMode
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.core.LocalizedString
import assistant.mobile.core.SessionManager
import assistant.mobile.ui.AuthenticationForm
import assistant.mobile.ui.FamilyScreen

@Composable
internal fun AuthenticationScreen(
    auth: AuthController,
    modifier: Modifier = Modifier,
    pendingDeletion: Boolean,
    onOpenDeletion: () -> Unit,
    serverName: String,
    serverHost: String,
    onChangeServer: () -> Unit,
    onInvite: () -> Unit,
    onOwnServer: () -> Unit,
) {
    val state by auth.state.collectAsStateWithLifecycle()
    BackHandler(enabled = state.mode != AuthMode.SignIn) {
        if (state.mode != AuthMode.Redeem || !state.busy) auth.showSignIn()
    }
    val wait = retrySeconds(state.retryAtMillis)
    AuthenticationForm(
        auth, state, wait, pendingDeletion, onOpenDeletion, onInvite, onOwnServer,
        localized = { localized(it) }, modifier = modifier,
    ) { enabled -> SelectedServerRow(serverName, serverHost, onChangeServer, enabled) }
}

@Composable
internal fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: LocalizedString,
    tag: String,
    enabled: Boolean = true,
    error: LocalizedString? = null,
) {
    assistant.mobile.ui.AuthTextField(value, onValueChange, localized(label), tag, enabled,
        error?.let { localized(it) })
}

@Composable
internal fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: LocalizedString,
    tag: String,
    enabled: Boolean = true,
    error: LocalizedString? = null,
    onDone: () -> Unit = {},
) {
    assistant.mobile.ui.PasswordField(value, onValueChange, localized(label), tag, enabled,
        error?.let { localized(it) }, onDone)
}

@Composable
internal fun WelcomeScreen(sessions: SessionManager, onNavigate: (FamilyScreen) -> Unit) {
    val identity by sessions.identity.collectAsStateWithLifecycle()
    ScreenColumn("screen_Welcome") {
        ScreenTitle(localized(GeneratedStrings.Welcome.title(identity?.name.orEmpty())))
        Text(localized(GeneratedStrings.Welcome.text))
        val starts = buildList {
            add(Triple(FamilyScreen.Assistant, GeneratedStrings.Welcome.ask, GeneratedStrings.Welcome.askText))
            if (identity?.scopes?.contains("nutrition.write") == true)
                add(Triple(FamilyScreen.Food, GeneratedStrings.Welcome.food, GeneratedStrings.Welcome.foodText))
            if (identity?.scopes?.contains("tasks.write") == true)
                add(Triple(FamilyScreen.Tasks, GeneratedStrings.Welcome.task, GeneratedStrings.Welcome.taskText))
        }
        starts.forEach { (screen, title, description) ->
            Button(onClick = { onNavigate(screen) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Column { Text(localized(title)); Text(localized(description), style = MaterialTheme.typography.bodySmall) }
            }
        }
        TextButton(onClick = { onNavigate(FamilyScreen.Today) }, modifier = Modifier.heightIn(min = 48.dp).testTag("welcome_continue")) {
            Text(localized(GeneratedStrings.Welcome.later))
        }
    }
}

@Composable
internal fun NoAccessScreen(onToday: () -> Unit) {
    ScreenColumn("screen_NoAccess") {
        ScreenTitle(localized(GeneratedStrings.State.noAccessTitle))
        Text(localized(GeneratedStrings.State.noAccessText))
        Button(onClick = onToday, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(localized(GeneratedStrings.Nav.today))
        }
    }
}
