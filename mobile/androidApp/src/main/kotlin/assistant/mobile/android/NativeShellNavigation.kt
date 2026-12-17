package assistant.mobile.android

import android.os.Trace
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import assistant.mobile.core.NativeIdentity
import assistant.mobile.core.ThemePreference
import assistant.mobile.design.R as DesignR
import assistant.mobile.design.navigationBarContainer
import assistant.mobile.design.ui.NavigationMotion
import assistant.mobile.design.ui.QuickActionRow
import assistant.mobile.design.ui.QuickActionTile
import assistant.mobile.design.ui.SegmentedChoice
import assistant.mobile.design.ui.Spacing
import assistant.mobile.ui.Destination
import assistant.mobile.ui.FamilyScreen
import assistant.mobile.ui.NavigationController
import assistant.mobile.ui.NavigationTarget
import assistant.mobile.ui.TabDisplay
import assistant.mobile.ui.isTopLevel
import assistant.mobile.ui.primaryNavigation
import assistant.mobile.ui.secondaryNavigation
import assistant.mobile.ui.traceLabel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NavigationScaffold(
    navigation: NavigationController,
    scopes: List<String>,
    onVoice: () -> Unit,
    panels: @Composable (Boolean) -> Unit,
    leading: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    screen: @Composable (FamilyScreen, Destination) -> Unit,
) {
    val imeVisible = WindowInsets.isImeVisible
    val tabBarVisible = navigation.current.hasTabBar() && !imeVisible
    val density = LocalDensity.current
    var panelsHeight by remember { mutableStateOf(0.dp) }
    var tabHeight by remember { mutableStateOf(0.dp) }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        bottomBar = {
            Column {
                Column(Modifier.onSizeChanged { panelsHeight = with(density) { it.height.toDp() } }) {
                    panels(!tabBarVisible)
                }
                if (tabBarVisible) {
                    Box(Modifier.onSizeChanged { tabHeight = with(density) { it.height.toDp() } }) {
                        NativeTabBar(scopes, navigation.tab,
                            onOpen = navigation::selectTab, onVoice = onVoice)
                    }
                }
            }
        },
    ) { padding ->
        val render: @Composable (FamilyScreen, Destination) -> Unit = { owner, destination ->
            val topLevel = destination.isTopLevel()
            val chrome = ScreenChrome(
                onBack = if (topLevel || destination == Destination.Section(FamilyScreen.Welcome)) null else navigation::pop,
                consumeReselect = if (navigation.wantsScroll(owner, destination)) navigation::consumeScroll else null,
                leading = if (destination == Destination.Section(FamilyScreen.Today)) leading else null,
                actions = { if (topLevel) actions() },
            )
            CompositionLocalProvider(LocalScreenChrome provides chrome) {
                val firstDraw = remember(destination) { FirstSceneDraw(destination) }
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                DisposableEffect(lifecycle, destination) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) firstDraw.resumed()
                    }
                    lifecycle.addObserver(observer)
                    onDispose { lifecycle.removeObserver(observer) }
                }
                // Read bar heights in layout and keep each scene's own bottom inset.
                val reserveTabs = destination.hasTabBar() && !imeVisible
                val insets = remember(padding, reserveTabs) {
                    object : PaddingValues by padding {
                        override fun calculateBottomPadding() = panelsHeight + if (reserveTabs) tabHeight else 0.dp
                    }
                }
                Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)
                    .background(MaterialTheme.colorScheme.background)
                    .drawWithContent { firstDraw.draw { drawContent() } }) {
                    screen(owner, destination)
                }
            }
        }
        TabDisplay(navigation, render)
    }
}

internal fun Destination.hasTabBar() = this != Destination.Glasses

private val motionEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

internal class FirstSceneDraw(destination: Destination) {
    private val label = destination.traceLabel()
    private var first = true

    fun resumed() {
        Trace.beginSection("Bro.resumed.$label")
        Trace.endSection()
    }

    inline fun draw(content: () -> Unit) {
        if (!first) return content()
        first = false
        Trace.beginSection("Bro.firstDraw.$label")
        try { content() } finally { Trace.endSection() }
    }
}

private val NavigationTarget.icon: Int
    get() = when (screen) {
        FamilyScreen.Today -> DesignR.drawable.lucide_house
        FamilyScreen.Food -> DesignR.drawable.lucide_utensils
        FamilyScreen.Tasks -> DesignR.drawable.lucide_list_todo
        FamilyScreen.Assistant -> DesignR.drawable.lucide_message_circle
        FamilyScreen.Timers -> DesignR.drawable.lucide_timer
        FamilyScreen.Recordings -> DesignR.drawable.lucide_audio_lines
        FamilyScreen.Circle -> DesignR.drawable.lucide_users
        FamilyScreen.Activity -> DesignR.drawable.lucide_dumbbell
        FamilyScreen.Personal -> DesignR.drawable.lucide_user
        FamilyScreen.Places -> DesignR.drawable.lucide_route
        FamilyScreen.Settings -> DesignR.drawable.lucide_settings
        else -> error("No navigation icon for $screen")
    }

@Composable
internal fun NativeTabBar(
    scopes: List<String>,
    selected: FamilyScreen?,
    onOpen: (FamilyScreen) -> Unit,
    onVoice: () -> Unit,
) {
    val tabs = primaryNavigation.filter { it.availableTo(scopes) }
    val voiceIndex = (tabs.size + 1) / 2
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(
            modifier = Modifier.testTag("native_tab_bar"),
            containerColor = MaterialTheme.colorScheme.navigationBarContainer,
            tonalElevation = 0.dp,
        ) {
            for (index in 0..tabs.size) {
                if (index == voiceIndex) {
                    // Material 3's navigation cells are 80 dp; the action stays centred in its own cell.
                    Box(Modifier.weight(1f).height(80.dp), contentAlignment = Alignment.Center) {
                        FilledIconButton(onClick = onVoice, shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.size(48.dp).testTag("voice_tab")) {
                            Icon(painterResource(DesignR.drawable.lucide_mic), stringResource(DesignR.string.dictation_start))
                        }
                    }
                }
                if (index < tabs.size) {
                    val tab = tabs[index]
                    NavigationBarItem(
                        selected = selected == tab.screen,
                        onClick = { onOpen(tab.screen) },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(stringResource(tab.screen.title), maxLines = 1) },
                        modifier = Modifier.testTag("tab_${tab.screen.name}"),
                    )
                }
            }
        }
    }
}

@Composable
internal fun RowScope.NativeShellActions(
    identity: NativeIdentity?,
    unread: Int,
    onDevices: () -> Unit,
    onNotifications: () -> Unit,
    onProfile: () -> Unit,
) {
    NativeToolbarIconButton(onClick = onDevices, modifier = Modifier.testTag("open_devices_sheet")) {
        Icon(painterResource(DesignR.drawable.lucide_monitor_smartphone), stringResource(DesignR.string.devices_status_title))
    }
    NotificationBell(unread, onNotifications)
    val description = stringResource(DesignR.string.profile_open)
    NativeToolbarIconButton(onClick = onProfile, modifier = Modifier.testTag("profile_menu").semantics { contentDescription = description }) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp).clearAndSetSemantics {}) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(profileInitials(identity), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun profileInitials(identity: NativeIdentity?): String =
    (identity?.name?.takeIf { it.isNotBlank() } ?: identity?.login.orEmpty())
        .split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }

/** Animate entry on a layer; Material retains drag, accessibility and predictive dismissal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NavigationSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable (close: () -> Unit) -> Unit) {
    val density = LocalDensity.current
    val sheet = remember(density) {
        SheetState(
            skipPartiallyExpanded = true,
            initialValue = SheetValue.Expanded,
            positionalThreshold = { with(density) { 56.dp.toPx() } },
            velocityThreshold = { with(density) { 125.dp.toPx() } },
        )
    }
    val offset = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val spec = tween<Float>(NavigationMotion.SheetMs, easing = motionEasing)
    LaunchedEffect(offset) { offset.animateTo(0f, spec) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet,
        modifier = modifier.graphicsLayer { translationY = offset.value * size.height }) {
        content {
            scope.launch {
                offset.animateTo(1f, spec)
                onDismiss()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NativeProfileSheet(
    identity: NativeIdentity,
    plugins: NativePluginsController,
    pluginState: NativePluginsState,
    theme: ThemePreference,
    onThemeChanged: (ThemePreference) -> Unit,
    onDismiss: () -> Unit,
    onOpen: (FamilyScreen) -> Unit,
    onPlugin: (String) -> Unit,
    onLogout: () -> Unit,
) {
    LaunchedEffect(plugins) { plugins.refresh() }
    var leaving by remember { mutableStateOf(false) }
    NavigationSheet(onDismiss, Modifier.testTag("profile_sheet")) { close ->
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            Column {
                Text(identity.name, style = MaterialTheme.typography.titleLarge)
                Text("@${identity.login}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val tiles = secondaryNavigation.filter { it.availableTo(identity.scopes) }
                .map { ProfileTile(stringResource(it.screen.title), it.icon, "open_${it.screen.name}") { onOpen(it.screen) } } +
                pluginState.installations.map { installation ->
                    ProfileTile(installation.title, DesignR.drawable.lucide_blocks, "plugin_open_${installation.installationId}") {
                        onPlugin(installation.installationId)
                    }
                }
            val sectionsDescription = stringResource(DesignR.string.profile_sections)
            QuickActionRow(columns = 3, modifier = Modifier.semantics { contentDescription = sectionsDescription }) {
                tiles.forEach { tile ->
                    QuickActionTile(tile.icon, tile.title, onClick = {
                        if (!leaving) {
                            leaving = true
                            tile.open()
                            close()
                        }
                    }, testTag = tile.tag)
                }
            }
            if (pluginState.loading) StatusMessage(assistant.mobile.core.GeneratedStrings.State.loading)
            if (pluginState.error != null) {
                ErrorMessage(assistant.mobile.core.GeneratedStrings.State.errorTitle, "plugins_error")
                FilledTonalButton(onClick = plugins::reload, modifier = Modifier.testTag("plugins_retry")) {
                    Text(stringResource(DesignR.string.common_retry))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(stringResource(DesignR.string.theme_title), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val themes = listOf(ThemePreference.System, ThemePreference.Light, ThemePreference.Dark)
                val themeLabels = mapOf(
                    ThemePreference.System to stringResource(DesignR.string.theme_system),
                    ThemePreference.Light to stringResource(DesignR.string.theme_light),
                    ThemePreference.Dark to stringResource(DesignR.string.theme_dark),
                )
                SegmentedChoice(
                    options = themes,
                    selected = theme,
                    onSelect = onThemeChanged,
                    label = { themeLabels.getValue(it) },
                    icon = {
                        when (it) {
                            ThemePreference.System -> DesignR.drawable.lucide_monitor
                            ThemePreference.Light -> DesignR.drawable.lucide_sun
                            ThemePreference.Dark -> DesignR.drawable.lucide_moon
                        }
                    },
                    testTag = "profile_theme",
                    optionTestTag = { "profile_theme_${it.name.lowercase()}" },
                )
            }
            OutlinedButton(onClick = { onDismiss(); onLogout() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_logout")) {
                Icon(painterResource(DesignR.drawable.lucide_log_out), contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(stringResource(DesignR.string.profile_logout), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = Spacing.s))
            }
        }
    }
}

private data class ProfileTile(val title: String, val icon: Int, val tag: String, val open: () -> Unit)
