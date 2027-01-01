package com.kunvarpreet.standbymode.core.media

import android.app.Notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCountsTest {
    @Test fun excludesOwnMediaOngoingAndGroupedSummaries() {
        val service = MediaNotificationListenerService
        assertFalse(service.include(true, null, 0))
        assertFalse(service.include(false, Notification.CATEGORY_TRANSPORT, 0))
        assertFalse(service.include(false, null, Notification.FLAG_ONGOING_EVENT))
        assertFalse(service.include(false, "msg", Notification.FLAG_GROUP_SUMMARY))
        assertTrue(service.include(false, "msg", 0))
        assertTrue(service.include(false, null, 0))
    }

    @Test fun mediaConnectionAndCallbacksAloneNeverQueryEvenAfterReconnect() {
        val counts = NotificationCounts()
        var queries = 0
        val query = { ++queries }
        counts.connect(query)
        counts.changed()
        counts.disconnect(query)
        counts.connect(query)
        counts.changed()
        assertEquals(0, queries)
        val results = mutableListOf<Int?>()
        val session = counts.Session({ true }) { results.add(it) }
        session.start()
        counts.changed()
        counts.disconnect(query)
        counts.connect(query)
        counts.changed()
        assertEquals(listOf(1, 2, null), results)
        assertEquals(2, queries)
        session.start()
        session.stop()
        counts.changed()
        assertEquals(listOf(1, 2, null, 3, null), results)
        assertEquals(3, queries)
    }

    @Test fun checkBeforeAndAfterQueryAndFailClosedOnRevocation() {
        val counts = NotificationCounts()
        var allowed = false
        var queries = 0
        var revoked = false
        counts.connect {
            queries++
            if (revoked) throw SecurityException()
            allowed = false
            15
        }
        val results = mutableListOf<Int?>()
        val session = counts.Session({ allowed }) { results.add(it) }
        session.start()
        assertEquals(0, queries)
        allowed = true
        session.start()
        allowed = true
        revoked = true
        session.start()
        counts.changed()
        assertEquals(2, queries)
        assertEquals(listOf(null, null, null), results)
    }

    @Test fun twoWidgetsShareChangesButHideIndependently() {
        val counts = NotificationCounts()
        var queries = 0
        counts.connect { ++queries }
        var a: Int? = null
        var b: Int? = null
        val first = counts.Session({ true }) { a = it }
        val second = counts.Session({ true }) { b = it }
        first.start()
        second.start()
        counts.changed()
        assertEquals(3, a)
        assertEquals(a, b)
        first.stop()
        counts.changed()
        assertEquals(null, a)
        assertEquals(4, b)
        second.stop()
        counts.changed()
        assertEquals(4, queries)
        assertEquals(null, b)
    }
}
