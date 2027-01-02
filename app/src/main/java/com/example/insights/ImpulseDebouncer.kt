package com.example.insights

import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe in-memory anti-spam debouncer preventing rapid window/tap bursts
 * from inflating impulse counts before writing to Room.
 */
class ImpulseDebouncer {

    private val lastLoggedTimestampMs = ConcurrentHashMap<String, Long>()

    fun debounceWindowMs(eventType: String): Long = when (eventType) {
        InsightImpulseEventEntity.TYPE_BLOCKED_OPEN -> BLOCKED_OPEN_DEBOUNCE_MS
        InsightImpulseEventEntity.TYPE_TEMP_UNLOCK_5M,
        InsightImpulseEventEntity.TYPE_HEART_SPENT -> UNLOCK_OR_HEART_DEBOUNCE_MS
        else -> BLOCKED_OPEN_DEBOUNCE_MS
    }

    /**
     * Returns true if the event should be recorded; false if it is a duplicate within its debounce window.
     */
    fun shouldRecord(
        eventType: String,
        packageName: String,
        timestampMs: Long
    ): Boolean {
        if (eventType !in InsightImpulseEventEntity.VALID_TYPES) return false
        val key = "$eventType:$packageName"
        val windowMs = debounceWindowMs(eventType)
        var accepted = false
        lastLoggedTimestampMs.compute(key) { _, previous ->
            if (previous == null || timestampMs < previous || (timestampMs - previous) >= windowMs) {
                accepted = true
                timestampMs
            } else {
                accepted = false
                previous
            }
        }
        return accepted
    }

    fun clear() {
        lastLoggedTimestampMs.clear()
    }

    companion object {
        const val BLOCKED_OPEN_DEBOUNCE_MS = 60_000L
        const val UNLOCK_OR_HEART_DEBOUNCE_MS = 10_000L
    }
}
