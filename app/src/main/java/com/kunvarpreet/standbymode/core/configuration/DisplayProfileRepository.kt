package com.kunvarpreet.standbymode.core.configuration

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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

        // Legacy settings switches edit only the original Duo stacks. Grid stacks are independent.
        internal fun setWidgetEnabled(preferences: MutablePreferences, type: DuoWidgetType, enabled: Boolean) =
            type in DuoPanes.switchable && ProfileStorage.mutate(preferences) { profile ->
                // Seed both panes on first enable only. Restoring must respect a one-pane setup.
                val existing = DuoPanes.contains(profile, type) || DuoPanes.ids.any { id ->
                    profile.getPane(id)?.hiddenWidgets?.values?.any { it.widgetType == type } == true
                }
                val panes = profile.panes.mapValues { (id, pane) ->
                    if (id !in DuoPanes.ids) pane else pane.setVisibility(type, enabled, addMissing = !existing)
                }
                profile.copy(panes = panes)
            }
    }

    internal val stateFlow: Flow<ProfileState> = dataStore.data
        .map(ProfileStorage::read)
        .catch { exception ->
            if (exception is IOException) emit(ProfileState.protected()) else throw exception
        }

    val profileFlow: Flow<DisplayProfile> = stateFlow.map { it.profile }

    /** Reject stale previews rather than replacing edits made while the selector was open. */
    internal suspend fun applyLayout(expected: ProfileState, layout: String): Boolean {
        if (!DashboardLayout.canSwitch(expected) || layout == expected.profile.layoutMode ||
            layout !in DashboardLayout.modes
        ) return false
        var applied = false
        dataStore.edit { preferences ->
            if (ProfileStorage.read(preferences) == expected) {
                applied = ProfileStorage.mutate(preferences) { DashboardLayout.preview(it, layout) }
            }
        }
        return applied
    }

    internal suspend fun selectProfile(expected: ProfileState, slot: ProfileSlot): Boolean {
        var accepted = false
        dataStore.edit { accepted = ProfileStorage.select(it, expected, slot) }
        return accepted
    }

    /**
     * Updates the active widget index for a specific pane.
     */
    suspend fun updatePaneSelectedIndex(paneId: String, newIndex: Int) {
        updateProfile { current ->
            current.editExistingPane(paneId) { pane ->
                pane.withSafeIndex(newIndex)
            }
        }
    }

    suspend fun selectWidget(paneId: String, instanceId: String) {
        updateProfile { profile ->
            profile.editExistingPane(paneId) { pane ->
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
            current.editExistingPane(paneId) { pane ->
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
                    selectedIndex = if (select) pane.widgets.size else pane.selectedIndex,
                    hiddenSelection = if (select) null else pane.hiddenSelection
                )
            }
        }
    }

    // Undo is scoped to the exact pane, saved copy and post-edit state the editor displayed.
    internal data class PaneUndo(
        val slot: ProfileSlot,
        val profileId: String,
        val before: PaneConfig,
        val after: PaneConfig
    )

    internal suspend fun changeFromEditor(
        pane: PaneConfig,
        slot: ProfileSlot?,
        instanceId: String,
        replacement: WidgetInstanceConfig? = null
    ): PaneUndo? {
        val index = pane.widgets.indexOfFirst { it.instanceId == instanceId }
        if (index < 0) return null
        val after = if (replacement == null) pane.withWidgets(pane.widgets.filterNot { it.instanceId == instanceId })
            else pane.copy(widgets = pane.widgets.toMutableList().apply { set(index, replacement) })
        var undo: PaneUndo? = null
        dataStore.edit { prefs ->
            val state = ProfileStorage.read(prefs)
            if ((slot != null && state.slot != slot) || state.profile.getPane(pane.paneId) != pane) return@edit
            if (ProfileStorage.mutate(prefs) { it.updatePane(pane.paneId) { after } }) {
                undo = PaneUndo(ProfileStorage.read(prefs).slot, state.profile.id, pane, after)
            }
        }
        return undo
    }

    internal suspend fun undoPaneChange(change: PaneUndo): Boolean {
        var restored = false
        dataStore.edit { prefs ->
            val state = ProfileStorage.read(prefs)
            if (state.slot == change.slot && state.profile.id == change.profileId &&
                state.profile.getPane(change.after.paneId) == change.after
            ) {
                restored = ProfileStorage.mutate(prefs) { it.updatePane(change.before.paneId) { change.before } }
            }
        }
        return restored
    }

    /**
     * Removes a widget instance by ID from a pane stack.
     * Clamps selected index safely so active position remains valid.
     */
    suspend fun removeWidgetFromPane(paneId: String, instanceId: String) {
        updateProfile { current ->
            current.editExistingPane(paneId) { pane ->
                val remaining = pane.widgets.filterNot { it.instanceId == instanceId }
                pane.withWidgets(remaining)
            }
        }
    }

    suspend fun moveWidget(paneId: String, instanceId: String, offset: Int) {
        updateProfile { profile ->
            profile.editExistingPane(paneId) { pane ->
                val index = pane.widgets.indexOfFirst { it.instanceId == instanceId }
                val destination = index + offset
                if (index < 0 || destination !in pane.widgets.indices) return@editExistingPane pane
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
            current.editExistingPane(paneId) { pane ->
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
            current.editExistingPane(paneId) { pane ->
                val updated = pane.widgets.map { widget ->
                    if (widget.instanceId == oldInstanceId) newWidget else widget
                }
                pane.copy(widgets = updated)
            }
        }
    }

    /**
     * Saves a confirmed layout transactionally, promoting only if the old reader cannot use it.
     * False means the current state was protected or the candidate could not be stored safely.
     */
    suspend fun saveProfile(profile: DisplayProfile): Boolean =
        updateProfile { profile }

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
            current.editExistingPane(paneId) { pane ->
                pane.copy(widgets = pane.widgets.map { widget ->
                    if (widget.instanceId == instanceId) transform(widget)
                    else widget
                })
            }
        }
    }

    // A delayed selection, move or style change must not recreate a removed pane.
    // Explicit add is the only stack action that may initialize an empty slot.
    private fun DisplayProfile.editExistingPane(id: String, edit: (PaneConfig) -> PaneConfig): DisplayProfile =
        if (id in panes) updatePane(id, edit) else this

    private suspend fun updateProfile(transform: (DisplayProfile) -> DisplayProfile): Boolean {
        var accepted = false
        dataStore.edit { accepted = ProfileStorage.mutate(it, transform) }
        return accepted
    }
}
