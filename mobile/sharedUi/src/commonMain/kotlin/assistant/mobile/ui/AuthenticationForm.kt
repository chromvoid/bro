package assistant.mobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import assistant.mobile.core.AuthController
import assistant.mobile.core.AuthField
import assistant.mobile.core.AuthLinkKind
import assistant.mobile.core.AuthMode
import assistant.mobile.core.AuthState
import assistant.mobile.core.GeneratedStrings
import assistant.mobile.design.ui.Spacing
import kotlinx.coroutines.launch

@Composable
fun AuthenticationForm(
    auth: AuthController,
    state: AuthState,
    wait: Long,
    pendingDeletion: Boolean,
    onOpenDeletion: () -> Unit,
    onInvite: () -> Unit,
    onOwnServer: () -> Unit,
    modifier: Modifier = Modifier,
    selectedServer: @Composable (enabled: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    // Secrets deliberately have no Saver and never enter the Activity's saved state.
    var password by remember(state.mode, state.linkKind) { mutableStateOf("") }
    var repeat by remember(state.mode, state.linkKind) { mutableStateOf("") }
    val invite = state.linkKind == AuthLinkKind.Invite
    val submit = {
        val secret = password
        val confirmation = repeat
        password = ""
        repeat = ""
        keyboard?.hide()
        focus.clearFocus()
        scope.launch {
            if (state.mode == AuthMode.Redeem) auth.redeem(secret, confirmation) else auth.signIn(secret)
        }
        Unit
    }
    val tag = if (state.mode == AuthMode.Redeem) "screen_Redeem" else "screen_Login"
    Column(modifier.fillMaxSize().testTag(tag)) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            if (state.mode == AuthMode.SignIn) selectedServer(!state.busy)
            if (pendingDeletion) TextButton(onClick = onOpenDeletion, modifier = Modifier.testTag("login_deletion")) {
                Text(GeneratedStrings.AccountDeletion.check.text)
            }
            when (state.mode) {
                AuthMode.SignIn -> {
                    ScreenTitle(GeneratedStrings.Auth.welcomeBack.text)
                    Text(GeneratedStrings.Auth.signInHint.text)
                    if (state.expired) {
                        Text(GeneratedStrings.Auth.expiredTitle.text, style = MaterialTheme.typography.titleMedium)
                        FormMessage(GeneratedStrings.Auth.expiredText.text, "auth_expired")
                    }
                    AuthTextField(state.login, auth::updateLogin, GeneratedStrings.Auth.login.text, "login_login",
                        enabled = !state.busy, error = state.fieldErrors[AuthField.Login]?.text)
                    PasswordField(password, { password = it }, GeneratedStrings.Auth.password.text, "login_password",
                        enabled = !state.busy, onDone = { if (!state.busy && wait == 0L && password.isNotEmpty()) submit() })
                    state.error?.let { FormMessage(it.text, "auth_error", error = true) }
                    if (wait > 0) FormMessage(GeneratedStrings.Auth.pauseText(wait.toString()).text, "auth_retry")
                    Button(
                        onClick = submit,
                        enabled = !state.busy && wait == 0L && state.login.isNotBlank() && password.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("login_submit"),
                    ) { Text((if (state.busy) GeneratedStrings.Auth.signingIn else GeneratedStrings.Auth.signIn).text) }
                    TextButton(onClick = auth::showRestore, modifier = Modifier.heightIn(min = 48.dp).testTag("login_restore")) {
                        Text(GeneratedStrings.Auth.forgot.text)
                    }
                    OutlinedButton(onClick = onInvite, enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("login_invite")) {
                        Text(GeneratedStrings.NativeServer.inviteTitle.text,
                            modifier = Modifier.fillMaxWidth().wrapContentHeight(), textAlign = TextAlign.Center)
                    }
                    OutlinedButton(onClick = onOwnServer, enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("login_own_server")) {
                        Text(GeneratedStrings.NativeServer.ownTitle.text,
                            modifier = Modifier.fillMaxWidth().wrapContentHeight(), textAlign = TextAlign.Center)
                    }
                }
                AuthMode.Restore -> {
                    ScreenTitle(GeneratedStrings.Auth.restoreTitle.text)
                    Text(GeneratedStrings.Auth.restoreText.text)
                    Text(GeneratedStrings.Auth.restoreLink.text)
                    Button(onClick = auth::showSignIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(GeneratedStrings.Auth.backToSignIn.text)
                    }
                }
                AuthMode.LinkExpired -> {
                    ScreenTitle(GeneratedStrings.Auth.linkExpiredTitle.text)
                    FormMessage(GeneratedStrings.Auth.linkExpiredText.text, "status_message")
                    Button(onClick = auth::showSignIn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(GeneratedStrings.Auth.backToSignIn.text)
                    }
                }
                AuthMode.Redeem -> {
                    ScreenTitle((if (invite) GeneratedStrings.Auth.inviteTitle else GeneratedStrings.Auth.resetTitle).text)
                    Text((if (invite) GeneratedStrings.Auth.inviteHint else GeneratedStrings.Auth.resetHint).text)
                    if (invite) {
                        AuthTextField(state.name, auth::updateName, GeneratedStrings.Auth.name.text, "redeem_name",
                            enabled = !state.busy, error = state.fieldErrors[AuthField.Name]?.text)
                        AuthTextField(state.login, auth::updateLogin, GeneratedStrings.Auth.login.text, "redeem_login",
                            enabled = !state.busy, error = state.fieldErrors[AuthField.Login]?.text)
                        Text(GeneratedStrings.Auth.loginRule.text, style = MaterialTheme.typography.bodySmall)
                    }
                    PasswordField(password, { password = it }, GeneratedStrings.Auth.newPassword.text, "redeem_password",
                        enabled = !state.busy, error = state.fieldErrors[AuthField.Password]?.text)
                    Text(GeneratedStrings.Auth.passwordRule("12").text, style = MaterialTheme.typography.bodySmall)
                    PasswordField(repeat, { repeat = it }, GeneratedStrings.Auth.repeatPassword.text, "redeem_repeat",
                        enabled = !state.busy, error = state.fieldErrors[AuthField.Repeat]?.text)
                    if (invite) {
                        AuthTextField(state.timezone, auth::updateTimezone, GeneratedStrings.Auth.timezone.text, "redeem_timezone",
                            enabled = !state.busy, error = state.fieldErrors[AuthField.Timezone]?.text)
                        Text(GeneratedStrings.Auth.timezoneHint.text, style = MaterialTheme.typography.bodySmall)
                    }
                    state.error?.let { FormMessage(it.text, "auth_error", error = true) }
                    if (wait > 0) FormMessage(GeneratedStrings.Auth.pauseText(wait.toString()).text, "auth_retry")
                    Button(onClick = submit, enabled = !state.busy && wait == 0L && password.isNotEmpty() && repeat.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("redeem_submit")) {
                        Text((if (invite) GeneratedStrings.Auth.acceptInvite else GeneratedStrings.Auth.savePassword).text)
                    }
                    Text(GeneratedStrings.Auth.oneTimeLink.text, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = auth::showSignIn, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(GeneratedStrings.Auth.backToSignIn.text)
                    }
                }
            }
        }
    }
}

@Composable
fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    tag: String,
    enabled: Boolean = true,
    error: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        isError = error != null,
        label = { Text(label) },
        supportingText = error?.let { message -> { Text(message) } },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    tag: String,
    enabled: Boolean = true,
    error: String? = null,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        isError = error != null,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        label = { Text(label) },
        supportingText = error?.let { message -> { Text(message) } },
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
private fun ScreenTitle(title: String) {
    Text(title, modifier = Modifier.semantics { heading() }.testTag("screen_title"),
        style = MaterialTheme.typography.headlineLarge)
}

@Composable
private fun FormMessage(text: String, tag: String, error: Boolean = false) {
    Text(text, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag(tag).semantics {
            liveRegion = if (error) LiveRegionMode.Assertive else LiveRegionMode.Polite
        })
}
