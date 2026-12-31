package com.kunvarpreet.standbymode.core.system

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlin.math.roundToInt

@ConsistentCopyVisibility
internal data class Capacity private constructor(val used: Long, val total: Long) {
    val percent: Int get() = (100.0 * used / total).roundToInt()

    companion object {
        fun from(total: Long, available: Long): Capacity? =
            if (total <= 0 || available !in 0..total) null else Capacity(total - available, total)
    }
}

internal data class Dashboard(
    val ram: Capacity? = null,
    val storage: Capacity? = null,
    val connection: Connection? = null
)

/** A single upstream subscription for both panes, torn down on screen-off or the last unsubscribe. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
internal fun dashboardState(
    scope: CoroutineScope,
    interactive: Flow<Boolean>,
    connection: Flow<Connection?>,
    ram: () -> Capacity?,
    storage: () -> Capacity?,
    waitForNext: suspend (Long) -> Unit = { delay(it) }
) = interactive.distinctUntilChanged().transformLatest { awake ->
    if (!awake) {
        emit(Dashboard())
        return@transformLatest
    }
    fun samples(interval: Long, read: () -> Capacity?) = flow {
        while (true) {
            emit(read())
            waitForNext(interval)
        }
    }.distinctUntilChanged()
    emitAll(combine(samples(5_000, ram), samples(30_000, storage), connection, ::Dashboard))
}.stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), Dashboard())
