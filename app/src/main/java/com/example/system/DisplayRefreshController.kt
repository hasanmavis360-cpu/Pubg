package com.example.system

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.WindowManager
import com.example.data.DisplayModeInfo
import kotlin.math.abs
import kotlin.math.roundToInt

class DisplayRefreshController(private val context: Context) {

    private val displayManager: DisplayManager? =
        context.getSystemService(DisplayManager::class.java)

    fun readDefaultDisplay(): Display? =
        displayManager?.getDisplay(Display.DEFAULT_DISPLAY)

    fun getCurrentRefreshRate(): Float =
        readDefaultDisplay()?.refreshRate ?: 60f

    fun getCurrentModeId(): Int =
        readDefaultDisplay()?.mode?.modeId ?: -1

    fun getMaxSupportedHz(modes: List<DisplayModeInfo>): Int =
        modes.maxOfOrNull { it.roundedHz } ?: 60

    fun getSupportedModes(): List<DisplayModeInfo> {
        val display = readDefaultDisplay() ?: return emptyList()
        return display.supportedModes
            .map { mode ->
                DisplayModeInfo(
                    modeId = mode.modeId,
                    width = mode.physicalWidth,
                    height = mode.physicalHeight,
                    refreshRate = mode.refreshRate,
                    roundedHz = mode.refreshRate.roundToInt(),
                )
            }
            .sortedWith(compareByDescending<DisplayModeInfo> { it.roundedHz }.thenByDescending { it.width * it.height })
    }

    fun getAvailableHzOptions(modes: List<DisplayModeInfo>): List<Int> {
        val detected = modes.map { it.roundedHz }.distinct()
        return (detected + listOf(60, 90, 120)).distinct().sorted()
    }

    /**
     * Locks the Activity Window to the requested refresh rate (e.g. 120 Hz)
     * using official Android Display.Mode IDs and preferredRefreshRate.
     * Note: Android clamps to the physical display panel's highest supported mode.
     */
    fun applyRefreshRateLock(
        activity: Activity,
        targetHz: Int,
        lockEnabled: Boolean,
        supportedModes: List<DisplayModeInfo>,
    ): DisplayModeInfo? {
        val window = activity.window ?: return null
        val params = window.attributes
        val activeDisplay = readDefaultDisplay()
        val currentResolution = activeDisplay?.mode?.let { it.physicalWidth * it.physicalHeight } ?: 0

        if (!lockEnabled) {
            params.preferredDisplayModeId = 0
            params.preferredRefreshRate = 0f
            window.attributes = params
            return null
        }

        // Prefer matching native resolution first, then exact targetHz (or closest supported mode)
        val sameResModes = supportedModes.filter { it.width * it.height == currentResolution }
        val pool = if (sameResModes.isNotEmpty()) sameResModes else supportedModes
        val exactMode = pool.firstOrNull { abs(it.roundedHz - targetHz) <= 2 }
        val bestMode = exactMode ?: pool.minByOrNull { abs(it.roundedHz - targetHz) }

        if (bestMode != null) {
            params.preferredDisplayModeId = bestMode.modeId
            params.preferredRefreshRate = maxOf(bestMode.refreshRate, targetHz.toFloat())
        } else {
            params.preferredDisplayModeId = 0
            params.preferredRefreshRate = targetHz.toFloat()
        }
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        window.attributes = params
        return bestMode
    }
}
