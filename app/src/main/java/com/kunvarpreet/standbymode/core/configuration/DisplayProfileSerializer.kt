package com.kunvarpreet.standbymode.core.configuration

import com.kunvarpreet.standbymode.core.preferences.AccentColorOption
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.preferences.UserClockPreferences
import com.kunvarpreet.standbymode.core.widget.DuoWidgetPolicy
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import org.json.JSONArray
import org.json.JSONObject

/**
 * Robust JSON serialization and deserialization for [DisplayProfile] and its child configurations.
 * Uses standard org.json primitives with zero external dependency overhead.
 */
object DisplayProfileSerializer {

    const val CURRENT_SCHEMA_VERSION = 2

    fun serializeProfile(profile: DisplayProfile): String {
        val root = JSONObject()
        root.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        root.put("id", profile.id)
        root.put("name", profile.name)
        root.put("layoutMode", profile.layoutMode)
        root.put("isDefault", profile.isDefault)

        val panesObj = JSONObject()
        for ((paneId, paneConfig) in profile.panes) {
            val paneJson = JSONObject()
            paneJson.put("paneId", paneConfig.paneId)
            paneJson.put("selectedIndex", paneConfig.selectedIndex)

            val widgetsArray = JSONArray()
            for (widget in paneConfig.widgets) {
                val widgetJson = JSONObject()
                widgetJson.put("instanceId", widget.instanceId)
                widgetJson.put("widgetType", widget.widgetType.name)
                if (widget.appWidgetId != null) {
                    widgetJson.put("appWidgetId", widget.appWidgetId)
                }

                if (widget.clockAppearance != null) {
                    val clockJson = JSONObject()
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

                widgetsArray.put(widgetJson)
            }
            paneJson.put("widgets", widgetsArray)
            panesObj.put(paneId, paneJson)
        }
        root.put("panes", panesObj)

        return root.toString()
    }

    fun deserializeProfile(jsonString: String?): DisplayProfile {
        if (jsonString.isNullOrBlank()) {
            return DisplayProfile.createDefaultProfile()
        }

        return try {
            val root = JSONObject(jsonString)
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
                    val selectedIndex = paneJson.optInt("selectedIndex", 0)
                    val widgetsArray = paneJson.optJSONArray("widgets")
                    val widgetsList = mutableListOf<WidgetInstanceConfig>()

                    if (widgetsArray != null) {
                        for (i in 0 until widgetsArray.length()) {
                            val widgetJson = widgetsArray.getJSONObject(i)
                            val instanceId = widgetJson.optString("instanceId", "widget_$i")
                            val typeName = widgetJson.optString("widgetType", DuoWidgetType.CLOCK.name)
                            val widgetType = try {
                                DuoWidgetType.valueOf(typeName)
                            } catch (e: Exception) {
                                DuoWidgetType.CLOCK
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
                                    use24HourFormat = cJson.optBoolean("use24HourFormat", false)
                                )
                            } else if (widgetType == DuoWidgetType.CLOCK) {
                                clockAppearance = ClockAppearanceConfig()
                            }

                            val customSettings = mutableMapOf<String, String>()
                            val settingsObj = widgetJson.optJSONObject("customSettings")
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
                                    customSettings = customSettings
                                )
                            )
                        }
                    }

                    panesMap[paneId] = PaneConfig(
                        paneId = paneId,
                        widgets = widgetsList,
                        selectedIndex = selectedIndex
                    )
                }
            }

            if (panesMap.isEmpty()) {
                DisplayProfile.createDefaultProfile()
            } else {
                DisplayProfile(
                    id = id,
                    name = name,
                    layoutMode = layoutMode,
                    panes = panesMap,
                    isDefault = isDefault
                )
            }
        } catch (e: Exception) {
            DisplayProfile.createDefaultProfile()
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
            panes = listOf(PaneConfig.PANE_LEFT, PaneConfig.PANE_RIGHT).associateWith(::migratePane)
        )
    }
}
