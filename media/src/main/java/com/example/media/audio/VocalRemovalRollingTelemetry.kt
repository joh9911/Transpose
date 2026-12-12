package com.example.media.audio

import kotlin.math.ceil

internal const val VOCAL_REMOVAL_TELEMETRY_WARMUP_CHUNKS = 8
internal const val VOCAL_REMOVAL_TELEMETRY_WINDOW_CHUNKS = 128

internal data class VocalRemovalTelemetrySample(
    val stftMs: Float,
    val onnxNativeMs: Float,
    val filterMs: Float,
    val istftMs: Float,
    val totalMs: Float,
    val inputAvailableMs: Float,
    val outputAvailableMs: Float
)

internal data class VocalRemovalPercentiles(
    val p50: Float,
    val p95: Float,
    val p99: Float
)

internal data class VocalRemovalTelemetrySnapshot(
    val sampleCount: Int,
    val stft: VocalRemovalPercentiles,
    val onnxNative: VocalRemovalPercentiles,
    val filter: VocalRemovalPercentiles,
    val istft: VocalRemovalPercentiles,
    val total: VocalRemovalPercentiles,
    val inputAvailable: VocalRemovalPercentiles,
    val outputAvailable: VocalRemovalPercentiles
)

internal class VocalRemovalRollingTelemetry(
    private val warmupChunks: Int = VOCAL_REMOVAL_TELEMETRY_WARMUP_CHUNKS,
    windowChunks: Int = VOCAL_REMOVAL_TELEMETRY_WINDOW_CHUNKS
) {
    private val stft = RollingPercentileWindow(windowChunks)
    private val onnxNative = RollingPercentileWindow(windowChunks)
    private val filter = RollingPercentileWindow(windowChunks)
    private val istft = RollingPercentileWindow(windowChunks)
    private val total = RollingPercentileWindow(windowChunks)
    private val inputAvailable = RollingPercentileWindow(windowChunks)
    private val outputAvailable = RollingPercentileWindow(windowChunks)
    private var observedChunks = 0

    init {
        require(warmupChunks >= 0) { "warmupChunks must be non-negative" }
    }

    fun record(sample: VocalRemovalTelemetrySample): VocalRemovalTelemetrySnapshot? {
        observedChunks += 1
        if (observedChunks <= warmupChunks) return null

        stft.add(sample.stftMs)
        onnxNative.add(sample.onnxNativeMs)
        filter.add(sample.filterMs)
        istft.add(sample.istftMs)
        total.add(sample.totalMs)
        inputAvailable.add(sample.inputAvailableMs)
        outputAvailable.add(sample.outputAvailableMs)
        return currentSnapshot()
    }

    fun currentSnapshot(): VocalRemovalTelemetrySnapshot? {
        if (stft.size == 0) return null
        return VocalRemovalTelemetrySnapshot(
            sampleCount = stft.size,
            stft = stft.percentiles(),
            onnxNative = onnxNative.percentiles(),
            filter = filter.percentiles(),
            istft = istft.percentiles(),
            total = total.percentiles(),
            inputAvailable = inputAvailable.percentiles(),
            outputAvailable = outputAvailable.percentiles()
        )
    }

    fun reset() {
        observedChunks = 0
        stft.clear()
        onnxNative.clear()
        filter.clear()
        istft.clear()
        total.clear()
        inputAvailable.clear()
        outputAvailable.clear()
    }
}

private class RollingPercentileWindow(private val capacity: Int) {
    private val values = ArrayDeque<Float>(capacity)

    val size: Int
        get() = values.size

    init {
        require(capacity > 0) { "capacity must be positive" }
    }

    fun add(value: Float) {
        if (values.size == capacity) {
            values.removeFirst()
        }
        values.addLast(value)
    }

    fun percentiles(): VocalRemovalPercentiles {
        require(values.isNotEmpty()) { "percentiles require at least one sample" }
        val sorted = values.toMutableList()
        sorted.sort()
        return VocalRemovalPercentiles(
            p50 = sorted.nearestRank(50),
            p95 = sorted.nearestRank(95),
            p99 = sorted.nearestRank(99)
        )
    }

    fun clear() {
        values.clear()
    }
}

private fun List<Float>.nearestRank(percentile: Int): Float {
    val index = (ceil(percentile / 100.0 * size).toInt() - 1)
        .coerceIn(0, lastIndex)
    return this[index]
}
