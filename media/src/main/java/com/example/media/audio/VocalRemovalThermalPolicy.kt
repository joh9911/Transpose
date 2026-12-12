package com.example.media.audio

import android.content.Context
import android.os.Build
import android.os.PowerManager

enum class VocalRemovalThermalState {
    Normal,
    Warm,
    Hot,
    Severe
}

data class VocalRemovalThermalSample(
    val thermalStatus: Int?,
    val thermalHeadroom: Float?
)

fun interface VocalRemovalThermalSampler {
    fun sample(): VocalRemovalThermalSample?
}

data class VocalRemovalThermalDecision(
    val sampleState: VocalRemovalThermalState,
    val policyState: VocalRemovalThermalState,
    val sample: VocalRemovalThermalSample?
) {
    val disableConfidenceFilter: Boolean =
        policyState == VocalRemovalThermalState.Hot || policyState == VocalRemovalThermalState.Severe

    val disableVocalRemoval: Boolean =
        policyState == VocalRemovalThermalState.Severe

    fun nextSessionXnnpackThreads(currentThreads: Int): Int =
        if (disableConfidenceFilter) {
            (currentThreads - 1).coerceAtLeast(1)
        } else {
            currentThreads.coerceAtLeast(1)
        }
}

class VocalRemovalThermalPolicy private constructor(
    private val sampler: VocalRemovalThermalSampler,
    private val minPollIntervalMs: Long,
    private var lastDecision: VocalRemovalThermalDecision
) {
    constructor(
        context: Context
    ) : this(
        sampler = PowerManagerVocalRemovalThermalSampler(context.applicationContext),
        minPollIntervalMs = MIN_POLL_INTERVAL_MS,
        lastDecision = DEFAULT_DECISION
    )

    constructor(
        sampler: VocalRemovalThermalSampler,
        minPollIntervalMs: Long = MIN_POLL_INTERVAL_MS
    ) : this(
        sampler = sampler,
        minPollIntervalMs = minPollIntervalMs,
        lastDecision = DEFAULT_DECISION
    )

    private var lastPollMs: Long = Long.MIN_VALUE
    private var policyState: VocalRemovalThermalState = VocalRemovalThermalState.Normal
    private var consecutiveHotOrSevere: Int = 0
    private var consecutiveLower: Int = 0

    @Synchronized
    fun poll(nowMs: Long = System.currentTimeMillis()): VocalRemovalThermalDecision {
        if (lastPollMs != Long.MIN_VALUE && nowMs - lastPollMs < minPollIntervalMs) {
            return lastDecision
        }
        lastPollMs = nowMs

        val sample = sampler.sample()
        val sampleState = classify(sample)
        policyState = applyHysteresis(sampleState)
        lastDecision = VocalRemovalThermalDecision(
            sampleState = sampleState,
            policyState = policyState,
            sample = sample
        )
        return lastDecision
    }

    private fun applyHysteresis(sampleState: VocalRemovalThermalState): VocalRemovalThermalState {
        val hotOrSevere = sampleState == VocalRemovalThermalState.Hot ||
            sampleState == VocalRemovalThermalState.Severe
        if (hotOrSevere) {
            consecutiveHotOrSevere += 1
            consecutiveLower = 0
            return if (consecutiveHotOrSevere >= HOT_HYSTERESIS_SAMPLES) sampleState else policyState
        }

        consecutiveHotOrSevere = 0
        if (policyState == VocalRemovalThermalState.Hot || policyState == VocalRemovalThermalState.Severe) {
            consecutiveLower += 1
            return if (consecutiveLower >= RECOVER_HYSTERESIS_SAMPLES) {
                consecutiveLower = 0
                sampleState
            } else {
                policyState
            }
        }

        consecutiveLower = 0
        return sampleState
    }

    private fun classify(sample: VocalRemovalThermalSample?): VocalRemovalThermalState {
        val thermalStatus = sample?.thermalStatus
        if (thermalStatus != null && thermalStatus >= SEVERE_THERMAL_STATUS) {
            return VocalRemovalThermalState.Severe
        }

        val thermalHeadroom = sample?.thermalHeadroom
        if (thermalHeadroom == null || thermalHeadroom.isNaN()) {
            return VocalRemovalThermalState.Normal
        }

        return when {
            thermalHeadroom >= SEVERE_HEADROOM -> VocalRemovalThermalState.Severe
            thermalHeadroom >= HOT_HEADROOM -> VocalRemovalThermalState.Hot
            thermalHeadroom >= WARM_HEADROOM -> VocalRemovalThermalState.Warm
            else -> VocalRemovalThermalState.Normal
        }
    }

    companion object {
        private const val MIN_POLL_INTERVAL_MS = 1_000L
        private const val WARM_HEADROOM = 0.80f
        private const val HOT_HEADROOM = 0.90f
        private const val SEVERE_HEADROOM = 1.00f
        private const val SEVERE_THERMAL_STATUS = 3
        private const val HOT_HYSTERESIS_SAMPLES = 3
        private const val RECOVER_HYSTERESIS_SAMPLES = 10

        private val DEFAULT_DECISION = VocalRemovalThermalDecision(
            sampleState = VocalRemovalThermalState.Normal,
            policyState = VocalRemovalThermalState.Normal,
            sample = null
        )
    }
}

private class PowerManagerVocalRemovalThermalSampler(
    context: Context
) : VocalRemovalThermalSampler {
    private val powerManager: PowerManager? =
        context.getSystemService(PowerManager::class.java)

    override fun sample(): VocalRemovalThermalSample? {
        val manager = powerManager ?: return null
        val thermalStatus = readThermalStatus(manager)
        val thermalHeadroom = readThermalHeadroom(manager)
        if (thermalStatus == null && thermalHeadroom == null) return null
        return VocalRemovalThermalSample(
            thermalStatus = thermalStatus,
            thermalHeadroom = thermalHeadroom
        )
    }

    private fun readThermalStatus(powerManager: PowerManager): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return powerManager.currentThermalStatus
    }

    private fun readThermalHeadroom(powerManager: PowerManager): Float? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return powerManager.getThermalHeadroom(0)
    }
}
