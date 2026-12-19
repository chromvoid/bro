package assistant.mobile.android

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import assistant.mobile.android.ambient.AmbientRuntime
import assistant.mobile.core.recordings.RecordingsController
import assistant.mobile.core.AccountDeletionController
import assistant.mobile.core.AccountDeletionState
import assistant.mobile.core.AuthController
import assistant.mobile.core.AuthLink
import assistant.mobile.core.NativeAuthDestination
import assistant.mobile.core.NativeServerCheckResult
import assistant.mobile.core.NativeServerSwitchResult
import assistant.mobile.core.AuthMode
import assistant.mobile.core.SessionLease
import assistant.mobile.core.SessionManager
import assistant.mobile.core.SettingsController
import assistant.mobile.core.NativeUpdateController
import assistant.mobile.core.ThemePreference
import assistant.mobile.core.assistant.AssistantController
import assistant.mobile.core.today.TodayController
import assistant.mobile.core.today.TodayAttentionController
import assistant.mobile.core.tasks.TasksController
import assistant.mobile.core.tasks.TaskAssistantController
import assistant.mobile.core.tasks.TaskState
import assistant.mobile.core.timers.TimersController
import assistant.mobile.core.notifications.NotificationsController
import assistant.mobile.core.notifications.NativeNotificationCoordinator
import assistant.mobile.core.notifications.notificationDestination
import assistant.mobile.android.notify.AndroidNotifications
import assistant.mobile.android.whoop.WhoopRepository
import assistant.mobile.android.glasses.EvenG2Route
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build
import kotlinx.coroutines.launch
import assistant.mobile.core.food.FoodController
import assistant.mobile.core.food.FoodStatsController
import assistant.mobile.core.devices.DevicesController
import assistant.mobile.core.devices.DisplayController
import assistant.mobile.core.ring.RingCollectorsController
import assistant.mobile.platform.ring.RingController
import assistant.mobile.android.body.assets.AndroidBodyAssetRepository
import assistant.mobile.core.body.BodyPresentationController
import assistant.mobile.core.personal.PersonalController
import assistant.mobile.core.personal.PersonalHistoryController
import assistant.mobile.core.personal.PersonalSourcesController
import assistant.mobile.core.personal.PersonalDdxController
import assistant.mobile.core.personal.PersonalDerivedScore
import assistant.mobile.core.personal.PersonalRecoveryOwner
import assistant.mobile.core.sharing.SharingController
import assistant.mobile.core.challenges.ChallengesController
import assistant.mobile.core.circle.CircleController
import assistant.mobile.core.activity.ActivityController
import assistant.mobile.core.calls.CallsController
import assistant.mobile.core.calls.CallsState
import assistant.mobile.core.calls.CallAudioRoute
import assistant.mobile.core.location.LocationController
import assistant.mobile.core.places.PlacesController
import assistant.mobile.core.speech.SpeechPlaybackController
import assistant.mobile.core.speech.SpeechSettingsController
import assistant.mobile.core.dictation.DictationController
import assistant.mobile.core.photos.ImageAcquisition
import assistant.mobile.core.photos.PhotoNormalizer
import assistant.mobile.core.photos.PhotoAttachmentController
import assistant.mobile.core.photos.PrivateConversationImages
import assistant.mobile.design.R as DesignR
import assistant.mobile.ui.Destination
import assistant.mobile.ui.FamilyDetail
import assistant.mobile.ui.FamilyScreen
import assistant.mobile.ui.NavigationController
import assistant.mobile.ui.PushistikLaunch
import assistant.mobile.android.whoop.WhoopCard
import assistant.mobile.ui.HealthScreen
import assistant.mobile.ui.availableTo
import assistant.mobile.ui.children
import assistant.mobile.ui.nativeDestination
import assistant.mobile.ui.primarySection

val NativeBackgroundKey = SemanticsPropertyKey<Int>("NativeBackground")
const val ASSISTANT_DRAFT_TARGET = "assistant.compose"

/** Account authority controls the entire private navigation tree, including remembered entries. */
@Composable
internal fun NativeApp(
    theme: ThemePreference,
    onThemeChanged: (ThemePreference) -> Unit,
    auth: AuthController,
    settings: SettingsController,
    deletion: AccountDeletionController,
    sessions: SessionManager,
    assistant: AssistantController,
    today: TodayController,
    food: FoodController,
    foodStats: FoodStatsController,
    tasks: TasksController,
    timers: TimersController,
    notifications: NotificationsController,
    notificationDelivery: NativeNotificationCoordinator,
    notificationPlatform: AndroidNotifications,
    taskAssistant: TaskAssistantController,
    taskImages: PrivateConversationImages,
    devices: DevicesController,
    display: DisplayController,
    whoop: WhoopRepository,
    personal: PersonalController,
    personalHistory: PersonalHistoryController,
    personalSources: PersonalSourcesController,
    personalDdx: PersonalDdxController,
    bodyPresentation: BodyPresentationController,
    bodyAssets: AndroidBodyAssetRepository,
    plugins: NativePluginsController,
    circle: CircleController,
    sharing: SharingController,
    challenges: ChallengesController,
    activity: ActivityController,
    location: LocationController,
    places: PlacesController,
    attention: TodayAttentionController,
    dictation: DictationController,
    speech: SpeechPlaybackController,
    speechSettings: SpeechSettingsController,
    dictationPermission: DictationPermissionBridge,
    photos: PhotoAttachmentController,
    images: PrivateConversationImages,
    photoNormalizer: PhotoNormalizer,
    photoAcquisition: ImageAcquisition?,
    fileExport: FileExportBridge,
    onOpenManagement: () -> Unit,
    onAssistantAccess: ((String) -> Unit)? = null,
    appVersion: String,
    updates: NativeUpdateController,
    onInstallPermission: () -> Unit,
    calls: CallsController? = null,
    callPermission: DictationPermissionBridge? = null,
    bluetoothPermission: DictationPermissionBridge? = null,
    callAudioRouteNames: () -> Map<CallAudioRoute, String> = { emptyMap() },
    ambient: AmbientRuntime? = null,
    recordings: RecordingsController? = null,
    ring: RingController? = null,
    ringCollectors: RingCollectorsController? = null,
    serverName: String,
    serverOrigin: String,
    defaultServerOrigin: String,
    checkServer: suspend (String) -> NativeServerCheckResult,
    switchServer: suspend (NativeServerCheckResult.Compatible, AuthLink?) -> NativeServerSwitchResult,
    hasServerData: suspend () -> Boolean,
    serverInvitation: NativeAuthDestination?,
    onServerInvitationHandled: (NativeAuthDestination) -> Unit,
    command: NavigationCommand?,
    onCommandHandled: (NavigationCommand) -> Unit,
    launcherStart: Boolean = false,
) {
    val upgradeContext = LocalContext.current
    var acknowledgeUpgrade by remember { mutableStateOf(LegacyShellUpgrade.needsAcknowledgement(upgradeContext)) }
    if (acknowledgeUpgrade) AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.upgrade_native_title)) },
        text = { Text(stringResource(R.string.upgrade_native_message)) },
        confirmButton = { TextButton(onClick = {
            LegacyShellUpgrade.acknowledge(upgradeContext)
            acknowledgeUpgrade = false
        }, modifier = Modifier.testTag("upgrade_acknowledge")) { Text(stringResource(R.string.upgrade_native_continue)) } },
    )
    FileExportHost(fileExport)
    if (callPermission != null && bluetoothPermission != null) CallPermissions(callPermission, bluetoothPermission)
    val callState = calls?.state?.collectAsStateWithLifecycle()?.value ?: CallsState()
    val callScope = rememberCoroutineScope()
    val lease by sessions.leases.collectAsStateWithLifecycle()
    val identity by sessions.identity.collectAsStateWithLifecycle()
    val authState by auth.state.collectAsStateWithLifecycle()
    val launch = remember {
        if (launcherStart && lease != null && identity != null && !authState.welcome &&
            !acknowledgeUpgrade && android.animation.ValueAnimator.areAnimatorsEnabled()
        ) PushistikLaunch() else null
    }
    // Keep the account's routes while the transient server form replaces their presentation.
    val navigation = key(lease?.namespace, lease?.generation) {
        rememberNavigationController(authState.welcome, tasks::closeEditor)
    }
    val observedDeletion by deletion.state.collectAsStateWithLifecycle()
    val deletionState = observedDeletion.takeIf { lease == null || it.namespace == lease?.namespace }
        ?: AccountDeletionState()
    var showDeletion by rememberSaveable { mutableStateOf(false) }
    // Server invitations and form values stay outside saved navigation and Activity state.
    var serverEntry by remember { mutableStateOf<NativeServerEntry?>(null) }
    var currentServerHasData by remember { mutableStateOf(true) }
    LaunchedEffect(serverEntry, serverInvitation) {
        if (serverEntry != null || serverInvitation != null) {
            currentServerHasData = true
            currentServerHasData = try { hasServerData() } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) { true }
        }
    }
    val closeServerSelection = {
        serverEntry = null
        serverInvitation?.let(onServerInvitationHandled)
        Unit
    }
    val background = MaterialTheme.colorScheme.background
    Surface(
        modifier = Modifier.fillMaxSize().imePadding().testTag("native_root")
            .semantics { this[NativeBackgroundKey] = background.toArgb() },
        color = background,
    ) {
        val activeLease = lease
        val activeIdentity = identity
        when {
            serverEntry != null || serverInvitation != null -> {
                Scaffold(topBar = { NativeAuthHeader() }) { padding ->
                    ServerSelectionScreen(
                        entry = serverEntry ?: NativeServerEntry.Invite,
                        currentName = serverName,
                        currentOrigin = serverOrigin,
                        defaultOrigin = defaultServerOrigin,
                        hasSession = activeLease != null,
                        hasCurrentData = currentServerHasData,
                        check = checkServer,
                        switchServer = switchServer,
                        onRedeem = { link -> auth.acceptLink(link); closeServerSelection() },
                        onClose = closeServerSelection,
                        destination = serverInvitation,
                        modifier = Modifier.padding(padding),
                    )
                }
            }
            authState.signingOut -> {
                Scaffold(topBar = { NativeAuthHeader() }) { padding ->
                    ScreenColumn("screen_SigningOut", Modifier.padding(padding)) {
                        Text(stringResource(R.string.auth_runtime_signing_out), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            (activeLease == null || activeIdentity == null) && (showDeletion || deletionState.status != null) -> {
                Scaffold(topBar = { NativeAuthHeader() }) { padding ->
                    AccountDeletionScreen(deletion, Modifier.padding(padding), statusOnly = true,
                        onFinished = { deletion.acknowledgeCompleted(); showDeletion = false })
                }
            }
            activeLease == null || activeIdentity == null || authState.mode in setOf(AuthMode.Redeem, AuthMode.LinkExpired) -> {
                Scaffold(topBar = { NativeAuthHeader() }) { padding ->
                    AuthenticationScreen(
                        auth = auth,
                        modifier = Modifier.padding(padding),
                        pendingDeletion = deletionState.hasRecovery,
                        onOpenDeletion = { showDeletion = true },
                        serverName = serverName,
                        serverHost = android.net.Uri.parse(serverOrigin).let { uri ->
                            uri.host.orEmpty() + if (uri.port != -1) ":${uri.port}" else ""
                        },
                        onChangeServer = { serverEntry = NativeServerEntry.Custom },
                        onInvite = { serverEntry = NativeServerEntry.Invite },
                        onOwnServer = { serverEntry = NativeServerEntry.Custom },
                    )
                }
            }
            else -> key(activeLease.namespace, activeLease.generation) {
                // Expiry removes this composition; a different account cannot recover its saved UI.
                AppShell(
                    theme, onThemeChanged, auth, settings, deletion, sessions, assistant, today, food, foodStats, tasks, timers, taskAssistant, taskImages, devices, display, whoop, personal, plugins, circle, sharing, challenges, activity, attention, dictation, speech, speechSettings, dictationPermission,
                    photos, images, photoNormalizer, photoAcquisition, fileExport,
                    activeLease, onOpenManagement, appVersion, updates, onInstallPermission,
                    onAssistantAccess,
                    personalHistory, personalSources, personalDdx, bodyPresentation, bodyAssets,
                    notifications, notificationDelivery, notificationPlatform,
                    calls,
                    location, places,
                    ambient, recordings,
                    ring, ringCollectors,
                    serverName, serverOrigin, { serverEntry = NativeServerEntry.Custom },
                    navigation, command, onCommandHandled, launch,
                )
            }
        }
    }
    if (lease != null && calls != null) NativeCallOverlay(callState,
        onAnswer = calls::answer, onDecline = calls::decline, onHangUp = calls::hangUp,
        onToggleMute = calls::toggleMute,
        onRouteChange = { route ->
            callScope.launch {
                if (route != CallAudioRoute.BLUETOOTH || bluetoothPermission?.request() == true) calls.setRoute(route)
            }
        }, routeNames = callAudioRouteNames(), onClearError = calls::clearError)
    if (lease != null && calls != null) NativeCallNotice(callState, onDismiss = calls::clearError)
}

@Composable
private fun AppShell(
    theme: ThemePreference,
    onThemeChanged: (ThemePreference) -> Unit,
    auth: AuthController,
    settings: SettingsController,
    deletion: AccountDeletionController,
    sessions: SessionManager,
    assistant: AssistantController,
    today: TodayController,
    food: FoodController,
    foodStats: FoodStatsController,
    tasks: TasksController,
    timers: TimersController,
    taskAssistant: TaskAssistantController,
    taskImages: PrivateConversationImages,
    devices: DevicesController,
    display: DisplayController,
    whoop: WhoopRepository,
    personal: PersonalController,
    plugins: NativePluginsController,
    circle: CircleController,
    sharing: SharingController,
    challenges: ChallengesController,
    activity: ActivityController,
    attention: TodayAttentionController,
    dictation: DictationController,
    speech: SpeechPlaybackController,
    speechSettings: SpeechSettingsController,
    dictationPermission: DictationPermissionBridge,
    photos: PhotoAttachmentController,
    images: PrivateConversationImages,
    photoNormalizer: PhotoNormalizer,
    photoAcquisition: ImageAcquisition?,
    fileExport: FileExportBridge,
    lease: SessionLease,
    onOpenManagement: () -> Unit,
    appVersion: String,
    updates: NativeUpdateController,
    onInstallPermission: () -> Unit,
    onAssistantAccess: ((String) -> Unit)?,
    personalHistory: PersonalHistoryController,
    personalSources: PersonalSourcesController,
    personalDdx: PersonalDdxController,
    bodyPresentation: BodyPresentationController,
    bodyAssets: AndroidBodyAssetRepository,
    notifications: NotificationsController,
    notificationDelivery: NativeNotificationCoordinator,
    notificationPlatform: AndroidNotifications,
    calls: CallsController?,
    location: LocationController,
    places: PlacesController,
    ambient: AmbientRuntime?,
    recordings: RecordingsController?,
    ring: RingController?,
    ringCollectors: RingCollectorsController?,
    serverName: String,
    serverOrigin: String,
    onChangeServer: () -> Unit,
    navigation: NavigationController,
    command: NavigationCommand?,
    onCommandHandled: (NavigationCommand) -> Unit,
    launch: PushistikLaunch?,
) {
    NotificationsLifecycle(notifications, lease)
    val observedNotifications by notifications.state.collectAsStateWithLifecycle()
    val notificationState = observedNotifications?.takeIf { it.namespace == lease.namespace }
    val notificationDevice by notificationDelivery.state.collectAsStateWithLifecycle()
    val notificationScope = rememberCoroutineScope()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationPlatform.asked = true
        notificationDelivery.refreshState()
        if (granted && sessions.isCurrent(lease)) notificationScope.launch { notificationDelivery.enable() }
    }
    val enableNotifications = {
        if (sessions.isCurrent(lease)) {
            if (Build.VERSION.SDK_INT >= 33 && !notificationPlatform.granted()) {
                notificationPlatform.asked = true
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else notificationScope.launch { notificationDelivery.enable() }
        }
        Unit
    }
    val callState = calls?.state?.collectAsStateWithLifecycle()?.value ?: CallsState()
    val speechState by speech.state.collectAsStateWithLifecycle()
    DevicesLifecycle(devices)
    RingCollectorsLifecycle(ringCollectors)
    val voice = dictation.state.collectAsStateWithLifecycle()
    val dictating by remember(voice) { androidx.compose.runtime.derivedStateOf { voice.value.active } }
    val authState by auth.state.collectAsStateWithLifecycle()
    val identity by sessions.identity.collectAsStateWithLifecycle()
    val ambientState = ambient?.state?.collectAsStateWithLifecycle()?.value
    var showDevices by rememberSaveable { mutableStateOf(false) }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    val observedPlugins by plugins.state.collectAsStateWithLifecycle()
    val pluginState = observedPlugins.takeIf { it.namespace == lease.namespace } ?: NativePluginsState()
    // Voice is an in-memory action: restored route keys never restart the microphone.
    var voiceSequence by remember { mutableStateOf(0L) }
    var dictationRequest by remember { mutableStateOf<Long?>(null) }
    val consumeDictationRequest: (Long) -> Boolean = { request ->
        if (dictationRequest == request) { dictationRequest = null; true } else false
    }
    val openTopLevel: (Destination) -> Unit = { destination ->
        showDevices = false
        showProfile = false
        dictationRequest = null
        navigation.openExternal(destination)
    }
    val widgets = rememberWidgets(lease.namespace)
    val currentDestination = navigation.current
    val taskScreenVisible = when (currentDestination) {
        is Destination.Section -> currentDestination.screen == FamilyScreen.Tasks
        is Destination.TaskList, is Destination.TaskNew -> true
        is Destination.Detail -> currentDestination.screen in setOf(FamilyDetail.Task, FamilyDetail.SharedList)
        else -> false
    }
    val tasksLifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(tasks, lease, tasksLifecycle, taskScreenVisible) {
        val observer = LifecycleEventObserver { _, event ->
            if (taskScreenVisible) when (event) {
                Lifecycle.Event.ON_START -> tasks.activate()
                Lifecycle.Event.ON_STOP -> tasks.deactivate()
                else -> Unit
            }
        }
        tasksLifecycle.addObserver(observer)
        if (taskScreenVisible && tasksLifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) tasks.activate()
        onDispose {
            tasksLifecycle.removeObserver(observer)
            if (taskScreenVisible) tasks.deactivate()
        }
    }
    LaunchedEffect(currentDestination) {
        if (currentDestination.primarySection() != FamilyScreen.Assistant) dictationRequest = null
    }
    val dictate = {
        if (navigation.current.primarySection() != FamilyScreen.Assistant) {
            openTopLevel(Destination.Section(FamilyScreen.Assistant))
        }
        voiceSequence += 1
        dictationRequest = voiceSequence
    }
    val writableRing = ring.takeIf { identity?.scopes?.contains("personal.write") == true }
    RingScreenLifecycle(writableRing, showDevices || navigation.current == Destination.Section(FamilyScreen.Devices))
    val fixAssistantAccess = onAssistantAccess.takeIf { identity?.systemAdmin == true }
    val currentOpenManagement = rememberUpdatedState(onOpenManagement)
    LaunchedEffect(authState.welcome, command, identity) {
        navigation.welcome(authState.welcome)
        if (authState.welcome || command == null || identity == null) return@LaunchedEffect
        val target = command.destination
        if (sessions.isCurrent(lease) && (command.owner == null || sessions.isCurrent(command.owner))) {
            showDevices = false
            showProfile = false
            dictationRequest = null
            when {
                target == null -> showProfile = true
                !target.availableTo(identity?.scopes.orEmpty()) -> navigation.push(Destination.Section(FamilyScreen.NoAccess))
                else -> navigation.openExternal(target)
            }
        }
        onCommandHandled(command)
    }
    val openDisplay = { id: String ->
        val destination = Destination.Detail(FamilyDetail.Device, id)
        navigation.push(destination)
        Unit
    }
    val deviceRevoked = {
        if (navigation.current is Destination.Detail) navigation.pop()
        navigation.push(Destination.Section(FamilyScreen.Devices))
    }
    val openTask: (String, String) -> Unit = { id, tab ->
        navigation.push(Destination.Detail(FamilyDetail.Task, id, taskTab = tab))
    }
    val replaceTask: (String, String) -> Unit = { id, tab ->
        val destination = navigation.current as? Destination.Detail
        if (destination?.screen == FamilyDetail.Task) {
            navigation.replace(destination.copy(id = id, taskTab = tab))
        }
    }
    val createTask: (String?, TaskState) -> Unit = { listId, initialState ->
        navigation.push(Destination.TaskNew(listId, initialState))
    }
    val openPersonalSource = { id: String ->
        navigation.push(Destination.Detail(FamilyDetail.PersonalSource, id))
    }
    val openPersonalSourceRow = { source: String, row: String ->
        navigation.push(Destination.Detail(FamilyDetail.PersonalSourceRow, row, source))
    }
    val openPersonalHistory = {
        navigation.push(Destination.Section(FamilyScreen.PersonalHistory))
    }
    val openPersonalDerived = { score: PersonalDerivedScore ->
        navigation.push(Destination.PersonalHistory("derived_scores", score.resultId))
    }
    val openSourceHistory = { metric: String, period: Int ->
        navigation.push(Destination.PersonalHistory(metric = metric, period = period))
    }
    val toCircle = { openTopLevel(Destination.Section(FamilyScreen.Circle)) }
    val toAssistant = { openTopLevel(Destination.Section(FamilyScreen.Assistant)) }
    val openChannel = { id: String -> navigation.push(Destination.Detail(FamilyDetail.Channel, id)) }
    val openSpace = { id: String -> navigation.push(Destination.Detail(FamilyDetail.Space, id)) }
    val navigatePlugin = navigation::plugin
    NavigationScaffold(
        navigation = navigation,
        scopes = identity?.scopes.orEmpty(),
        onVoice = dictate,
        panels = { navigationBarInset ->
            NativeCallElsewhere(callState, onHangUp = { calls?.hangUp() })
            SpeechPlayerPanel(speech, onOpenSettings = { navigation.push(Destination.Section(FamilyScreen.SpeechSettings)) },
                navigationBarInset = navigationBarInset)
        },
        leading = { TodayPushistik(launch, toAssistant) },
        actions = {
            NativeShellActions(identity, notificationState?.unread ?: 0,
                onDevices = { showDevices = true },
                onNotifications = { navigation.push(Destination.Section(FamilyScreen.Notifications)) },
                onProfile = { showProfile = true })
        },
    ) { owner, destination ->
        val isCurrent = owner == navigation.tab && destination == navigation.current
        val goBack: () -> Unit = {
            if (owner == navigation.tab && destination == navigation.current) navigation.pop()
        }
        @Composable
        fun Chat(message: String? = null, recovery: String? = null) {
            AssistantScreen(assistant, circle, lease, dictation, dictationPermission, speech = speech,
                timezone = identity?.timezone ?: "UTC",
                photos = photos, images = images, photoNormalizer = photoNormalizer,
                photoAcquisition = photoAcquisition, fileExport = fileExport,
                onSpeechSettings = { navigation.push(Destination.Section(FamilyScreen.SpeechSettings)) },
                initialMessageId = message, initialRecoveryKey = recovery,
                dictationRequest = dictationRequest.takeIf { isCurrent },
                onDictationRequestHandled = { request ->
                    navigation.tab == owner && navigation.current == destination && consumeDictationRequest(request)
                },
                onFixAccess = fixAssistantAccess)
        }
        if (!destination.availableTo(identity?.scopes.orEmpty())) {
            NoAccessScreen(goBack)
            return@NavigationScaffold
        }
        when (destination) {
            Destination.Glasses -> { EvenG2Route(onBack = goBack) }
            is Destination.Section -> {
                @Composable
                fun DeviceConnections(close: () -> Unit) {
                    if ("personal.write" !in identity?.scopes.orEmpty()) return
                    val timezone = identity?.timezone ?: "UTC"
                    whoop?.let { WhoopCard(it, timezone, accountUser = lease.namespace.userId) }
                    writableRing?.let { device ->
                        RingScreenLifecycle(device, true)
                        RingCard(device, timezone, ringCollectors, lease) { metric ->
                            close()
                            openSourceHistory(metric, 7)
                        }
                    }
                }
                val navigate = { screen: FamilyScreen ->
                    val target = Destination.Section(screen)
                    if (screen == FamilyScreen.Assistant) openTopLevel(target) else navigation.push(target)
                    Unit
                }
                when (destination.screen) {
                    FamilyScreen.Today -> {
                        TodayScreen(today, lease, navigate, widgets = widgets, open = navigation::push,
                            onOpenFood = { date -> navigation.push(Destination.FoodDay(date, openAdd = true)) },
                            onOpenTask = { id -> navigation.push(Destination.Detail(FamilyDetail.Task, id)) },
                            recordingsCard = {
                                if (ambient != null && ambientState != null) {
                                    TodayRecordingsCard(ambientState, onClearQueue = { ambient.clear() },
                                        onRecordings = { navigate(FamilyScreen.Recordings) })
                                }
                            },
                        )
                    }
                    FamilyScreen.Health -> HealthScreen(
                        today.health, lease, identity?.timezone ?: "UTC",
                        scopes = identity?.scopes.orEmpty(), open = navigation::push, topBar = { NativeTopBar(it) },
                        connections = { close ->
                            PersonalConnectionsSheet(close, openPersonalSource) { DeviceConnections(it) }
                        })
                    FamilyScreen.Settings -> SettingsScreen(
                        settings, sessions, auth, navigate,
                        appVersion, updates, onInstallPermission,
                        serverName, serverOrigin, onChangeServer,
                    )
                    FamilyScreen.Management, FamilyScreen.ManagementUsers, FamilyScreen.Moderation,
                    FamilyScreen.Audit -> ManagementScreen(
                        destination.screen, settings.management, sessions, lease, navigate,
                        { currentOpenManagement.value() },
                    )
                    FamilyScreen.Notifications -> NotificationsScreen(notifications, lease, attention,
                        onRecover = { entry ->
                            when (entry.requiredScope) {
                                "nutrition.read" -> navigation.push(Destination.FoodDay())
                                "tasks.read" -> navigation.push(Destination.Section(FamilyScreen.Tasks))
                                "timers.read" -> navigation.push(Destination.Section(FamilyScreen.Timers))
                                "personal.read" -> navigation.push(Destination.PersonalEntry(recoveryKey = entry.key))
                                "activity.read" -> navigation.push(Destination.ActivityEntry(recoveryKey = entry.key))
                                else -> openTopLevel(Destination.AssistantEntry(recoveryKey = entry.key))
                            }
                        },
                        onOpen = { notification -> notificationDestination(notification.link)?.let { target ->
                            val route = target.nativeDestination()
                            if (route.availableTo(identity?.scopes.orEmpty())) openTopLevel(route)
                            else navigation.push(Destination.Section(FamilyScreen.NoAccess))
                        } })
                    FamilyScreen.NotificationSettings -> NotificationSettingsScreen(notifications, lease,
                        notificationDevice, onEnable = enableNotifications,
                        onDisable = { notificationScope.launch { notificationDelivery.disable() } })
                    FamilyScreen.SpeechSettings -> SpeechSettingsScreen(
                        speechSettings,
                        onPreview = { connection, voice, model -> if (!dictation.state.value.active) speech.preview(connection, voice, model) },
                        onStopPreview = { if (speech.state.value.key == "preview") speech.stop() },
                        previewPlaying = speechState.active && speechState.key == "preview",
                        previewProblem = speechState.problem?.let(::speechProblemLabel).takeIf { speechState.key == "preview" },
                    )
                    FamilyScreen.Recordings -> if (recordings != null) RecordingsScreen(recordings, lease,
                        playbackAllowed = !callState.busy && !dictating, onBeforePlayback = speech::stop)
                        else SectionScreen(FamilyScreen.Recordings, navigate)
                    FamilyScreen.Capabilities -> CapabilitiesScreen(settings, sessions)
                    FamilyScreen.Devices -> DevicesScreen(devices, lease, openDisplay,
                        timezone = identity?.timezone ?: "UTC",
                        whoop = whoop.takeIf { "personal.write" in identity?.scopes.orEmpty() },
                        onOpenGlasses = { navigation.push(Destination.Glasses) },
                        ring = writableRing, ringCollectors = ringCollectors,
                        onOpenRingOriginals = { metric -> openSourceHistory(metric, 7) })
                    FamilyScreen.Food -> FoodScreen(food, lease,
                        onOpenStats = { navigate(FamilyScreen.FoodStats) },
                        onOpenAssistant = { navigate(FamilyScreen.Assistant) })
                    FamilyScreen.FoodStats -> FoodStatsScreen(foodStats, lease, onBack = goBack)
                    FamilyScreen.Tasks -> TasksScreen(tasks, lease, taskImages, openTask, createTask,
                        onListAccess = { id -> navigation.push(Destination.Detail(FamilyDetail.ListAccess, id)) })
                    FamilyScreen.Timers -> TimersScreen(timers, lease,
                        onOpenTask = { id -> navigation.push(Destination.Detail(FamilyDetail.Task, id)) })
                    FamilyScreen.Personal -> PersonalScreen(personal, lease,
                        onOpenProfile = { navigate(FamilyScreen.Profile) },
                        onOpenGoals = { navigate(FamilyScreen.Goals) },
                        onOpenHistory = openPersonalHistory,
                        onOpenSources = { navigate(FamilyScreen.Sources) },
                        onOpenDerived = openPersonalDerived, bodyPresentation = bodyPresentation, bodyAssets = bodyAssets)
                    FamilyScreen.Activity -> ActivityScreen(activity, lease,
                        onOpenSession = { id -> navigation.push(Destination.Detail(FamilyDetail.ActivitySession, id)) },
                        onNewSession = { navigation.push(Destination.ActivityEntry(newSession = true)) },
                        ringController = ring.takeIf { identity?.scopes?.contains("personal.read") == true })
                    FamilyScreen.Places -> PlacesScreen(places, lease,
                        onDay = { date -> navigation.push(Destination.Detail(FamilyDetail.PlacesDay, date)) })
                    FamilyScreen.LocationSettings -> LocationSettingsScreen(location, lease,
                        timezone = identity?.timezone ?: "UTC")
                    FamilyScreen.Profile -> PersonalProfileScreen(personal, lease)
                    FamilyScreen.Goals -> PersonalGoalsScreen(personal, lease, onProfile = { navigate(FamilyScreen.Profile) })
                    FamilyScreen.PersonalHistory -> PersonalHistoryScreen(personalHistory, lease, onBack = goBack,
                        bodyPresentation = bodyPresentation, bodyAssets = bodyAssets, onOpenProfile = { navigate(FamilyScreen.Profile) })
                    FamilyScreen.Sources -> PersonalSourcesScreen(personalSources, lease, openPersonalSource, openSourceHistory) { close ->
                        DeviceConnections(close)
                    }
                    FamilyScreen.Circle, FamilyScreen.Spaces -> CircleScreen(circle, lease,
                        onFriends = { navigate(FamilyScreen.Friends) }, onSpace = openSpace, onChannel = openChannel,
                        onShared = { navigate(FamilyScreen.Shared) })
                    FamilyScreen.Friends -> CircleFriendsScreen(circle, lease, onChannel = openChannel)
                    FamilyScreen.SharingSettings -> SharingScreen(sharing, lease,
                        onMembers = { id -> navigation.push(Destination.Detail(FamilyDetail.SpaceMembers, id)) },
                        onList = { id -> navigation.push(Destination.TaskList(id)) },
                        onFriends = { navigate(FamilyScreen.Friends) })
                    FamilyScreen.Shared -> SharedScreen(sharing, lease,
                        onOpen = { id -> if (id == null) navigate(FamilyScreen.Shared)
                            else navigation.push(Destination.SharedProjection(id)) })
                    FamilyScreen.Assistant -> Chat()
                    FamilyScreen.AccountDeletion -> AccountDeletionScreen(deletion, account = lease.namespace)
                    FamilyScreen.Welcome -> WelcomeScreen(sessions) {
                        auth.dismissWelcome()
                        openTopLevel(Destination.Section(it))
                    }
                    FamilyScreen.NoAccess -> NoAccessScreen { navigate(FamilyScreen.Today) }
                    else -> SectionScreen(destination.screen, navigate)
                }
            }
            is Destination.AssistantEntry -> Chat(recovery = destination.recoveryKey)
            is Destination.FoodDay -> {
                FoodScreen(food, lease, initialDate = destination.date, openAdd = destination.openAdd, onAddClosed = goBack,
                    onOpenStats = { navigation.push(Destination.Section(FamilyScreen.FoodStats)) },
                    onOpenAssistant = { openTopLevel(Destination.Section(FamilyScreen.Assistant)) })
            }
            is Destination.TaskList -> {
                TasksScreen(tasks, lease, taskImages, openTask, createTask, initialListId = destination.id,
                    onListAccess = { id -> navigation.push(Destination.Detail(FamilyDetail.ListAccess, id)) })
            }
            is Destination.TaskNew -> {
                TaskDetailScreen(tasks, taskAssistant, timers, lease, taskImages, photoNormalizer,
                    photoAcquisition, fileExport, isCurrent = isCurrent,
                    initialListId = destination.listId,
                    initialState = destination.initialState, onOpenTask = replaceTask, onClose = goBack)
            }
            is Destination.SharedProjection -> {
                SharedScreen(sharing, lease, sharedId = destination.id, initialDay = destination.day,
                    onOpen = { id -> if (id == null) goBack() else navigation.push(Destination.SharedProjection(id)) })
            }
            Destination.TimerNew, is Destination.Timer -> {
                TimersScreen(timers, lease, onOpenTask = { id -> navigation.push(Destination.Detail(FamilyDetail.Task, id)) },
                    initialTimerId = (destination as? Destination.Timer)?.id, createFirst = destination == Destination.TimerNew)
            }
            is Destination.Reminder -> {
                TimersScreen(timers, lease, onOpenTask = { id -> navigation.push(Destination.Detail(FamilyDetail.Task, id)) },
                    initialReminderId = destination.id)
            }
            is Destination.PersonalEntry -> {
                LaunchedEffect(destination.recoveryKey, lease) {
                    destination.recoveryKey?.let { recoveryKey ->
                        val target = runCatching { personal.recoveryOwner(recoveryKey) }.getOrNull()
                        val screen = when (target) {
                            PersonalRecoveryOwner.History -> FamilyScreen.PersonalHistory
                            PersonalRecoveryOwner.Sources -> FamilyScreen.Sources
                            else -> null
                        }
                        if (screen != null && sessions.isCurrent(lease) && navigation.tab == owner && navigation.current == destination) {
                            navigation.replace(Destination.Section(screen))
                        }
                    }
                }
                PersonalScreen(personal, lease,
                    onOpenProfile = { navigation.push(Destination.Section(FamilyScreen.Profile)) },
                    onOpenGoals = { navigation.push(Destination.Section(FamilyScreen.Goals)) },
                    onOpenHistory = openPersonalHistory,
                    onOpenSources = { navigation.push(Destination.Section(FamilyScreen.Sources)) },
                    onOpenDerived = openPersonalDerived,
                    openWeight = destination.openWeight, recoveryKey = destination.recoveryKey,
                    bodyPresentation = bodyPresentation, bodyAssets = bodyAssets)
            }
            is Destination.PersonalHistory -> {
                PersonalHistoryScreen(personalHistory, lease, onBack = goBack,
                    initialMetric = destination.metric, initialResultId = destination.resultId,
                    initialPeriod = destination.period, initialEnd = destination.endDay, bodyPresentation = bodyPresentation, bodyAssets = bodyAssets,
                    onOpenProfile = { navigation.push(Destination.Section(FamilyScreen.Profile)) })
            }
            is Destination.Plugin -> {
                NativePluginScreen(plugins, destination.installation, destination.screen, destination.coin) { screen, coin ->
                    navigatePlugin(destination.installation, screen, coin)
                }
            }
            is Destination.ActivityEntry -> {
                if (destination.newSession) ActivitySessionScreen(activity, lease, null, goBack)
                else ActivityScreen(activity, lease,
                    onOpenSession = { id -> navigation.push(Destination.Detail(FamilyDetail.ActivitySession, id)) },
                    onNewSession = { navigation.push(Destination.ActivityEntry(newSession = true)) },
                    initialDay = destination.day, journalPeriod = destination.journalPeriod,
                    recoveryKey = destination.recoveryKey,
                    ringController = ring.takeIf { identity?.scopes?.contains("personal.read") == true })
            }
            is Destination.Detail -> {
                if (destination.screen == FamilyDetail.AssistantMessage) {
                    Chat(message = destination.id)
                } else if (destination.screen == FamilyDetail.ActivitySession) {
                    ActivitySessionScreen(activity, lease, destination.id, goBack)
                } else if (destination.screen == FamilyDetail.PlacesDay) {
                    PlaceDayScreen(places, lease, destination.id, goBack)
                } else if (destination.screen == FamilyDetail.Task) {
                    TaskDetailScreen(tasks, taskAssistant, timers, lease, taskImages, photoNormalizer,
                        photoAcquisition, fileExport, isCurrent = isCurrent,
                        taskId = destination.id,
                        initialTab = destination.taskTab, onOpenTask = replaceTask, onClose = goBack)
                } else if (destination.screen == FamilyDetail.SharedList) {
                    TasksScreen(tasks, lease, taskImages, openTask, createTask, initialListId = destination.id,
                        onListAccess = { id -> navigation.push(Destination.Detail(FamilyDetail.ListAccess, id)) })
                } else if (destination.screen == FamilyDetail.Device) {
                    DisplayScreen(display, lease, destination.id, deviceRevoked,
                        timezone = identity?.timezone ?: "UTC")
                } else if (destination.screen == FamilyDetail.PersonalSource) {
                    PersonalSourceScreen(personalSources, personalDdx, lease, destination.id,
                        openPersonalSourceRow, openSourceHistory)
                } else if (destination.screen == FamilyDetail.PersonalSourceRow) {
                    PersonalSourceDataScreen(personalSources, lease, requireNotNull(destination.parentId),
                        destination.id, openSourceHistory)
                } else if (destination.screen == FamilyDetail.PluginScreen) {
                    NativePluginScreen(plugins, destination.id, destination.parentId ?: "home", null) { screen, coin ->
                        navigatePlugin(destination.id, screen, coin)
                    }
                } else if (destination.screen == FamilyDetail.Channel) {
                    CircleChatScreen(circle, lease, destination.id, toCircle, toAssistant,
                        timezone = identity?.timezone ?: "UTC",
                        onCall = calls?.takeIf { identity?.scopes?.containsAll(setOf("calls.read", "calls.write")) == true }
                            ?.let { it::dial }, callsBusy = callState.busy)
                } else if (destination.screen == FamilyDetail.Space) {
                    CircleSpaceScreen(circle, lease, destination.id,
                        onMembers = { navigation.push(Destination.Detail(FamilyDetail.SpaceMembers, destination.id)) },
                        onChannel = openChannel,
                        onList = { id -> navigation.push(Destination.TaskList(id)) },
                        onToCircle = toCircle, onToAssistant = toAssistant,
                        onChallenges = { navigation.push(Destination.Detail(FamilyDetail.SpaceChallenges, destination.id)) },
                        canReadChallenges = "challenges.read" in identity?.scopes.orEmpty())
                } else if (destination.screen == FamilyDetail.SpaceChallenges) {
                    ChallengesScreen(challenges, lease, destination.id,
                        onChallenge = { id -> navigation.push(Destination.Detail(FamilyDetail.Challenge, id)) },
                        onToCircle = toCircle, onToAssistant = toAssistant)
                } else if (destination.screen == FamilyDetail.Challenge) {
                    ChallengeScreen(challenges, lease, destination.id,
                        onFood = { navigation.push(Destination.Section(FamilyScreen.Food)) },
                        onToCircle = toCircle, onToAssistant = toAssistant)
                } else if (destination.screen == FamilyDetail.ListAccess) {
                    ListGrantsScreen(sharing, lease, destination.id)
                } else if (destination.screen == FamilyDetail.SpaceMembers) {
                    CircleMembersScreen(circle, lease, destination.id, toCircle, toAssistant)
                } else PlaceholderScreen(destination.screen.title)
            }
        }
    }
    if (launch?.active == true) {
        if (currentDestination == Destination.Section(FamilyScreen.Today) && !callState.busy && !dictating) {
            PushistikAwakening(launch)
        } else {
            LaunchedEffect(launch) { launch.active = false }
        }
    }
    if (showProfile) identity?.let { viewer ->
        // Keep the sheet mounted while the target enters behind it.
        fun openFromProfile(destination: Destination) {
            dictationRequest = null
            navigation.push(destination)
        }
        NativeProfileSheet(viewer, plugins, pluginState, theme, onThemeChanged,
            onDismiss = { showProfile = false },
            onOpen = { openFromProfile(Destination.Section(it)) }, onPlugin = { openFromProfile(Destination.Plugin(it)) },
            onLogout = { notificationScope.launch { auth.signOut() } })
    }
    if (showDevices) DevicesSheet(devices, lease, onDismiss = { showDevices = false },
        onOpenDisplay = openDisplay, timezone = identity?.timezone ?: "UTC", whoop = whoop,
        onOpenGlasses = { navigation.push(Destination.Glasses) },
        onOpenSource = { source ->
            if (source == null) navigation.push(Destination.Section(FamilyScreen.Sources))
            else openPersonalSource(source)
        }, ring = writableRing, ringCollectors = ringCollectors,
        onOpenRingOriginals = { metric -> openSourceHistory(metric, 7) })
}

/** Radio commands belong to a visible ring screen and its current native session. */
@Composable
private fun RingScreenLifecycle(controller: RingController?, visible: Boolean) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(controller, lifecycle, visible) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller?.setForegroundVisible(visible)
                Lifecycle.Event.ON_STOP -> controller?.setForegroundVisible(false)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        controller?.setForegroundVisible(visible && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        onDispose { lifecycle.removeObserver(observer); controller?.setForegroundVisible(false) }
    }
}

@Composable
private fun RingCollectorsLifecycle(controller: RingCollectorsController?) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(controller, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller?.activate()
                Lifecycle.Event.ON_STOP -> controller?.deactivate()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) controller?.activate()
        onDispose { lifecycle.removeObserver(observer); controller?.deactivate() }
    }
}

@Composable
private fun DevicesLifecycle(controller: DevicesController) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(controller, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> controller.activate()
                Lifecycle.Event.ON_STOP -> controller.deactivate()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) controller.activate()
        onDispose { lifecycle.removeObserver(observer); controller.deactivate() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NativeAuthHeader() {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
        title = { Text(stringResource(DesignR.string.app_title), style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            Image(painterResource(R.drawable.ic_bro_foreground), contentDescription = null,
                modifier = Modifier.padding(start = 12.dp).size(48.dp))
        },
    )
}

@Composable
private fun SectionScreen(screen: FamilyScreen, onNavigate: (FamilyScreen) -> Unit) {
    ScreenColumn("screen_${screen.name}", title = screen.title) {
        UnavailableCard()
        screen.children().forEach { child ->
            Button(onClick = { onNavigate(child) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_${child.name}")) {
                Text(stringResource(child.title))
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: Int) {
    ScreenColumn("screen_Placeholder", title = title) {
        UnavailableCard()
    }
}
