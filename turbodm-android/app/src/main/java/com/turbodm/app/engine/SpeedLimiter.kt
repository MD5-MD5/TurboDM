package com.turbodm.app.engine

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SpeedLimiter {

    @Volatile
    private var maxBytesPerSec: Long = 0L

    private val mutex = Mutex()
    private var nextAvailableNanos: Long = System.nanoTime()

    fun setLimitKbPerSec(limitKb: Int) {
        maxBytesPerSec = if (limitKb > 0) limitKb.toLong() * 1024L else 0L
        if (maxBytesPerSec == 0L) {
            nextAvailableNanos = System.nanoTime()
        }
    }

    suspend fun acquire(bytes: Int) {
        val limit = maxBytesPerSec
        if (limit <= 0L || bytes <= 0) return

        val waitMillis: Long = mutex.withLock {
            val now = System.nanoTime()
            if (nextAvailableNanos < now) {
                nextAvailableNanos = now
            }
            val durationNanos = (bytes.toLong() * 1_000_000_000L) / limit
            val waitNanos = nextAvailableNanos - now
            nextAvailableNanos += durationNanos
            waitNanos / 1_000_000L
        }

        if (waitMillis > 0L) {
            delay(waitMillis.coerceAtMost(1000L))
        }
    }
}
