package com.example.media.audio

/** Startup reserve is explicit; recovery reserve is adaptive. Never confuse the two in logs. */
internal object VocalRemovalBufferPolicy {
    fun startupChunks(property: String?): Int = property?.toIntOrNull()?.coerceIn(1, 3) ?: 1

    fun startupBytes(intervalBytes: Int, chunks: Int): Int =
        intervalBytes.coerceAtLeast(0) * chunks.coerceIn(1, 3)
}

/** Keep the first result queued briefly while the next window fills. Never block the audio thread. */
internal class VocalRemovalWarmup {
    var chunks = 1
        private set
    var heldFrames = 0
        private set
    private var reserveFrames = RESERVE_FRAMES

    fun reset(property: String?) {
        chunks = VocalRemovalBufferPolicy.startupChunks(property)
        // An explicit diagnostic setting keeps the original whole-interval A/B behavior.
        reserveFrames = if (property?.toIntOrNull() in 1..3) 0 else RESERVE_FRAMES
        heldFrames = 0
    }

    fun ready(availableBytes: Int, intervalBytes: Int, inputFrames: Int): Boolean {
        if (inputFrames <= 0 || intervalBytes <= 0) return false
        if (availableBytes < VocalRemovalBufferPolicy.startupBytes(intervalBytes, chunks)) return false
        if (availableBytes >= intervalBytes * 2 || inputFrames > reserveFrames - heldFrames) return true
        heldFrames += inputFrames
        return false
    }

    private companion object {
        // Up to 93 ms of additional input at the model's 44.1 kHz.
        const val RESERVE_FRAMES = 4096
    }
}

internal data class VocalRemovalOutputSnapshot(
    val shortfallEvents: Long,
    val missingFrames: Long,
    val maxMissingFrames: Int
)

/** Counts only actual ACTIVE output deficits, including those hidden by the grace period. */
internal class VocalRemovalOutputHealth {
    private var events = 0L
    private var missing = 0L
    private var maxMissing = 0

    @Synchronized
    fun record(requestedBytes: Int, readBytes: Int, bytesPerFrame: Int) {
        if (bytesPerFrame <= 0 || readBytes >= requestedBytes) return
        val frames = (requestedBytes - readBytes.coerceAtLeast(0)) / bytesPerFrame
        if (frames <= 0) return
        events++
        missing += frames
        maxMissing = maxOf(maxMissing, frames)
    }

    @Synchronized
    fun snapshot() = VocalRemovalOutputSnapshot(events, missing, maxMissing)

    @Synchronized
    fun reset() {
        events = 0
        missing = 0
        maxMissing = 0
    }
}
