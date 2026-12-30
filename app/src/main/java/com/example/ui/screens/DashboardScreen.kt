package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.TaktikUiState
import com.example.data.ThermalState
import com.example.ui.components.FpsTelemetryChart
import com.example.ui.components.HzCircularGauge
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.OptimizationToggleRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LockEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RadarAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.VoltCyan
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun DashboardScreen(
    state: TaktikUiState,
    onSelectHz: (Int) -> Unit,
    onToggleLockRefresh: (Boolean) -> Unit,
    onToggleSustained: (Boolean) -> Unit,
    onTogglePerformanceHint: (Boolean) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleThermalGuard: (Boolean) -> Unit,
    onToggleStressTest: () -> Unit,
    onChangeStressLevel: (Int) -> Unit,
    onResetStats: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onLaunchPubg: () -> Unit,
    suggestedSafeHz: Int?,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Hero Telemetry Card
        item {
            HeroTelemetryCard(
                state = state,
                onOpenDisplaySettings = onOpenDisplaySettings,
                onLaunchPubg = onLaunchPubg,
            )
        }

        // Thermal Guard Warning Banner (only shown when warm/hot)
        item {
            AnimatedVisibility(visible = state.stabilizer.thermalGuardEnabled && suggestedSafeHz != null) {
                suggestedSafeHz?.let { safeHz ->
                    Surface(
                        color = RadarAmber.copy(alpha = 0.12f),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, RadarAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Sıcaklık uyarısı",
                                tint = RadarAmber,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Termal Koruma Önerisi (${state.telemetry.batteryTempC.roundToInt()}°C)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = RadarAmber,
                                )
                                Text(
                                    text = "FPS düşüşünü önlemek için ${safeHz}Hz sabit moda geçin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onSelectHz(safeHz) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RadarAmber,
                                    contentColor = ObsidianBg,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("thermal_apply_safe_hz_button"),
                            ) {
                                Text("${safeHz}Hz", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Refresh Rate (Hz) Selector
        item {
            TacticalCard {
                SectionHeader(
                    title = "Ekran Hz Sabitleyici",
                    subtitle = "Panelin desteklediği yenileme hızı modları",
                    trailing = {
                        StatusPill(
                            text = "Aktif ${state.fps.activeRefreshRate.roundToInt()}Hz",
                            accentColor = if (state.stabilizer.lockRefreshRate) LockEmerald else VoltCyan,
                        )
                    },
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.availableHzOptions) { hz ->
                        val selected = state.stabilizer.targetHz == hz && state.stabilizer.lockRefreshRate
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onSelectHz(hz) }
                                .testTag("hz_option_${hz}_chip"),
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) VoltCyan else MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(
                                1.dp,
                                if (selected) VoltCyan else HairlineBorder,
                            ),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 18.dp),
                            ) {
                                Text(
                                    text = "$hz Hz",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ObsidianBg else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val maxPanelHz = state.supportedModes.maxOfOrNull { it.roundedHz } ?: 60
                val locked120 = state.stabilizer.targetHz == 120 && state.stabilizer.lockRefreshRate
                Button(
                    onClick = { onSelectHz(120) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (locked120) LockEmerald else VoltCyan,
                        contentColor = ObsidianBg,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lock_120hz_button"),
                ) {
                    Text(
                        text = if (locked120) "120 Hz Kilidi Aktif" else "Ekranı 120 Hz'e Kilitle",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (maxPanelHz < 120) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Bu cihaz/panel en fazla ${maxPanelHz} Hz bildiriyor; Android donanım sınırının üstüne çıkamaz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RadarAmber,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Shizuku Sistem Kilidi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPill(
                        text = state.shizuku.status.label,
                        accentColor = when (state.shizuku.status) {
                            com.example.data.ShizukuStatus.CONNECTED -> LockEmerald
                            com.example.data.ShizukuStatus.PERMISSION_NEEDED -> RadarAmber
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                OptimizationToggleRow(
                    icon = Icons.Rounded.DisplaySettings,
                    title = "Sabit Yenileme Kilidi",
                    description = "Bu pencerede yenileme hızını seçilen ${state.stabilizer.targetHz}Hz değerine sabitler.",
                    checked = state.stabilizer.lockRefreshRate,
                    onCheckedChange = onToggleLockRefresh,
                    accentColor = VoltCyan,
                    testTag = "lock_hz_switch",
                )
            }
        }

        // Real-time FPS Telemetry Graph & Stability Metrics
        item {
            TacticalCard {
                SectionHeader(
                    title = "Canlı FPS ve Kare Kararlılığı",
                    subtitle = "Hedef: ${state.fps.targetFps} FPS · Kararlılık Skoru %${state.fps.stabilityScore}",
                    trailing = {
                        IconButton(
                            onClick = onResetStats,
                            modifier = Modifier.testTag("reset_fps_stats_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "FPS sayacını sıfırla",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                FpsTelemetryChart(
                    history = state.fps.history,
                    targetFps = state.fps.targetFps,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricMiniTile(
                        label = "ORT. FPS",
                        value = if (state.fps.averageFps > 0f) state.fps.averageFps.roundToInt().toString() else "--",
                        subtitle = "Akıcılık",
                        accentColor = VoltCyan,
                        modifier = Modifier.weight(1f),
                    )
                    MetricMiniTile(
                        label = "1% LOW",
                        value = if (state.fps.onePercentLow > 0f) state.fps.onePercentLow.roundToInt().toString() else "--",
                        subtitle = "Dip FPS",
                        accentColor = LockEmerald,
                        modifier = Modifier.weight(1f),
                    )
                    MetricMiniTile(
                        label = "KARE ms",
                        value = if (state.fps.frameTimeMs > 0f) String.format("%.1f", state.fps.frameTimeMs) else "--",
                        subtitle = "Gecikme",
                        accentColor = if (state.fps.frameTimeMs <= 18f) VoltCyan else RadarAmber,
                        modifier = Modifier.weight(1f),
                    )
                    MetricMiniTile(
                        label = "TAKILMA",
                        value = state.fps.jankCount.toString(),
                        subtitle = "Jank",
                        accentColor = if (state.fps.jankCount == 0) LockEmerald else SignalCoral,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onToggleStressTest,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.stabilizer.stressTestActive) SignalCoral else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (state.stabilizer.stressTestActive) ObsidianBg else VoltCyan,
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("fps_stress_test_button"),
                    ) {
                        Icon(
                            imageVector = if (state.stabilizer.stressTestActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.stabilizer.stressTestActive) "Yük Testini Durdur" else "FPS Stabilite Testi",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                        )
                    }
                }

                AnimatedVisibility(visible = state.stabilizer.stressTestActive) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        LiveRenderStressCanvas(loadLevel = state.stabilizer.stressLoadLevel)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Yük Yoğunluğu: Seviye ${state.stabilizer.stressLoadLevel}/4",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = when (state.stabilizer.stressLoadLevel) {
                                    1 -> "Hafif"
                                    2 -> "Orta"
                                    3 -> "Yoğun"
                                    else -> "Ekstrem"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = RadarAmber,
                            )
                        }
                        Slider(
                            value = state.stabilizer.stressLoadLevel.toFloat(),
                            onValueChange = { onChangeStressLevel(it.roundToInt()) },
                            valueRange = 1f..4f,
                            steps = 2,
                            colors = SliderDefaults.colors(
                                thumbColor = RadarAmber,
                                activeTrackColor = RadarAmber,
                            ),
                            modifier = Modifier.testTag("stress_load_slider"),
                        )
                    }
                }
            }
        }

        // Anti-Stutter / FPS Optimization Engine Module
        item {
            TacticalCard {
                SectionHeader(
                    title = "Kasma Önleme Optimizasyonları",
                    subtitle = "Android pencere ve zamanlayıcı iyileştirmeleri",
                )
                Spacer(modifier = Modifier.height(8.dp))
                OptimizationToggleRow(
                    icon = Icons.Rounded.Speed,
                    title = "Kararlı Performans Modu",
                    description = if (state.telemetry.sustainedSupported) {
                        "Isınmaya bağlı ani FPS düşüşlerini sınırlamak için sabit saat hızı ister."
                    } else {
                        "Cihaz desteklerse sabit saat hızı ister (bu modelde otomatik yönetiliyor)."
                    },
                    checked = state.stabilizer.sustainedPerformance,
                    onCheckedChange = onToggleSustained,
                    accentColor = LockEmerald,
                    badgeText = if (state.fps.sustainedActive) "AKTİF" else null,
                    testTag = "sustained_perf_switch",
                )
                OptimizationToggleRow(
                    icon = Icons.Rounded.Bolt,
                    title = "Kare Hızı İpucu (ADPF)",
                    description = if (state.telemetry.performanceHintSupported) {
                        "Android 12+ PerformanceHintManager ile kare sürelerini sisteme bildirir."
                    } else {
                        "Android 12 ve üzeri cihazlarda aktif kare zamanlama desteği sağlar."
                    },
                    checked = state.stabilizer.performanceHintEnabled,
                    onCheckedChange = onTogglePerformanceHint,
                    accentColor = VoltCyan,
                    badgeText = if (state.fps.hintSessionActive) "BAĞLI" else null,
                    testTag = "adpf_hint_switch",
                )
                OptimizationToggleRow(
                    icon = Icons.Rounded.LightMode,
                    title = "Ekranı Açık Tut",
                    description = "Hassasiyet ve FPS kalibrasyonu sırasında ekranın kararmasını önler.",
                    checked = state.stabilizer.keepScreenOn,
                    onCheckedChange = onToggleKeepScreenOn,
                    accentColor = RadarAmber,
                    testTag = "keep_screen_on_switch",
                )
                OptimizationToggleRow(
                    icon = Icons.Rounded.Thermostat,
                    title = "Termal Koruma Uyarısı",
                    description = "Cihaz ısındığında FPS dalgalanmasını önlemek için güvenli Hz önerir.",
                    checked = state.stabilizer.thermalGuardEnabled,
                    onCheckedChange = onToggleThermalGuard,
                    accentColor = SignalCoral,
                    testTag = "thermal_guard_switch",
                )
            }
        }

        // Real Device Health Telemetry
        item {
            TacticalCard {
                SectionHeader(
                    title = "Cihaz Telemetrisi",
                    subtitle = "${state.telemetry.modelName} · ${state.telemetry.androidVersion}",
                )
                Spacer(modifier = Modifier.height(12.dp))
                // RAM Usage Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = VoltCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "RAM Kullanımı",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Text(
                        text = "${state.telemetry.ramUsedMb} / ${state.telemetry.ramTotalMb} MB (%${state.telemetry.ramUsedPercent})",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.telemetry.ramUsedPercent > 82) SignalCoral else VoltCyan,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (state.telemetry.ramUsedPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (state.telemetry.ramUsedPercent > 82) SignalCoral else VoltCyan,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val tempColor = when {
                        state.telemetry.batteryTempC >= 42f -> SignalCoral
                        state.telemetry.batteryTempC >= 39f -> RadarAmber
                        else -> LockEmerald
                    }
                    MetricMiniTile(
                        label = "PİL & ISI",
                        value = "%${state.telemetry.batteryLevel}",
                        subtitle = if (state.telemetry.batteryTempC > 0f) {
                            "${String.format("%.1f", state.telemetry.batteryTempC)}°C${if (state.telemetry.isCharging) " · Şarj" else ""}"
                        } else {
                            "Ölçülüyor"
                        },
                        accentColor = tempColor,
                        modifier = Modifier.weight(1f),
                    )
                    val thermalColor = when (state.telemetry.thermalState) {
                        ThermalState.NORMAL -> LockEmerald
                        ThermalState.LIGHT -> VoltCyan
                        ThermalState.MODERATE -> RadarAmber
                        ThermalState.SEVERE, ThermalState.CRITICAL -> SignalCoral
                        ThermalState.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    MetricMiniTile(
                        label = "TERMAL",
                        value = state.telemetry.thermalState.label,
                        subtitle = "Oyun: ${state.telemetry.gameModeLabel}",
                        accentColor = thermalColor,
                        modifier = Modifier.weight(1f),
                    )
                    MetricMiniTile(
                        label = "İŞLEMCİ",
                        value = "${state.telemetry.cpuCores} Çek.",
                        subtitle = "Aktif",
                        accentColor = VoltCyan,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroTelemetryCard(
    state: TaktikUiState,
    onOpenDisplaySettings: () -> Unit,
    onLaunchPubg: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_tactical_1798662263732)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, VoltCyan.copy(alpha = 0.35f)),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_hero_tactical_1798662263732,
                contentDescription = stringResource(R.string.hero_banner_cd),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp),
            )
            // Dark tactical gradient scrim for crystal-clear foreground telemetry
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.94f),
                                ObsidianBg.copy(alpha = 0.80f),
                                ObsidianBg.copy(alpha = 0.45f),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(
                            text = stringResource(R.string.hero_badge_safe),
                            accentColor = LockEmerald,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "PUBG Mobile Hz & FPS Sabitleyici",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    HzCircularGauge(
                        currentFps = state.fps.currentFps,
                        targetHz = state.stabilizer.targetHz,
                        stabilityScore = state.fps.stabilityScore,
                        locked = state.stabilizer.lockRefreshRate,
                        modifier = Modifier.size(116.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onLaunchPubg,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoltCyan,
                            contentColor = ObsidianBg,
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_launch_pubg_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.telemetry.pubgInstalledPackage != null) "PUBG Başlat" else "Oyun Kontrol",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenDisplaySettings,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, VoltCyan.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VoltCyan),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_display_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sistem Hz",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRenderStressCanvas(loadLevel: Int) {
    val transition = rememberInfiniteTransition(label = "stress_render")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "stress_phase",
    )
    val ringCount = loadLevel * 12
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(ObsidianBg)
            .border(1.dp, HairlineBorder, MaterialTheme.shapes.medium),
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (i in 0 until ringCount) {
            val angle = phase + (i * 0.42f)
            val radius = 12f + (i % 6) * 6.5f
            val x = cx + cos(angle) * (size.width * 0.36f * ((i % 7) / 6f))
            val y = cy + sin(angle * 1.4f) * (size.height * 0.32f)
            drawCircle(
                color = if (i % 3 == 0) RadarAmber.copy(alpha = 0.55f) else VoltCyan.copy(alpha = 0.45f),
                radius = radius,
                center = Offset(x, y),
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }
    }
}
