package com.kunvarpreet.standbymode.core.configuration

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.preferences.DuoProfileMigration
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DuoProfilePersistenceTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun editorPreservesIdentityAcrossMovesReplacementAndAnEmptyStack() = runBlocking {
        val job = Job()
        val file = File(folder.root, "editor.preferences_pb")
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
        val repo = DisplayProfileRepository(store)
        val id = PaneConfig.PANE_RIGHT
        suspend fun pane() = repo.profileFlow.first().panes.getValue(id)
        val original = DisplayProfile.createDefaultProfile()
        try {
            repo.saveProfile(original.updatePane(id) { PaneConfig(id) })
            val first = WidgetInstanceConfig(widgetType = DuoWidgetType.CLOCK)
            val second = WidgetInstanceConfig(widgetType = DuoWidgetType.CLOCK)
            repo.addWidgetToPane(id, first, select = true)
            repo.addWidgetToPane(id, second, select = true)
            repo.moveWidget(id, second.instanceId, -1)
            repo.moveWidget(id, second.instanceId, -1)
            assertEquals(listOf(second, first), pane().widgets)
            assertEquals(second, pane().activeWidget)

            val weather = WidgetInstanceConfig(widgetType = DuoWidgetType.WEATHER)
            repo.replaceWidgetInPane(id, second.instanceId, weather)
            repo.moveWidget(id, second.instanceId, 1)
            assertEquals(weather, pane().activeWidget)
            repo.moveWidget(id, weather.instanceId, 1)
            assertEquals(listOf(first, weather), pane().widgets)
            repo.removeWidgetFromPane(id, weather.instanceId)
            assertEquals(first, pane().activeWidget)
            repo.removeWidgetFromPane(id, first.instanceId)
            assertEquals(PaneConfig(id), pane())
            repo.addWidgetToPane(id, weather, select = true)
            assertEquals(weather, pane().activeWidget)
            assertEquals(original.getPane(PaneConfig.PANE_LEFT),
                repo.profileFlow.first().getPane(PaneConfig.PANE_LEFT))
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun upgradeEditAndReopenPreservesBothInstancesAndTheirAppearance() = runBlocking {
        val file = File(folder.root, "clock.preferences_pb")
        val legacyJob = Job()
        val legacy = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + legacyJob)) { file }
        legacy.edit {
            it[stringPreferencesKey("clock_face")] = ClockFaceType.ANALOG.name
            it[booleanPreferencesKey("show_calendar_agenda")] = true
        }
        legacyJob.cancelAndJoin()

        fun open(job: Job) = PreferenceDataStoreFactory.create(
            migrations = listOf(DuoProfileMigration), scope = CoroutineScope(Dispatchers.IO + job)
        ) { file }

        val job = Job()
        val store = open(job)
        val repo = DisplayProfileRepository(store)
        val profile = repo.profileFlow.first()
        val left = profile.panes.getValue(PaneConfig.PANE_LEFT)
        val right = profile.panes.getValue(PaneConfig.PANE_RIGHT)
        assertEquals(ClockFaceType.ANALOG, left.activeWidget!!.clockAppearance!!.clockFaceType)
        assertEquals(listOf(DuoWidgetType.BATTERY_STATUS, DuoWidgetType.CALENDAR, DuoWidgetType.CLOCK),
            right.widgets.map { it.widgetType })

        val secondClock = WidgetInstanceConfig(instanceId = "another-clock", widgetType = DuoWidgetType.CLOCK)
        repo.addWidgetToPane(left.paneId, secondClock)
        repo.selectWidget(left.paneId, secondClock.instanceId)
        val leftAppearance = secondClock.clockAppearance!!.copy(
            showSeconds = true,
            fontFamily = ClockAppearanceConfig.SERIF_FONT,
            size = ClockSize.COMPACT
        )
        val rightClock = right.widgets.single { it.widgetType == DuoWidgetType.CLOCK }
        val rightAppearance = leftAppearance.copy(
            fontFamily = ClockAppearanceConfig.MONOSPACE_FONT,
            size = ClockSize.MEDIUM
        )
        repo.updateWidgetClockAppearance(left.paneId, secondClock.instanceId, leftAppearance)
        repo.selectWidget(right.paneId, rightClock.instanceId)
        repo.updateWidgetClockAppearance(right.paneId, rightClock.instanceId, rightAppearance)
        repo.reorderPaneWidgets(left.paneId, listOf(secondClock.instanceId))
        val edited = repo.profileFlow.first()
        assertEquals(secondClock.copy(clockAppearance = leftAppearance),
            edited.getPane(left.paneId)!!.activeWidget)
        assertEquals(left.activeWidget, edited.getPane(left.paneId)!!.widgets[1])
        assertEquals(rightClock.copy(clockAppearance = rightAppearance),
            edited.getPane(right.paneId)!!.activeWidget)
        assertEquals(edited, DisplayProfileRepository(store).profileFlow.first())
        assertEquals(ClockFaceType.ANALOG.name, store.data.first()[stringPreferencesKey("clock_face")])
        store.edit { it[stringPreferencesKey("clock_face")] = ClockFaceType.RETRO_FLIP.name }
        job.cancelAndJoin()

        val secondJob = Job()
        try {
            assertEquals(edited, DisplayProfileRepository(open(secondJob)).profileFlow.first())
        } finally {
            secondJob.cancelAndJoin()
        }
    }
}
