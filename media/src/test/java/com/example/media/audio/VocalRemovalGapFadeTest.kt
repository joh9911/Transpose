package com.example.media.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class VocalRemovalGapFadeTest {
    private val fade = VocalRemovalGapFade()

    private fun pcm(vararg samples: Int) = ByteBuffer.allocate(samples.size * 2)
        .order(ByteOrder.LITTLE_ENDIAN).apply { samples.forEach { putShort(it.toShort()) } }.array()

    @Test fun completeGapKeepsChannelsSeparateAndEndsAtZero() {
        val data = ByteArray(12)
        fade.fill(data, 0, 12, pcm(1, 2, 9000, -6000), 4)
        assertArrayEquals(pcm(6000, -4000, 3000, -2000, 0, 0), data)
    }

    @Test fun partialGapUsesLastProcessedFrameAndPreservesPrefix() {
        val data = pcm(-32768, 24000, 11, 22, 33, 44)
        fade.fill(data, 4, data.size, pcm(100, 200), 4)
        assertArrayEquals(pcm(-32768, 24000, -16384, 12000, 0, 0), data)
    }

    @Test fun recoveryRampsAcrossCallbacksAndResetCancelsIt() {
        fade.fill(ByteArray(4), 0, 4, byteArrayOf(), 4)
        repeat(65) { index ->
            val data = pcm(6400, -12800)
            fade.fill(data, 4, 4, byteArrayOf(), 4)
            val step = minOf(index + 1, 64)
            assertArrayEquals(pcm(100 * step, -200 * step), data)
        }
        fade.fill(ByteArray(4), 0, 4, byteArrayOf(), 4)
        fade.reset()
        val data = pcm(1234, -4321)
        fade.fill(data, 4, 4, byteArrayOf(), 4)
        assertArrayEquals(pcm(1234, -4321), data)
    }

    @Test fun tailBeyondFadeIsSilent() {
        val data = ByteArray(1024) { 1 }
        fade.fill(data, 0, data.size, pcm(8000, -8000), 4)
        assertEquals(0, data.drop(64 * 4).count { it.toInt() != 0 })
    }
}
