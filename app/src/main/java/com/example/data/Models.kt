package com.example.data

enum class SensitivityCategory(val label: String, val shortLabel: String) {
    CAMERA("Kamera Hassasiyeti", "Kamera"),
    ADS("Ateş (ADS / Tepme)", "Ateş / ADS"),
    GYRO("Jiroskop Hassasiyeti", "Jiroskop"),
}

enum class ScopeSlot(
    val id: String,
    val label: String,
    val shortLabel: String,
    val isScope: Boolean,
    val isFpp: Boolean,
    val isTpp: Boolean,
    val defaultCamera: Int,
    val defaultAds: Int,
    val defaultGyro: Int,
    val maxCameraAds: Int,
    val maxGyro: Int,
    val zoomFactor: Float,
) {
    TPP_FREE(
        id = "tpp_free",
        label = "3. Şahıs Dürbünsüz (TPP)",
        shortLabel = "TPP",
        isScope = false,
        isFpp = false,
        isTpp = true,
        defaultCamera = 120,
        defaultAds = 110,
        defaultGyro = 300,
        maxCameraAds = 300,
        maxGyro = 500,
        zoomFactor = 1.0f,
    ),
    FPP_FREE(
        id = "fpp_free",
        label = "1. Şahıs Dürbünsüz (FPP)",
        shortLabel = "1. Şahıs",
        isScope = false,
        isFpp = true,
        isTpp = false,
        defaultCamera = 105,
        defaultAds = 98,
        defaultGyro = 285,
        maxCameraAds = 300,
        maxGyro = 500,
        zoomFactor = 1.15f,
    ),
    RED_DOT(
        id = "red_dot",
        label = "Lazer & Holo (Red Dot)",
        shortLabel = "Lazer",
        isScope = true,
        isFpp = false,
        isTpp = false,
        defaultCamera = 60,
        defaultAds = 58,
        defaultGyro = 260,
        maxCameraAds = 300,
        maxGyro = 500,
        zoomFactor = 1.4f,
    ),
    SCOPE_2X(
        id = "scope_2x",
        label = "2x Dürbün",
        shortLabel = "2x",
        isScope = true,
        isFpp = false,
        isTpp = false,
        defaultCamera = 42,
        defaultAds = 40,
        defaultGyro = 210,
        maxCameraAds = 300,
        maxGyro = 500,
        zoomFactor = 2.0f,
    ),
    SCOPE_3X(
        id = "scope_3x",
        label = "3x Dürbün",
        shortLabel = "3x",
        isScope = true,
        isFpp = false,
        isTpp = false,
        defaultCamera = 28,
        defaultAds = 27,
        defaultGyro = 165,
        maxCameraAds = 300,
        maxGyro = 500,
        zoomFactor = 3.0f,
    ),
    SCOPE_4X(
        id = "scope_4x",
        label = "4x Dürbün",
        shortLabel = "4x",
        isScope = true,
        isFpp = false,
        isTpp = false,
        defaultCamera = 20,
        defaultAds = 19,
        defaultGyro = 135,
        maxCameraAds = 300,
        maxGyro = 500,
        zoomFactor = 4.0f,
    ),
    SCOPE_6X(
        id = "scope_6x",
        label = "6x Dürbün",
        shortLabel = "6x",
        isScope = true,
        isFpp = false,
        isTpp = false,
        defaultCamera = 14,
        defaultAds = 13,
        defaultGyro = 95,
        maxCameraAds = 300,
        maxGyro = 500,
        zoomFactor = 6.0f,
    ),
    SCOPE_8X(
        id = "scope_8x",
        label = "8x Dürbün",
        shortLabel = "8x",
        isScope = true,
        isFpp = false,
        isTpp = false,
        defaultCamera = 11,
        defaultAds = 10,
        defaultGyro = 68,
        maxCameraAds = 300,
        maxGyro = 400,
        zoomFactor = 8.0f,
    ),
}

enum class ThermalState(val label: String) {
    NORMAL("Serin"),
    LIGHT("Hafif Ilık"),
    MODERATE("Ilık"),
    SEVERE("Sıcak"),
    CRITICAL("Kritik"),
    UNKNOWN("Ölçülüyor"),
}

data class DisplayModeInfo(
    val modeId: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
    val roundedHz: Int,
)

data class StabilizerSettings(
    val targetHz: Int = 120,
    val lockRefreshRate: Boolean = true,
    val sustainedPerformance: Boolean = true,
    val performanceHintEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val thermalGuardEnabled: Boolean = true,
    val stressTestActive: Boolean = false,
    val stressLoadLevel: Int = 2, // 1..4
)

data class SensitivityConfig(
    val globalReductionPct: Int = 12,
    val tppReductionPct: Int = 18,
    val fppReductionPct: Int = 26,
    val scopeReductionPct: Int = 30,
    val recoilBalancePct: Int = 24,
    val gyroEnabled: Boolean = true,
    val gyroBoost500Enabled: Boolean = false,
    val gyroBoostTarget: Int = 500,
    val activeCategory: SensitivityCategory = SensitivityCategory.ADS,
    val baseCamera: Map<ScopeSlot, Int> = ScopeSlot.entries.associateWith { it.defaultCamera },
    val baseAds: Map<ScopeSlot, Int> = ScopeSlot.entries.associateWith { it.defaultAds },
    val baseGyro: Map<ScopeSlot, Int> = ScopeSlot.entries.associateWith { it.defaultGyro },
    val activePresetId: String = "zero_recoil",
)

data class ComputedSensitivityEntry(
    val slot: ScopeSlot,
    val baseValue: Int,
    val balancedValue: Int,
    val deltaPercent: Int,
    val stabilityScore: Int, // 0..100
)

data class ProPreset(
    val id: String,
    val name: String,
    val tag: String,
    val description: String,
    val globalReductionPct: Int,
    val tppReductionPct: Int,
    val fppReductionPct: Int,
    val scopeReductionPct: Int,
    val recoilBalancePct: Int,
)

data class SavedProfile(
    val id: String,
    val name: String,
    val globalReductionPct: Int,
    val tppReductionPct: Int,
    val fppReductionPct: Int,
    val scopeReductionPct: Int,
    val recoilBalancePct: Int,
    val createdAt: Long,
)

data class FpsSnapshot(
    val currentFps: Float = 0f,
    val averageFps: Float = 0f,
    val onePercentLow: Float = 0f,
    val frameTimeMs: Float = 0f,
    val jankCount: Int = 0,
    val stabilityScore: Int = 100,
    val activeRefreshRate: Float = 60f,
    val history: List<Float> = emptyList(),
    val targetFps: Int = 60,
    val sustainedActive: Boolean = false,
    val hintSessionActive: Boolean = false,
)

data class DeviceTelemetry(
    val modelName: String = "",
    val androidVersion: String = "",
    val cpuCores: Int = 0,
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val ramUsedPercent: Int = 0,
    val batteryLevel: Int = 0,
    val batteryTempC: Float = 0f,
    val isCharging: Boolean = false,
    val thermalState: ThermalState = ThermalState.NORMAL,
    val sustainedSupported: Boolean = false,
    val performanceHintSupported: Boolean = false,
    val pubgInstalledPackage: String? = null,
    val gameModeLabel: String = "Standart",
)

data class ChecklistItem(
    val id: String,
    val title: String,
    val detail: String,
    val impactLabel: String,
    val checked: Boolean = false,
)

enum class ShizukuStatus(val label: String) {
    NOT_INSTALLED("Yüklü Değil"),
    NOT_RUNNING("Servis Kapalı"),
    PERMISSION_NEEDED("İzin Gerekli"),
    CONNECTED("Bağlı"),
}

data class ShizukuState(
    val status: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val version: Int = 0,
    val uid: Int = -1,
    val systemHzLocked: Int? = null,
    val animationScale: Float? = null,
    val lastLog: String = "Durum kontrol ediliyor...",
)

data class TaktikUiState(
    val stabilizer: StabilizerSettings = StabilizerSettings(),
    val sensitivity: SensitivityConfig = SensitivityConfig(),
    val fps: FpsSnapshot = FpsSnapshot(),
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val supportedModes: List<DisplayModeInfo> = emptyList(),
    val availableHzOptions: List<Int> = listOf(60),
    val currentModeId: Int = -1,
    val savedProfiles: List<SavedProfile> = emptyList(),
    val checklist: List<ChecklistItem> = defaultChecklist(),
    val statusMessage: String? = null,
    val selectedTestSlot: ScopeSlot = ScopeSlot.FPP_FREE,
    val compareBalancedInLab: Boolean = true,
    val shizuku: ShizukuState = ShizukuState(),
)

fun defaultChecklist(): List<ChecklistItem> = listOf(
    ChecklistItem(
        id = "battery_saver",
        title = "Pil Tasarrufunu Kapat",
        detail = "Pil tasarrufu ekran Hz değerini 60Hz'e ve işlemci hızını düşürür.",
        impactLabel = "Yüksek Etki",
    ),
    ChecklistItem(
        id = "display_peak",
        title = "Sistem Ekran Ayarını Yüksek Hz Yap",
        detail = "Android ekran ayarlarından 90Hz / 120Hz sabit yenileme seçin.",
        impactLabel = "Yüksek Etki",
    ),
    ChecklistItem(
        id = "bg_apps",
        title = "Arka Plan Uygulamalarını Temizle",
        detail = "Oyun öncesi açık kalan video, tarayıcı ve sosyal medya uygulamalarını kapatın.",
        impactLabel = "Orta Etki",
    ),
    ChecklistItem(
        id = "thermal_cool",
        title = "Şarjda Oynamaktan Kaçın",
        detail = "Isınma 41°C üstüne çıktığında FPS düşüşü (throttling) başlar.",
        impactLabel = "Yüksek Etki",
    ),
    ChecklistItem(
        id = "pubg_gfx",
        title = "Grafik: Akıcı + Maksimum Kare Hızı",
        detail = "Stabil FPS için oyun içi grafikleri Akıcı, kare hızını Aşırı / 90 FPS seçin.",
        impactLabel = "Yüksek Etki",
    ),
    ChecklistItem(
        id = "apply_sens",
        title = "Dengelenmiş Hassasiyeti Oyuna Gir",
        detail = "Kopyalanan TPP/FPP ve dürbün değerlerini PUBG Mobile hassasiyet menüsüne yazın.",
        impactLabel = "Tepme Kontrol",
    ),
)
