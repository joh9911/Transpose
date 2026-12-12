package com.example.media.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VocalRemovalBufferPolicyTest {
    @Test fun defaultDoesNotSilentlyAddStartupLatency() {
        assertEquals(98304, VocalRemovalBufferPolicy.startupBytes(98304, VocalRemovalBufferPolicy.startupChunks(null)))
        assertEquals(1, VocalRemovalBufferPolicy.startupChunks("invalid"))
    }
    @Test fun twoChunksReallyRequireTwoCompletedIntervals() {
        assertEquals(196608, VocalRemovalBufferPolicy.startupBytes(98304, VocalRemovalBufferPolicy.startupChunks("2")))
        assertEquals(1, VocalRemovalBufferPolicy.startupChunks("0"))
        assertEquals(3, VocalRemovalBufferPolicy.startupChunks("999"))
    }
    @Test fun partialAndCompleteShortfallsCountFramesNotChannels() {
        val health = VocalRemovalOutputHealth()
        health.record(4096, 4096, 4)
        health.record(4096, 2048, 4)
        health.record(4096, 0, 4)
        assertEquals(VocalRemovalOutputSnapshot(2, 1536, 1024), health.snapshot())
    }
    @Test fun resetDoesNotCarryDeficitsAcrossSeekOrToggle() {
        val health = VocalRemovalOutputHealth()
        health.record(4096, 0, 2)
        health.reset()
        assertEquals(VocalRemovalOutputSnapshot(0, 0, 0), health.snapshot())
    }

    @Test fun reserveStartsOnlyAfterFirstOutputAndIsBounded() {
        val gate = VocalRemovalWarmup()
        gate.reset(null)
        repeat(16) { assertFalse(gate.ready(0, 98304, 1024)) }
        assertEquals(0, gate.heldFrames)
        repeat(4) { assertFalse(gate.ready(98304, 98304, 1024)) }
        assertTrue(gate.ready(98304, 98304, 1024))
        assertEquals(4096, gate.heldFrames)
    }

    @Test fun reserveNeverRoundsUpAndResetsForSeek() {
        val gate = VocalRemovalWarmup()
        gate.reset(null)
        assertFalse(gate.ready(98304, 98304, 3000))
        assertTrue(gate.ready(98304, 98304, 1500))
        gate.reset(null)
        assertEquals(0, gate.heldFrames)
        assertTrue(gate.ready(196608, 98304, 1024))
        assertTrue(gate.ready(98304, 98304, 8192))
    }

    @Test fun explicitChunkExperimentsPreserveOriginalThresholds() {
        val gate = VocalRemovalWarmup()
        for (chunks in 1..3) {
            gate.reset(chunks.toString())
            assertFalse(gate.ready(98304 * chunks - 1, 98304, 1024))
            assertTrue(gate.ready(98304 * chunks, 98304, 1024))
            assertEquals(0, gate.heldFrames)
        }
    }
}
