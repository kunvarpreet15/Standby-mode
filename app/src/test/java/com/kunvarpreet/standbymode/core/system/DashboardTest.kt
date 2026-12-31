package com.kunvarpreet.standbymode.core.system

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardTest {
    @Test fun validCapacityUsesAvailableSpaceAndRejectsInvalidTotals() {
        assertNull(Capacity.from(0, 0))
        assertNull(Capacity.from(1, 2))
        assertNull(Capacity.from(1, -1))
        assertEquals(0, Capacity.from(10, 10)?.percent)
        assertEquals(100, Capacity.from(Long.MAX_VALUE, 0)?.percent)
        assertEquals(63, Capacity.from(8, 3)?.percent)
    }

    @Test fun twoSubscribersUseOneTimerPairAndStopOnScreenOffOrLastExit() {
        val scope = CoroutineScope(Job() + Dispatchers.Unconfined)
        val screen = MutableStateFlow(true)
        val clock = MutableStateFlow(0L)
        fun tick() { clock.value += 5_000L }
        var ram = 0
        var disk = 0
        val network = MutableStateFlow<Connection?>(Connection.WIFI)
        val state = dashboardState(scope, screen, network,
            ram = { ram++; Capacity.from(8, 3) },
            storage = { disk++; Capacity.from(10, 4) },
            waitForNext = { interval ->
                val due = clock.value + interval
                clock.first { it >= due }
            }
        )
        fun subscribe() = scope.launch { state.collect {} }
        try {
            tick()
            assertEquals(0 to 0, ram to disk)
            val left = subscribe()
            val right = subscribe()
            assertEquals(1 to 1, ram to disk)
            assertEquals(1, network.subscriptionCount.value)
            for (type in listOf(Connection.WIFI, Connection.CELLULAR, Connection.OFFLINE, null, Connection.WIFI)) {
                network.value = type
                assertEquals(type, state.value.connection)
            }
            repeat(5) { tick() }
            assertEquals(6 to 1, ram to disk)
            left.cancel()
            tick()
            assertEquals(7 to 2, ram to disk)
            assertEquals(1, network.subscriptionCount.value)
            screen.value = false
            assertEquals(0, network.subscriptionCount.value)
            repeat(12) { tick() }
            assertEquals(7 to 2, ram to disk)
            assertEquals(Dashboard(), state.value)
            screen.value = true
            assertEquals(8 to 3, ram to disk)
            right.cancel()
            repeat(10) {
                val observer = subscribe()
                assertEquals(1, network.subscriptionCount.value)
                observer.cancel()
                assertEquals(0, network.subscriptionCount.value)
            }
            val stopped = ram to disk
            repeat(12) { tick() }
            assertEquals(stopped, ram to disk)
            assertEquals(0, screen.subscriptionCount.value)
            assertEquals(0, clock.subscriptionCount.value)
        } finally {
            scope.cancel()
        }
    }
}
