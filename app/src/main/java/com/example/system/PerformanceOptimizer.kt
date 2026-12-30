package com.example.system

import android.app.Activity
import android.app.ActivityManager
import android.app.GameManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PerformanceHintManager
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.WindowManager
import com.example.data.DeviceTelemetry
import com.example.data.ThermalState

class PerformanceOptimizer(private val context: Context) {

    private val powerManager: PowerManager? =
        context.getSystemService(PowerManager::class.java)
    private val activityManager: ActivityManager? =
        context.getSystemService(ActivityManager::class.java)

    private var hintSession: PerformanceHintManager.Session? = null
    private var hintSessionTargetNs: Long = 0L

    private val pubgPackages = listOf(
        "com.tencent.ig",      // PUBG Mobile Global
        "com.pubg.imobile",    // BGMI
        "com.pubg.krmobile",   // KR/JP
        "com.vng.pubgmobile",  // VN
        "com.rekoo.pubgm",     // TW
    )

    fun isSustainedPerformanceSupported(): Boolean {
        return try {
            powerManager?.isSustainedPerformanceModeSupported == true
        } catch (_: Throwable) {
            false
        }
    }

    fun isPerformanceHintSupported(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(PerformanceHintManager::class.java) != null
    }

    /**
     * Applies Android window-level stabilization flags:
     * - Keep screen awake during testing/calibration
     * - Sustained Performance Mode to curb thermal throttling spikes
     * - ADPF PerformanceHintManager session (API 31+) for steady frame pacing
     */
    fun applyWindowOptimizations(
        activity: Activity,
        keepScreenOn: Boolean,
        sustainedEnabled: Boolean,
        hintEnabled: Boolean,
        targetHz: Int,
    ): Pair<Boolean, Boolean> {
        val window = activity.window ?: return false to false

        if (keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val sustainedActive = try {
            if (isSustainedPerformanceSupported()) {
                window.setSustainedPerformanceMode(sustainedEnabled)
                sustainedEnabled
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }

        val hintActive = configureHintSession(
            enabled = hintEnabled,
            targetHz = targetHz.coerceAtLeast(30),
        )

        return sustainedActive to hintActive
    }

    private fun configureHintSession(enabled: Boolean, targetHz: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val targetNs = (1_000_000_000L / targetHz.coerceAtLeast(30))
        return try {
            if (!enabled) {
                releaseHintSession()
                false
            } else {
                if (hintSession != null && hintSessionTargetNs == targetNs) {
                    return true
                }
                releaseHintSession()
                val manager = context.getSystemService(PerformanceHintManager::class.java) ?: return false
                val tids = intArrayOf(Process.myTid())
                val session = manager.createHintSession(tids, targetNs)
                hintSession = session
                hintSessionTargetNs = targetNs
                session != null
            }
        } catch (_: Throwable) {
            hintSession = null
            false
        }
    }

    /**
     * Reports actual frame duration to Android ADPF scheduler so CPU/GPU clocks
     * stay balanced without stutter or unnecessary heat spikes.
     */
    fun reportFrameDurationNanos(actualDurationNs: Long) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val session = hintSession ?: return
        try {
            if (actualDurationNs in 500_000L..100_000_000L) {
                session.reportActualWorkDuration(actualDurationNs)
            }
        } catch (_: Throwable) {
            // Device firmware may reject hints temporarily
        }
    }

    fun releaseHintSession() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                hintSession?.close()
            } catch (_: Throwable) {
                // Ignore close failures
            }
        }
        hintSession = null
        hintSessionTargetNs = 0L
    }

    fun readTelemetry(): DeviceTelemetry {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val ramPct = if (totalMb > 0L) ((usedMb * 100L) / totalMb).toInt().coerceIn(0, 100) else 0

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val thermalState = readThermalState(tempC)
        val model = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .replaceFirstChar { it.uppercase() }

        return DeviceTelemetry(
            modelName = model.ifBlank { "Android Cihaz" },
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            cpuCores = Runtime.getRuntime().availableProcessors(),
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            ramUsedPercent = ramPct,
            batteryLevel = batteryPct,
            batteryTempC = tempC,
            isCharging = charging,
            thermalState = thermalState,
            sustainedSupported = isSustainedPerformanceSupported(),
            performanceHintSupported = isPerformanceHintSupported(),
            pubgInstalledPackage = findInstalledPubgPackage(),
            gameModeLabel = readGameModeLabel(),
        )
    }

    private fun readThermalState(fallbackTempC: Float): ThermalState {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                return when (powerManager?.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> ThermalState.NORMAL
                    PowerManager.THERMAL_STATUS_LIGHT -> ThermalState.LIGHT
                    PowerManager.THERMAL_STATUS_MODERATE -> ThermalState.MODERATE
                    PowerManager.THERMAL_STATUS_SEVERE -> ThermalState.SEVERE
                    PowerManager.THERMAL_STATUS_CRITICAL,
                    PowerManager.THERMAL_STATUS_EMERGENCY,
                    PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalState.CRITICAL
                    else -> ThermalState.NORMAL
                }
            } catch (_: Throwable) {
                // Fallback to battery temperature estimate below
            }
        }
        return when {
            fallbackTempC <= 0f -> ThermalState.UNKNOWN
            fallbackTempC < 36f -> ThermalState.NORMAL
            fallbackTempC < 39.5f -> ThermalState.LIGHT
            fallbackTempC < 42.5f -> ThermalState.MODERATE
            fallbackTempC < 45f -> ThermalState.SEVERE
            else -> ThermalState.CRITICAL
        }
    }

    private fun readGameModeLabel(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return "Standart"
        return try {
            val gameManager = context.getSystemService(GameManager::class.java) ?: return "Standart"
            when (gameManager.gameMode) {
                GameManager.GAME_MODE_PERFORMANCE -> "Performans"
                GameManager.GAME_MODE_BATTERY -> "Pil Tasarrufu"
                GameManager.GAME_MODE_STANDARD -> "Standart"
                else -> "Otomatik"
            }
        } catch (_: Throwable) {
            "Standart"
        }
    }

    fun findInstalledPubgPackage(): String? {
        val pm = context.packageManager
        for (pkg in pubgPackages) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                return pkg
            } catch (_: PackageManager.NameNotFoundException) {
                // Check next region package
            }
        }
        return null
    }

    fun openSystemAction(action: String, fallbackAction: String? = Settings.ACTION_SETTINGS): Boolean {
        val intents = listOfNotNull(action, fallbackAction)
        for (target in intents) {
            try {
                val intent = Intent(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try fallback
            } catch (_: SecurityException) {
                // Try fallback
            }
        }
        return false
    }

    fun launchPubgMobile(): Boolean {
        val pkg = findInstalledPubgPackage() ?: return false
        return try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun suggestOptimalHzForTemp(currentTargetHz: Int, telemetry: DeviceTelemetry): Int? {
        val isHot = telemetry.thermalState == ThermalState.SEVERE ||
            telemetry.thermalState == ThermalState.CRITICAL ||
            telemetry.batteryTempC >= 41.5f
        val isWarm = telemetry.thermalState == ThermalState.MODERATE || telemetry.batteryTempC >= 39.5f
        return when {
            isHot && currentTargetHz > 60 -> 60
            isWarm && currentTargetHz > 90 -> 90
            else -> null
        }
    }
}
