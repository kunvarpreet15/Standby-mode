package com.kunvarpreet.standbymode.core.preferences

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileSerializer
import com.kunvarpreet.standbymode.core.configuration.ProfileStorage
import com.kunvarpreet.standbymode.core.display.NightSchedule
import com.kunvarpreet.standbymode.core.photoframe.PhotoFrameLogic
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.clockDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "standby_clock_preferences",
    produceMigrations = { listOf(DuoProfileMigration) }
)

internal object DuoProfileMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) =
        ProfileStorage.needsLegacyMigration(currentData)

    override suspend fun migrate(currentData: Preferences): Preferences {
        if (!shouldMigrate(currentData)) return currentData
        val profile = DisplayProfileSerializer.migrateFromLegacyPreferences(readClockPreferences(currentData))
        return currentData.toMutablePreferences().apply {
            this[DisplayProfileRepository.KEY_ACTIVE_PROFILE_JSON] = DisplayProfileSerializer.serializeProfile(profile)
            this[DisplayProfileRepository.KEY_SCHEMA_VERSION] = DisplayProfileSerializer.CURRENT_SCHEMA_VERSION
        }
    }

    override suspend fun cleanUp() = Unit
}

private object PreferencesKeys {
    val SCHEDULE = booleanPreferencesKey("night_schedule")
    val START = intPreferencesKey("night_start_minute")
    val END = intPreferencesKey("night_end_minute")
    val LIGHT_SENSOR = booleanPreferencesKey("night_light_sensor")
    val CLOCK_FACE = stringPreferencesKey("clock_face")
    val IS_24_HOUR = booleanPreferencesKey("is_24_hour")
    val SHOW_SECONDS = booleanPreferencesKey("show_seconds")
    val SHOW_DATE = booleanPreferencesKey("show_date")
    val ACCENT_COLOR = stringPreferencesKey("accent_color")
    val IS_NIGHT_MODE_ENABLED = booleanPreferencesKey("is_night_mode_enabled")
    val SHOW_CHARGING_NOTIFICATION = booleanPreferencesKey("show_charging_notification")
    val IS_BURN_IN_PROTECTION_ENABLED = booleanPreferencesKey("is_burn_in_protection_enabled")
    val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
    val SHOW_BATTERY_STATUS = booleanPreferencesKey("show_battery_status")
    val FULLSCREEN_MEDIA = booleanPreferencesKey("show_fullscreen_media")
    val SHOW_MEDIA_PLAYER = booleanPreferencesKey("show_media_player")
    val SHOW_CALENDAR_AGENDA = booleanPreferencesKey("show_calendar_agenda")
    val SHOW_WEATHER_WIDGET = booleanPreferencesKey("show_weather_widget")
    val SHOW_PHOTO_FRAME = booleanPreferencesKey("show_photo_frame")
    val PHOTO_FRAME_URIS = stringPreferencesKey("photo_frame_uris")
    val AUTO_ACTIVATE_ON_CHARGE_AND_LANDSCAPE = booleanPreferencesKey("auto_activate_on_charge_and_landscape")
    val WIRELESS_CHARGING_ONLY = booleanPreferencesKey("wireless_charging_only")
    val IS_ONBOARDING_COMPLETED = booleanPreferencesKey("is_onboarding_completed")
    val LOCK_DEVICE_ON_NOTIFICATION_ACTIVATION = booleanPreferencesKey("lock_device_on_notification_activation")
}

private fun readClockPreferences(preferences: Preferences): UserClockPreferences {
    val clockFaceName = preferences[PreferencesKeys.CLOCK_FACE]
    val is24Hour = preferences[PreferencesKeys.IS_24_HOUR] ?: false
    val showSeconds = preferences[PreferencesKeys.SHOW_SECONDS] ?: false
    val showDate = preferences[PreferencesKeys.SHOW_DATE] ?: true
    val accentColorName = preferences[PreferencesKeys.ACCENT_COLOR]
    val isNightModeEnabled = preferences[PreferencesKeys.IS_NIGHT_MODE_ENABLED] ?: false
    val showChargingNotification = preferences[PreferencesKeys.SHOW_CHARGING_NOTIFICATION] ?: false
    val isBurnInProtectionEnabled = preferences[PreferencesKeys.IS_BURN_IN_PROTECTION_ENABLED] ?: true
    val keepScreenAwake = preferences[PreferencesKeys.KEEP_SCREEN_AWAKE] ?: true
    val showBatteryStatus = preferences[PreferencesKeys.SHOW_BATTERY_STATUS] ?: false
    val showMediaPlayer = preferences[PreferencesKeys.SHOW_MEDIA_PLAYER] ?: false
    val showCalendarAgenda = preferences[PreferencesKeys.SHOW_CALENDAR_AGENDA] ?: false
    val showWeatherWidget = preferences[PreferencesKeys.SHOW_WEATHER_WIDGET] ?: false
    val showPhotoFrame = preferences[PreferencesKeys.SHOW_PHOTO_FRAME] ?: false
    val rawPhotoUris = preferences[PreferencesKeys.PHOTO_FRAME_URIS]
    val photoFrameUris = PhotoFrameLogic.deserializeUriList(rawPhotoUris)
    val autoActivateOnChargeAndLandscape = preferences[PreferencesKeys.AUTO_ACTIVATE_ON_CHARGE_AND_LANDSCAPE] ?: false
    val isOnboardingCompleted = preferences[PreferencesKeys.IS_ONBOARDING_COMPLETED] ?: false
    val lockDeviceOnNotificationActivation = preferences[PreferencesKeys.LOCK_DEVICE_ON_NOTIFICATION_ACTIVATION] ?: false

    return UserClockPreferences(
        nightSchedule = NightSchedule(
            enabled = preferences[PreferencesKeys.SCHEDULE] ?: false,
            startMinute = preferences[PreferencesKeys.START] ?: NightSchedule().startMinute,
            endMinute = preferences[PreferencesKeys.END] ?: NightSchedule().endMinute,
            useLightSensor = preferences[PreferencesKeys.LIGHT_SENSOR] ?: false
        ),
        clockFace = ClockFaceType.fromName(clockFaceName),
        is24Hour = is24Hour,
        showSeconds = showSeconds,
        showDate = showDate,
        accentColor = AccentColorOption.fromName(accentColorName),
        isNightModeEnabled = isNightModeEnabled,
        showChargingNotification = showChargingNotification,
        isBurnInProtectionEnabled = isBurnInProtectionEnabled,
        keepScreenAwake = keepScreenAwake,
        showBatteryStatus = showBatteryStatus,
        showMediaPlayer = showMediaPlayer,
        showFullscreenMedia = preferences[PreferencesKeys.FULLSCREEN_MEDIA] ?: showMediaPlayer,
        showCalendarAgenda = showCalendarAgenda,
        showWeatherWidget = showWeatherWidget,
        showPhotoFrame = showPhotoFrame,
        photoFrameUris = photoFrameUris,
        autoActivateOnChargeAndLandscape = autoActivateOnChargeAndLandscape,
        isOnboardingCompleted = isOnboardingCompleted,
        lockDeviceOnNotificationActivation = lockDeviceOnNotificationActivation,
        wirelessChargingOnly = preferences[PreferencesKeys.WIRELESS_CHARGING_ONLY] ?: false
    )
}

/**
 * Repository managing persistent clock preferences via Jetpack DataStore.
 */
class PreferencesRepository internal constructor(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.clockDataStore)

    val preferencesFlow: Flow<UserClockPreferences> = store.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::readClockPreferences)

    private suspend fun safeEdit(action: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        try {
            store.edit(action)
        } catch (e: IOException) {
            android.util.Log.e("PreferencesRepository", "I/O error updating clock preferences in DataStore", e)
        }
    }

    suspend fun setScheduleEnabled(enabled: Boolean) = safeEdit { it[PreferencesKeys.SCHEDULE] = enabled }

    suspend fun setLightSensorEnabled(enabled: Boolean) = safeEdit { it[PreferencesKeys.LIGHT_SENSOR] = enabled }

    suspend fun updateWirelessChargingOnly(enabled: Boolean) =
        safeEdit { it[PreferencesKeys.WIRELESS_CHARGING_ONLY] = enabled }

    suspend fun setScheduleTime(start: Boolean, minute: Int) {
        require(minute in 0 until 1440)
        safeEdit { it[if (start) PreferencesKeys.START else PreferencesKeys.END] = minute }
    }

    suspend fun updateClockFace(clockFace: ClockFaceType) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.CLOCK_FACE] = clockFace.name
        }
    }

    suspend fun update24Hour(is24Hour: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.IS_24_HOUR] = is24Hour
        }
    }

    suspend fun updateShowSeconds(showSeconds: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.SHOW_SECONDS] = showSeconds
        }
    }

    suspend fun updateShowDate(showDate: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.SHOW_DATE] = showDate
        }
    }

    suspend fun updateAccentColor(accentColor: AccentColorOption) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.ACCENT_COLOR] = accentColor.name
        }
    }

    suspend fun updateNightMode(isNightModeEnabled: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.IS_NIGHT_MODE_ENABLED] = isNightModeEnabled
        }
    }

    suspend fun updateShowChargingNotification(showChargingNotification: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.SHOW_CHARGING_NOTIFICATION] = showChargingNotification
        }
    }

    suspend fun updateBurnInProtection(isBurnInProtectionEnabled: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.IS_BURN_IN_PROTECTION_ENABLED] = isBurnInProtectionEnabled
        }
    }

    suspend fun updateKeepScreenAwake(keepScreenAwake: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.KEEP_SCREEN_AWAKE] = keepScreenAwake
        }
    }

    suspend fun updateShowBatteryStatus(showBatteryStatus: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.SHOW_BATTERY_STATUS] = showBatteryStatus
        }
    }

    suspend fun updateFullscreenMedia(enabled: Boolean) = safeEdit {
        it[PreferencesKeys.FULLSCREEN_MEDIA] = enabled
    }

    suspend fun updateShowMediaPlayer(showMediaPlayer: Boolean) {
        safeEdit { preferences ->
            if (DisplayProfileRepository.setWidgetEnabled(preferences, DuoWidgetType.MEDIA, showMediaPlayer)) {
                // Before the switches were split, one value controlled both surfaces.
                if (PreferencesKeys.FULLSCREEN_MEDIA !in preferences) {
                    preferences[PreferencesKeys.FULLSCREEN_MEDIA] = preferences[PreferencesKeys.SHOW_MEDIA_PLAYER] ?: false
                }
                preferences[PreferencesKeys.SHOW_MEDIA_PLAYER] = showMediaPlayer
            }
        }
    }

    suspend fun updateShowCalendarAgenda(showCalendarAgenda: Boolean) {
        safeEdit { preferences ->
            if (DisplayProfileRepository.setWidgetEnabled(preferences, DuoWidgetType.CALENDAR, showCalendarAgenda)) {
                preferences[PreferencesKeys.SHOW_CALENDAR_AGENDA] = showCalendarAgenda
            }
        }
    }

    suspend fun updateShowWeatherWidget(showWeatherWidget: Boolean) {
        safeEdit { preferences ->
            if (DisplayProfileRepository.setWidgetEnabled(preferences, DuoWidgetType.WEATHER, showWeatherWidget)) {
                preferences[PreferencesKeys.SHOW_WEATHER_WIDGET] = showWeatherWidget
            }
        }
    }

    suspend fun updateShowPhotoFrame(showPhotoFrame: Boolean) {
        safeEdit { preferences ->
            if (DisplayProfileRepository.setWidgetEnabled(preferences, DuoWidgetType.PHOTO_FRAME, showPhotoFrame)) {
                preferences[PreferencesKeys.SHOW_PHOTO_FRAME] = showPhotoFrame
            }
        }
    }

    /** Return grants safe to release only after the new selection is durable. */
    suspend fun updatePhotoFrameUris(uris: List<String>): List<String> {
        val sanitized = PhotoFrameLogic.sanitizeUriList(uris)
        var previous = emptyList<String>()
        store.edit { preferences ->
            previous = PhotoFrameLogic.deserializeUriList(preferences[PreferencesKeys.PHOTO_FRAME_URIS])
            preferences[PreferencesKeys.PHOTO_FRAME_URIS] = PhotoFrameLogic.serializeUriList(sanitized)
        }
        return PhotoFrameLogic.findOrphanedUris(previous, sanitized)
    }

    suspend fun updateAutoActivateOnChargeAndLandscape(enabled: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.AUTO_ACTIVATE_ON_CHARGE_AND_LANDSCAPE] = enabled
        }
    }

    suspend fun updateOnboardingCompleted(completed: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.IS_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun updateLockDeviceOnNotificationActivation(enabled: Boolean) {
        safeEdit { preferences ->
            preferences[PreferencesKeys.LOCK_DEVICE_ON_NOTIFICATION_ACTIVATION] = enabled
        }
    }
}
