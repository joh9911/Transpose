package com.example.benchmark

import android.content.Intent
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VocalRemovalStabilityBenchmark {
    private val device: UiDevice =
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Test
    fun defaultYoutubeVideoConfiguresVocalRemovalAt44100Hz() {
        println("VocalRemovalStability mediaInput=$DEFAULT_YOUTUBE_VIDEO_ID")

        try {
            enableRuntimeDiagnosticLogs()
            device.executeShellCommand("logcat -c")
            launchTargetApp()

            dismissBlockingDialogs()
            navigateToConvert()
            enableVocalRemoval()
            device.executeShellCommand("logcat -c")
            startDefaultYoutubePlayback()

            val matchingConfig = waitForVocalRemoval44100HzConfig()
            println("VocalRemovalStability matchedConfig=$matchingConfig")

            SystemClock.sleep(PLAYBACK_LOG_COLLECTION_MS)
        } finally {
            device.executeShellCommand("setprop $RUNTIME_LOGS_PROPERTY 0")
        }
    }

    private fun enableRuntimeDiagnosticLogs() {
        device.executeShellCommand("setprop $RUNTIME_LOGS_PROPERTY 1")
        val value = device.executeShellCommand("getprop $RUNTIME_LOGS_PROPERTY").trim()
        println("VocalRemovalStability runtimeLogsProperty=$RUNTIME_LOGS_PROPERTY value=$value")
        if (value != "1") {
            throw AssertionError("Failed to enable $RUNTIME_LOGS_PROPERTY; observed '$value'")
        }
    }

    private fun launchTargetApp() {
        device.pressHome()

        val context = InstrumentationRegistry.getInstrumentation().context
        val intent = context.packageManager.getLaunchIntentForPackage(TARGET_PACKAGE)
            ?: throw AssertionError("No launch intent for $TARGET_PACKAGE")
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)

        waitForForegroundTarget("launch")
    }

    private fun dismissBlockingDialogs() {
        val dismissLabels = listOf("Later", "OK", "나중에", "확인")
        repeat(2) {
            val dismissButton = dismissLabels.firstNotNullOfOrNull { label ->
                device.wait(Until.findObject(By.text(label)), SHORT_TIMEOUT_MS)
            }
            dismissButton?.click()
        }
    }

    private fun navigateToConvert() {
        clickRequired(By.desc(CONVERT_TAB), "Convert tab")
        waitForVocalRemovalLabel("Vocal Removal section")
    }

    private fun enableVocalRemoval() {
        val label = waitForVocalRemovalLabel("Vocal Removal section")
        label.click()

        val switch = device.wait(Until.findObject(By.clazz(SWITCH_CLASS)), SHORT_TIMEOUT_MS)
        if (switch != null) {
            if (!switch.isChecked) {
                switch.click()
            }
            return
        }

        val bounds = label.visibleBounds
        device.click(device.displayWidth - SWITCH_RIGHT_MARGIN_PX, bounds.centerY())
    }

    private fun startDefaultYoutubePlayback() {
        clickRequired(By.desc(SEARCH_BUTTON), "Search button")

        val searchField = waitForAnyObject(
            selectors = listOf(By.clazz(EDIT_TEXT_CLASS), By.text(YOUTUBE_SEARCH_HINT)),
            description = "Youtube Search field"
        )
        searchField.click()
        searchField.text = DEFAULT_YOUTUBE_VIDEO_ID
        device.pressEnter()

        clickRequired(By.desc(COMMON_VIDEO_ITEM), "first video result for $DEFAULT_YOUTUBE_VIDEO_ID")

        if (device.wait(Until.findObject(By.desc(COLLAPSE_PLAYER_BUTTON)), MEDIUM_TIMEOUT_MS) != null) {
            device.pressBack()
        }

        clickRequired(By.desc(CONVERT_TAB), "Convert tab after playback starts")
    }

    private fun waitForVocalRemoval44100HzConfig(): String {
        val deadline = SystemClock.uptimeMillis() + CONFIG_LOG_TIMEOUT_MS
        var lastLogcat = ""
        var lastConfigLines: List<String> = emptyList()

        while (SystemClock.uptimeMillis() < deadline) {
            lastLogcat = device.executeShellCommand("logcat -d -s VocalRT AudioPipe")
            lastConfigLines = CONFIG_LINE_REGEX.findAll(lastLogcat).map { it.value }.toList()
            val matchingConfig = lastConfigLines.firstOrNull { it.contains(REQUIRED_SAMPLE_RATE) }
            if (matchingConfig != null) {
                return matchingConfig
            }
            SystemClock.sleep(LOG_POLL_INTERVAL_MS)
        }

        throw AssertionError(
            "VocalRemovalStability failed for mediaInput=$DEFAULT_YOUTUBE_VIDEO_ID: " +
                "expected CONFIG line with $REQUIRED_SAMPLE_RATE before counting the run.\n" +
                "CONFIG lines:\n${lastConfigLines.joinToString(separator = "\n").ifBlank { "<none>" }}\n" +
                "Log tail:\n${lastLogcat.lines().takeLast(LOG_TAIL_LINES).joinToString("\n")}"
        )
    }

    private fun waitForForegroundTarget(stage: String) {
        val deadline = SystemClock.uptimeMillis() + LONG_TIMEOUT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            if (device.currentPackageName == TARGET_PACKAGE) return
            SystemClock.sleep(UI_POLL_INTERVAL_MS)
        }
        failWithUiState("Timed out waiting for foreground $TARGET_PACKAGE after $stage")
    }

    private fun clickRequired(selector: BySelector, description: String) {
        waitForObject(selector, description).click()
    }

    private fun waitForVocalRemovalLabel(description: String): UiObject2 {
        return waitForAnyObject(
            selectors = VOCAL_REMOVAL_LABELS.map { label -> By.text(label) },
            description = description
        )
    }

    private fun waitForObject(selector: BySelector, description: String): UiObject2 {
        assertTargetForeground("waiting for $description")
        return device.wait(Until.findObject(selector), LONG_TIMEOUT_MS)
            ?: failWithUiState("Timed out waiting for $description")
    }

    private fun waitForAnyObject(
        selectors: List<BySelector>,
        description: String
    ): UiObject2 {
        assertTargetForeground("waiting for $description")
        val deadline = SystemClock.uptimeMillis() + LONG_TIMEOUT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            assertTargetForeground("waiting for $description")
            selectors.firstNotNullOfOrNull { selector -> device.findObject(selector) }?.let {
                return it
            }
            SystemClock.sleep(UI_POLL_INTERVAL_MS)
        }
        failWithUiState("Timed out waiting for $description")
    }

    private fun assertTargetForeground(stage: String) {
        val currentPackage = device.currentPackageName
        if (currentPackage != TARGET_PACKAGE) {
            failWithUiState(
                "Expected foreground package $TARGET_PACKAGE while $stage, but was $currentPackage"
            )
        }
    }

    private fun failWithUiState(message: String): Nothing {
        val artifactSummary = captureUiState(message)
        throw AssertionError("$message\n$artifactSummary")
    }

    private fun captureUiState(reason: String): String {
        val safeReason = reason.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_')
        val prefix = "task-10-fix-${SystemClock.uptimeMillis()}-$safeReason"
        val packageFile = File(evidenceDir, "$prefix-package.txt")
        val hierarchyFile = File(evidenceDir, "$prefix-uiautomator.xml")
        val screenshotFile = File(evidenceDir, "$prefix-screenshot.png")

        val packageResult = runCatching {
            packageFile.writeText("currentPackage=${device.currentPackageName}\n")
            packageFile.absolutePath
        }.getOrElse { "package capture failed: ${it.message}" }
        val hierarchyResult = runCatching {
            device.dumpWindowHierarchy(hierarchyFile)
            hierarchyFile.absolutePath
        }.getOrElse { "hierarchy capture failed: ${it.message}" }
        val screenshotResult = runCatching {
            if (!device.takeScreenshot(screenshotFile)) {
                throw IllegalStateException("UiDevice.takeScreenshot returned false")
            }
            screenshotFile.absolutePath
        }.getOrElse { "screenshot capture failed: ${it.message}" }

        return "Captured task-10 UI evidence: package=$packageResult, " +
            "hierarchy=$hierarchyResult, screenshot=$screenshotResult"
    }

    private val evidenceDir: File by lazy {
        File(
            InstrumentationRegistry.getInstrumentation().context.getExternalFilesDir(null),
            "task-10-fix-vocal-removal-stability"
        ).apply { mkdirs() }
    }

    private companion object {
        private const val TARGET_PACKAGE = "com.example.transpose"
        private const val DEFAULT_YOUTUBE_VIDEO_ID = "dQw4w9WgXcQ"
        private const val REQUIRED_SAMPLE_RATE = "sampleRate=44100"
        private const val RUNTIME_LOGS_PROPERTY = "debug.transpose.vocal.rt_logs"

        private const val CONVERT_TAB = "Convert"
        private val VOCAL_REMOVAL_LABELS = listOf("Vocal Removal", "보컬 제거")
        private const val SEARCH_BUTTON = "Search"
        private const val YOUTUBE_SEARCH_HINT = "Youtube Search"
        private const val COMMON_VIDEO_ITEM = "CommonVideoItem"
        private const val COLLAPSE_PLAYER_BUTTON = "Collapse player"

        private const val EDIT_TEXT_CLASS = "android.widget.EditText"
        private const val SWITCH_CLASS = "android.widget.Switch"
        private const val SWITCH_RIGHT_MARGIN_PX = 72

        private val SHORT_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(2)
        private val MEDIUM_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(5)
        private val LONG_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(30)
        private val CONFIG_LOG_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(45)
        private val PLAYBACK_LOG_COLLECTION_MS = TimeUnit.SECONDS.toMillis(30)
        private val LOG_POLL_INTERVAL_MS = TimeUnit.SECONDS.toMillis(1)
        private const val UI_POLL_INTERVAL_MS = 250L
        private const val LOG_TAIL_LINES = 80

        private val CONFIG_LINE_REGEX = Regex("""\bCONFIG\b[^\n]*""")
    }
}
