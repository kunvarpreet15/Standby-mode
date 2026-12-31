package com.kunvarpreet.standbymode.core.configuration

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.preferences.clockDataStore
import com.kunvarpreet.standbymode.core.widget.BatteryStyle
import com.kunvarpreet.standbymode.core.widget.DuoClockStyle
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.WidgetCatalog
import com.kunvarpreet.standbymode.core.widget.withClockStyle
import com.kunvarpreet.standbymode.core.widget.withPanelStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Repository responsible for persisting and mutating [DisplayProfile]s and pane widget configurations.
 * Handles schema versioning and guarantees configuration isolation across panes.
 */
class DisplayProfileRepository(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.clockDataStore)

    companion object {
        val KEY_SCHEMA_VERSION = intPreferencesKey("profile_schema_version")
        val KEY_ACTIVE_PROFILE_JSON = stringPreferencesKey("active_display_profile_json")

        private fun editableProfile(preferences: Preferences): DisplayProfile? {
            val version = preferences[KEY_SCHEMA_VERSION]
            if (version != null && version > DisplayProfileSerializer.CURRENT_SCHEMA_VERSION) return null
            return DisplayProfileSerializer.readProfile(preferences[KEY_ACTIVE_PROFILE_JSON])
        }

        private fun mutate(
            preferences: MutablePreferences,
            transform: (DisplayProfile) -> DisplayProfile
        ): Boolean {
            val current = editableProfile(preferences) ?: return false
            val updated = transform(current)
            if (updated != current || preferences[KEY_ACTIVE_PROFILE_JSON].isNullOrBlank()) {
                preferences[KEY_SCHEMA_VERSION] = DisplayProfileSerializer.CURRENT_SCHEMA_VERSION
                preferences[KEY_ACTIVE_PROFILE_JSON] = DisplayProfileSerializer.serializeProfile(updated)
            }
            return true
        }

        internal fun setWidgetEnabled(preferences: MutablePreferences, type: DuoWidgetType, enabled: Boolean) =
            mutate(preferences) { profile ->
                val panes = profile.panes.mapValues { (id, pane) ->
                    if (id != PaneConfig.PANE_LEFT && id != PaneConfig.PANE_RIGHT) return@mapValues pane
                    if (pane.widgets.any { it.widgetType == type } == enabled) return@mapValues pane
                    val widgets = if (enabled) pane.widgets + WidgetInstanceConfig(widgetType = type)
                        else pane.widgets.filterNot { it.widgetType == type }
                    pane.withWidgets(widgets)
                }
                profile.copy(panes = panes)
            }
    }

    val profileFlow: Flow<DisplayProfile> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            editableProfile(preferences) ?: DisplayProfile.createDefaultProfile().copy(isReadOnly = true)
        }

    /**
     * Updates the active widget index for a specific pane.
     */
    suspend fun updatePaneSelectedIndex(paneId: String, newIndex: Int) {
        updateProfile { current ->
            current.updatePane(paneId) { pane ->
                pane.withSafeIndex(newIndex)
            }
        }
    }

    suspend fun selectWidget(paneId: String, instanceId: String) {
        updateProfile { profile ->
            profile.updatePane(paneId) { pane ->
                val index = pane.widgets.indexOfFirst { it.instanceId == instanceId }
                if (index >= 0) pane.withSafeIndex(index) else pane
            }
        }
    }

    /**
     * Updates the clock appearance of a specific widget instance in a specific pane.
     * Guarantees that changes to this instance do NOT affect any other widget instance.
     */
    suspend fun updateWidgetClockAppearance(
        paneId: String,
        instanceId: String,
        appearance: ClockAppearanceConfig
    ) = updateWidgetClockAppearance(paneId, instanceId) { appearance }

    suspend fun updateWidgetClockAppearance(
        paneId: String,
        instanceId: String,
        transform: (ClockAppearanceConfig) -> ClockAppearanceConfig
    ) {
        updateProfile { current ->
            current.updatePane(paneId) { pane ->
                val updatedWidgets = pane.widgets.map { widget ->
                    if (widget.instanceId == instanceId && widget.widgetType == DuoWidgetType.CLOCK) {
                        widget.copy(clockAppearance = transform(widget.clockAppearance ?: ClockAppearanceConfig()))
                    } else {
                        widget
                    }
                }
                pane.copy(widgets = updatedWidgets)
            }
        }
    }

    /**
     * Appends a new widget instance to a pane stack.
     */
    suspend fun addWidgetToPane(paneId: String, widget: WidgetInstanceConfig, select: Boolean = false) {
        updateProfile { current ->
            current.updatePane(paneId) { pane ->
                pane.copy(
                    widgets = pane.widgets + widget,
                    selectedIndex = if (select) pane.widgets.size else pane.selectedIndex
                )
            }
        }
    }

    /**
     * Removes a widget instance by ID from a pane stack.
     * Clamps selected index safely so active position remains valid.
     */
    suspend fun removeWidgetFromPane(paneId: String, instanceId: String) {
        updateProfile { current ->
            current.updatePane(paneId) { pane ->
                val remaining = pane.widgets.filterNot { it.instanceId == instanceId }
                pane.withWidgets(remaining)
            }
        }
    }

    suspend fun moveWidget(paneId: String, instanceId: String, offset: Int) {
        updateProfile { profile ->
            profile.updatePane(paneId) { pane ->
                val index = pane.widgets.indexOfFirst { it.instanceId == instanceId }
                val destination = index + offset
                if (index < 0 || destination !in pane.widgets.indices) return@updatePane pane
                val widgets = pane.widgets.toMutableList()
                widgets.add(destination, widgets.removeAt(index))
                pane.withWidgets(widgets)
            }
        }
    }

    /**
     * Reorders widgets in a pane according to the provided list of instance IDs.
     */
    suspend fun reorderPaneWidgets(paneId: String, newOrderInstanceIds: List<String>) {
        updateProfile { current ->
            current.updatePane(paneId) { pane ->
                val widgetMap = pane.widgets.associateBy { it.instanceId }
                val reordered = newOrderInstanceIds.distinct().mapNotNull { widgetMap[it] }
                // Append any unmentioned widgets to avoid losing data
                val remaining = pane.widgets.filter { it.instanceId !in newOrderInstanceIds }
                val finalList = reordered + remaining
                pane.withWidgets(finalList)
            }
        }
    }

    /**
     * Replaces a specific widget instance with a new widget.
     */
    suspend fun replaceWidgetInPane(
        paneId: String,
        oldInstanceId: String,
        newWidget: WidgetInstanceConfig
    ) {
        updateProfile { current ->
            current.updatePane(paneId) { pane ->
                val updated = pane.widgets.map { widget ->
                    if (widget.instanceId == oldInstanceId) newWidget else widget
                }
                pane.copy(widgets = updated)
            }
        }
    }

    /**
     * Saves an entire [DisplayProfile] transactionally.
     */
    suspend fun saveProfile(profile: DisplayProfile) {
        if (!profile.isReadOnly) updateProfile { profile }
    }

    suspend fun updateBatteryStyle(paneId: String, instanceId: String, style: BatteryStyle) =
        updateStyle(paneId, instanceId) { WidgetCatalog.withBatteryStyle(it, style) }

    suspend fun updateClockStyle(paneId: String, instanceId: String, face: ClockFaceType, style: DuoClockStyle) =
        updateStyle(paneId, instanceId) { it.withClockStyle(face, style) }

    suspend fun updatePanelStyle(
        paneId: String,
        instanceId: String,
        type: DuoWidgetType,
        style: DuoPanelStyle
    ) = updateStyle(paneId, instanceId) { it.withPanelStyle(type, style) }

    private suspend fun updateStyle(
        paneId: String,
        instanceId: String,
        transform: (WidgetInstanceConfig) -> WidgetInstanceConfig
    ) {
        updateProfile { current ->
            val pane = current.getPane(paneId) ?: return@updateProfile current
            current.updatePane(paneId) {
                pane.copy(widgets = pane.widgets.map { widget ->
                    if (widget.instanceId == instanceId) transform(widget)
                    else widget
                })
            }
        }
    }

    private suspend fun updateProfile(transform: (DisplayProfile) -> DisplayProfile) {
        dataStore.edit { preferences -> mutate(preferences, transform) }
    }
}
