package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.taktikDataStore: DataStore<Preferences> by preferencesDataStore(name = "taktik_hz_prefs")

data class PersistedAppData(
    val stabilizer: StabilizerSettings,
    val sensitivity: SensitivityConfig,
    val savedProfiles: List<SavedProfile>,
    val checkedChecklistIds: Set<String>,
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val TARGET_HZ = intPreferencesKey("target_hz")
        val LOCK_REFRESH = booleanPreferencesKey("lock_refresh")
        val SUSTAINED_PERF = booleanPreferencesKey("sustained_perf")
        val PERF_HINT = booleanPreferencesKey("perf_hint")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val THERMAL_GUARD = booleanPreferencesKey("thermal_guard")
        val STRESS_LOAD = intPreferencesKey("stress_load")

        val GLOBAL_RED = intPreferencesKey("global_red")
        val TPP_RED = intPreferencesKey("tpp_red")
        val FPP_RED = intPreferencesKey("fpp_red")
        val SCOPE_RED = intPreferencesKey("scope_red")
        val RECOIL_BAL = intPreferencesKey("recoil_bal")
        val GYRO_ENABLED = booleanPreferencesKey("gyro_enabled")
        val GYRO_BOOST_500 = booleanPreferencesKey("gyro_boost_500")
        val GYRO_BOOST_TARGET = intPreferencesKey("gyro_boost_target")
        val ACTIVE_PRESET = stringPreferencesKey("active_preset")
        val BASE_CAMERA = stringPreferencesKey("base_camera")
        val BASE_ADS = stringPreferencesKey("base_ads")
        val BASE_GYRO = stringPreferencesKey("base_gyro")

        val SAVED_PROFILES = stringPreferencesKey("saved_profiles")
        val CHECKED_IDS = stringPreferencesKey("checked_ids")
    }

    val dataFlow: Flow<PersistedAppData> = context.taktikDataStore.data.map { prefs ->
        val stabilizer = StabilizerSettings(
            targetHz = prefs[Keys.TARGET_HZ] ?: 120,
            lockRefreshRate = prefs[Keys.LOCK_REFRESH] ?: true,
            sustainedPerformance = prefs[Keys.SUSTAINED_PERF] ?: true,
            performanceHintEnabled = prefs[Keys.PERF_HINT] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            thermalGuardEnabled = prefs[Keys.THERMAL_GUARD] ?: true,
            stressTestActive = false,
            stressLoadLevel = (prefs[Keys.STRESS_LOAD] ?: 2).coerceIn(1, 4),
        )
        val sensitivity = SensitivityConfig(
            globalReductionPct = prefs[Keys.GLOBAL_RED] ?: 12,
            tppReductionPct = prefs[Keys.TPP_RED] ?: 18,
            fppReductionPct = prefs[Keys.FPP_RED] ?: 26,
            scopeReductionPct = prefs[Keys.SCOPE_RED] ?: 30,
            recoilBalancePct = prefs[Keys.RECOIL_BAL] ?: 24,
            gyroEnabled = prefs[Keys.GYRO_ENABLED] ?: true,
            gyroBoost500Enabled = prefs[Keys.GYRO_BOOST_500] ?: false,
            gyroBoostTarget = (prefs[Keys.GYRO_BOOST_TARGET] ?: 500).coerceIn(400, 500),
            activePresetId = prefs[Keys.ACTIVE_PRESET] ?: "zero_recoil",
            baseCamera = decodeSlotMap(prefs[Keys.BASE_CAMERA]) { it.defaultCamera },
            baseAds = decodeSlotMap(prefs[Keys.BASE_ADS]) { it.defaultAds },
            baseGyro = decodeSlotMap(prefs[Keys.BASE_GYRO]) { it.defaultGyro },
        )
        val profiles = decodeProfiles(prefs[Keys.SAVED_PROFILES])
        val checkedIds = prefs[Keys.CHECKED_IDS]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

        PersistedAppData(
            stabilizer = stabilizer,
            sensitivity = sensitivity,
            savedProfiles = profiles,
            checkedChecklistIds = checkedIds,
        )
    }

    suspend fun saveStabilizer(settings: StabilizerSettings) {
        context.taktikDataStore.edit { prefs ->
            prefs[Keys.TARGET_HZ] = settings.targetHz
            prefs[Keys.LOCK_REFRESH] = settings.lockRefreshRate
            prefs[Keys.SUSTAINED_PERF] = settings.sustainedPerformance
            prefs[Keys.PERF_HINT] = settings.performanceHintEnabled
            prefs[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
            prefs[Keys.THERMAL_GUARD] = settings.thermalGuardEnabled
            prefs[Keys.STRESS_LOAD] = settings.stressLoadLevel
        }
    }

    suspend fun saveSensitivity(config: SensitivityConfig) {
        context.taktikDataStore.edit { prefs ->
            prefs[Keys.GLOBAL_RED] = config.globalReductionPct
            prefs[Keys.TPP_RED] = config.tppReductionPct
            prefs[Keys.FPP_RED] = config.fppReductionPct
            prefs[Keys.SCOPE_RED] = config.scopeReductionPct
            prefs[Keys.RECOIL_BAL] = config.recoilBalancePct
            prefs[Keys.GYRO_ENABLED] = config.gyroEnabled
            prefs[Keys.GYRO_BOOST_500] = config.gyroBoost500Enabled
            prefs[Keys.GYRO_BOOST_TARGET] = config.gyroBoostTarget
            prefs[Keys.ACTIVE_PRESET] = config.activePresetId
            prefs[Keys.BASE_CAMERA] = encodeSlotMap(config.baseCamera)
            prefs[Keys.BASE_ADS] = encodeSlotMap(config.baseAds)
            prefs[Keys.BASE_GYRO] = encodeSlotMap(config.baseGyro)
        }
    }

    suspend fun saveProfiles(profiles: List<SavedProfile>) {
        context.taktikDataStore.edit { prefs ->
            prefs[Keys.SAVED_PROFILES] = encodeProfiles(profiles)
        }
    }

    suspend fun saveCheckedChecklist(ids: Set<String>) {
        context.taktikDataStore.edit { prefs ->
            prefs[Keys.CHECKED_IDS] = ids.joinToString(",")
        }
    }

    private fun encodeSlotMap(map: Map<ScopeSlot, Int>): String {
        return ScopeSlot.entries.joinToString(",") { slot ->
            "${slot.id}:${map[slot] ?: slot.defaultAds}"
        }
    }

    private fun decodeSlotMap(raw: String?, fallback: (ScopeSlot) -> Int): Map<ScopeSlot, Int> {
        val defaults = ScopeSlot.entries.associateWith(fallback).toMutableMap()
        if (raw.isNullOrBlank()) return defaults
        raw.split(",").forEach { pair ->
            val parts = pair.split(":")
            if (parts.size == 2) {
                val slot = ScopeSlot.entries.firstOrNull { it.id == parts[0] }
                val value = parts[1].toIntOrNull()
                if (slot != null && value != null) {
                    defaults[slot] = value
                }
            }
        }
        return defaults
    }

    private fun encodeProfiles(profiles: List<SavedProfile>): String {
        return profiles.joinToString(";;") { p ->
            val safeName = p.name.replace("|", " ").replace(";;", " ")
            "${p.id}|$safeName|${p.globalReductionPct}|${p.tppReductionPct}|${p.fppReductionPct}|${p.scopeReductionPct}|${p.recoilBalancePct}|${p.createdAt}"
        }
    }

    private fun decodeProfiles(raw: String?): List<SavedProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";;").mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size != 8) return@mapNotNull null
            SavedProfile(
                id = parts[0],
                name = parts[1],
                globalReductionPct = parts[2].toIntOrNull() ?: return@mapNotNull null,
                tppReductionPct = parts[3].toIntOrNull() ?: return@mapNotNull null,
                fppReductionPct = parts[4].toIntOrNull() ?: return@mapNotNull null,
                scopeReductionPct = parts[5].toIntOrNull() ?: return@mapNotNull null,
                recoilBalancePct = parts[6].toIntOrNull() ?: return@mapNotNull null,
                createdAt = parts[7].toLongOrNull() ?: 0L,
            )
        }
    }
}
