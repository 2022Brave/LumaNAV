package com.example.core
import org.junit.Assert.*
import org.junit.Test

class NotificationSnapshotCacheTest {
    data class Entry(val key: String, val value: String)
    @Test fun missingSnapshotPreservesUnrelatedNavigationAndMedia() {
        val cache = NotificationSnapshotCache<Entry> { it.key }
        val nav = Entry("navigation", "turn")
        val media = Entry("media", "song")
        val next = Entry("media", "next song")
        assertEquals(listOf(nav,media), cache.update(listOf(nav,media)))
        assertNull(cache.update(null))
        assertEquals(listOf(nav,next), cache.update(null, posted=next))
        assertEquals(listOf(nav), cache.update(null, removedKey="media"))
        assertEquals(emptyList<Entry>(), cache.update(emptyList()))
    }
    @Test fun callbackWinsOverRacingSnapshotAndDisconnectClears() {
        val cache = NotificationSnapshotCache<Entry> { it.key }
        val nav = Entry("navigation", "old")
        val updated = Entry("navigation", "new")
        assertEquals(listOf(updated), cache.update(listOf(nav), posted=updated))
        cache.clear()
        assertEquals(emptyList<Entry>(), cache.update(null, removedKey="unrelated"))
    }
    @Test fun failedRetryWithdrawsOnlyUnconfirmedCachedEntries() {
        val cache = NotificationSnapshotCache<Entry> { it.key }
        val nav = Entry("navigation", "old turn")
        val audio = Entry("media", "old action")
        val freshNav = Entry("navigation", "new turn")
        assertEquals(listOf(nav, audio), cache.update(listOf(nav, audio)))
        assertEquals(listOf(freshNav, audio), cache.update(null, posted = freshNav))
        assertEquals(listOf(freshNav), cache.update(null, discardUnconfirmed = true))
        val next = Entry("media", "actual new action")
        assertEquals(listOf(freshNav, next), cache.update(null, posted = next, discardUnconfirmed = true))
        assertEquals(listOf(next), cache.update(null, removedKey = "navigation", discardUnconfirmed = true))
        // A recovered empty snapshot is authoritative.
        assertEquals(emptyList<Entry>(), cache.update(emptyList()))
    }

    @Test fun authoritativeRecoveryRestoresCurrentNotificationsAndResetsUncertainty() {
        val cache = NotificationSnapshotCache<Entry> { it.key }
        val first = Entry("navigation", "first")
        val second = Entry("navigation", "second")
        cache.update(listOf(first))
        assertEquals(emptyList<Entry>(), cache.update(null, discardUnconfirmed = true))
        assertEquals(listOf(second), cache.update(listOf(second)))
        assertNull(cache.update(null))
        assertEquals(listOf(second), cache.update(null, posted = second, discardUnconfirmed = true))
        cache.clear()
        assertEquals(emptyList<Entry>(), cache.update(null, discardUnconfirmed = true))
    }
}
