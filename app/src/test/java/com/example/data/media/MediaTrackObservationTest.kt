package com.example.data.media

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaTrackObservationTest {
    private val before = MediaTrackEvidence("session-A", "id1", 7L, "Song", "Artist", "Album", 70)
    private fun compare(after: MediaTrackEvidence, previous: Boolean = false) =
        MediaTrackObservation.compare(before, after, previous)
    @Test fun identicalSongNameButNewQueueItemIsAChange() {
        assertEquals(MediaTrackObservation.Result.CHANGED, compare(before.copy(queueId = 8L)))
    }
    @Test fun differentMediaIdIsAChange() {
        assertEquals(MediaTrackObservation.Result.CHANGED, compare(before.copy(mediaId = "id2")))
    }
    @Test fun lostPositionIsNotAReportedRestart() {
        assertEquals(MediaTrackObservation.Result.INDETERMINATE, compare(before.copy(positionSec = null), true))
    }
    @Test fun confirmedPreviousRestartCounts() {
        assertEquals(MediaTrackObservation.Result.CHANGED, compare(before.copy(positionSec = 1), true))
    }
    @Test fun sessionDisappearanceOrReplacementIsIndeterminate() {
        assertEquals(MediaTrackObservation.Result.INDETERMINATE, compare(before.copy(sessionIdentity = "session-B")))
        assertEquals(MediaTrackObservation.Result.INDETERMINATE, compare(before.copy(sessionIdentity = null)))
    }
    @Test fun incompleteMetadataDoesNotProveChange() {
        assertEquals(MediaTrackObservation.Result.INDETERMINATE,
            compare(before.copy(mediaId = null, queueId = null, title = null, artist = null, album = null)))
    }
}
