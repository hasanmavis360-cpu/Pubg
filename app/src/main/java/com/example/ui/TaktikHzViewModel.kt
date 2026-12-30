package com.example.ui

import android.app.Activity
import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChecklistItem
import com.example.data.ProPreset
import com.example.data.SavedProfile
import com.example.data.ScopeSlot
import com.example.data.SensitivityCalculator
import com.example.data.SensitivityCategory
import com.example.data.SensitivityConfig
import com.example.data.SettingsRepository
import com.example.data.StabilizerSettings
import com.example.data.TaktikUiState
import com.example.data.defaultChecklist
import com.example.system.DisplayRefreshController
import com.example.system.FrameRateMonitor
import com.example.system.PerformanceOptimizer
import com.example.system.ShizukuManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.UUID

class TaktikHzViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)
    val displayController = DisplayRefreshController(application)
    val optimizer = PerformanceOptimizer(application)
    val shizukuManager = ShizukuManager(application)
    val frameMonitor = FrameRateMonitor(
        refreshReader = { displayController.getCurrentRefreshRate() },
        onFrameDurationNanos = { ns -> optimizer.reportFrameDurationNanos(ns) },
    )

    private var activityRef: WeakReference<Activity>? = null

    private val _uiState = MutableStateFlow(TaktikUiState())
    val uiState: StateFlow<TaktikUiState> = _uiState.asStateFlow()

    init {
        refreshDisplayCapabilities()
        refreshTelemetry()

        viewModelScope.launch {
            repository.dataFlow.collect { data ->
                val availableHz = _uiState.value.availableHzOptions
                val adjustedHz = if (availableHz.contains(data.stabilizer.targetHz)) {
                    data.stabilizer.targetHz
                } else {
                    availableHz.maxOrNull() ?: 60
                }
                val stabilizer = data.stabilizer.copy(
                    targetHz = adjustedHz,
                    stressTestActive = _uiState.value.stabilizer.stressTestActive,
                )
                val updatedChecklist = defaultChecklist().map { item ->
                    item.copy(checked = data.checkedChecklistIds.contains(item.id))
                }
                _uiState.update { current ->
                    current.copy(
                        stabilizer = stabilizer,
                        sensitivity = data.sensitivity.copy(activeCategory = current.sensitivity.activeCategory),
                        savedProfiles = data.savedProfiles,
                        checklist = updatedChecklist,
                    )
                }
                applyActiveOptimizations()
            }
        }

        viewModelScope.launch {
            frameMonitor.snapshot.collect { snap ->
                _uiState.update { it.copy(fps = snap) }
            }
        }

        viewModelScope.launch {
            shizukuManager.state.collect { shizukuState ->
                _uiState.update { it.copy(shizuku = shizukuState) }
            }
        }

        // Refresh device telemetry (RAM, battery temperature, thermal status) periodically
        viewModelScope.launch {
            while (isActive) {
                refreshTelemetry()
                delay(2500L)
            }
        }
    }

    fun attachActivity(activity: Activity) {
        activityRef = WeakReference(activity)
        shizukuManager.registerListeners()
        refreshDisplayCapabilities()
        applyActiveOptimizations()
        frameMonitor.start()
    }

    fun onHostResume() {
        shizukuManager.refreshStatus()
        refreshDisplayCapabilities()
        refreshTelemetry()
        applyActiveOptimizations()
        frameMonitor.start()
    }

    fun onHostPause() {
        frameMonitor.stop()
        optimizer.releaseHintSession()
    }

    private fun refreshDisplayCapabilities() {
        val modes = displayController.getSupportedModes()
        val hzOptions = displayController.getAvailableHzOptions(modes)
        val currentModeId = displayController.getCurrentModeId()
        _uiState.update { state ->
            val target = if (hzOptions.contains(state.stabilizer.targetHz)) {
                state.stabilizer.targetHz
            } else {
                120
            }
            state.copy(
                supportedModes = modes,
                availableHzOptions = hzOptions,
                currentModeId = currentModeId,
                stabilizer = state.stabilizer.copy(targetHz = target),
            )
        }
    }

    fun refreshTelemetry() {
        val info = optimizer.readTelemetry()
        _uiState.update { it.copy(telemetry = info) }
    }

    private fun applyActiveOptimizations() {
        val activity = activityRef?.get() ?: return
        val state = _uiState.value
        val s = state.stabilizer
        val appliedMode = displayController.applyRefreshRateLock(
            activity = activity,
            targetHz = s.targetHz,
            lockEnabled = s.lockRefreshRate,
            supportedModes = state.supportedModes,
        )
        val (sustainedActive, hintActive) = optimizer.applyWindowOptimizations(
            activity = activity,
            keepScreenOn = s.keepScreenOn,
            sustainedEnabled = s.sustainedPerformance,
            hintEnabled = s.performanceHintEnabled,
            targetHz = s.targetHz,
        )
        frameMonitor.updateModeFlags(
            targetHz = appliedMode?.roundedHz ?: s.targetHz,
            sustained = sustainedActive,
            hintActive = hintActive,
        )
    }

    fun selectTargetHz(hz: Int) {
        val maxPanelHz = displayController.getMaxSupportedHz(_uiState.value.supportedModes)
        updateStabilizer { it.copy(targetHz = hz, lockRefreshRate = true) }
        if (_uiState.value.shizuku.status == com.example.data.ShizukuStatus.CONNECTED) {
            viewModelScope.launch {
                val (_, msg) = shizukuManager.lockSystemRefreshRate(hz)
                postMessage(msg)
            }
        } else {
            val msg = if (hz > maxPanelHz) {
                "${hz} Hz kilidi istendi (ekran paneli maks ${maxPanelHz} Hz destekliyor)"
            } else {
                "Ekran ${hz} Hz yenileme hızına kilitlendi"
            }
            postMessage(msg)
        }
    }

    fun lockTo120Hz() {
        selectTargetHz(120)
    }

    // Shizuku Controls
    fun refreshShizuku() {
        shizukuManager.refreshStatus()
        postMessage("Shizuku durumu güncellendi")
    }

    fun requestShizukuPermission() {
        val ok = shizukuManager.requestPermission()
        if (!ok) {
            if (!shizukuManager.isShizukuInstalled()) {
                postMessage("Shizuku cihazda yüklü değil")
            } else {
                postMessage("Önce Shizuku servisini başlatın")
            }
        }
    }

    fun openShizukuApp() {
        val ok = shizukuManager.openShizukuApp()
        if (!ok) postMessage("Shizuku uygulaması bulunamadı")
    }

    fun lockSystemHzWithShizuku(hz: Int = _uiState.value.stabilizer.targetHz) {
        viewModelScope.launch {
            val (_, msg) = shizukuManager.lockSystemRefreshRate(hz)
            postMessage(msg)
        }
    }

    fun resetSystemHzWithShizuku() {
        viewModelScope.launch {
            val (_, msg) = shizukuManager.resetSystemRefreshRate()
            postMessage(msg)
        }
    }

    fun applyAnimScaleWithShizuku(scale: Float) {
        viewModelScope.launch {
            val (_, msg) = shizukuManager.setSystemAnimationScale(scale)
            postMessage(msg)
        }
    }

    fun setLockRefreshRate(enabled: Boolean) {
        updateStabilizer { it.copy(lockRefreshRate = enabled) }
        postMessage(if (enabled) "Sabit Hz kilidi açıldı" else "Sistem otomatik Hz moduna döndü")
    }

    fun setSustainedPerformance(enabled: Boolean) {
        updateStabilizer { it.copy(sustainedPerformance = enabled) }
    }

    fun setPerformanceHint(enabled: Boolean) {
        updateStabilizer { it.copy(performanceHintEnabled = enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        updateStabilizer { it.copy(keepScreenOn = enabled) }
    }

    fun setThermalGuard(enabled: Boolean) {
        updateStabilizer { it.copy(thermalGuardEnabled = enabled) }
    }

    fun toggleStressTest() {
        val next = !_uiState.value.stabilizer.stressTestActive
        _uiState.update { it.copy(stabilizer = it.stabilizer.copy(stressTestActive = next)) }
        frameMonitor.resetStats()
        postMessage(if (next) "Canlı FPS stabilite yük testi başladı" else "Yük testi durduruldu")
    }

    fun setStressLoadLevel(level: Int) {
        updateStabilizer { it.copy(stressLoadLevel = level.coerceIn(1, 4)) }
    }

    fun resetFpsStats() {
        frameMonitor.resetStats()
        postMessage("FPS ve takılma sayacı sıfırlandı")
    }

    private fun updateStabilizer(transform: (StabilizerSettings) -> StabilizerSettings) {
        val updated = transform(_uiState.value.stabilizer)
        _uiState.update { it.copy(stabilizer = updated) }
        applyActiveOptimizations()
        viewModelScope.launch { repository.saveStabilizer(updated) }
    }

    // Sensitivity Controls (TPP/FPP + Scopes + Recoil Balance)
    fun selectSensitivityCategory(category: SensitivityCategory) {
        _uiState.update { it.copy(sensitivity = it.sensitivity.copy(activeCategory = category)) }
    }

    fun updateReductionSliders(
        globalPct: Int? = null,
        tppPct: Int? = null,
        fppPct: Int? = null,
        scopePct: Int? = null,
        recoilPct: Int? = null,
    ) {
        updateSensitivity { c ->
            c.copy(
                globalReductionPct = (globalPct ?: c.globalReductionPct).coerceIn(0, 50),
                tppReductionPct = (tppPct ?: c.tppReductionPct).coerceIn(0, 55),
                fppReductionPct = (fppPct ?: c.fppReductionPct).coerceIn(0, 55),
                scopeReductionPct = (scopePct ?: c.scopeReductionPct).coerceIn(0, 60),
                recoilBalancePct = (recoilPct ?: c.recoilBalancePct).coerceIn(0, 50),
                activePresetId = "custom",
            )
        }
    }

    fun setGyroEnabled(enabled: Boolean) {
        updateSensitivity { c ->
            val nextCat = if (!enabled && c.activeCategory == SensitivityCategory.GYRO) {
                SensitivityCategory.ADS
            } else {
                c.activeCategory
            }
            c.copy(gyroEnabled = enabled, activeCategory = nextCat)
        }
    }

    fun setGyroBoost500(enabled: Boolean) {
        updateSensitivity { c ->
            c.copy(
                gyroEnabled = if (enabled) true else c.gyroEnabled,
                gyroBoost500Enabled = enabled,
                activeCategory = if (enabled) SensitivityCategory.GYRO else c.activeCategory,
            )
        }
        postMessage(
            if (enabled) "Jiroskop 500% hedef modu açıldı (PUBG içi sınır 400%)"
            else "Jiroskop standart moda döndü",
        )
    }

    fun setGyroBoostTarget(target: Int) {
        updateSensitivity { c ->
            c.copy(
                gyroEnabled = true,
                gyroBoost500Enabled = true,
                gyroBoostTarget = target.coerceIn(400, 500),
            )
        }
    }

    fun applyGyro500ToAll() {
        val all500 = ScopeSlot.entries.associateWith { 500 }
        updateSensitivity { c ->
            c.copy(
                gyroEnabled = true,
                gyroBoost500Enabled = true,
                gyroBoostTarget = 500,
                baseGyro = all500,
                activeCategory = SensitivityCategory.GYRO,
                activePresetId = "custom",
            )
        }
        postMessage("Tüm jiroskop değerleri %500 hedefe ayarlandı")
    }

    fun adjustBaseSlotValue(category: SensitivityCategory, slot: ScopeSlot, delta: Int) {
        val maxVal = if (category == SensitivityCategory.GYRO) slot.maxGyro else slot.maxCameraAds
        updateSensitivity { c ->
            when (category) {
                SensitivityCategory.CAMERA -> {
                    val cur = c.baseCamera[slot] ?: slot.defaultCamera
                    c.copy(baseCamera = c.baseCamera + (slot to (cur + delta).coerceIn(5, maxVal)))
                }
                SensitivityCategory.ADS -> {
                    val cur = c.baseAds[slot] ?: slot.defaultAds
                    c.copy(baseAds = c.baseAds + (slot to (cur + delta).coerceIn(5, maxVal)))
                }
                SensitivityCategory.GYRO -> {
                    val cur = c.baseGyro[slot] ?: slot.defaultGyro
                    c.copy(baseGyro = c.baseGyro + (slot to (cur + delta).coerceIn(20, maxVal)))
                }
            }
        }
    }

    fun applyProPreset(preset: ProPreset) {
        updateSensitivity { c ->
            c.copy(
                globalReductionPct = preset.globalReductionPct,
                tppReductionPct = preset.tppReductionPct,
                fppReductionPct = preset.fppReductionPct,
                scopeReductionPct = preset.scopeReductionPct,
                recoilBalancePct = preset.recoilBalancePct,
                activePresetId = preset.id,
            )
        }
        postMessage("\"${preset.name}\" profili uygulandı")
    }

    fun resetSensitivityDefaults() {
        updateSensitivity { SensitivityConfig(activeCategory = it.activeCategory, gyroEnabled = it.gyroEnabled) }
        postMessage("Varsayılan temel hassasiyetler geri yüklendi")
    }

    fun saveCustomProfile(name: String) {
        createAndSaveCustomProfile(name)
    }

    fun createAndSaveCustomProfile(name: String): SavedProfile? {
        val trimmed = name.trim().take(24)
        if (trimmed.isEmpty()) return null
        val s = _uiState.value.sensitivity
        val newProfile = SavedProfile(
            id = UUID.randomUUID().toString().take(8),
            name = trimmed,
            globalReductionPct = s.globalReductionPct,
            tppReductionPct = s.tppReductionPct,
            fppReductionPct = s.fppReductionPct,
            scopeReductionPct = s.scopeReductionPct,
            recoilBalancePct = s.recoilBalancePct,
            createdAt = System.currentTimeMillis(),
        )
        val updated = listOf(newProfile) + _uiState.value.savedProfiles
        _uiState.update { it.copy(savedProfiles = updated) }
        viewModelScope.launch { repository.saveProfiles(updated) }
        postMessage("\"$trimmed\" kaydedildi")
        return newProfile
    }

    fun loadSavedProfile(profile: SavedProfile) {
        updateSensitivity { c ->
            c.copy(
                globalReductionPct = profile.globalReductionPct,
                tppReductionPct = profile.tppReductionPct,
                fppReductionPct = profile.fppReductionPct,
                scopeReductionPct = profile.scopeReductionPct,
                recoilBalancePct = profile.recoilBalancePct,
                activePresetId = profile.id,
            )
        }
        postMessage("\"${profile.name}\" yüklendi")
    }

    fun loadCloudProfile(
        id: String,
        name: String,
        globalReductionPct: Int,
        tppReductionPct: Int,
        fppReductionPct: Int,
        scopeReductionPct: Int,
        recoilBalancePct: Int,
        gyroBoost500: Boolean,
        gyroBoostTarget: Int,
        targetHz: Int,
    ) {
        updateSensitivity { c ->
            c.copy(
                globalReductionPct = globalReductionPct.coerceIn(0, 50),
                tppReductionPct = tppReductionPct.coerceIn(0, 55),
                fppReductionPct = fppReductionPct.coerceIn(0, 55),
                scopeReductionPct = scopeReductionPct.coerceIn(0, 60),
                recoilBalancePct = recoilBalancePct.coerceIn(0, 50),
                gyroBoost500Enabled = gyroBoost500,
                gyroBoostTarget = gyroBoostTarget.coerceIn(400, 500),
                gyroEnabled = if (gyroBoost500) true else c.gyroEnabled,
                activePresetId = id,
            )
        }
        if (targetHz in 60..165) {
            updateStabilizer { it.copy(targetHz = targetHz, lockRefreshRate = true) }
        }
        postMessage("\"$name\" buluttan yüklendi")
    }

    fun applyAiRecommendation(
        recommendedHz: Int,
        globalReductionPct: Int,
        tppReductionPct: Int,
        fppReductionPct: Int,
        scopeReductionPct: Int,
        recoilBalancePct: Int,
        gyroTarget: Int,
    ) {
        updateSensitivity { c ->
            c.copy(
                globalReductionPct = globalReductionPct.coerceIn(0, 50),
                tppReductionPct = tppReductionPct.coerceIn(0, 55),
                fppReductionPct = fppReductionPct.coerceIn(0, 55),
                scopeReductionPct = scopeReductionPct.coerceIn(0, 60),
                recoilBalancePct = recoilBalancePct.coerceIn(0, 50),
                gyroEnabled = true,
                gyroBoost500Enabled = gyroTarget > 400,
                gyroBoostTarget = gyroTarget.coerceIn(400, 500),
                activePresetId = "custom",
            )
        }
        selectTargetHz(recommendedHz.coerceIn(60, 165))
        postMessage("Taktik Koç önerisi uygulandı (${recommendedHz} Hz)")
    }

    fun deleteSavedProfile(profileId: String) {
        val updated = _uiState.value.savedProfiles.filterNot { it.id == profileId }
        _uiState.update { it.copy(savedProfiles = updated) }
        viewModelScope.launch { repository.saveProfiles(updated) }
        postMessage("Profil silindi")
    }

    private fun updateSensitivity(transform: (SensitivityConfig) -> SensitivityConfig) {
        val updated = transform(_uiState.value.sensitivity)
        _uiState.update { it.copy(sensitivity = updated) }
        viewModelScope.launch { repository.saveSensitivity(updated) }
    }

    // Lab Controls
    fun selectTestSlot(slot: ScopeSlot) {
        _uiState.update { it.copy(selectedTestSlot = slot) }
    }

    fun setCompareBalancedInLab(balanced: Boolean) {
        _uiState.update { it.copy(compareBalancedInLab = balanced) }
    }

    // Checklist
    fun toggleChecklistItem(item: ChecklistItem) {
        val updated = _uiState.value.checklist.map {
            if (it.id == item.id) it.copy(checked = !it.checked) else it
        }
        _uiState.update { it.copy(checklist = updated) }
        val checkedIds = updated.filter { it.checked }.map { it.id }.toSet()
        viewModelScope.launch { repository.saveCheckedChecklist(checkedIds) }
    }

    fun getFormattedShareText(): String {
        val state = _uiState.value
        return SensitivityCalculator.formatShareText(state.sensitivity, state.stabilizer.targetHz)
    }

    // Safe System Intents
    fun openDisplaySettings() {
        val ok = optimizer.openSystemAction(Settings.ACTION_DISPLAY_SETTINGS)
        if (!ok) postMessage("Ekran ayarları açılamadı")
    }

    fun openDeveloperSettings() {
        val ok = optimizer.openSystemAction(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        if (!ok) postMessage("Geliştirici seçenekleri kapalı olabilir")
    }

    fun openBatteryOptimizationSettings() {
        val ok = optimizer.openSystemAction(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (!ok) postMessage("Pil optimizasyon ekranı açılamadı")
    }

    fun prepareGameEngine() {
        shizukuManager.refreshStatus()
        refreshDisplayCapabilities()
        refreshTelemetry()
        applyActiveOptimizations()
        if (_uiState.value.shizuku.status == com.example.data.ShizukuStatus.CONNECTED) {
            viewModelScope.launch {
                shizukuManager.lockSystemRefreshRate(_uiState.value.stabilizer.targetHz)
            }
        }
    }

    fun launchPubgReturningResult(): Boolean {
        return optimizer.launchPubgMobile()
    }

    fun launchPubg() {
        val ok = optimizer.launchPubgMobile()
        if (!ok) postMessage("PUBG Mobile cihazda yüklü görünmüyor")
    }

    fun postMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        shizukuManager.unregisterListeners()
        frameMonitor.stop()
        optimizer.releaseHintSession()
        super.onCleared()
    }
}
