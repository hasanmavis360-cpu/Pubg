package com.example.data

import kotlin.math.roundToInt

object SensitivityCalculator {

    val proPresets: List<ProPreset> = listOf(
        ProPreset(
            id = "zero_recoil",
            name = "Sıfır Sekme",
            tag = "M416 / 4x-6x",
            description = "Dürbün açıkken mermi tepmesini minimuma indirir, 1. şahıs kontrolünü sıkılaştırır.",
            globalReductionPct = 12,
            tppReductionPct = 18,
            fppReductionPct = 26,
            scopeReductionPct = 32,
            recoilBalancePct = 28,
        ),
        ProPreset(
            id = "fpp_rush",
            name = "1. Şahıs Rush",
            tag = "FPP Dengeli",
            description = "Yakın çatışma ve 1. şahıs modunda kaymayı azaltır, hızlı nişan tutuşu sağlar.",
            globalReductionPct = 8,
            tppReductionPct = 14,
            fppReductionPct = 30,
            scopeReductionPct = 22,
            recoilBalancePct = 20,
        ),
        ProPreset(
            id = "tpp_control",
            name = "3. Şahıs Stabil",
            tag = "TPP Klasik",
            description = "TPP ve omuz kamerasında aşırı dönmeyi engeller, tüm dürbünleri yumuşatır.",
            globalReductionPct = 10,
            tppReductionPct = 26,
            fppReductionPct = 20,
            scopeReductionPct = 24,
            recoilBalancePct = 18,
        ),
        ProPreset(
            id = "sniper_lock",
            name = "Keskin Nişancı",
            tag = "6x / 8x Kilit",
            description = "Yüksek yakınlaştırmalı dürbünlerde mikro titremeyi önler, nokta atışı verir.",
            globalReductionPct = 16,
            tppReductionPct = 15,
            fppReductionPct = 24,
            scopeReductionPct = 42,
            recoilBalancePct = 34,
        ),
    )

    fun getBaseValue(config: SensitivityConfig, category: SensitivityCategory, slot: ScopeSlot): Int {
        return when (category) {
            SensitivityCategory.CAMERA -> config.baseCamera[slot] ?: slot.defaultCamera
            SensitivityCategory.ADS -> config.baseAds[slot] ?: slot.defaultAds
            SensitivityCategory.GYRO -> config.baseGyro[slot] ?: slot.defaultGyro
        }
    }

    /**
     * Computes balanced reduced sensitivity to minimize vertical recoil & camera overshoot
     * across both 1st/3rd person (FPP/TPP) and optical scopes.
     */
    fun computeSlot(
        config: SensitivityConfig,
        category: SensitivityCategory,
        slot: ScopeSlot,
    ): ComputedSensitivityEntry {
        val base = getBaseValue(config, category, slot)
        val combinedReduction = effectiveReductionRatio(config, category, slot)
        val minVal = if (category == SensitivityCategory.GYRO) 15 else 4
        val maxVal = if (category == SensitivityCategory.GYRO) slot.maxGyro else slot.maxCameraAds
        val rawTarget = if (category == SensitivityCategory.GYRO && config.gyroBoost500Enabled) {
            // Boost gyroscope towards target (up to 500%) while respecting soft scope damping
            val scaleFactor = config.gyroBoostTarget / 400f
            val boosted = (base * scaleFactor).roundToInt()
            if (slot.isTpp || slot.isFpp) config.gyroBoostTarget.coerceIn(base, maxVal) else boosted.coerceIn(base, maxVal)
        } else {
            base
        }
        val balanced = if (category == SensitivityCategory.GYRO && config.gyroBoost500Enabled) {
            val dampedBoost = (rawTarget * (1f - (config.scopeReductionPct / 100f) * (if (slot.isScope) 0.35f else 0.1f)))
            dampedBoost.roundToInt().coerceIn(minVal, maxVal)
        } else {
            (base * (1f - combinedReduction))
                .roundToInt()
                .coerceIn(minVal, maxVal)
        }
        val actualDeltaPct = if (base > 0) {
            (((balanced - base).toFloat() / base.toFloat()) * 100f).roundToInt()
        } else {
            0
        }
        val stabilityScore = if (category == SensitivityCategory.GYRO && config.gyroBoost500Enabled) {
            (78 - ((balanced - 300).coerceAtLeast(0) * 0.08f) + config.recoilBalancePct * 0.35f)
                .roundToInt()
                .coerceIn(45, 96)
        } else {
            (52 + (-actualDeltaPct) * 1.15f + (if (category == SensitivityCategory.ADS) 8f else 0f))
                .roundToInt()
                .coerceIn(40, 99)
        }

        return ComputedSensitivityEntry(
            slot = slot,
            baseValue = base,
            balancedValue = balanced,
            deltaPercent = actualDeltaPct,
            stabilityScore = stabilityScore,
        )
    }

    fun effectiveReductionRatio(
        config: SensitivityConfig,
        category: SensitivityCategory,
        slot: ScopeSlot,
    ): Float {
        // Combine global + mode-specific reduction with soft cap so sensitivity stays playable
        val global = config.globalReductionPct / 100f
        val specific = when {
            slot.isFpp -> config.fppReductionPct / 100f
            slot.isTpp -> config.tppReductionPct / 100f
            else -> {
                // Slightly progressive curve for higher magnification scopes (2x -> 8x)
                val zoomBonus = when (slot) {
                    ScopeSlot.RED_DOT -> 0.85f
                    ScopeSlot.SCOPE_2X -> 0.95f
                    ScopeSlot.SCOPE_3X -> 1.00f
                    ScopeSlot.SCOPE_4X -> 1.08f
                    ScopeSlot.SCOPE_6X -> 1.14f
                    ScopeSlot.SCOPE_8X -> 1.18f
                    else -> 1.0f
                }
                (config.scopeReductionPct / 100f) * zoomBonus
            }
        }
        val recoilBonus = when (category) {
            SensitivityCategory.ADS -> (config.recoilBalancePct / 100f) * 0.42f
            SensitivityCategory.GYRO -> (config.recoilBalancePct / 100f) * 0.25f
            SensitivityCategory.CAMERA -> (config.recoilBalancePct / 100f) * 0.14f
        }
        // Multiplicative damping keeps values smooth without collapsing to 0
        val kept = (1f - global * 0.48f) * (1f - specific * 0.72f) * (1f - recoilBonus)
        return (1f - kept).coerceIn(0f, 0.62f)
    }

    fun computeAllForCategory(
        config: SensitivityConfig,
        category: SensitivityCategory,
    ): List<ComputedSensitivityEntry> = ScopeSlot.entries.map { computeSlot(config, category, it) }

    fun stabilityLabel(score: Int): String = when {
        score >= 86 -> "Sıfır Sekme"
        score >= 74 -> "Çok Stabil"
        score >= 62 -> "Dengeli"
        else -> "Standart"
    }

    fun formatShareText(config: SensitivityConfig, targetHz: Int): String {
        val sb = StringBuilder()
        sb.appendLine("TaktikHz — PUBG Mobile Hassasiyet ve FPS Ayarları")
        sb.appendLine("Hedef Yenileme: ${targetHz}Hz | Genel Azaltma: -%${config.globalReductionPct}")
        sb.appendLine("TPP: -%${config.tppReductionPct} | 1. Şahıs (FPP): -%${config.fppReductionPct} | Dürbün: -%${config.scopeReductionPct} | Tepme Denge: -%${config.recoilBalancePct}")
        sb.appendLine()
        val categories = if (config.gyroEnabled) {
            SensitivityCategory.entries
        } else {
            listOf(SensitivityCategory.CAMERA, SensitivityCategory.ADS)
        }
        for (cat in categories) {
            sb.appendLine("■ ${cat.label}")
            for (entry in computeAllForCategory(config, cat)) {
                val sign = if (entry.deltaPercent > 0) "+" else ""
                val overCapNote = if (cat == SensitivityCategory.GYRO && entry.balancedValue > 400) " (oyun içi maks 400%)" else ""
                sb.appendLine("  • ${entry.slot.label}: ${entry.baseValue}% → ${entry.balancedValue}% ($sign${entry.deltaPercent}%)$overCapNote")
            }
            sb.appendLine()
        }
        return sb.toString().trimEnd()
    }
}
