package com.example.core

/** A missing binder snapshot is not an empty snapshot. Event deltas remain
 * authoritative. After the retry fails, withdraw only entries which have not
 * been confirmed by a callback during the failed-read episode. */
internal class NotificationSnapshotCache<T>(private val key: (T) -> String) {
    private val values = LinkedHashMap<String, T>()
    private var unconfirmed: MutableSet<String>? = null

    fun update(fresh: List<T>?, posted: T? = null, removedKey: String? = null,
        discardUnconfirmed: Boolean = false): List<T>? {
        if (fresh != null) {
            values.clear()
            fresh.forEach { values[key(it)] = it }
            unconfirmed = null
        } else if (unconfirmed == null) {
            unconfirmed = values.keys.toMutableSet()
        }
        if (removedKey != null) {
            values.remove(removedKey)
            unconfirmed?.remove(removedKey)
        }
        if (posted != null) {
            val postedKey = key(posted)
            values[postedKey] = posted
            unconfirmed?.remove(postedKey)
        }
        if (fresh == null && discardUnconfirmed) {
            unconfirmed?.forEach { values.remove(it) }
            unconfirmed?.clear()
        } else if (fresh == null && posted == null && removedKey == null) return null
        return values.values.toList()
    }

    fun clear() { values.clear(); unconfirmed = null }
}
