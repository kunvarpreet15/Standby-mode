package com.kunvarpreet.standbymode.core.widget

import com.kunvarpreet.standbymode.core.configuration.WidgetInstanceConfig

enum class BatteryStyle(val key: String, val label: String) {
    ORIGINAL("original", "Original"),
    RING("ring", "Ring"),
    BAR("bar", "Bar"),
    MINIMAL("minimal", "Minimal")
}

/** Stable wire names are independent of picker labels and lowercase preference IDs. */
enum class WidgetCatalog(
    val type: DuoWidgetType,
    val wireName: String,
    val source: Source
) {
    CLOCK(DuoWidgetType.CLOCK, "CLOCK", Source.TIME),
    BATTERY(DuoWidgetType.BATTERY_STATUS, "BATTERY_STATUS", Source.BATTERY),
    MEDIA(DuoWidgetType.MEDIA, "MEDIA", Source.MEDIA),
    CALENDAR(DuoWidgetType.CALENDAR, "CALENDAR", Source.CALENDAR),
    WEATHER(DuoWidgetType.WEATHER, "WEATHER", Source.WEATHER),
    PHOTOS(DuoWidgetType.PHOTO_FRAME, "PHOTO_FRAME", Source.PHOTOS),
    SCHEDULE(DuoWidgetType.SCHEDULE, "SCHEDULE", Source.CALENDAR),
    SYSTEM_DASHBOARD(DuoWidgetType.SYSTEM_DASHBOARD, "SYSTEM_DASHBOARD", Source.SYSTEM),
    NOTIFICATION_COUNT(DuoWidgetType.NOTIFICATION_COUNT, "NOTIFICATION_COUNT", Source.NOTIFICATIONS);

    enum class Source { TIME, BATTERY, MEDIA, CALENDAR, WEATHER, PHOTOS, SYSTEM, NOTIFICATIONS }

    companion object {
        const val DASHBOARD_ENABLED = true
        const val SCHEDULE_ENABLED = true
        const val BATTERY_STYLES_ENABLED = true
        private const val STYLE_KEY = "appearance.style"
        private val byType = entries.associateBy { it.type }
        private val byName = entries.associateBy { it.wireName }

        fun definition(type: DuoWidgetType) = byType[type]
        fun decode(name: String) = byName[name]?.takeIf {
            (it != SCHEDULE || SCHEDULE_ENABLED) && (it != SYSTEM_DASHBOARD || DASHBOARD_ENABLED)
        }?.type ?: DuoWidgetType.UNAVAILABLE

        fun batteryStyle(widget: WidgetInstanceConfig): BatteryStyle {
            if (!BATTERY_STYLES_ENABLED || widget.widgetType != DuoWidgetType.BATTERY_STATUS) {
                return BatteryStyle.ORIGINAL
            }
            return BatteryStyle.entries.firstOrNull { it.key == widget.customSettings[STYLE_KEY] }
                ?: BatteryStyle.ORIGINAL
        }

        fun withBatteryStyle(widget: WidgetInstanceConfig, style: BatteryStyle): WidgetInstanceConfig {
            if (!BATTERY_STYLES_ENABLED || widget.widgetType != DuoWidgetType.BATTERY_STATUS) return widget
            val settings = if (style == BatteryStyle.ORIGINAL) widget.customSettings - STYLE_KEY
                else widget.customSettings + (STYLE_KEY to style.key)
            return widget.copy(customSettings = settings)
        }
    }
}
