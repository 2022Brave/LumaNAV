package com.example.data.media

/** Only compare metadata from the same actual Android session. Missing metadata
 * and duration corrections are not evidence of a track change. */
internal data class MediaTrackEvidence(
    val sessionIdentity: Any?,
    val mediaId: String?,
    val queueId: Long?,
    val title: String?,
    val artist: String?,
    val album: String?,
    val positionSec: Int?
)

internal object MediaTrackObservation {
    enum class Result { CHANGED, UNCHANGED, INDETERMINATE }

    fun compare(before: MediaTrackEvidence, after: MediaTrackEvidence, previous: Boolean): Result {
        if (before.sessionIdentity == null || before.sessionIdentity != after.sessionIdentity)
            return Result.INDETERMINATE
        fun changed(a: Any?, b: Any?) = a != null && b != null && a != b
        fun textChanged(a: String?, b: String?) = !a.isNullOrBlank() && !b.isNullOrBlank() && a != b
        if (changed(before.mediaId, after.mediaId) || changed(before.queueId, after.queueId) ||
            textChanged(before.title, after.title) || textChanged(before.artist, after.artist) ||
            textChanged(before.album, after.album)) return Result.CHANGED
        if (previous && before.positionSec != null && after.positionSec != null &&
            before.positionSec >= 3 && after.positionSec + 1L < before.positionSec) return Result.CHANGED
        if (previous && (before.positionSec == null || after.positionSec == null)) return Result.INDETERMINATE
        val identified = (before.mediaId != null && after.mediaId != null) ||
            (before.queueId != null && after.queueId != null) ||
            (!before.title.isNullOrBlank() && !after.title.isNullOrBlank())
        return if (identified) Result.UNCHANGED else Result.INDETERMINATE
    }
}
