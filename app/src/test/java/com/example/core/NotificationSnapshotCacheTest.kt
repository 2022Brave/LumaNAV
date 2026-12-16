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
}
