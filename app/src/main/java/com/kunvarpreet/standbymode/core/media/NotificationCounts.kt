package com.kunvarpreet.standbymode.core.media

/**
 * Main-thread bridge. The listener supplies a query only while connected. Changes invalidate
 * visible sessions without passing notification records to the UI or caching a result here.
 */
internal class NotificationCounts {
    private var query: (() -> Int?)? = null
    private val sessions = mutableSetOf<Session>()

    val observing get() = sessions.isNotEmpty()

    fun connect(source: () -> Int?) {
        if (query !== source) {
            sessions.toList().forEach { it.stop() }
            query = source
        }
    }

    fun disconnect(source: () -> Int?) {
        if (query !== source) return
        query = null
        sessions.toList().forEach { it.stop() }
    }

    fun changed() {
        if (sessions.isEmpty()) return
        sessions.toList().forEach { it.checkVisibility() }
        if (sessions.isEmpty()) return
        val count = try {
            query?.invoke()
        } catch (_: SecurityException) {
            null
        }
        sessions.toList().forEach { session ->
            if (count == null) session.stop() else session.publish(count)
        }
    }

    inner class Session(
        private val allowed: () -> Boolean,
        private val display: (Int?) -> Unit
    ) {
        fun start() {
            sessions.add(this)
            changed()
        }

        fun checkVisibility() {
            if (!allowed()) stop()
        }

        fun publish(count: Int) {
            if (allowed()) display(count) else stop()
        }

        fun stop() {
            if (sessions.remove(this)) display(null)
        }
    }
}
