package com.example.media.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class VocalRemovalThermalPolicyTest {

    @Test
    fun classifiesNormalWarmHotAndSevere_whenHeadroomCrossesThresholds() {
        val sampler = QueueThermalSampler(listOf(
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.79f),
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.80f),
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.95f),
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 1.00f)
        ))
        val policy = VocalRemovalThermalPolicy(sampler = sampler)

        assertEquals(VocalRemovalThermalState.Normal, policy.poll(nowMs = 1_000L).sampleState)
        assertEquals(VocalRemovalThermalState.Warm, policy.poll(nowMs = 2_000L).sampleState)
        assertEquals(VocalRemovalThermalState.Hot, policy.poll(nowMs = 3_000L).sampleState)
        assertEquals(VocalRemovalThermalState.Severe, policy.poll(nowMs = 4_000L).sampleState)
    }

    @Test
    fun treatsUnsupportedAndNanAsNormal_whenSamplerHasNoUsableReading() {
        val sampler = QueueThermalSampler(listOf(
            null,
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = Float.NaN)
        ))
        val policy = VocalRemovalThermalPolicy(sampler = sampler)

        assertEquals(VocalRemovalThermalState.Normal, policy.poll(nowMs = 1_000L).sampleState)
        assertEquals(VocalRemovalThermalState.Normal, policy.poll(nowMs = 2_000L).sampleState)
        assertFalse(policy.poll(nowMs = 2_000L).disableConfidenceFilter)
    }

    @Test
    fun keepsCachedDecision_whenPolledMoreOftenThanOncePerSecond() {
        val sampler = QueueThermalSampler(listOf(
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.70f),
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 1.00f)
        ))
        val policy = VocalRemovalThermalPolicy(sampler = sampler)

        val first = policy.poll(nowMs = 1_000L)
        val cached = policy.poll(nowMs = 1_999L)
        val second = policy.poll(nowMs = 2_000L)

        assertSame(first, cached)
        assertEquals(2, sampler.calls)
        assertEquals(VocalRemovalThermalState.Severe, second.sampleState)
    }

    @Test
    fun entersDowngradedHotOnlyAfterThreeConsecutiveHotSamples() {
        val sampler = QueueThermalSampler(listOf(
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.95f),
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.95f),
            VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.95f)
        ))
        val policy = VocalRemovalThermalPolicy(sampler = sampler)

        assertFalse(policy.poll(nowMs = 1_000L).disableConfidenceFilter)
        assertFalse(policy.poll(nowMs = 2_000L).disableConfidenceFilter)
        val downgraded = policy.poll(nowMs = 3_000L)

        assertEquals(VocalRemovalThermalState.Hot, downgraded.policyState)
        assertTrue(downgraded.disableConfidenceFilter)
        assertEquals(1, downgraded.nextSessionXnnpackThreads(currentThreads = 2))
        assertEquals(1, downgraded.nextSessionXnnpackThreads(currentThreads = 1))
    }

    @Test
    fun recoversOnlyAfterTenConsecutiveLowerSamples() {
        val hotSamples = List(3) { VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.95f) }
        val normalSamples = List(10) { VocalRemovalThermalSample(thermalStatus = null, thermalHeadroom = 0.70f) }
        val policy = VocalRemovalThermalPolicy(sampler = QueueThermalSampler(hotSamples + normalSamples))

        policy.poll(nowMs = 1_000L)
        policy.poll(nowMs = 2_000L)
        assertEquals(VocalRemovalThermalState.Hot, policy.poll(nowMs = 3_000L).policyState)

        for (i in 4L..12L) {
            assertEquals(VocalRemovalThermalState.Hot, policy.poll(nowMs = i * 1_000L).policyState)
        }
        val recovered = policy.poll(nowMs = 13_000L)

        assertEquals(VocalRemovalThermalState.Normal, recovered.policyState)
        assertFalse(recovered.disableConfidenceFilter)
    }

    @Test
    fun severeStatusRequestsVocalRemovalDisable_afterHysteresis() {
        val severeStatus = 3
        val policy = VocalRemovalThermalPolicy(
            sampler = QueueThermalSampler(listOf(
                VocalRemovalThermalSample(thermalStatus = severeStatus, thermalHeadroom = 0.50f),
                VocalRemovalThermalSample(thermalStatus = severeStatus, thermalHeadroom = 0.50f),
                VocalRemovalThermalSample(thermalStatus = severeStatus, thermalHeadroom = 0.50f)
            ))
        )

        policy.poll(nowMs = 1_000L)
        policy.poll(nowMs = 2_000L)
        val decision = policy.poll(nowMs = 3_000L)

        assertEquals(VocalRemovalThermalState.Severe, decision.policyState)
        assertTrue(decision.disableVocalRemoval)
    }

    private class QueueThermalSampler(
        private val samples: List<VocalRemovalThermalSample?>
    ) : VocalRemovalThermalSampler {
        var calls: Int = 0
            private set

        override fun sample(): VocalRemovalThermalSample? {
            val index = calls
            calls += 1
            return samples.getOrNull(index)
        }
    }
}
