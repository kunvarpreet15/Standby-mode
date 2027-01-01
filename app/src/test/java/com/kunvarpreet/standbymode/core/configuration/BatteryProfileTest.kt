package com.kunvarpreet.standbymode.core.configuration

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.kunvarpreet.standbymode.core.preferences.DuoProfileMigration
import com.kunvarpreet.standbymode.core.widget.BatteryStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.WidgetCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BatteryProfileTest {
    @get:Rule val folder = TemporaryFolder()
    private val id = PaneConfig.PANE_RIGHT
    private val key = DisplayProfileRepository.KEY_ACTIVE_PROFILE_JSON
    private val battery = WidgetInstanceConfig("a", DuoWidgetType.BATTERY_STATUS,
        appWidgetId = 23, customSettings = mapOf("other" to "untouched"))

    @Test fun catalogPreservesWireNamesAndPickerOrder() {
        assertEquals(listOf("CLOCK", "BATTERY_STATUS", "MEDIA", "CALENDAR", "WEATHER", "PHOTO_FRAME", "SCHEDULE", "SYSTEM_DASHBOARD", "NOTIFICATION_COUNT"),
            WidgetCatalog.entries.map { it.wireName })
        assertEquals(DuoWidgetType.entries.filterNot { it == DuoWidgetType.UNAVAILABLE },
            WidgetCatalog.entries.map { it.type })
        WidgetCatalog.entries.forEach { assertEquals(it.type, WidgetCatalog.decode(it.wireName)) }
    }

    @Test fun unknownStyleFallsBackAndResetOnlyRemovesStyle() {
        val future = battery.copy(customSettings = battery.customSettings + ("appearance.style" to "future"))
        assertEquals(BatteryStyle.ORIGINAL, WidgetCatalog.batteryStyle(future))
        assertEquals("future", future.customSettings["appearance.style"])
        for (style in BatteryStyle.entries) {
            val edited = WidgetCatalog.withBatteryStyle(battery, style)
            assertEquals(style, WidgetCatalog.batteryStyle(edited))
            assertEquals(battery, WidgetCatalog.withBatteryStyle(edited, BatteryStyle.ORIGINAL))
        }
    }

    @Test fun unknownWidgetAndExtraFieldsSurviveAnEdit() {
        val json = """{"schemaVersion":2,"future":5,"panes":{"RIGHT_PANE":{
            "color":"blue","selectedIndex":12,"widgets":[
            {"instanceId":"x","widgetType":"FUTURE","data":[7]},
            {"instanceId":"a","widgetType":"BATTERY_STATUS","badge":true}]}}}"""
        val profile = DisplayProfileSerializer.deserializeProfile(json)
        val pane = profile.panes.getValue(id)
        assertEquals(DuoWidgetType.UNAVAILABLE, pane.widgets.first().widgetType)
        assertEquals("a", pane.activeWidget!!.instanceId)
        val updated = profile.updatePane(id) { it.withWidgets(it.widgets.reversed()) }
        val saved = JSONObject(DisplayProfileSerializer.serializeProfile(updated))
        val right = saved.getJSONObject("panes").getJSONObject(id)
        val widgets = right.getJSONArray("widgets")
        assertEquals(5, saved.getInt("future"))
        assertEquals("blue", right.getString("color"))
        assertTrue(widgets.getJSONObject(0).getBoolean("badge"))
        assertEquals("FUTURE", widgets.getJSONObject(1).getString("widgetType"))
        assertEquals(7, widgets.getJSONObject(1).getJSONArray("data").getInt(0))
    }

    @Test fun independentStylesSurviveConcurrentEditsReorderAndReopen() = runBlocking {
        val file = File(folder.root, "battery.preferences_pb")
        fun open(job: Job) = DisplayProfileRepository(
            PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file })
        val job = Job()
        val repo = open(job)
        val original = DisplayProfile.createDefaultProfile().updatePane(id) {
            PaneConfig(id, listOf(battery, battery.copy(instanceId = "b")), 1)
        }
        try {
            repo.saveProfile(original)
            coroutineScope {
                launch { repo.updateBatteryStyle(id, "a", BatteryStyle.RING) }
                launch { repo.updateBatteryStyle(id, "b", BatteryStyle.MINIMAL) }
                launch { repo.moveWidget(id, "b", -1) }
            }
            repo.updateBatteryStyle(id, "missing", BatteryStyle.BAR)
        } finally {
            job.cancelAndJoin()
        }
        val next = Job()
        try {
            val reopened = open(next).profileFlow.first()
            assertEquals(original.getPane(PaneConfig.PANE_LEFT), reopened.getPane(PaneConfig.PANE_LEFT))
            val right = reopened.panes.getValue(id)
            assertEquals("b", right.activeWidget!!.instanceId)
            assertEquals(listOf(BatteryStyle.MINIMAL, BatteryStyle.RING), right.widgets.map(WidgetCatalog::batteryStyle))
            assertEquals(battery, WidgetCatalog.withBatteryStyle(right.widgets.last(), BatteryStyle.ORIGINAL))
        } finally {
            next.cancelAndJoin()
        }
    }

    @Test fun damagedAndFutureProfilesCannotBeOverwritten() = runBlocking {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(folder.root, "protected.preferences_pb")
        }
        val repo = DisplayProfileRepository(store)
        try {
            val valid = DisplayProfileSerializer.serializeProfile(DisplayProfile.createDefaultProfile())
            for (raw in listOf("{", "{}", """{"panes":{"RIGHT_PANE":{}}}""",
                JSONObject(valid).put("schemaVersion", 99).toString())) {
                store.edit { it[key] = raw }
                assertTrue(repo.profileFlow.first().isReadOnly)
                repo.addWidgetToPane(id, battery)
                repo.saveProfile(DisplayProfile.createDefaultProfile())
                store.edit { assertFalse(DisplayProfileRepository.setWidgetEnabled(it, DuoWidgetType.MEDIA, false)) }
                assertEquals(raw, store.data.first()[key])
            }
            store.edit { it.remove(key); it[DisplayProfileRepository.KEY_SCHEMA_VERSION] = 99 }
            assertFalse(DuoProfileMigration.shouldMigrate(store.data.first()))
            assertTrue(repo.profileFlow.first().isReadOnly)
        } finally {
            job.cancelAndJoin()
        }
    }
}
