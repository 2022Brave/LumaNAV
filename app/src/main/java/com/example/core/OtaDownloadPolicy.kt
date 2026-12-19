package com.example.core

/** The DownloadManager provider may be temporarily unavailable after process restart. */
internal enum class OtaTransferObservation { UNAVAILABLE, MISSING, ACTIVE, PAUSED, COMPLETE, FAILED }

internal data class OtaTransferState(
    val keepRequest: Boolean,
    val downloading: Boolean,
    val ready: Boolean,
    val progress: Int,
    val message: String
)

internal object OtaDownloadPolicy {
    fun evaluate(
        observation: OtaTransferObservation,
        bytes: Long = 0L,
        total: Long = -1L,
        fileBytes: Long = 0L,
        previousProgress: Int = 0,
        failureReason: Int? = null
    ): OtaTransferState {
        // A reported 100% must not enable installation before DownloadManager reports completion.
        val progress = if (total > 0L) (bytes.toDouble() / total * 100).toInt().coerceIn(0, 99) else 0
        fun waiting(value: Int, message: String) = OtaTransferState(true, true, false, value, message)
        fun retry(message: String) = OtaTransferState(false, false, false, 0, message)
        return when (observation) {
            OtaTransferObservation.UNAVAILABLE ->
                waiting(previousProgress.coerceIn(0, 99), "Checking background download status · retrying")
            OtaTransferObservation.MISSING -> retry("Download no longer available · retry")
            OtaTransferObservation.ACTIVE -> waiting(progress, "Downloading in background")
            OtaTransferObservation.PAUSED -> waiting(progress, "Waiting for network or system download conditions")
            OtaTransferObservation.FAILED -> retry("Download failed (${failureReason ?: "unknown"}) · retry")
            OtaTransferObservation.COMPLETE -> {
                // Unknown total is permitted, but a missing or truncated file never becomes ready.
                // Package identity, version and signing certificates are checked again before installation.
                if (fileBytes > 0L && (total <= 0L || fileBytes == total)) {
                    OtaTransferState(true, false, true, 100, "Ready to install")
                } else retry("Downloaded file missing or incomplete · retry")
            }
        }
    }
}
