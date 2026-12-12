package com.example.media.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VocalRemovalRollingTelemetryTest {
    @Test
    fun percentilesUseNearestRankOrderingAcrossAllTrackedStages() {
        val telemetry = VocalRemovalRollingTelemetry(warmupChunks = 0, windowChunks = 8)

        telemetry.record(sampleFor(4f))
        telemetry.record(sampleFor(1f))
        telemetry.record(sampleFor(100f))
        telemetry.record(sampleFor(2f))
        val snapshot = telemetry.record(sampleFor(3f))!!

        assertEquals(5, snapshot.sampleCount)
        assertEquals(3f, snapshot.stft.p50, 0.0001f)
        assertEquals(100f, snapshot.stft.p95, 0.0001f)
        assertEquals(100f, snapshot.stft.p99, 0.0001f)
        assertEquals(13f, snapshot.onnxNative.p50, 0.0001f)
        assertEquals(110f, snapshot.onnxNative.p95, 0.0001f)
        assertEquals(23f, snapshot.filter.p50, 0.0001f)
        assertEquals(33f, snapshot.istft.p50, 0.0001f)
        assertEquals(43f, snapshot.total.p50, 0.0001f)
        assertEquals(53f, snapshot.inputAvailable.p50, 0.0001f)
        assertEquals(63f, snapshot.outputAvailable.p50, 0.0001f)
    }

    @Test
    fun warmupChunksAreExcludedFromRollingWindow() {
        val telemetry = VocalRemovalRollingTelemetry(warmupChunks = 2, windowChunks = 8)

        assertNull(telemetry.record(sampleFor(1_000f)))
        assertNull(telemetry.record(sampleFor(900f)))
        telemetry.record(sampleFor(10f))
        telemetry.record(sampleFor(30f))
        val snapshot = telemetry.record(sampleFor(20f))!!

        assertEquals(3, snapshot.sampleCount)
        assertEquals(20f, snapshot.stft.p50, 0.0001f)
        assertEquals(30f, snapshot.stft.p95, 0.0001f)
        assertEquals(30f, snapshot.stft.p99, 0.0001f)
    }

    @Test
    fun resetClearsWarmupAndPercentileState() {
        val telemetry = VocalRemovalRollingTelemetry(warmupChunks = 1, windowChunks = 8)

        telemetry.record(sampleFor(500f))
        telemetry.record(sampleFor(25f))
        assertEquals(1, telemetry.currentSnapshot()?.sampleCount)

        telemetry.reset()

        assertNull(telemetry.currentSnapshot())
        assertNull(telemetry.record(sampleFor(600f)))
        val snapshot = telemetry.record(sampleFor(7f))!!

        assertEquals(1, snapshot.sampleCount)
        assertEquals(7f, snapshot.stft.p50, 0.0001f)
        assertEquals(7f, snapshot.stft.p95, 0.0001f)
    }

    @Test
    fun windowTrimsOldestSamplesBeforeCalculatingPercentiles() {
        val telemetry = VocalRemovalRollingTelemetry(warmupChunks = 0, windowChunks = 3)

        telemetry.record(sampleFor(1f))
        telemetry.record(sampleFor(2f))
        telemetry.record(sampleFor(3f))
        val snapshot = telemetry.record(sampleFor(100f))!!

        assertEquals(3, snapshot.sampleCount)
        assertEquals(3f, snapshot.stft.p50, 0.0001f)
        assertEquals(100f, snapshot.stft.p95, 0.0001f)
        assertEquals(100f, snapshot.stft.p99, 0.0001f)
    }

    private fun sampleFor(base: Float): VocalRemovalTelemetrySample {
        return VocalRemovalTelemetrySample(
            stftMs = base,
            onnxNativeMs = base + 10f,
            filterMs = base + 20f,
            istftMs = base + 30f,
            totalMs = base + 40f,
            inputAvailableMs = base + 50f,
            outputAvailableMs = base + 60f
        )
    }
}
