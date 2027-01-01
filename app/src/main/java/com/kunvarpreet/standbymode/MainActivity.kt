package com.kunvarpreet.standbymode

import android.app.Activity
import android.content.ComponentName
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kunvarpreet.standbymode.core.activation.AutoActivationPolicy
import com.kunvarpreet.standbymode.core.activation.DeviceOrientation
import com.kunvarpreet.standbymode.core.activation.LaunchSource
import com.kunvarpreet.standbymode.core.admin.DeviceAdminPolicy
import com.kunvarpreet.standbymode.core.admin.LockActivationDecision
import com.kunvarpreet.standbymode.core.admin.StandByDeviceAdminManager
import com.kunvarpreet.standbymode.core.battery.BatteryState
import com.kunvarpreet.standbymode.core.battery.BatteryStateParser
import com.kunvarpreet.standbymode.core.battery.rememberBatteryState
import com.kunvarpreet.standbymode.core.burnin.BurnInProtectionPolicy
import com.kunvarpreet.standbymode.core.calendar.CalendarAgendaUiState
import com.kunvarpreet.standbymode.core.calendar.CalendarRepository
import com.kunvarpreet.standbymode.core.charging.ChargingNotificationManager
import com.kunvarpreet.standbymode.core.configuration.ActivePanes
import com.kunvarpreet.standbymode.core.configuration.DashboardLayout
import com.kunvarpreet.standbymode.core.configuration.ClockAppearanceConfig
import com.kunvarpreet.standbymode.core.configuration.DisplayProfile
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository
import com.kunvarpreet.standbymode.core.configuration.PaneConfig
import com.kunvarpreet.standbymode.core.display.BedsideBrightness
import com.kunvarpreet.standbymode.core.display.DisplaySpace
import com.kunvarpreet.standbymode.core.display.KeepScreenAwakePolicy
import com.kunvarpreet.standbymode.core.dream.DreamPolicy
import com.kunvarpreet.standbymode.core.media.MediaNotificationListenerService
import com.kunvarpreet.standbymode.core.media.MediaSessionRepository
import com.kunvarpreet.standbymode.core.media.MediaWidgetUiState
import com.kunvarpreet.standbymode.core.onboarding.OnboardingPolicy
import com.kunvarpreet.standbymode.core.photoframe.AsyncPhotoLoader
import com.kunvarpreet.standbymode.core.photoframe.FaceCropAnalyzer
import com.kunvarpreet.standbymode.core.photoframe.PhotoFrameLogic
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.preferences.ClockThemePalette
import com.kunvarpreet.standbymode.core.preferences.PreferencesRepository
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.time.rememberLiveTime
import com.kunvarpreet.standbymode.core.weather.WeatherRepository
import com.kunvarpreet.standbymode.core.weather.WeatherUiState
import com.kunvarpreet.standbymode.core.widget.DuoWidgetPolicy
import com.kunvarpreet.standbymode.ui.clock.AnalogClockDialView
import com.kunvarpreet.standbymode.ui.clock.BatteryStatusPill
import com.kunvarpreet.standbymode.ui.clock.BoldDigitalClockView
import com.kunvarpreet.standbymode.ui.clock.DatePill
import com.kunvarpreet.standbymode.ui.clock.RetroFlipClockView
import com.kunvarpreet.standbymode.ui.display.PageDotsIndicator
import com.kunvarpreet.standbymode.ui.duo.ClockStylePicker
import com.kunvarpreet.standbymode.ui.duo.DuoLayoutScreen
import com.kunvarpreet.standbymode.core.configuration.ProfileSlot
import com.kunvarpreet.standbymode.ui.duo.PaneEditor
import com.kunvarpreet.standbymode.ui.media.MediaMiniWidget
import com.kunvarpreet.standbymode.ui.onboarding.OnboardingScreen
import com.kunvarpreet.standbymode.ui.photoframe.FullscreenPhotoFrameScreen
import com.kunvarpreet.standbymode.ui.settings.OvernightControls
import com.kunvarpreet.standbymode.ui.settings.SettingsButton
import com.kunvarpreet.standbymode.ui.settings.ProfileChoiceDialog
import com.kunvarpreet.standbymode.ui.settings.SettingsScreen
import com.kunvarpreet.standbymode.ui.theme.StandByBackground
import com.kunvarpreet.standbymode.ui.theme.StandByModeTheme
import com.kunvarpreet.standbymode.ui.theme.StandBySurfaceCard
import com.kunvarpreet.standbymode.ui.theme.StandByTextMuted
import com.kunvarpreet.standbymode.ui.theme.StandByTextPrimary
import kotlinx.coroutines.launch

/**
 * Root navigation destinations.
 */
enum class AppScreen {
    CLOCK,
    SETTINGS,
    ONBOARDING
}

class MainActivity : ComponentActivity() {

    private lateinit var preferencesRepository: PreferencesRepository
    private var currentIntentState by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferencesRepository = PreferencesRepository(applicationContext)
        currentIntentState = intent

        enableEdgeToEdge()
        setContent {
            StandByModeTheme {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    val direction = LocalLayoutDirection.current
                    val insets = WindowInsets.safeDrawing
                    val width = constraints.maxWidth - insets.getLeft(density, direction) - insets.getRight(density, direction)
                    val height = constraints.maxHeight - insets.getTop(density) - insets.getBottom(density)
                    val widthDp = width / density.density
                    val heightDp = height / density.density
                    StandByAppShell(
                        repository = preferencesRepository,
                        incomingIntent = currentIntentState,
                        quadFits = DashboardLayout.fits(widthDp, heightDp, density.fontScale),
                        sixFits = DashboardLayout.fits(widthDp, heightDp, density.fontScale, DisplayProfile.LAYOUT_SIX)
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        currentIntentState = intent
    }

    override fun onStart() {
        super.onStart()
        ChargingNotificationManager.isAppInForeground = true
        ChargingNotificationManager.cancelNotification(this)
    }

    override fun onStop() {
        super.onStop()
        ChargingNotificationManager.isAppInForeground = false
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onDestroy() {
        super.onDestroy()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        FaceCropAnalyzer.releaseDetector()
    }
}

/**
 * Production App Shell managing persistent preferences and screen navigation.
 */
@Composable
fun StandByAppShell(
    modifier: Modifier = Modifier,
    repository: PreferencesRepository,
    incomingIntent: Intent? = null,
    quadFits: Boolean = false,
    sixFits: Boolean = false
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val profileRepository = remember(context) { DisplayProfileRepository(context.applicationContext) }
    val loadedProfile by profileRepository.stateFlow.collectAsState(initial = null)
    val preferencesNullable by repository.preferencesFlow.collectAsState(
        initial = null
    )

    if (preferencesNullable == null || loadedProfile == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(StandByBackground)
        )
        return
    }
    val preferences = preferencesNullable!!

    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
    }
    val window = activity?.window

    var currentScreen by rememberSaveable {
        val target = activity?.intent?.getStringExtra(DreamPolicy.EXTRA_TARGET_SCREEN)
        if (target == DreamPolicy.SCREEN_SETTINGS) {
            activity.intent?.removeExtra(DreamPolicy.EXTRA_TARGET_SCREEN)
            mutableStateOf(AppScreen.SETTINGS)
        } else {
            mutableStateOf(
                if (preferences.isOnboardingCompleted) AppScreen.CLOCK else AppScreen.ONBOARDING
            )
        }
    }

    // Hoist pager state across screen navigation so returning from Settings restores the viewed display space
    val pagerState = rememberPagerState(
        initialPage = DisplaySpace.DEFAULT_PAGE_INDEX
    ) {
        DisplaySpace.entries.size
    }

    var launchSource by rememberSaveable {
        mutableStateOf(LaunchSource.MANUAL)
    }

    val configuration = LocalConfiguration.current
    val currentOrientation = remember(configuration.orientation) {
        DeviceOrientation.fromConfiguration(configuration.orientation)
    }

    val mediaSessionRepository = remember(context) {
        MediaSessionRepository(context.applicationContext)
    }

    val calendarRepository = remember(context) {
        CalendarRepository(context.applicationContext)
    }

    val weatherRepository = remember(context) {
        WeatherRepository(context.applicationContext)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isActivityForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var isDeviceAdminActive by remember {
        mutableStateOf(StandByDeviceAdminManager.isDeviceAdminActive(context))
    }
    var hasExecutedNotificationLock by rememberSaveable { mutableStateOf(false) }
    var hasPendingNotificationLockRequest by remember { mutableStateOf(false) }
    var showAdminSetupRequiredDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isActivityForeground = true
                    isDeviceAdminActive = StandByDeviceAdminManager.isDeviceAdminActive(context)
                    mediaSessionRepository.refreshAccess()
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> {
                    isActivityForeground = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(window) {
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val storage = loadedProfile!!
    val profile = storage.profile
    var showLayouts by rememberSaveable(storage.conflict) { mutableStateOf(false) }
    var postponed by rememberSaveable(storage.conflict) { mutableStateOf(false) }
    // Settings can reveal the system bars. Keep editing the dashboard the user came from.
    val fits = if (profile.layoutMode == DisplayProfile.LAYOUT_SIX) sixFits else quadFits
    val dashboardFits = if (currentScreen == AppScreen.SETTINGS) {
        rememberSaveable(profile.layoutMode, storage.slot) { fits }
    } else fits
    val panes = remember(profile, dashboardFits) { DashboardLayout.resolve(profile, dashboardFits) }
    val currentDisplaySpace = DisplaySpace.fromPageIndex(pagerState.currentPage)
    val visible = remember(currentScreen, isActivityForeground, currentDisplaySpace, panes) {
        DuoWidgetPolicy.VisibleWidgets(currentScreen, isActivityForeground, currentDisplaySpace, panes.types)
    }
    val duoNeedsSeconds = visible.panesVisible && panes.needsSeconds

    // Live time engine is shared across screens without duplicating tickers
    val formattedTime by rememberLiveTime(
        showSeconds = duoNeedsSeconds || (preferences.showSeconds && preferences.clockFace != ClockFaceType.RETRO_FLIP),
        is24Hour = preferences.is24Hour
    )

    val shouldObserveBattery = visible.battery(
        pill = preferences.showBatteryStatus,
        keepAwake = preferences.keepScreenAwake,
        autoActivate = preferences.autoActivateOnChargeAndLandscape,
        source = launchSource
    )

    val batteryState = rememberBatteryState(
        enabled = shouldObserveBattery,
        isClockScreen = currentScreen == AppScreen.CLOCK,
        isActivityForeground = isActivityForeground
    )

    LaunchedEffect(isActivityForeground, incomingIntent) {
        if (isActivityForeground) {
            val currentIntent = incomingIntent ?: activity?.intent
            if (currentIntent?.getStringExtra(DreamPolicy.EXTRA_TARGET_SCREEN) == DreamPolicy.SCREEN_SETTINGS) {
                currentScreen = AppScreen.SETTINGS
                currentIntent.removeExtra(DreamPolicy.EXTRA_TARGET_SCREEN)
            }
            val lockToken = currentIntent?.getStringExtra(
                ChargingNotificationManager.EXTRA_NOTIFICATION_LOCK_TOKEN
            )
            if (ChargingNotificationManager.consumeNotificationLockToken(lockToken)) {
                launchSource = LaunchSource.AUTO_ACTIVATED
                hasPendingNotificationLockRequest = true
                hasExecutedNotificationLock = false
                if (currentScreen == AppScreen.SETTINGS && preferences.isOnboardingCompleted) {
                    currentScreen = AppScreen.CLOCK
                }
            }
            currentIntent?.removeExtra(ChargingNotificationManager.EXTRA_NOTIFICATION_LOCK_TOKEN)
            currentIntent?.removeExtra(AutoActivationPolicy.EXTRA_AUTO_ACTIVATED)
        }
    }

    // Fullscreen Immersive Mode: hide status and navigation bars during auto-activated ambient session
    val insetsController = remember(window) {
        window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    }
    val foregroundAutoActivation = isActivityForeground && AutoActivationPolicy.canAutoActivate(
        isAutoActivationEnabled = preferences.autoActivateOnChargeAndLandscape,
        isCharging = batteryState.isPluggedIn == true,
        orientation = currentOrientation,
        isChargingSourceAllowed = AutoActivationPolicy.allowsChargingSource(
            preferences.wirelessChargingOnly, batteryState.isWirelessPowered
        )
    )
    val shouldHideSystemBars = DeviceAdminPolicy.shouldHideSystemBars(
        launchSource, currentScreen, foregroundAutoActivation
    )

    LaunchedEffect(shouldHideSystemBars, insetsController) {
        if (insetsController != null) {
            if (shouldHideSystemBars) {
                insetsController.systemBarsBehavior = DeviceAdminPolicy.resolveSystemBarsBehavior()
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(window) {
        onDispose {
            window?.let {
                WindowCompat.getInsetsController(it, it.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Opt-in Device Admin Lock Evaluation
    LaunchedEffect(
        hasPendingNotificationLockRequest,
        preferences.lockDeviceOnNotificationActivation,
        launchSource,
        isDeviceAdminActive,
        hasExecutedNotificationLock
    ) {
        if (!hasPendingNotificationLockRequest) return@LaunchedEffect
        val lockDecision = DeviceAdminPolicy.evaluateLockDecision(
            isLockPreferenceEnabled = preferences.lockDeviceOnNotificationActivation,
            launchSource = launchSource,
            isAdminActive = isDeviceAdminActive,
            hasExecutedLock = hasExecutedNotificationLock,
            isNotificationLockRequest = true
        )
        hasPendingNotificationLockRequest = false
        when (lockDecision) {
            LockActivationDecision.EXECUTE_LOCK -> {
                hasExecutedNotificationLock = true
                StandByDeviceAdminManager.lockDeviceNow(context)
            }
            LockActivationDecision.SHOW_ADMIN_SETUP_REQUIRED -> {
                hasExecutedNotificationLock = true
                showAdminSetupRequiredDialog = true
            }
            LockActivationDecision.PROCEED_WITHOUT_LOCK -> {}
        }
    }

    var autoSessionReachedLandscape by rememberSaveable(launchSource) { mutableStateOf(false) }
    LaunchedEffect(
        launchSource,
        batteryState.isPluggedIn,
        currentOrientation,
        currentScreen
    ) {
        if (launchSource == LaunchSource.AUTO_ACTIVATED && currentOrientation == DeviceOrientation.LANDSCAPE) {
            autoSessionReachedLandscape = true
        }
        if (AutoActivationPolicy.shouldDismissAutoSession(
                launchSource = launchSource,
                isPluggedIn = batteryState.isPluggedIn,
                orientation = currentOrientation,
                currentScreen = currentScreen,
                hasReachedLandscape = autoSessionReachedLandscape
            )
        ) {
            activity?.finish()
        }
    }

    val shouldKeepScreenOn = remember(
        preferences.keepScreenAwake,
        currentScreen,
        isActivityForeground,
        batteryState.isCharging
    ) {
        KeepScreenAwakePolicy.shouldKeepScreenOn(
            isPreferenceEnabled = preferences.keepScreenAwake,
            currentScreen = currentScreen,
            isActivityForeground = isActivityForeground,
            isCharging = batteryState.isCharging
        )
    }

    LaunchedEffect(shouldKeepScreenOn, window) {
        if (window != null) {
            if (shouldKeepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // A widget added directly in a pane is independent of fullscreen preferences.
    val shouldObserveMedia = visible.media(visible.panesVisible || preferences.showMediaPlayer)

    DisposableEffect(shouldObserveMedia, mediaSessionRepository) {
        if (shouldObserveMedia) {
            mediaSessionRepository.startObserving()
        } else {
            mediaSessionRepository.stopObserving()
        }
        onDispose {
            mediaSessionRepository.stopObserving()
        }
    }

    val mediaWidgetUiState by mediaSessionRepository.uiStateFlow.collectAsState()

    if (visible.calendar(enabled = true)) {
        LifecycleResumeEffect(calendarRepository) {
            calendarRepository.startObserving()
            onPauseOrDispose { calendarRepository.stopObserving() }
        }
    }

    val calendarUiState by calendarRepository.uiState.collectAsState()

    if (visible.weather(enabled = true)) {
        LifecycleResumeEffect(weatherRepository) {
            weatherRepository.startObserving()
            onPauseOrDispose { weatherRepository.stopObserving() }
        }
    }

    val weatherUiState by weatherRepository.uiState.collectAsState()

    val openMediaSettings = remember(context) {
        {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                putExtra(
                    ":settings:fragment_args_key",
                    ComponentName(context, MediaNotificationListenerService::class.java).flattenToString()
                )
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Exception) {}
            }
        }
    }

    val openCalendarSettings = remember(context) {
        {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Exception) {}
            }
        }
    }

    val openWeatherSettings = remember(context) {
        {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                try {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Exception) {}
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = PhotoFrameLogic.MAX_PHOTO_COUNT
        )
    ) { uris ->
        if (uris.isNotEmpty()) {
            val sanitized = PhotoFrameLogic.sanitizeUriList(
                uris.map { it.toString() },
                PhotoFrameLogic.MAX_PHOTO_COUNT
            )
            val contentResolver = context.contentResolver
            for (uriString in sanitized) {
                try {
                    val uri = uriString.toUri()
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "Failed to take persistable URI permission for $uriString", e)
                }
            }
            val previousUris = preferences.photoFrameUris
            val orphanedUris = PhotoFrameLogic.findOrphanedUris(previousUris, sanitized)
            for (oldUriString in orphanedUris) {
                try {
                    val uri = oldUriString.toUri()
                    contentResolver.releasePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "Failed to release URI permission for $oldUriString", e)
                }
            }
            coroutineScope.launch {
                repository.updatePhotoFrameUris(sanitized)
            }
        }
    }

    val onLaunchPhotoPicker: () -> Unit = remember(photoPickerLauncher) {
        {
            try {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Failed to launch Photo Picker", e)
            }
        }
    }

    val onRemoveAllPhotos: () -> Unit = remember(context, preferences.photoFrameUris) {
        {
            val previousUris = preferences.photoFrameUris
            val contentResolver = context.contentResolver
            for (uriString in previousUris) {
                try {
                    val uri = uriString.toUri()
                    contentResolver.releasePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (e: Exception) {
                    android.util.Log.w("MainActivity", "Failed to release URI permission for $uriString", e)
                }
            }
            AsyncPhotoLoader.clearCache()
            coroutineScope.launch {
                repository.updatePhotoFrameUris(emptyList())
            }
        }
    }

    val promptForLayout = storage.conflict && !postponed && isActivityForeground &&
        currentScreen == AppScreen.CLOCK && launchSource == LaunchSource.MANUAL && !foregroundAutoActivation
    if (showLayouts || promptForLayout) {
        ProfileChoiceDialog(storage,
            onDismiss = { showLayouts = false; postponed = true },
            onSelect = { slot ->
                coroutineScope.launch {
                    val saved = try {
                        profileRepository.selectProfile(storage, slot)
                    } catch (_: java.io.IOException) {
                        false
                    }
                    if (!saved) Toast.makeText(context, "Could not switch layouts. Try again.", Toast.LENGTH_SHORT).show()
                    showLayouts = false
                }
            }
        )
    }

    fun editWidgetSetting(change: suspend () -> Unit) {
        if (profile.isReadOnly) showLayouts = true else coroutineScope.launch { change() }
    }

    when (currentScreen) {
        AppScreen.CLOCK -> {
            var editingPaneId by rememberSaveable(profile.id, panes.layout) { mutableStateOf<String?>(null) }
            val editing = panes.find(editingPaneId)
            if (editing != null && !profile.isReadOnly) {
                key(panes.layout, editing.id) {
                    PaneEditor(
                        editing.pane, profileRepository, coroutineScope,
                        allowExtended = storage.slot == ProfileSlot.EXTENDED || storage.alternative == null,
                        label = editing.label,
                        layoutState = storage,
                        quadFits = quadFits,
                        sixFits = sixFits
                    ) { editingPaneId = null }
                }
            } else if (editingPaneId != null) {
                LaunchedEffect(editingPaneId) { editingPaneId = null }
            }
            BedsideBrightness(window, preferences.nightSchedule, isActivityForeground) { night, touch ->
                FullscreenClockScreen(
                    preferences = preferences.copy(isNightModeEnabled = preferences.isNightModeEnabled || night),
                    formattedTime = formattedTime,
                    batteryState = batteryState,
                    mediaWidgetUiState = mediaWidgetUiState,
                    calendarUiState = calendarUiState,
                    weatherUiState = weatherUiState,
                    pagerState = pagerState,
                    panes = panes,
                    visible = visible,
                    onEditPane = { if (profile.isReadOnly) showLayouts = true else editingPaneId = it },
                    onPaneWidgetChanged = { paneId, instanceId ->
                        coroutineScope.launch { profileRepository.selectWidget(paneId, instanceId) }
                    },
                    onMediaPlayPause = { mediaSessionRepository.playPause() },
                    onMediaPrevious = { mediaSessionRepository.skipToPrevious() },
                    onMediaNext = { mediaSessionRepository.skipToNext() },
                    onMediaSeek = { positionMillis -> mediaSessionRepository.seekTo(positionMillis) },
                    onOpenMediaPermissionSettings = openMediaSettings,
                    onOpenCalendarPermissionSettings = openCalendarSettings,
                    onCalendarRetry = { calendarRepository.refresh() },
                    onOpenWeatherPermissionSettings = openWeatherSettings,
                    onWeatherRetry = { weatherRepository.refresh() },
                    onLaunchPhotoPicker = onLaunchPhotoPicker,
                    onOpenFullscreenPhotoFrame = {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(DisplaySpace.PHOTO_FRAME.pageIndex)
                        }
                    },
                    onOpenSettings = { currentScreen = AppScreen.SETTINGS },
                    modifier = modifier.then(touch)
                )
            }
        }
        AppScreen.SETTINGS -> {
            BackHandler {
                currentScreen = AppScreen.CLOCK
            }
            var targetId by rememberSaveable(profile.id, storage.slot, panes.layout) {
                mutableStateOf(PaneConfig.PANE_FULLSCREEN)
            }
            val target = panes.clock(targetId)
            if (target == null && targetId != PaneConfig.PANE_FULLSCREEN) {
                LaunchedEffect(targetId) { targetId = PaneConfig.PANE_FULLSCREEN }
            }
            val instance = target?.selected
            val editorPreferences = instance?.clockAppearance?.applyTo(preferences) ?: preferences
            val previewTime by rememberLiveTime(editorPreferences.showSeconds, editorPreferences.is24Hour)

            fun editClock(global: suspend () -> Unit, change: (ClockAppearanceConfig) -> ClockAppearanceConfig) {
                coroutineScope.launch {
                    if (target != null && instance != null) {
                        if (profile.isReadOnly) showLayouts = true
                        else profileRepository.updateWidgetClockAppearance(target.id, instance.instanceId, change)
                    } else {
                        global()
                    }
                }
            }

            SettingsScreen(
                duoClock = instance,
                overnightControls = { OvernightControls(preferences, repository) },
                clockTargetSelector = {
                    if (panes.isGrid) {
                        Text("Widget switches apply to Duo. Press and hold a grid cell to change its stack.")
                    }
                    if (storage.alternative != null || profile.isReadOnly) {
                        TextButton(onClick = { showLayouts = true }) {
                            Text(if (profile.isReadOnly) "Review saved layout" else "Switch saved layout")
                        }
                    }
                    if (panes.clocks.isNotEmpty()) {
                        Text("Clock to edit")
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = target == null, onClick = { targetId = PaneConfig.PANE_FULLSCREEN },
                                label = { Text("Fullscreen") })
                            for (pane in panes.clocks) {
                                FilterChip(selected = target == pane, onClick = { targetId = pane.id },
                                    label = { Text(pane.label) })
                            }
                        }
                        if (instance != null && !profile.isReadOnly) {
                            key(panes.layout, target.id, instance.instanceId) {
                                ClockStylePicker(instance) { style ->
                                    coroutineScope.launch {
                                        profileRepository.updateClockStyle(target.id, instance.instanceId,
                                            editorPreferences.clockFace, style)
                                    }
                                }
                            }
                        }
                    }
                },
                preferences = editorPreferences,
                formattedTime = previewTime,
                onClockFaceChanged = { face ->
                    editClock({ repository.updateClockFace(face) }) { it.copy(clockFaceType = face) }
                },
                on24HourChanged = { enabled ->
                    editClock({ repository.update24Hour(enabled) }) { it.copy(use24HourFormat = enabled) }
                },
                onShowSecondsChanged = { enabled ->
                    editClock({ repository.updateShowSeconds(enabled) }) { it.copy(showSeconds = enabled) }
                },
                onShowDateChanged = { enabled ->
                    editClock({ repository.updateShowDate(enabled) }) { it.copy(showDateCapsule = enabled) }
                },
                onAccentColorChanged = { color ->
                    editClock({ repository.updateAccentColor(color) }) { it.copy(accentColor = color) }
                },
                onNightModeChanged = { isNightMode ->
                    coroutineScope.launch { repository.updateNightMode(isNightMode) }
                },
                onShowChargingNotificationChanged = { showChargingNotification ->
                    coroutineScope.launch { repository.updateShowChargingNotification(showChargingNotification) }
                },
                onAutoActivateChanged = { autoActivate ->
                    coroutineScope.launch { repository.updateAutoActivateOnChargeAndLandscape(autoActivate) }
                },
                onWirelessChargingOnlyChanged = { enabled ->
                    coroutineScope.launch {
                        repository.updateWirelessChargingOnly(enabled)
                        if (enabled && !BatteryStateParser.read(context).isWirelessPowered) {
                            ChargingNotificationManager.cancelNotification(context)
                        }
                    }
                },
                onLockDeviceOnNotificationActivationChanged = { lockEnabled ->
                    coroutineScope.launch { repository.updateLockDeviceOnNotificationActivation(lockEnabled) }
                },
                onBurnInProtectionChanged = { isBurnInProtectionEnabled ->
                    coroutineScope.launch { repository.updateBurnInProtection(isBurnInProtectionEnabled) }
                },
                onKeepScreenAwakeChanged = { keepAwake ->
                    coroutineScope.launch { repository.updateKeepScreenAwake(keepAwake) }
                },
                onShowBatteryStatusChanged = { showBattery ->
                    coroutineScope.launch { repository.updateShowBatteryStatus(showBattery) }
                },
                onShowMediaPlayerChanged = { showMedia ->
                    editWidgetSetting { repository.updateShowMediaPlayer(showMedia) }
                },
                onShowCalendarAgendaChanged = { showCalendar ->
                    editWidgetSetting { repository.updateShowCalendarAgenda(showCalendar) }
                },
                onShowWeatherWidgetChanged = { showWeather ->
                    editWidgetSetting { repository.updateShowWeatherWidget(showWeather) }
                },
                onTogglePhotoFrame = { showPhotoFrame ->
                    editWidgetSetting { repository.updateShowPhotoFrame(showPhotoFrame) }
                },
                onLaunchPhotoPicker = onLaunchPhotoPicker,
                onRemoveAllPhotos = onRemoveAllPhotos,
                onOpenFullscreenPhotoFrame = {
                    currentScreen = AppScreen.CLOCK
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(DisplaySpace.PHOTO_FRAME.pageIndex)
                    }
                },
                onOpenDreamSettings = {
                    val launched = DreamPolicy.openDreamSettingsSafely(context)
                    if (!launched) {
                        Toast.makeText(
                            context,
                            "Please open Android Settings > Display > Screen saver",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                onRevisitOnboarding = { currentScreen = AppScreen.ONBOARDING },
                onDismiss = { currentScreen = AppScreen.CLOCK },
                modifier = modifier
            )
        }
        AppScreen.ONBOARDING -> {
            OnboardingScreen(
                preferences = preferences,
                onToggleAutoActivate = { enabled ->
                    coroutineScope.launch {
                        repository.updateAutoActivateOnChargeAndLandscape(enabled)
                    }
                },
                onToggleKeepScreenAwake = { enabled ->
                    coroutineScope.launch {
                        repository.updateKeepScreenAwake(enabled)
                    }
                },
                onCompleteOnboarding = {
                    coroutineScope.launch {
                        repository.updateOnboardingCompleted(true)
                    }
                    currentScreen = OnboardingPolicy.resolveExitScreen(
                        wasPreviouslyCompleted = preferences.isOnboardingCompleted
                    )
                },
                onDismiss = {
                    currentScreen = OnboardingPolicy.resolveExitScreen(
                        wasPreviouslyCompleted = preferences.isOnboardingCompleted
                    )
                },
                modifier = modifier
            )
        }
    }

    if (showAdminSetupRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showAdminSetupRequiredDialog = false },
            title = {
                Text(
                    text = "Device Admin Setup Required",
                    color = StandByTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif
                )
            },
            text = {
                Text(
                    text = "Device lock on notification activation is enabled, but StandByMode is not currently active as a Device Administrator.\n\nActivate Device Admin with the Force Lock policy to allow StandByMode to lock your screen when opening from charging notifications.",
                    color = StandByTextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.SansSerif
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAdminSetupRequiredDialog = false
                        try {
                            context.startActivity(
                                StandByDeviceAdminManager.createAddDeviceAdminIntent(context)
                            )
                        } catch (e: Exception) {
                            android.util.Log.e("MainActivity", "Failed to launch device admin settings", e)
                        }
                    }
                ) {
                    Text(
                        text = "Configure Admin",
                        color = StandByTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdminSetupRequiredDialog = false }) {
                    Text(
                        text = "Dismiss",
                        color = StandByTextMuted,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            },
            containerColor = StandBySurfaceCard,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

/**
 * StandBy ambient display screen hosting horizontal swipe navigation between
 * Duo Layout (Page 0), Fullscreen Clock (Page 1) and Photo Frame (Page 2).
 */
@Composable
internal fun FullscreenClockScreen(
    modifier: Modifier = Modifier,
    preferences: UserClockPreferences,
    formattedTime: com.kunvarpreet.standbymode.core.time.FormattedTime,
    batteryState: BatteryState = BatteryState(),
    mediaWidgetUiState: MediaWidgetUiState = MediaWidgetUiState.NoActiveMedia,
    calendarUiState: CalendarAgendaUiState = CalendarAgendaUiState.Loading,
    weatherUiState: WeatherUiState = WeatherUiState.Loading,
    pagerState: PagerState = rememberPagerState(initialPage = DisplaySpace.DEFAULT_PAGE_INDEX) {
        DisplaySpace.entries.size
    },
    panes: ActivePanes = ActivePanes.resolve(DisplayProfile()),
    visible: DuoWidgetPolicy.VisibleWidgets = DuoWidgetPolicy.VisibleWidgets(
        AppScreen.CLOCK, true, DisplaySpace.fromPageIndex(pagerState.currentPage), panes.types
    ),
    onEditPane: (String) -> Unit = {},
    onPaneWidgetChanged: (String, String) -> Unit = { _, _ -> },
    onMediaPlayPause: () -> Unit = {},
    onMediaPrevious: () -> Unit = {},
    onMediaNext: () -> Unit = {},
    onMediaSeek: (Long) -> Unit = {},
    onOpenMediaPermissionSettings: () -> Unit = {},
    onOpenCalendarPermissionSettings: () -> Unit = {},
    onCalendarRetry: () -> Unit = {},
    onOpenWeatherPermissionSettings: () -> Unit = {},
    onWeatherRetry: () -> Unit = {},
    onLaunchPhotoPicker: () -> Unit = {},
    onOpenFullscreenPhotoFrame: (() -> Unit)? = null,
    onOpenSettings: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var photoFrameOriginSpace by rememberSaveable { mutableStateOf<DisplaySpace?>(null) }
    val palette = ClockThemePalette.resolve(
        isNightMode = preferences.isNightModeEnabled,
        selectedAccent = preferences.accentColor
    )

    // Determine target pixel shift offset based on current 5-minute interval and protection preference
    val bucketIndex = formattedTime.timestamp.epochSecond / (BurnInProtectionPolicy.INTERVAL_MINUTES * 60L)
    val targetOffset = remember(bucketIndex, preferences.isBurnInProtectionEnabled) {
        BurnInProtectionPolicy.calculateOffset(
            instant = formattedTime.timestamp,
            isEnabled = preferences.isBurnInProtectionEnabled
        )
    }

    // Gentle 400ms transition between nearby offsets
    val animatedX by animateDpAsState(
        targetValue = targetOffset.xDp.dp,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "burn_in_pixel_shift_x"
    )
    val animatedY by animateDpAsState(
        targetValue = targetOffset.yDp.dp,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "burn_in_pixel_shift_y"
    )

    // Reset origin space when user navigates away from Photo Frame horizontally
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != DisplaySpace.PHOTO_FRAME.pageIndex) {
            photoFrameOriginSpace = null
        }
    }

    if (pagerState.currentPage == DisplaySpace.FULLSCREEN_CLOCK.pageIndex) {
        BackHandler {
            coroutineScope.launch {
                pagerState.animateScrollToPage(DisplaySpace.DUO_LAYOUT.pageIndex)
            }
        }
    } else if (pagerState.currentPage == DisplaySpace.PHOTO_FRAME.pageIndex) {
        val returnTarget = photoFrameOriginSpace ?: DisplaySpace.FULLSCREEN_CLOCK
        BackHandler {
            photoFrameOriginSpace = null
            coroutineScope.launch {
                pagerState.animateScrollToPage(returnTarget.pageIndex)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StandByBackground)
            .safeDrawingPadding()
    ) {
        // Horizontal display space pager: 3 primary display spaces (Duo Layout, Fullscreen Clock, Photo Frame)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = "StandBy display spaces pager"
                }
        ) { pageIndex ->
            val displaySpace = DisplaySpace.fromPageIndex(pageIndex)

            when (displaySpace) {
                DisplaySpace.DUO_LAYOUT -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset {
                                IntOffset(
                                    x = animatedX.roundToPx(),
                                    y=animatedY.roundToPx()
                                )
                            }
//                                (x = animatedX, y = animatedY)
                    ) {
                        DuoLayoutScreen(
                            preferences = preferences,
                            formattedTime = formattedTime,
                            batteryState = batteryState,
                            mediaWidgetUiState = mediaWidgetUiState,
                            calendarUiState = calendarUiState,
                            weatherUiState = weatherUiState,
                            panes = panes,
                            visible = visible,
                            dashboardSettled = pagerState.settledPage == DisplaySpace.DUO_LAYOUT.pageIndex &&
                                !pagerState.isScrollInProgress,
                            onPaneWidgetChanged = onPaneWidgetChanged,
                            onEditPane = onEditPane,
                            onMediaPlayPause = onMediaPlayPause,
                            onMediaPrevious = onMediaPrevious,
                            onMediaNext = onMediaNext,
                            onMediaSeek = onMediaSeek,
                            onOpenMediaPermissionSettings = onOpenMediaPermissionSettings,
                            onOpenCalendarPermissionSettings = onOpenCalendarPermissionSettings,
                            onCalendarRetry = onCalendarRetry,
                            onOpenWeatherPermissionSettings = onOpenWeatherPermissionSettings,
                            onWeatherRetry = onWeatherRetry,
                            onLaunchPhotoPicker = onLaunchPhotoPicker,
                            onOpenFullscreenPhotoFrame = {
                                photoFrameOriginSpace = DisplaySpace.DUO_LAYOUT
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(DisplaySpace.PHOTO_FRAME.pageIndex)
                                }
                            },
                            onOpenSettings = onOpenSettings,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                DisplaySpace.FULLSCREEN_CLOCK -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset {
                                IntOffset(
                                    x = animatedX.roundToPx(),
                                    y=animatedY.roundToPx()
                                )
                            }
//                                (x = animatedX, y = animatedY)
                    ) {
                        FullscreenClockPage(
                            preferences = preferences,
                            formattedTime = formattedTime,
                            batteryState = batteryState,
                            palette = palette,
                            mediaWidgetUiState = mediaWidgetUiState,
                            onMediaPlayPause = onMediaPlayPause,
                            onMediaPrevious = onMediaPrevious,
                            onMediaNext = onMediaNext,
                            onMediaSeek = onMediaSeek,
                            onOpenMediaPermissionSettings = onOpenMediaPermissionSettings,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                DisplaySpace.PHOTO_FRAME -> {
                    val returnTarget = photoFrameOriginSpace ?: DisplaySpace.FULLSCREEN_CLOCK
                    // Fullscreen Photo Frame: full-bleed without clock pixel shift
                    FullscreenPhotoFrameScreen(
                        photoUris = preferences.photoFrameUris,
                        isSlideshowActive = visible.fullscreenPhotos(preferences.showPhotoFrame),
                        isNightMode = preferences.isNightModeEnabled,
                        accentColor = palette.accentColor,
                        formattedTime = formattedTime,
                        showDate = preferences.showDate,
                        onBack = {
                            photoFrameOriginSpace = null
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(returnTarget.pageIndex)
                            }
                        },
                        onChoosePhotos = onLaunchPhotoPicker,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Keep Settings clear of the upper-right grid cell and its photo controls.
        val gridPage = visible.panesVisible && panes.isGrid
        SettingsButton(
            onClick = onOpenSettings,
            isNightMode = preferences.isNightModeEnabled,
            modifier = Modifier
                .align(if (gridPage) Alignment.BottomEnd else Alignment.TopEnd)
                .padding(end = 16.dp, top = if (gridPage) 0.dp else 8.dp)
        )

        // Bottom-Center: Subtle Page Dots Indicator (Stationary across all display spaces)
        PageDotsIndicator(
            dashboardTitle = "${panes.name} Layout",
            pageCount = DisplaySpace.entries.size,
            currentPage = pagerState.currentPage,
            accentColor = palette.accentColor,
            isNightMode = preferences.isNightModeEnabled,
            onPageSelected = { targetPage ->
                coroutineScope.launch {
                    pagerState.animateScrollToPage(targetPage)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
        )
    }
}

/**
 * Fullscreen ambient clock page preserving the existing single-focus clock experience,
 * including date capsule, optional battery indicator, center clock face, and compact media player.
 */
@Composable
fun FullscreenClockPage(
    preferences: UserClockPreferences,
    formattedTime: com.kunvarpreet.standbymode.core.time.FormattedTime,
    batteryState: BatteryState,
    palette: ClockThemePalette,
    mediaWidgetUiState: MediaWidgetUiState,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeek: (Long) -> Unit,
    onOpenMediaPermissionSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "Fullscreen Clock display"
            }
    ) {
        // Top-Left: Date Capsule and Battery Status Indicator
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (preferences.showDate && formattedTime.formattedDate.isNotBlank()) {
                DatePill(
                    dateText = formattedTime.formattedDate,
                    isNightMode = preferences.isNightModeEnabled
                )
            }

            if (preferences.showBatteryStatus && batteryState.isAvailable) {
                BatteryStatusPill(
                    batteryState = batteryState,
                    accentColor = palette.accentColor,
                    isNightMode = preferences.isNightModeEnabled
                )
            }
        }

        // Center: Active Clock Face
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (preferences.showMediaPlayer) 88.dp else 24.dp),
            contentAlignment = Alignment.Center
        ) {
            when (preferences.clockFace) {
                ClockFaceType.BOLD_DIGITAL -> {
                    BoldDigitalClockView(
                        hours = formattedTime.hours,
                        minutes = formattedTime.minutes,
                        seconds = if (preferences.showSeconds) formattedTime.seconds else null,
                        amPm = formattedTime.amPm,
                        accentColor = palette.accentColor,
                        isNightMode = preferences.isNightModeEnabled,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                ClockFaceType.ANALOG -> {
                    val hourInt = formattedTime.hours.toIntOrNull() ?: 0
                    val minInt = formattedTime.minutes.toIntOrNull() ?: 0
                    val secInt = formattedTime.seconds?.toIntOrNull()

                    AnalogClockDialView(
                        hours = hourInt,
                        minutes = minInt,
                        seconds = secInt,
                        showSeconds = preferences.showSeconds,
                        accentColor = palette.accentColor,
                        isNightMode = preferences.isNightModeEnabled,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                ClockFaceType.RETRO_FLIP -> {
                    RetroFlipClockView(
                        hours = formattedTime.hours,
                        minutes = formattedTime.minutes,
                        isNightMode = preferences.isNightModeEnabled,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Bottom-Center: Compact Media Widget (positioned comfortably above stationary page dots)
        if (preferences.showMediaPlayer) {
            MediaMiniWidget(
                uiState = mediaWidgetUiState,
                isNightMode = preferences.isNightModeEnabled,
                accentColor = palette.accentColor,
                onPlayPause = onMediaPlayPause,
                onPrevious = onMediaPrevious,
                onNext = onMediaNext,
                onSeek = onMediaSeek,
                onOpenPermissionSettings = onOpenMediaPermissionSettings,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            )
        }
    }
}

@Preview(
    name = "Clock Screen - Landscape",
    device = "spec:width=800dp,height=400dp,dpi=320",
    showBackground = true,
    backgroundColor = 0xFF000000
)
@Composable
fun FullscreenClockLandscapePreview() {
    StandByModeTheme {
        FullscreenClockScreen(
            preferences = UserClockPreferences(),
            formattedTime = com.kunvarpreet.standbymode.core.time.FormattedTime(
                hours = "10",
                minutes = "42",
                seconds = "47",
                amPm = "AM",
                formattedDate = "WED, OCT 18"
            ),
            onOpenSettings = {}
        )
    }
}

@Preview(
    name = "Clock Screen - Portrait",
    device = "spec:width=400dp,height=800dp,dpi=320",
    showBackground = true,
    backgroundColor = 0xFF000000
)
@Composable
fun FullscreenClockPortraitPreview() {
    StandByModeTheme {
        FullscreenClockScreen(
            preferences = UserClockPreferences(),
            formattedTime = com.kunvarpreet.standbymode.core.time.FormattedTime(
                hours = "10",
                minutes = "42",
                seconds = "47",
                amPm = "AM",
                formattedDate = "WED, OCT 18"
            ),
            onOpenSettings = {}
        )
    }
}
