package com.example.core

internal object OtaVersionPolicy {
    fun isObsolete(code: Int, version: String?, installedCode: Int, installedVersion: String): Boolean =
        if (code > 0) code <= installedCode else version == installedVersion

    fun isNewer(code: Int?, version: String, installedCode: Int, installedVersion: String): Boolean {
        if (code != null && code > 0) return code > installedCode
        // Legacy release without numeric code: accept only a strictly newer semantic name.
        fun parts(value: String): List<Int>? {
            val tokens = value.split('.')
            if (tokens.size != 3) return null
            return tokens.map { it.toIntOrNull()?.takeIf { number -> number >= 0 } ?: return null }
        }
        val candidate = parts(version) ?: return false
        val installed = parts(installedVersion) ?: return false
        return (0..2).firstOrNull { candidate[it] != installed[it] }?.let { candidate[it] > installed[it] } ?: false
    }
}
