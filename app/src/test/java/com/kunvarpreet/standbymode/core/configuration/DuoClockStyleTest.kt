package com.kunvarpreet.standbymode.core.configuration

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kunvarpreet.standbymode.core.preferences.ClockFaceType
import com.kunvarpreet.standbymode.core.widget.DuoClockStyle
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import com.kunvarpreet.standbymode.core.widget.duoClockStyle
import com.kunvarpreet.standbymode.core.widget.withClockStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DuoClockStyleTest {
    @get:Rule val folder = TemporaryFolder()
    private val digital = ClockFaceType.BOLD_DIGITAL
    private val analog = ClockFaceType.ANALOG
    private val clock = WidgetInstanceConfig("a", DuoWidgetType.CLOCK, customSettings = mapOf("other" to "keep"))

    @Test fun existingClocksAndUnsupportedStylesUseOriginal() {
        val original = DisplayProfile.createDefaultProfile()
        original.panes.values.flatMap { it.widgets }.forEach {
            assertEquals(DuoClockStyle.ORIGINAL, it.duoClockStyle)
        }
        val unknown = clock.copy(customSettings = mapOf("appearance.digital.style" to "future"))
        val saved = original.updatePane(PaneConfig.PANE_LEFT) { it.copy(widgets = listOf(unknown)) }
        val restored = DisplayProfileSerializer.deserializeProfile(DisplayProfileSerializer.serializeProfile(saved))
        assertEquals(saved, restored)
        assertEquals(DuoClockStyle.ORIGINAL, restored.getPane(PaneConfig.PANE_LEFT)!!.activeWidget!!.duoClockStyle)
    }

    @Test fun stylesAreIndependentAndReversible() {
        for (d in DuoClockStyle.choices(digital)) for (a in DuoClockStyle.choices(analog)) {
            val first = clock.withClockStyle(digital, d)
            val second = first.copy(clockAppearance = ClockAppearanceConfig(analog)).withClockStyle(analog, a)
            assertEquals(a, second.duoClockStyle)
            val flip = second.copy(clockAppearance = ClockAppearanceConfig(ClockFaceType.RETRO_FLIP))
            assertEquals(DuoClockStyle.ORIGINAL, flip.duoClockStyle)
            val reset = flip.copy(clockAppearance = ClockAppearanceConfig()).withClockStyle(digital, DuoClockStyle.ORIGINAL)
            assertEquals(d, second.copy(clockAppearance = ClockAppearanceConfig()).duoClockStyle)
            assertEquals(a, reset.copy(clockAppearance = ClockAppearanceConfig(analog)).duoClockStyle)
            assertEquals(clock, first.withClockStyle(digital, DuoClockStyle.ORIGINAL))
        }
    }

    @Test fun staleAndIncompatibleChangesDoNothing() {
        assertEquals(clock, clock.withClockStyle(analog, DuoClockStyle.CLASSIC))
        assertEquals(clock, clock.withClockStyle(digital, DuoClockStyle.BAUHAUS))
        val battery = WidgetInstanceConfig("b", DuoWidgetType.BATTERY_STATUS)
        assertEquals(battery, battery.withClockStyle(digital, DuoClockStyle.MODERN))
        assertEquals(listOf(DuoClockStyle.ORIGINAL), DuoClockStyle.choices(ClockFaceType.RETRO_FLIP))
    }

    @Test fun reorderConcurrentAppearanceChangesAndRestartKeepIndependentStyles() = runBlocking {
        val file = File(folder.root, "clockstyles.preferences_pb")
        fun open(job: Job) = DisplayProfileRepository(
            PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file })
        val left = PaneConfig.PANE_LEFT
        val original = DisplayProfile.createDefaultProfile().updatePane(left) {
            PaneConfig(left, listOf(clock, clock.copy(instanceId = "b")), 1)
        }
        val job = Job()
        try {
            val repo = open(job)
            repo.saveProfile(original)
            coroutineScope {
                launch { repo.updateClockStyle(left, "b", digital, DuoClockStyle.MODERN) }
                launch { repo.updateClockStyle(left, "a", digital, DuoClockStyle.LARGE) }
                launch { repo.updateWidgetClockAppearance(left, "b") { it.copy(showSeconds = true, size = ClockSize.COMPACT) } }
                launch { repo.moveWidget(left, "b", -1) }
            }
            repo.updateWidgetClockAppearance(left, "b") { it.copy(clockFaceType = analog) }
            repo.updateClockStyle(left, "b", analog, DuoClockStyle.CHRONOGRAPH)
        } finally {
            job.cancelAndJoin()
        }
        val next = Job()
        try {
            val profile = open(next).profileFlow.first()
            assertEquals(original.getPane(PaneConfig.PANE_RIGHT), profile.getPane(PaneConfig.PANE_RIGHT))
            val pane = profile.panes.getValue(left)
            val active = pane.activeWidget!!
            assertEquals("b", active.instanceId)
            assertEquals(DuoClockStyle.CHRONOGRAPH, active.duoClockStyle)
            assertEquals(DuoClockStyle.MODERN, active.copy(clockAppearance = ClockAppearanceConfig()).duoClockStyle)
            assertEquals("keep", active.customSettings["other"])
            assertEquals(ClockAppearanceConfig(analog, showSeconds = true, size = ClockSize.COMPACT), active.clockAppearance)
            assertEquals(DuoClockStyle.LARGE, pane.widgets.last().duoClockStyle)
        } finally {
            next.cancelAndJoin()
        }
    }
}
