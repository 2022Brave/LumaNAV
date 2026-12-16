package com.example.core

/** A missing binder snapshot is not an empty snapshot. Event deltas remain authoritative. */
internal class NotificationSnapshotCache<T>(private val key: (T) -> String) {
    private val values = LinkedHashMap<String, T>()
    fun update(fresh: List<T>?, posted: T? = null, removedKey: String? = null): List<T>? {
        if (fresh != null) {
            values.clear()
            fresh.forEach { values[key(it)] = it }
        } else if (posted == null && removedKey == null) return null
        if (removedKey != null) values.remove(removedKey)
        if (posted != null) values[key(posted)] = posted
        return values.values.toList()
    }
    fun clear() { values.clear() }
}
