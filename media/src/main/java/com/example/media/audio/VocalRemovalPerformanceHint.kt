package com.example.media.audio

import android.content.Context
import android.os.Build
import android.os.PerformanceHintManager
import android.os.Process
import androidx.annotation.RequiresApi

internal class VocalRemovalPerformanceHint(
    private val context: Context,
    private val logInfo: (String) -> Unit,
    private val logWarning: (String) -> Unit
) {
    private val lock = Any()
    private var session: PerformanceHintManager.Session? = null
    private var targetDurationNs: Long = 0L
    private var loggedUnsupported = false
    private var loggedNullSession = false
    private var loggedReady = false
    private var loggedReportFailed = false
    private var loggedCloseFailed = false
    private var loggedTargetUpdateFailed = false
    private var loggedCreateFailed = false

    fun ensureSessionForCurrentThread(processIntervalMs: Float) {
        if (processIntervalMs <= 0f) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            logUnsupportedOnce("unsupported_api sdk=${Build.VERSION.SDK_INT}")
            return
        }
        ensureSessionForCurrentThreadApi31(processIntervalMs)
    }

    fun reportActualDuration(totalChunkMs: Float) {
        if (totalChunkMs < 0f) return
        val actualDurationNs = millisToNanos(totalChunkMs)
        synchronized(lock) {
            val activeSession = session
            if (activeSession == null) {
                logNullSessionOnce("report_without_session")
                return
            }
            runCatching {
                activeSession.reportActualWorkDuration(actualDurationNs)
            }.onFailure { t ->
                logReportFailedOnce("PERF_HINT report_failed type=${t.javaClass.simpleName} message=${t.message}")
            }
        }
    }

    fun close() {
        synchronized(lock) {
            session?.let { activeSession ->
                runCatching { activeSession.close() }
                    .onFailure { t ->
                        logCloseFailedOnce("PERF_HINT close_failed type=${t.javaClass.simpleName} message=${t.message}")
                    }
            }
            session = null
            targetDurationNs = 0L
            loggedReady = false
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun ensureSessionForCurrentThreadApi31(processIntervalMs: Float) {
        val desiredTargetNs = millisToNanos(processIntervalMs * TARGET_DURATION_RATIO)
        synchronized(lock) {
            val activeSession = session
            if (activeSession != null) {
                if (targetDurationNs != desiredTargetNs) {
                    runCatching {
                        activeSession.updateTargetWorkDuration(desiredTargetNs)
                        targetDurationNs = desiredTargetNs
                    }.onFailure { t ->
                        logTargetUpdateFailedOnce(
                            "PERF_HINT target_update_failed type=${t.javaClass.simpleName} message=${t.message}"
                        )
                    }
                }
                return
            }

            val manager = context.getSystemService(PerformanceHintManager::class.java)
            if (manager == null) {
                logNullSessionOnce("service_unavailable")
                return
            }

            val threadId = Process.myTid()
            val createdSession = runCatching {
                manager.createHintSession(intArrayOf(threadId), desiredTargetNs)
            }.onFailure { t ->
                logCreateFailedOnce(
                    "PERF_HINT create_failed threadId=$threadId type=${t.javaClass.simpleName} message=${t.message}"
                )
            }.getOrNull()

            if (createdSession == null) {
                logNullSessionOnce("create_returned_null")
                return
            }

            session = createdSession
            targetDurationNs = desiredTargetNs
            if (!loggedReady) {
                loggedReady = true
                logInfo(
                    "PERF_HINT ready threadId=$threadId targetMs=" +
                        "${desiredTargetNs / NANOS_PER_MILLISECOND} ratio=$TARGET_DURATION_RATIO"
                )
            }
        }
    }

    private fun logUnsupportedOnce(reason: String) {
        synchronized(lock) {
            if (loggedUnsupported) return
            loggedUnsupported = true
            logInfo("PERF_HINT unsupported reason=$reason")
        }
    }

    private fun logNullSessionOnce(reason: String) {
        if (loggedNullSession) return
        loggedNullSession = true
        logInfo("PERF_HINT null_session reason=$reason")
    }

    private fun logReportFailedOnce(message: String) {
        if (loggedReportFailed) return
        loggedReportFailed = true
        logWarning(message)
    }

    private fun logCloseFailedOnce(message: String) {
        if (loggedCloseFailed) return
        loggedCloseFailed = true
        logWarning(message)
    }

    private fun logTargetUpdateFailedOnce(message: String) {
        if (loggedTargetUpdateFailed) return
        loggedTargetUpdateFailed = true
        logWarning(message)
    }

    private fun logCreateFailedOnce(message: String) {
        if (loggedCreateFailed) return
        loggedCreateFailed = true
        logWarning(message)
    }

    private fun millisToNanos(milliseconds: Float): Long {
        return (milliseconds * NANOS_PER_MILLISECOND.toFloat()).toLong().coerceAtLeast(1L)
    }

    private companion object {
        private const val TARGET_DURATION_RATIO = 0.65f
        private const val NANOS_PER_MILLISECOND = 1_000_000L
    }
}
