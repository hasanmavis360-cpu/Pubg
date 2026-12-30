package com.example.system

import android.view.Choreographer
import com.example.data.FpsSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Real Choreographer-based frame pacing and FPS telemetry monitor.
 * Tracks live FPS, frame time (ms), 1% low FPS, jank frames, and stability score.
 */
class FrameRateMonitor(
    private val refreshReader: () -> Float,
    private val onFrameDurationNanos: (Long) -> Unit,
) : Choreographer.FrameCallback {

    private val choreographer: Choreographer = Choreographer.getInstance()
    private val _snapshot = MutableStateFlow(FpsSnapshot())
    val snapshot: StateFlow<FpsSnapshot> = _snapshot.asStateFlow()

    private var running = false
    private var lastFrameNs = 0L
    private var windowStartNs = 0L
    private var frameCount = 0
    private var jankCount = 0
    private var targetFps = 60
    private var sustainedActive = false
    private var hintSessionActive = false

    private val recentFrameDurationsMs = ArrayDeque<Float>(120)
    private val fpsHistory = ArrayDeque<Float>(60)

    fun start() {
        if (running) return
        running = true
        lastFrameNs = 0L
        windowStartNs = 0L
        frameCount = 0
        choreographer.postFrameCallback(this)
    }

    fun stop() {
        running = false
        choreographer.removeFrameCallback(this)
    }

    fun resetStats() {
        jankCount = 0
        recentFrameDurationsMs.clear()
        fpsHistory.clear()
    }

    fun updateModeFlags(targetHz: Int, sustained: Boolean, hintActive: Boolean) {
        targetFps = targetHz.coerceAtLeast(30)
        sustainedActive = sustained
        hintSessionActive = hintActive
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return

        if (lastFrameNs != 0L) {
            val deltaNs = (frameTimeNanos - lastFrameNs).coerceAtLeast(1_000_000L)
            val deltaMs = deltaNs / 1_000_000f
            val budgetMs = 1000f / targetFps.coerceAtLeast(30)

            onFrameDurationNanos(deltaNs)

            if (deltaMs > budgetMs * 1.45f) {
                jankCount++
            }
            if (recentFrameDurationsMs.size >= 120) {
                recentFrameDurationsMs.removeFirst()
            }
            recentFrameDurationsMs.addLast(deltaMs)
        } else {
            windowStartNs = frameTimeNanos
        }

        lastFrameNs = frameTimeNanos
        frameCount++

        val elapsedNs = frameTimeNanos - windowStartNs
        if (elapsedNs >= 350_000_000L) { // Update UI ~3 times per second for crisp smooth charts
            val currentFps = (frameCount * 1_000_000_000f / elapsedNs).coerceIn(1f, 240f)
            if (fpsHistory.size >= 48) {
                fpsHistory.removeFirst()
            }
            fpsHistory.addLast(currentFps)

            val avgFps = if (fpsHistory.isNotEmpty()) fpsHistory.average().toFloat() else currentFps
            val avgFrameMs = if (recentFrameDurationsMs.isNotEmpty()) {
                recentFrameDurationsMs.average().toFloat()
            } else {
                1000f / currentFps
            }

            // 1% low from worst frame times in rolling window
            val worstFrameMs = if (recentFrameDurationsMs.isNotEmpty()) {
                val sorted = recentFrameDurationsMs.sortedDescending()
                val sampleIdx = (sorted.size * 0.05f).toInt().coerceIn(0, sorted.lastIndex)
                sorted[sampleIdx].coerceAtLeast(4f)
            } else {
                avgFrameMs
            }
            val onePercentLow = (1000f / worstFrameMs).coerceIn(1f, currentFps.coerceAtLeast(avgFps))

            // Stability score based on variance relative to average FPS and active refresh rate
            val variance = if (fpsHistory.size >= 3) {
                val sumSq = fpsHistory.sumOf { ((it - avgFps) * (it - avgFps)).toDouble() }
                sqrt(sumSq / fpsHistory.size).toFloat()
            } else {
                0f
            }
            val dropFromTarget = abs(targetFps - avgFps) / targetFps.toFloat()
            val stability = (100f - (variance * 2.2f) - (dropFromTarget * 18f))
                .roundToInt()
                .coerceIn(25, 100)

            _snapshot.value = FpsSnapshot(
                currentFps = currentFps,
                averageFps = avgFps,
                onePercentLow = onePercentLow,
                frameTimeMs = avgFrameMs,
                jankCount = jankCount,
                stabilityScore = stability,
                activeRefreshRate = refreshReader(),
                history = fpsHistory.toList(),
                targetFps = targetFps,
                sustainedActive = sustainedActive,
                hintSessionActive = hintSessionActive,
            )

            windowStartNs = frameTimeNanos
            frameCount = 0
        }

        choreographer.postFrameCallback(this)
    }
}
