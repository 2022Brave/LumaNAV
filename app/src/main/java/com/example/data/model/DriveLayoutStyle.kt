package com.example.data.model

/** Stored by stable enum name; the pre-gallery dashboard is the migration default. */
enum class DriveLayoutStyle(val label: String, val description: String) {
    PRECISION("Precision", "Original floating cockpit"),
    ARC("Luma Arc", "Instrument-first split"),
    HORIZON("Luma Horizon", "Wide map and guidance ribbon"),
    SPORT("Luma Sport", "Digital speed and telemetry"),
    GLASS("Luma Glass", "Floating optical instruments"),
    ZEN("Luma Zen", "Minimal lower guidance ribbon");

    companion object {
        fun fromStored(value: String?): DriveLayoutStyle =
            entries.firstOrNull { it.name == value } ?: PRECISION
    }
}
