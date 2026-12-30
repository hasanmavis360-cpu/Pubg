package com.example.system

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.ShizukuState
import com.example.data.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

class ShizukuManager(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 4109
    }

    private val _state = MutableStateFlow(ShizukuState())
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        _state.value = _state.value.copy(
            status = ShizukuStatus.NOT_RUNNING,
            version = 0,
            uid = -1,
            lastLog = "Shizuku servisi bağlantısı kapandı",
        )
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE_SHIZUKU) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            refreshStatus(
                overrideLog = if (granted) "Shizuku izni verildi! Sistem Hz kilidi aktif." else "Shizuku izni reddedildi.",
            )
        }
    }

    private var listenersRegistered = false

    fun registerListeners() {
        if (!listenersRegistered) {
            try {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
                listenersRegistered = true
            } catch (_: Throwable) {
                // Shizuku service binder unavailable on this environment
            }
        }
        refreshStatus()
    }

    fun unregisterListeners() {
        if (!listenersRegistered) return
        try {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        } catch (_: Throwable) {
            // Ignore cleanup failure
        }
        listenersRegistered = false
    }

    fun isShizukuInstalled(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun refreshStatus(overrideLog: String? = null) {
        val installed = isShizukuInstalled()
        if (!installed) {
            _state.value = _state.value.copy(
                status = ShizukuStatus.NOT_INSTALLED,
                version = 0,
                uid = -1,
                lastLog = overrideLog ?: "Shizuku uygulaması cihazda yüklü değil",
            )
            return
        }

        val alive = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }

        if (!alive) {
            _state.value = _state.value.copy(
                status = ShizukuStatus.NOT_RUNNING,
                version = 0,
                uid = -1,
                lastLog = overrideLog ?: "Shizuku servisi çalışmıyor — uygulamadan başlatın",
            )
            return
        }

        val version = try {
            Shizuku.getVersion()
        } catch (_: Throwable) {
            0
        }
        val uid = try {
            Shizuku.getUid()
        } catch (_: Throwable) {
            -1
        }
        val granted = try {
            if (Shizuku.isPreV11()) {
                false
            } else {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }
        } catch (_: Throwable) {
            false
        }

        val status = if (granted) ShizukuStatus.CONNECTED else ShizukuStatus.PERMISSION_NEEDED
        val uidLabel = when (uid) {
            0 -> "Root"
            2000 -> "ADB"
            else -> "UID $uid"
        }
        val logText = overrideLog ?: if (granted) {
            "Bağlı ($uidLabel · v$version)"
        } else {
            "Servis çalışıyor ($uidLabel · v$version) — izin bekleniyor"
        }

        _state.value = _state.value.copy(
            status = status,
            version = version,
            uid = uid,
            lastLog = logText,
        )
    }

    fun requestPermission(): Boolean {
        refreshStatus()
        if (_state.value.status == ShizukuStatus.CONNECTED) return true
        if (_state.value.status != ShizukuStatus.PERMISSION_NEEDED) return false
        return try {
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            true
        } catch (_: Throwable) {
            _state.value = _state.value.copy(lastLog = "Shizuku izin isteği gönderilemedi")
            false
        }
    }

    fun openShizukuApp(): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun lockSystemRefreshRate(hz: Int): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (_state.value.status != ShizukuStatus.CONNECTED) {
            return@withContext false to "Shizuku bağlı değil"
        }
        val hzValue = hz.coerceIn(60, 165).toFloat()
        val r1 = runShellCommand("settings put system peak_refresh_rate $hzValue")
        val r2 = runShellCommand("settings put system min_refresh_rate $hzValue")
        val ok = r1.first && r2.first
        val msg = if (ok) {
            "Sistem geneli ${hz} Hz kilidi uygulandı (min/peak = $hzValue)"
        } else {
            "Komut hatası: ${(r1.second + " " + r2.second).trim().ifBlank { "yetki reddedildi" }}"
        }
        _state.value = _state.value.copy(
            lastLog = msg,
            systemHzLocked = if (ok) hz else _state.value.systemHzLocked,
        )
        ok to msg
    }

    suspend fun resetSystemRefreshRate(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (_state.value.status != ShizukuStatus.CONNECTED) {
            return@withContext false to "Shizuku bağlı değil"
        }
        runShellCommand("settings delete system min_refresh_rate")
        val r2 = runShellCommand("settings delete system peak_refresh_rate")
        val msg = if (r2.first) "Sistem Hz ayarı otomatiğe döndürüldü" else "Hz sıfırlama başarısız: ${r2.second}"
        _state.value = _state.value.copy(
            lastLog = msg,
            systemHzLocked = null,
        )
        r2.first to msg
    }

    suspend fun setSystemAnimationScale(scale: Float): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (_state.value.status != ShizukuStatus.CONNECTED) {
            return@withContext false to "Shizuku bağlı değil"
        }
        val v = scale.coerceIn(0f, 1.5f)
        val r1 = runShellCommand("settings put global window_animation_scale $v")
        val r2 = runShellCommand("settings put global transition_animation_scale $v")
        val r3 = runShellCommand("settings put global animator_duration_scale $v")
        val ok = r1.first && r2.first && r3.first
        val msg = if (ok) {
            "Sistem animasyon ölçeği ${v}x olarak ayarlandı"
        } else {
            "Animasyon ayarı uygulanamadı: ${r1.second}"
        }
        _state.value = _state.value.copy(
            lastLog = msg,
            animationScale = if (ok) v else _state.value.animationScale,
        )
        ok to msg
    }

    suspend fun readSystemRefreshValues(): String = withContext(Dispatchers.IO) {
        if (_state.value.status != ShizukuStatus.CONNECTED) return@withContext "Bağlı değil"
        val peak = runShellCommand("settings get system peak_refresh_rate").second.trim()
        val min = runShellCommand("settings get system min_refresh_rate").second.trim()
        "Peak: ${peak.ifBlank { "oto" }} · Min: ${min.ifBlank { "oto" }}"
    }

    private fun runShellCommand(command: String): Pair<Boolean, String> {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            method.isAccessible = true
            val process = method.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null,
            ) as? Process ?: return false to "Süreç başlatılamadı"

            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val error = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode == 0) {
                true to output.trim()
            } else {
                false to error.ifBlank { output }.trim()
            }
        } catch (t: Throwable) {
            false to (t.cause?.message ?: t.message ?: "Bilinmeyen hata")
        }
    }
}
