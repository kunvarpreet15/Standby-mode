package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.preferences.AccentColorOption
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.widget.DuoWidgetPolicy
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.WidgetCatalog
import org.json.JSONArray
import org.json.JSONObject

/**
 * Robust JSON serialization and deserialization for [DisplayProfile] and its child configurations.
 * Uses standard org.json primitives with zero external dependency overhead.
 */
object DisplayProfileSerializer {

    // Existing public methods are the v2 codec used for the rollback slot.
    const val CURRENT_SCHEMA_VERSION = 2
    internal const val EXTENDED_SCHEMA_VERSION = 3

    // Retain schema-compatible fields owned by another version when editing a sibling.
    private fun JSONObject.extras(vararg known: String): String? {
        val extras = JSONObject()
        for (key in keys()) if (key !in known) extras.put(key, get(key))
        return if (extras.length() == 0) null else extras.toString()
    }

    private fun objectWithExtras(raw: String?) = if (raw == null) JSONObject() else JSONObject(raw)

    fun serializeProfile(profile: DisplayProfile): String = encode(profile, CURRENT_SCHEMA_VERSION)

    internal fun encode(profile: DisplayProfile, version: Int): String {
        require(version == CURRENT_SCHEMA_VERSION || version == EXTENDED_SCHEMA_VERSION)
        val root = objectWithExtras(profile.extraFields)
        root.put("schemaVersion", version)
        root.put("id", profile.id)
        root.put("name", profile.name)
        root.put("layoutMode", profile.layoutMode)
        root.put("isDefault", profile.isDefault)

        val panesObj = JSONObject()
        for ((paneId, paneConfig) in profile.panes) {
            val paneJson = objectWithExtras(paneConfig.extraFields)
            paneJson.put("paneId", paneConfig.paneId)
            paneJson.put("selectedIndex", paneConfig.selectedIndex)

            val widgetsArray = JSONArray()
            for (widget in paneConfig.widgets) widgetsArray.put(encodeWidget(widget))
            // Keep optional hidden instances outside the visible array for older readers.
            if (paneConfig.hiddenWidgets.isNotEmpty()) {
                val saved = JSONObject()
                for ((position, widget) in paneConfig.hiddenWidgets) {
                    saved.put(position.toString(), encodeWidget(widget))
                }
                paneJson.put("duoHiddenWidgets", saved)
                paneConfig.hiddenSelection?.let { paneJson.put("duoHiddenSelection", it) }
            }
            paneJson.put("widgets", widgetsArray)
            panesObj.put(paneId, paneJson)
        }
        root.put("panes", panesObj)

        return root.toString()
    }

    private fun encodeWidget(widget: WidgetInstanceConfig): JSONObject {
        if (widget.widgetType == DuoWidgetType.UNAVAILABLE) {
            return JSONObject(requireNotNull(widget.unavailableRecord))
        }
        val widgetJson = objectWithExtras(widget.extraFields)
        widgetJson.put("instanceId", widget.instanceId)
        widgetJson.put("widgetType", requireNotNull(WidgetCatalog.definition(widget.widgetType)).wireName)
        if (widget.appWidgetId != null) {
            widgetJson.put("appWidgetId", widget.appWidgetId)
        }

        if (widget.clockAppearance != null) {
            val clockJson = objectWithExtras(widget.clockAppearance.extraFields)
            clockJson.put("clockFaceType", widget.clockAppearance.clockFaceType.name)
            clockJson.put("accentColor", widget.clockAppearance.accentColor.name)
            clockJson.put("fontFamily", widget.clockAppearance.fontFamily)
            clockJson.put("size", widget.clockAppearance.size.name)
            clockJson.put("showSeconds", widget.clockAppearance.showSeconds)
            clockJson.put("showDateCapsule", widget.clockAppearance.showDateCapsule)
            clockJson.put("use24HourFormat", widget.clockAppearance.use24HourFormat)
            widgetJson.put("clockAppearance", clockJson)
        }

        if (widget.customSettings.isNotEmpty()) {
            val settingsObj = JSONObject()
            for ((k, v) in widget.customSettings) {
                settingsObj.put(k, v)
            }
            widgetJson.put("customSettings", settingsObj)
        }
        return widgetJson
    }

    fun deserializeProfile(jsonString: String?): DisplayProfile =
        readProfile(jsonString) ?: DisplayProfile.createDefaultProfile()

    // A safe display fallback must never become the input to a destructive edit.
    internal fun readProfile(jsonString: String?, version: Int = CURRENT_SCHEMA_VERSION): DisplayProfile? {
        if (version != CURRENT_SCHEMA_VERSION && version != EXTENDED_SCHEMA_VERSION) return null
        if (jsonString.isNullOrBlank()) {
            return if (version == CURRENT_SCHEMA_VERSION) DisplayProfile.createDefaultProfile() else null
        }

        return try {
            val root = JSONObject(jsonString)
            if (root.has("schemaVersion")) {
                if (root.get("schemaVersion") != version) return null
            } else if (version != CURRENT_SCHEMA_VERSION) return null
            if (version == EXTENDED_SCHEMA_VERSION &&
                (root.optString("id").isBlank() || root.optString("layoutMode").isBlank())
            ) return null
            val id = root.optString("id", DisplayProfile.DEFAULT_PROFILE_ID)
            val name = root.optString("name", "Default Profile")
            val layoutMode = root.optString("layoutMode", DisplayProfile.LAYOUT_DUO)
            val isDefault = root.optBoolean("isDefault", true)

            val panesObj = root.optJSONObject("panes")
            val panesMap = mutableMapOf<String, PaneConfig>()

            if (panesObj != null) {
                val keys = panesObj.keys()
                while (keys.hasNext()) {
                    val paneId = keys.next()
                    val paneJson = panesObj.getJSONObject(paneId)
                    if (paneId.isBlank() || paneJson.optString("paneId", paneId) != paneId) return null
                    val selectedIndex = paneJson.optInt("selectedIndex", 0)
                    val widgetsArray = paneJson.getJSONArray("widgets")
                    val visibleCount = widgetsArray.length()
                    val positions = mutableListOf<Int>()
                    if (paneJson.has("duoHiddenWidgets")) {
                        if (paneId !in DuoPanes.ids) return null
                        val hidden = paneJson.getJSONObject("duoHiddenWidgets")
                        for (key in hidden.keys()) {
                            val position = key.toIntOrNull() ?: return null
                            if (position < 0 || position.toString() != key) return null
                            positions.add(position)
                            widgetsArray.put(hidden.getJSONObject(key))
                        }
                    }
                    val widgetsList = mutableListOf<WidgetInstanceConfig>()

                    for (i in 0 until widgetsArray.length()) {
                        val widgetJson = widgetsArray.getJSONObject(i)
                        val instanceId = widgetJson.getString("instanceId")
                        if (instanceId.isBlank() || widgetsList.any { it.instanceId == instanceId }) return null
                        val widgetType = WidgetCatalog.decode(widgetJson.getString("widgetType"))
                        if (widgetType == DuoWidgetType.UNAVAILABLE) {
                            widgetsList.add(WidgetInstanceConfig(
                                instanceId = instanceId,
                                widgetType = widgetType,
                                unavailableRecord = widgetJson.toString()
                            ))
                            continue
                        }
                        val appWidgetId = if (widgetJson.has("appWidgetId")) widgetJson.getInt("appWidgetId") else null

                        var clockAppearance: ClockAppearanceConfig? = null
                        if (widgetJson.has("clockAppearance")) {
                            val cJson = widgetJson.getJSONObject("clockAppearance")
                            clockAppearance = ClockAppearanceConfig(
                                clockFaceType = ClockFaceType.fromName(cJson.optString("clockFaceType")),
                                accentColor = AccentColorOption.fromName(cJson.optString("accentColor")),
                                fontFamily = cJson.optString("fontFamily")
                                    .takeIf { it in ClockAppearanceConfig.SUPPORTED_FONTS }
                                    ?: ClockAppearanceConfig.DEFAULT_FONT,
                                size = ClockSize.entries.firstOrNull { it.name == cJson.optString("size") }
                                    ?: ClockSize.STANDARD,
                                showSeconds = cJson.optBoolean("showSeconds", false),
                                showDateCapsule = cJson.optBoolean("showDateCapsule", true),
                                use24HourFormat = cJson.optBoolean("use24HourFormat", false),
                                extraFields = cJson.extras("clockFaceType", "accentColor", "fontFamily", "size",
                                    "showSeconds", "showDateCapsule", "use24HourFormat")
                            )
                        } else if (widgetType == DuoWidgetType.CLOCK) {
                            clockAppearance = ClockAppearanceConfig()
                        }

                        val customSettings = mutableMapOf<String, String>()
                        val settingsObj = if (widgetJson.has("customSettings")) widgetJson.getJSONObject("customSettings") else null
                        if (settingsObj != null) {
                            val sKeys = settingsObj.keys()
                            while (sKeys.hasNext()) {
                                val sk = sKeys.next()
                                customSettings[sk] = settingsObj.getString(sk)
                            }
                        }

                        widgetsList.add(
                            WidgetInstanceConfig(
                                instanceId = instanceId,
                                widgetType = widgetType,
                                clockAppearance = clockAppearance,
                                appWidgetId = appWidgetId,
                                customSettings = customSettings,
                                extraFields = widgetJson.extras("instanceId", "widgetType", "appWidgetId",
                                    "clockAppearance", "customSettings")
                            )
                        )
                    }

                    val hidden = positions.zip(widgetsList.drop(visibleCount)).toMap()
                    if (hidden.values.any { it.widgetType !in DuoPanes.switchable }) return null
                    val preferred = if (paneJson.has("duoHiddenSelection")) {
                        paneJson.getString("duoHiddenSelection").also { id ->
                            if (hidden.values.none { it.instanceId == id }) return null
                        }
                    } else null
                    panesMap[paneId] = PaneConfig(
                        paneId = paneId,
                        widgets = widgetsList.take(visibleCount),
                        hiddenWidgets = hidden,
                        hiddenSelection = preferred,
                        extraFields = paneJson.extras("paneId", "widgets", "selectedIndex",
                            "duoHiddenWidgets", "duoHiddenSelection"),
                        selectedIndex = selectedIndex.coerceIn(0, (visibleCount - 1).coerceAtLeast(0))
                    )
                }
            }

            if (panesMap.isEmpty()) {
                null
            } else {
                DisplayProfile(
                    id = id,
                    name = name,
                    layoutMode = layoutMode,
                    panes = panesMap,
                    isDefault = isDefault,
                    extraFields = root.extras("schemaVersion", "id", "name", "layoutMode", "isDefault", "panes")
                )
            }
        } catch (_: org.json.JSONException) {
            null
        }
    }

    /**
     * Migrates legacy flat [UserClockPreferences] (Schema Version 1) into a versioned [DisplayProfile] (Schema Version 2).
     * Preserves existing clock face, accent color, 24-hour setting, seconds toggle, date capsule,
     * and enabled widgets without any loss of user preferences.
     */
    fun migrateFromLegacyPreferences(legacy: UserClockPreferences): DisplayProfile {
        val migratedClockAppearance = ClockAppearanceConfig(
            clockFaceType = legacy.clockFace,
            accentColor = legacy.accentColor,
            fontFamily = ClockAppearanceConfig.DEFAULT_FONT,
            showSeconds = legacy.showSeconds,
            showDateCapsule = legacy.showDate,
            use24HourFormat = legacy.is24Hour
        )

        fun migratePane(id: String): PaneConfig {
            val left = id == PaneConfig.PANE_LEFT
            val types = DuoWidgetPolicy.getAvailableWidgets(left, legacy.showMediaPlayer,
                legacy.showCalendarAgenda, legacy.showWeatherWidget, legacy.showPhotoFrame)
            val default = DuoWidgetPolicy.getDefaultWidget(left, legacy.showMediaPlayer)
            val side = if (left) "left" else "right"
            val widgets = types.map { type ->
                WidgetInstanceConfig(
                    instanceId = "migrated_${side}_${type.name.lowercase()}",
                    widgetType = type,
                    clockAppearance = if (type == DuoWidgetType.CLOCK) migratedClockAppearance else null
                )
            }
            return PaneConfig(id, widgets, types.indexOf(default))
        }

        return DisplayProfile(
            name = "Bedside",
            panes = DuoPanes.ids.associateWith(::migratePane)
        )
    }
}
