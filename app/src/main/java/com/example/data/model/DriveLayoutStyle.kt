package com.example.data.model

/** Old saved layouts, including Precision, all open in Luma Glass. */
enum class DriveLayoutStyle(val label: String) {
    GLASS("Luma Glass");

    companion object {
        fun fromStored(value: String?): DriveLayoutStyle =
            entries.firstOrNull { it.name == value } ?: GLASS
    }
}
