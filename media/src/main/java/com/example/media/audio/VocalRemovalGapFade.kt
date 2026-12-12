package com.example.media.audio

/** Interleaved PCM16. Fade only processed material, never substitute the original vocals. */
internal class VocalRemovalGapFade {
    private var fadeInRemaining = 0

    fun reset() {
        fadeInRemaining = 0
    }

    fun fill(data: ByteArray, read: Int, size: Int, previous: ByteArray, frameBytes: Int) {
        val remaining = fadeInRemaining
        val frames = minOf(remaining, read / frameBytes)
        for (frame in 0 until frames) {
            val gain = FADE_FRAMES - remaining + frame + 1
            val start = frame * frameBytes
            for (offset in start until start + frameBytes step 2) {
                scale(data, offset, data, offset, gain, FADE_FRAMES)
            }
        }
        fadeInRemaining = remaining - frames
        if (read >= size) return

        val source = if (read >= frameBytes) data else previous
        val lastFrame = (if (read >= frameBytes) read else previous.size) - frameBytes
        val fade = if (lastFrame < 0) 0 else minOf(FADE_FRAMES, (size - read) / frameBytes)
        for (frame in 0 until fade) {
            val start = read + frame * frameBytes
            for (offset in 0 until frameBytes step 2) {
                scale(source, lastFrame + offset, data, start + offset, fade - frame - 1, fade)
            }
        }
        data.fill(0, read + fade * frameBytes, size)
        fadeInRemaining = FADE_FRAMES
    }

    private fun scale(src: ByteArray, from: Int, dst: ByteArray, to: Int, gain: Int, divisor: Int) {
        val sample = (src[from + 1].toInt() shl 8) or (src[from].toInt() and 0xff)
        val value = sample * gain / divisor
        dst[to] = value.toByte()
        dst[to + 1] = (value shr 8).toByte()
    }

    private companion object {
        const val FADE_FRAMES = 64
    }
}
