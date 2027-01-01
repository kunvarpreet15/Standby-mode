package com.kunvarpreet.standbymode.core.configuration

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository.Companion.KEY_ACTIVE_PROFILE_JSON
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository.Companion.KEY_SCHEMA_VERSION
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.preferences.DuoProfileMigration
import com.kunvarpreet.standbymode.core.preferences.PreferencesRepository
import com.kunvarpreet.standbymode.core.widget.BatteryStyle
import com.kunvarpreet.standbymode.core.widget.DuoPanelStyle
import com.kunvarpreet.standbymode.core.widget.panelStyle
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class ProfileStorageTest {
    @get:Rule val folder = TemporaryFolder()
    private val left = PaneConfig.PANE_LEFT
    private val right = PaneConfig.PANE_RIGHT
    private val base = DisplayProfile.createDefaultProfile()
    private val raw = "  " + DisplayProfileSerializer.serializeProfile(base) + "\n"
    private val quad = base.copy(layoutMode = DisplayProfile.LAYOUT_QUAD, name = "Extended")
    private val v3 = ProfileStorage.extendedJson
    private val marker = ProfileStorage.extendedVersion
    private val photos = stringPreferencesKey("photo_frame_uris")
    private val night = intPreferencesKey("night_start_minute")
    private val charging = booleanPreferencesKey("wireless_charging_only")
    private val onboarded = booleanPreferencesKey("is_onboarding_completed")

    private suspend fun open(
        migrate: Boolean = true,
        block: suspend (DataStore<Preferences>, DisplayProfileRepository) -> Unit
    ) {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(
            migrations = if (migrate) listOf(DuoProfileMigration) else emptyList(),
            scope = CoroutineScope(Dispatchers.IO + job)
        ) { File(folder.root, "upgrade.preferences_pb") }
        try {
            block(store, DisplayProfileRepository(store))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test fun hidingPhotosKeepsGrantsAndReplacementReturnsOnlyObsoleteUris() = runBlocking {
        val first = "content://photo/one"
        val second = "content://photo/two"
        open(migrate = false) { store, repo ->
            val settings = PreferencesRepository(store)
            store.edit { it[KEY_ACTIVE_PROFILE_JSON] = raw }
            assertTrue(settings.updatePhotoFrameUris(listOf(first, second)).isEmpty())
            settings.updateShowPhotoFrame(true)
            val original = repo.profileFlow.first()
            settings.updateShowPhotoFrame(false)
            assertEquals(listOf(first, second), settings.preferencesFlow.first().photoFrameUris)
            settings.updateShowPhotoFrame(true)
            assertEquals(original, repo.profileFlow.first())
            assertEquals(listOf(first), settings.updatePhotoFrameUris(listOf(second, second)))
            assertEquals(listOf(second), settings.preferencesFlow.first().photoFrameUris)
            assertEquals(listOf(second), settings.updatePhotoFrameUris(emptyList()))
        }
    }

    @Test fun oldMediaPreferenceInitiallyControlsBothThenFullscreenStaysIndependent() = runBlocking {
        val legacy = booleanPreferencesKey("show_media_player")
        open(migrate = false) { store, repo ->
            store.edit {
                it[legacy] = true
                it[KEY_ACTIVE_PROFILE_JSON] = raw
                it[photos] = "[]"
                it[onboarded] = true
            }
            val settings = PreferencesRepository(store)
            val before = store.data.first()
            assertTrue(settings.preferencesFlow.first().showFullscreenMedia)
            assertEquals(before, store.data.first())
            settings.updateShowMediaPlayer(false)
            assertFalse(DuoPanes.contains(repo.profileFlow.first(), DuoWidgetType.MEDIA))
            assertTrue(settings.preferencesFlow.first().showFullscreenMedia)
        }
        open { store, repo ->
            val settings = PreferencesRepository(store)
            assertTrue(settings.preferencesFlow.first().showFullscreenMedia)
            settings.updateShowMediaPlayer(true)
            assertEquals(base, repo.profileFlow.first())
            val before = store.data.first()
            settings.updateFullscreenMedia(false)
            assertFalse(settings.preferencesFlow.first().showFullscreenMedia)
            assertEquals(true, store.data.first()[legacy])
            assertEquals(before[KEY_ACTIVE_PROFILE_JSON], store.data.first()[KEY_ACTIVE_PROFILE_JSON])
            assertEquals(true, store.data.first()[onboarded])
        }
    }

    @Test fun switchesRestoreDuplicateStylesSelectionAndExactOrderAcrossRestart() = runBlocking {
        val media = DuoWidgetType.MEDIA
        val calendar = DuoWidgetType.CALENDAR
        val weather = DuoWidgetType.WEATHER
        val photosType = DuoWidgetType.PHOTO_FRAME
        val a = WidgetInstanceConfig("cover", media, customSettings = mapOf("appearance.style" to "album_art", "future" to "keep"))
        val b = WidgetInstanceConfig("small", media, customSettings = mapOf("appearance.style" to "compact"))
        val widgets = listOf(a, WidgetInstanceConfig("weather", weather),
            WidgetInstanceConfig("calendar", calendar, customSettings = mapOf("appearance.style" to "agenda")),
            b, WidgetInstanceConfig("photos", photosType, appWidgetId = 42))
        val duo = base.updatePane(left) { PaneConfig(left, widgets, 3) }
        val original = DashboardLayout.preview(DashboardLayout.preview(duo, DisplayProfile.LAYOUT_QUAD),
            DisplayProfile.LAYOUT_SIX)
        open(migrate = false) { store, repo ->
            store.edit {
                it[KEY_ACTIVE_PROFILE_JSON] = raw
                it[photos] = "[\"content://kept\"]"
                it[charging] = true
                it[night] = 1212
            }
            assertTrue(repo.saveProfile(original))
            for (type in listOf(media, weather, photosType, calendar)) {
                store.edit { assertTrue(DisplayProfileRepository.setWidgetEnabled(it, type, false)) }
            }
            assertTrue(repo.profileFlow.first().getPane(left)!!.widgets.isEmpty())
        }
        open { store, repo ->
            assertTrue(repo.profileFlow.first().getPane(left)!!.widgets.isEmpty())
            for (type in listOf(photosType, weather, media, calendar)) {
                store.edit { assertTrue(DisplayProfileRepository.setWidgetEnabled(it, type, true)) }
            }
            assertEquals(original, repo.profileFlow.first())
            val saved = store.data.first()
            assertEquals(raw, saved[KEY_ACTIVE_PROFILE_JSON])
            assertEquals("[\"content://kept\"]", saved[photos])
            assertEquals(true, saved[charging])
            assertEquals(1212, saved[night])
        }
        open { _, repo -> assertEquals(original, repo.profileFlow.first()) }
    }

    @Test fun firstEnableSeedsBothAndLaterEditsWinOverHiddenSelection() = runBlocking {
        val type = DuoWidgetType.PHOTO_FRAME
        open(migrate = false) { store, repo ->
            store.edit { it[KEY_ACTIVE_PROFILE_JSON] = raw }
            suspend fun toggle(value: Boolean) {
                store.edit { assertTrue(DisplayProfileRepository.setWidgetEnabled(it, type, value)) }
            }
            toggle(true)
            val original = repo.profileFlow.first()
            for (id in DuoPanes.ids) assertEquals(type, original.getPane(id)!!.widgets.last().widgetType)
            val pane = original.getPane(left)!!
            repo.selectWidget(left, pane.widgets.last().instanceId)
            toggle(false)
            toggle(false)
            repo.selectWidget(left, pane.widgets[1].instanceId)
            repo.removeWidgetFromPane(left, pane.widgets.first().instanceId)
            repo.addWidgetToPane(left, WidgetInstanceConfig("extra", DuoWidgetType.CLOCK))
            toggle(true)
            val restored = repo.profileFlow.first().getPane(left)!!
            assertEquals(pane.widgets.drop(1), restored.widgets.dropLast(1))
            assertEquals(pane.widgets[1], restored.activeWidget)
            assertEquals("extra", restored.widgets.last().instanceId)
        }
    }

    @Test fun undoRestoresExactPaneAndRejectsStaleChanges() = runBlocking {
        open(migrate = false) { store, repo ->
            store.edit { it[KEY_ACTIVE_PROFILE_JSON] = raw }
            val before = base.getPane(right)!!
            val id = before.activeWidget!!.instanceId
            val remove = requireNotNull(repo.changeFromEditor(before, ProfileSlot.COMPATIBLE, id))
            repo.updatePaneSelectedIndex(left, 1)
            assertTrue(repo.undoPaneChange(remove))
            assertEquals(before, repo.profileFlow.first().getPane(right))
            assertEquals(1, repo.profileFlow.first().getPane(left)!!.selectedIndex)
            val replacement = WidgetInstanceConfig(widgetType = DuoWidgetType.SCHEDULE)
            val replace = requireNotNull(repo.changeFromEditor(before, ProfileSlot.COMPATIBLE, id, replacement))
            assertTrue(repo.undoPaneChange(replace))
            assertEquals(before, repo.profileFlow.first().getPane(right))
            val later = requireNotNull(repo.changeFromEditor(before, ProfileSlot.EXTENDED, id))
            repo.addWidgetToPane(right, WidgetInstanceConfig("added", DuoWidgetType.BATTERY_STATUS))
            val saved = store.data.first()
            assertFalse(repo.undoPaneChange(later))
            assertNull(repo.changeFromEditor(before, ProfileSlot.EXTENDED, id))
            assertEquals(saved, store.data.first())
        }
    }

    @Test fun notificationWidgetPersistsOnlyPlacementAndPreservesOriginalPreferences() = runBlocking {
        val widget = WidgetInstanceConfig(widgetType = DuoWidgetType.NOTIFICATION_COUNT)
        lateinit var saved: Preferences
        open(migrate = false) { store, repo ->
            store.edit {
                it[KEY_ACTIVE_PROFILE_JSON] = raw
                it[charging] = true
                it[night] = 1234
                it[photos] = "[]"
                it[onboarded] = true
            }
            assertNull(store.data.first()[v3])
            repo.addWidgetToPane(left, widget, select = true)
            saved = store.data.first()
            assertEquals(raw, saved[KEY_ACTIVE_PROFILE_JSON])
            assertEquals(true, saved[charging])
            assertEquals(1234, saved[night])
            assertEquals("[]", saved[photos])
            assertEquals(true, saved[onboarded])
        }
        open { store, repo ->
            val profile = repo.profileFlow.first()
            assertEquals(widget, profile.panes.getValue(left).activeWidget)
            assertEquals(base.panes[right], profile.panes[right])
            assertEquals(saved[v3], store.data.first()[v3])
            assertEquals(raw, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
        }
    }

    @Test fun sixKeepsAllThreeLayoutsIndependentThroughRestartAndFallback() = runBlocking {
        val six = DisplayProfile.LAYOUT_SIX
        lateinit var savedQuad: DisplayProfile
        lateinit var savedSix: DisplayProfile
        open(migrate = false) { store, repo ->
            store.edit {
                it[KEY_ACTIVE_PROFILE_JSON] = raw
                it[photos] = """["content://test/kept"]"""
                it[night] = 1340
                it[charging] = true
                it[onboarded] = true
            }
            assertTrue(repo.applyLayout(repo.stateFlow.first(), DisplayProfile.LAYOUT_QUAD))
            repo.addWidgetToPane("quad_0", WidgetInstanceConfig(widgetType = DuoWidgetType.WEATHER), select = true)
            savedQuad = repo.profileFlow.first()
            val beforePreview = store.data.first()
            val draft = DashboardLayout.preview(savedQuad, six)
            assertEquals(beforePreview, store.data.first())
            assertEquals(6, draft.panes.keys.count { it.startsWith("six_") })
            val quadState = repo.stateFlow.first()
            assertTrue(repo.applyLayout(quadState, six))
            val grid = repo.profileFlow.first()
            for ((index, id) in DuoPanes.ids.withIndex()) {
                val original = base.panes.getValue(id).activeWidget!!
                val copy = grid.panes.getValue("six_$index").widgets.single()
                assertEquals(original, copy.copy(instanceId = original.instanceId))
                assertTrue(savedQuad.panes.values.none { pane -> pane.widgets.any { it.instanceId == copy.instanceId } })
            }
            for (i in 2..5) assertTrue(grid.panes.getValue("six_$i").widgets.isEmpty())
            repo.removeWidgetFromPane("six_0", grid.panes.getValue("six_0").activeWidget!!.instanceId)
            repo.addWidgetToPane("six_2", WidgetInstanceConfig(widgetType = DuoWidgetType.PHOTO_FRAME))
            repo.addWidgetToPane("six_3", WidgetInstanceConfig(widgetType = DuoWidgetType.PHOTO_FRAME))
            val clock = WidgetInstanceConfig(widgetType = DuoWidgetType.CLOCK)
            repo.addWidgetToPane("six_4", clock)
            repo.updateWidgetClockAppearance("six_4", clock.instanceId) { it.copy(showSeconds = true) }
            repo.addWidgetToPane("six_5", WidgetInstanceConfig(widgetType = DuoWidgetType.SCHEDULE))
            val media = WidgetInstanceConfig(widgetType = DuoWidgetType.MEDIA)
            repo.addWidgetToPane("six_5", media, select = true)
            repo.updatePanelStyle("six_5", media.instanceId, media.widgetType, DuoPanelStyle.ALBUM_ART)
            assertFalse(repo.applyLayout(quadState, DisplayProfile.LAYOUT_DUO))
            savedSix = repo.profileFlow.first()
        }
        open { store, repo ->
            assertEquals(savedSix, repo.profileFlow.first())
            val visible = DashboardLayout.resolve(savedSix, true)
            assertTrue(visible.animatePhoto("six_2"))
            assertFalse(visible.animatePhoto("six_3"))
            assertTrue(visible.clock("six_4")?.selected?.clockAppearance?.showSeconds == true)
            assertEquals(DuoPanelStyle.ALBUM_ART, visible.find("six_5")?.selected?.panelStyle)
            assertEquals(DuoPanes.ids, DashboardLayout.resolve(savedSix, false).cells.map { it.id })
            assertEquals(savedSix, repo.profileFlow.first())
            assertTrue(repo.applyLayout(repo.stateFlow.first(), DisplayProfile.LAYOUT_DUO))
            assertEquals(base.panes, repo.profileFlow.first().panes.filterKeys { it in DuoPanes.ids })
            assertEquals(raw, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
        }
        open { store, repo ->
            assertEquals(DisplayProfile.LAYOUT_DUO, repo.profileFlow.first().layoutMode)
            assertTrue(repo.applyLayout(repo.stateFlow.first(), DisplayProfile.LAYOUT_QUAD))
            assertEquals(savedQuad.panes, repo.profileFlow.first().panes.filterKeys { it in savedQuad.panes })
            assertTrue(repo.applyLayout(repo.stateFlow.first(), six))
            assertEquals(savedSix, repo.profileFlow.first())
            val data = store.data.first()
            assertEquals(raw, data[KEY_ACTIVE_PROFILE_JSON])
            assertEquals("""["content://test/kept"]""", data[photos])
            assertEquals(1340, data[night])
            assertEquals(true, data[charging])
            assertEquals(true, data[onboarded])
        }
    }

    @Test fun quadApplyRestoresIndependentStacksAcrossSwitchesAndRestart() = runBlocking {
        val original = base.updatePane(left) { it.withSafeIndex(1) }.updatePane(right) { it.withSafeIndex(2) }
        val snapshot = DisplayProfileSerializer.serializeProfile(original)
        lateinit var savedQuad: DisplayProfile
        open(migrate = false) { store, repo ->
            store.edit {
                it[KEY_ACTIVE_PROFILE_JSON] = snapshot
                it[photos] = """["content://test/quad"]"""
                it[night] = 1305
                it[charging] = true
            }
            val before = repo.stateFlow.first()
            val preview = DashboardLayout.preview(before.profile, DisplayProfile.LAYOUT_QUAD)
            assertTrue(preview.panes.getValue("quad_3").widgets.isEmpty())
            assertNull(store.data.first()[v3])
            assertTrue(repo.applyLayout(before, DisplayProfile.LAYOUT_QUAD))
            val seeded = repo.profileFlow.first()
            for ((index, id) in DuoPanes.ids.withIndex()) {
                val source = original.panes.getValue(id).activeWidget!!
                val copy = seeded.panes.getValue("quad_$index").widgets.single()
                assertFalse(source.instanceId == copy.instanceId)
                assertEquals(source, copy.copy(instanceId = source.instanceId))
            }
            val initial = repo.stateFlow.first()
            val clock = seeded.panes.getValue("quad_0").activeWidget!!
            repo.updateWidgetClockAppearance("quad_0", clock.instanceId) { it.copy(showSeconds = !it.showSeconds) }
            repo.removeWidgetFromPane("quad_1", seeded.panes.getValue("quad_1").activeWidget!!.instanceId)
            repo.addWidgetToPane("quad_2", WidgetInstanceConfig(widgetType = DuoWidgetType.MEDIA))
            repo.addWidgetToPane("quad_2", WidgetInstanceConfig(widgetType = DuoWidgetType.SCHEDULE), select = true)
            repo.addWidgetToPane("quad_3", WidgetInstanceConfig(widgetType = DuoWidgetType.WEATHER))
            savedQuad = repo.profileFlow.first()
            assertFalse(repo.applyLayout(initial, DisplayProfile.LAYOUT_DUO))
            assertEquals(savedQuad, repo.profileFlow.first())
            assertEquals(DuoPanes.ids, DashboardLayout.resolve(savedQuad, false).cells.map { it.id })
            assertEquals(savedQuad, repo.profileFlow.first())
        }
        open { store, repo ->
            assertEquals(savedQuad, repo.profileFlow.first())
            assertTrue(repo.applyLayout(repo.stateFlow.first(), DisplayProfile.LAYOUT_DUO))
            val restored = repo.profileFlow.first()
            assertEquals(original, restored.copy(panes = restored.panes.filterKeys { it in DuoPanes.ids }))
            assertEquals(snapshot, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
        }
        open { store, repo ->
            assertEquals(DisplayProfile.LAYOUT_DUO, repo.profileFlow.first().layoutMode)
            assertTrue(repo.applyLayout(repo.stateFlow.first(), DisplayProfile.LAYOUT_QUAD))
            assertEquals(savedQuad, repo.profileFlow.first())
            assertEquals(snapshot, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
            assertEquals(1305, store.data.first()[night])
            assertEquals(true, store.data.first()[charging])
            assertEquals("""["content://test/quad"]""", store.data.first()[photos])
            assertTrue(repo.selectProfile(repo.stateFlow.first(), ProfileSlot.COMPATIBLE))
            val compatible = repo.stateFlow.first()
            assertFalse(repo.applyLayout(compatible, DisplayProfile.LAYOUT_QUAD))
            assertEquals(savedQuad, repo.stateFlow.first().alternative)
        }
    }

    @Test fun editsAndLegacySwitchesLeaveDormantPanesAndUnrelatedSettingsIntact() = runBlocking {
        val extra = (0..5).associate { index ->
            val id = "six_$index"
            val clock = WidgetInstanceConfig("shared-id", DuoWidgetType.CLOCK)
            id to PaneConfig(id, listOf(clock, WidgetInstanceConfig("calendar", DuoWidgetType.CALENDAR)))
        }
        val extended = base.copy(panes = extra + base.panes)
        open(migrate = false) { store, repo ->
            store.edit {
                it[KEY_ACTIVE_PROFILE_JSON] = raw
                it[night] = 1350
            }
            assertTrue(repo.saveProfile(extended))
            for (enabled in listOf(false, true)) {
                store.edit { assertTrue(DisplayProfileRepository.setWidgetEnabled(it, DuoWidgetType.CALENDAR, enabled)) }
                val updated = repo.profileFlow.first()
                assertEquals(extra, updated.panes.filterKeys { it in extra })
                for (id in DuoPanes.ids) {
                    // A restore must not add a Calendar to the clock-only left pane.
                    val original = base.panes.getValue(id)
                    if (enabled) assertEquals(original, updated.panes.getValue(id))
                    else assertFalse(updated.panes.getValue(id).widgets.any { it.widgetType == DuoWidgetType.CALENDAR })
                }
            }
            repo.updateWidgetClockAppearance("six_5", "shared-id") { it.copy(showSeconds = true) }
            repo.selectWidget("six_3", "calendar")
            val before = store.data.first()
            repo.selectWidget("removed", "calendar")
            repo.removeWidgetFromPane("removed", "shared-id")
            repo.moveWidget("removed", "calendar", -1)
            repo.updateWidgetClockAppearance("removed", "shared-id") { it.copy(showSeconds = true) }
            assertEquals(before, store.data.first())
        }
        open { store, repo ->
            val restored = repo.profileFlow.first()
            assertEquals(raw, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
            assertEquals(1350, store.data.first()[night])
            assertEquals(DuoPanes.ids, ActivePanes.resolve(restored).cells.map { it.id })
            for ((id, original) in extra) {
                val actual = restored.panes.getValue(id)
                when (id) {
                    "six_5" -> assertTrue(actual.activeWidget?.clockAppearance?.showSeconds == true)
                    "six_3" -> assertEquals(original.withSafeIndex(1), actual)
                    else -> assertEquals(original, actual)
                }
            }
        }
    }

    @Test fun dashboardKeepsLegacySnapshotAndIndependentStylesOnRestart() = runBlocking {
        val type = DuoWidgetType.SYSTEM_DASHBOARD
        val first = WidgetInstanceConfig(widgetType = type)
        val second = WidgetInstanceConfig(widgetType = type)
        open(migrate = false) { store, repo ->
            store.edit {
                it[KEY_ACTIVE_PROFILE_JSON] = raw
                it[night] = 1350
                it[charging] = true
            }
            assertTrue(repo.profileFlow.first().panes.values.none { pane -> pane.widgets.any { it.widgetType == type } })
            assertNull(store.data.first()[v3])
            repo.addWidgetToPane(left, first, select = true)
            repo.addWidgetToPane(right, second, select = true)
            repo.updatePanelStyle(left, first.instanceId, type, DuoPanelStyle.RINGS)
            repo.updatePanelStyle(right, second.instanceId, type, DuoPanelStyle.GRID)
        }
        open { store, repo ->
            val data = store.data.first()
            assertEquals(raw, data[KEY_ACTIVE_PROFILE_JSON])
            assertEquals(1350, data[night])
            assertEquals(true, data[charging])
            val profile = repo.profileFlow.first()
            assertEquals(DuoPanelStyle.RINGS, profile.panes.getValue(left).activeWidget?.panelStyle)
            assertEquals(DuoPanelStyle.GRID, profile.panes.getValue(right).activeWidget?.panelStyle)
            assertEquals(DuoPanelStyle.MINIMAL, first.panelStyle)
            assertEquals(DuoPanelStyle.MINIMAL, first.copy(customSettings = mapOf("appearance.style" to "future")).panelStyle)
            for (id in listOf(left, right)) {
                assertEquals(base.panes.getValue(id).widgets, profile.panes.getValue(id).widgets.dropLast(1))
            }
        }
    }

    @Test fun scheduleIsOptInAndSurvivesCalendarRemovalAndRestart() = runBlocking {
        val schedule = WidgetInstanceConfig(widgetType = DuoWidgetType.SCHEDULE)
        open(migrate = false) { store, repo ->
            store.edit { it[KEY_ACTIVE_PROFILE_JSON] = raw }
            assertTrue(repo.profileFlow.first().panes.values.none { pane ->
                pane.widgets.any { it.widgetType == DuoWidgetType.SCHEDULE }
            })
            assertNull(store.data.first()[v3])
            repo.addWidgetToPane(left, schedule, select = true)
            assertEquals(DuoPanelStyle.LARGE_EVENT, repo.profileFlow.first().panes.getValue(left).activeWidget?.panelStyle)
            repo.updatePanelStyle(left, schedule.instanceId, schedule.widgetType, DuoPanelStyle.TIMELINE)
            for (enabled in listOf(true, false)) {
                store.edit { assertTrue(DisplayProfileRepository.setWidgetEnabled(it, DuoWidgetType.CALENDAR, enabled)) }
            }
        }
        open { store, repo ->
            assertEquals(raw, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
            val profile = repo.profileFlow.first()
            assertTrue(profile.panes.values.none { pane -> pane.widgets.any { it.widgetType == DuoWidgetType.CALENDAR } })
            val selected = profile.panes.getValue(left).activeWidget
            assertEquals(schedule.instanceId, selected?.instanceId)
            assertEquals(DuoPanelStyle.TIMELINE, selected?.panelStyle)
        }
    }

    @Test fun legacyUpgradeStaysCompatibleUntilFirstIncompatibleWrite() = runBlocking {
        open(migrate = false) { store, _ ->
            store.edit {
                it[stringPreferencesKey("clock_face")] = "ANALOG"
                it[booleanPreferencesKey("show_calendar_agenda")] = true
                it[photos] = """["content://test/1","content://test/2"]"""
                it[night] = 1395
                it[charging] = true
                it[onboarded] = true
            }
        }
        lateinit var compatible: Preferences
        open { store, repo ->
            val original = repo.profileFlow.first()
            assertEquals(ClockFaceType.ANALOG, original.getPane(left)!!.activeWidget!!.clockAppearance!!.clockFaceType)
            assertTrue(original.getPane(right)!!.widgets.any { it.widgetType == DuoWidgetType.CALENDAR })
            repo.moveWidget(left, original.getPane(left)!!.activeWidget!!.instanceId, 1)
            compatible = store.data.first()
            assertEquals(2, compatible[KEY_SCHEMA_VERSION])
            assertNull(compatible[v3])
            assertTrue(repo.saveProfile(repo.profileFlow.first().copy(layoutMode = DisplayProfile.LAYOUT_QUAD)))
        }
        open { store, repo ->
            val saved = store.data.first()
            compatible.asMap().forEach { (key, value) -> assertEquals(value, saved.asMap()[key]) }
            assertEquals(3, saved[marker])
            assertEquals(3, JSONObject(saved[v3]!!).getInt("schemaVersion"))
            val prior = DisplayProfileSerializer.deserializeProfile(saved[KEY_ACTIVE_PROFILE_JSON])
            assertEquals(prior.copy(layoutMode = DisplayProfile.LAYOUT_QUAD), repo.profileFlow.first())
        }
    }

    @Test fun rollbackSnapshotAndIndependentCopiesSurviveRestart() = runBlocking {
        open(migrate = false) { store, repo ->
            store.edit { it[KEY_ACTIVE_PROFILE_JSON] = raw; it[KEY_SCHEMA_VERSION] = 2 }
            assertEquals(base, repo.profileFlow.first())
            assertEquals(raw, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
            assertTrue(repo.saveProfile(quad))
            val battery = quad.getPane(right)!!.widgets.single { it.widgetType == DuoWidgetType.BATTERY_STATUS }
            coroutineScope {
                launch { repo.updateBatteryStyle(right, battery.instanceId, BatteryStyle.RING) }
                launch { repo.moveWidget(right, battery.instanceId, -1) }
                launch { store.edit { assertTrue(DisplayProfileRepository.setWidgetEnabled(it, DuoWidgetType.MEDIA, false)) } }
            }
            val edited = repo.profileFlow.first().getPane(right)!!.widgets
            assertEquals(BatteryStyle.RING, WidgetCatalog.batteryStyle(edited[1]))
            assertFalse(edited.any { it.widgetType == DuoWidgetType.MEDIA })
            assertEquals(raw, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
            assertEquals(base, DisplayProfileSerializer.deserializeProfile(store.data.first()[KEY_ACTIVE_PROFILE_JSON]))
        }
        // An older binary updates only the original key.
        val downgrade = base.copy(name = "Edited on older app")
        open(migrate = false) { store, _ ->
            store.edit { it[KEY_ACTIVE_PROFILE_JSON] = DisplayProfileSerializer.serializeProfile(downgrade) }
        }
        open { store, repo ->
            val conflict = repo.stateFlow.first()
            assertTrue(conflict.conflict && conflict.profile.isReadOnly)
            assertEquals(downgrade, conflict.alternative)
            val before = store.data.first()
            repo.updatePaneSelectedIndex(left, 1)
            assertFalse(repo.saveProfile(base))
            store.edit { assertFalse(DisplayProfileRepository.setWidgetEnabled(it, DuoWidgetType.WEATHER, false)) }
            assertEquals(before, store.data.first())
            assertTrue(repo.selectProfile(conflict, ProfileSlot.COMPATIBLE))
            assertEquals(downgrade, repo.profileFlow.first())
            assertFalse(repo.selectProfile(conflict, ProfileSlot.EXTENDED))
            assertFalse(repo.saveProfile(quad))
            repo.updatePaneSelectedIndex(left, 1)
            assertEquals(before[v3], store.data.first()[v3])
        }
        open { store, repo ->
            val older = repo.stateFlow.first()
            assertFalse(older.conflict)
            assertEquals(1, older.profile.getPane(left)!!.selectedIndex)
            val before = store.data.first()
            assertTrue(repo.selectProfile(older, ProfileSlot.EXTENDED))
            assertEquals(older.alternative, repo.profileFlow.first())
            assertEquals(before[v3], store.data.first()[v3])
            assertEquals(before[KEY_ACTIVE_PROFILE_JSON], store.data.first()[KEY_ACTIVE_PROFILE_JSON])
        }
        open { _, repo -> assertEquals(ProfileSlot.EXTENDED, repo.stateFlow.first().slot) }
    }

    @Test fun interruptedWriteAndInvalidCandidateLeaveOriginalBytesAlone() = runBlocking {
        open(migrate = false) { store, repo ->
            val before = store.edit { it[KEY_ACTIVE_PROFILE_JSON] = raw; it[KEY_SCHEMA_VERSION] = 2 }
            val invalid = quad.updatePane(left) { it.copy(widgets = it.widgets + it.widgets.first()) }
            assertFalse(repo.saveProfile(invalid))
            val missingRecord = WidgetInstanceConfig(widgetType = DuoWidgetType.UNAVAILABLE)
            assertFalse(repo.saveProfile(quad.updatePane(left) { it.withWidgets(listOf(missingRecord)) }))
            assertEquals(before, store.data.first())
            try {
                store.edit {
                    assertTrue(ProfileStorage.mutate(it) { quad })
                    throw IOException("Simulated cancellation before commit")
                }
            } catch (_: IOException) { /* expected */ }
            assertEquals(before, store.data.first())
        }
        open { store, repo ->
            assertEquals(base, repo.profileFlow.first())
            assertEquals(raw, store.data.first()[KEY_ACTIVE_PROFILE_JSON])
            assertNull(store.data.first()[v3])
        }
    }

    @Test fun extendedOnlyRestoreSkipsLegacyEvenWithMissingOrStaleMetadata() = runBlocking {
        open(migrate = false) { store, _ ->
            store.edit { it[v3] = DisplayProfileSerializer.encode(quad, 3) }
        }
        open { store, repo ->
            assertEquals(quad, repo.profileFlow.first())
            assertNull(store.data.first()[KEY_ACTIVE_PROFILE_JSON])
            store.edit { it[marker] = 2 }
            repo.updatePaneSelectedIndex(left, 2)
            assertEquals(2, repo.profileFlow.first().getPane(left)!!.selectedIndex)
            assertEquals(3, store.data.first()[marker])
            assertNull(store.data.first()[KEY_ACTIVE_PROFILE_JSON])
        }
    }

    @Test fun brokenOrFutureSlotBlocksEveryProfileWrite() = runBlocking {
        val extended = DisplayProfileSerializer.encode(quad, 3)
        for ((json, version) in listOf(null to 3, "{" to 3, "" to 3, raw to 3,
            JSONObject(extended).put("schemaVersion", 4).toString() to 3, extended to 4)) {
            val p = mutablePreferencesOf(KEY_ACTIVE_PROFILE_JSON to raw, marker to version)
            if (json != null) p[v3] = json
            val before = p.asMap().toMap()
            assertTrue(ProfileStorage.read(p).profile.isReadOnly)
            assertFalse(ProfileStorage.mutate(p) { quad })
            assertEquals(before, p.asMap())
            p.remove(KEY_ACTIVE_PROFILE_JSON)
            assertFalse(DuoProfileMigration.shouldMigrate(p))
            assertTrue(ProfileStorage.read(p).profile.isReadOnly)
        }
    }

    @Test fun ordinaryEditsStayOnV2AndNewPanesTriggerOnePromotion() {
        val p = mutablePreferencesOf(KEY_ACTIVE_PROFILE_JSON to raw, KEY_SCHEMA_VERSION to 2)
        val styled = base.updatePane(right) { pane ->
            pane.withWidgets(pane.widgets.map { WidgetCatalog.withBatteryStyle(it, BatteryStyle.BAR) })
        }
        assertTrue(ProfileStorage.mutate(p) { styled })
        val snapshot = p[KEY_ACTIVE_PROFILE_JSON]
        assertNull(p[v3])
        assertTrue(ProfileStorage.mutate(p) { it.updatePane("GRID_3") { pane -> pane } })
        assertEquals(snapshot, p[KEY_ACTIVE_PROFILE_JSON])
        assertEquals(styled, ProfileStorage.read(p).alternative)
        assertTrue(ProfileStorage.mutate(p) { it.copy(name = "After") })
        assertEquals(snapshot, p[KEY_ACTIVE_PROFILE_JSON])
        assertEquals("After", ProfileStorage.read(p).profile.name)
    }

    @Test fun invalidMetadataTypesCannotTriggerReset() {
        val p = mutablePreferencesOf(stringPreferencesKey("profile_schema_version") to "unknown")
        assertFalse(ProfileStorage.needsLegacyMigration(p))
        assertTrue(ProfileStorage.read(p).profile.isReadOnly)
        assertFalse(ProfileStorage.mutate(p) { quad })
        assertNull(p[KEY_ACTIVE_PROFILE_JSON])
    }

    @Test fun missingFingerprintDoesNotSilentlyChooseBetweenTwoProfiles() {
        val p = mutablePreferencesOf(KEY_ACTIVE_PROFILE_JSON to raw, v3 to DisplayProfileSerializer.encode(quad, 3))
        val conflict = ProfileStorage.read(p)
        assertTrue(conflict.conflict)
        assertTrue(ProfileStorage.select(p, conflict, ProfileSlot.EXTENDED))
        assertEquals(quad, ProfileStorage.read(p).profile)
        assertEquals(raw, p[KEY_ACTIVE_PROFILE_JSON])
    }

    @Test fun unavailableWidgetsAndSettingsSurviveExtendedEdits() {
        val extended = JSONObject(DisplayProfileSerializer.encode(quad, 3))
        val widget = extended.getJSONObject("panes").getJSONObject(left).getJSONArray("widgets").getJSONObject(0)
        widget.put("widgetType", "FUTURE_WIDGET").put("opaque", JSONObject().put("n", 42))
        val p = mutablePreferencesOf(v3 to extended.toString())
        assertEquals(DuoWidgetType.UNAVAILABLE, ProfileStorage.read(p).profile.getPane(left)!!.activeWidget!!.widgetType)
        assertTrue(ProfileStorage.mutate(p) { it.copy(name = "Changed") })
        val result = JSONObject(p[v3]!!).getJSONObject("panes").getJSONObject(left).getJSONArray("widgets").getJSONObject(0)
        assertEquals("FUTURE_WIDGET", result.getString("widgetType"))
        assertEquals(42, result.getJSONObject("opaque").getInt("n"))
    }
}
