package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.TaktikUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LockEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RadarAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.VoltCyan
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class LaunchStep(
    val title: String,
    val detail: String,
)

@Composable
fun GameLauncherScreen(
    state: TaktikUiState,
    onBack: () -> Unit,
    onPrepareEngine: () -> Unit,
    onCopySensitivity: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onLaunchPubgDirect: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val launchSteps = remember(state.stabilizer.targetHz, state.sensitivity.gyroBoost500Enabled, state.sensitivity.gyroBoostTarget) {
        listOf(
            LaunchStep(
                title = "Ekran ${state.stabilizer.targetHz} Hz Kilidi Doğrulanıyor",
                detail = "Pencere yenileme modu ve donanım hızlandırma yenileniyor",
            ),
            LaunchStep(
                title = "FPS ve Zamanlayıcı Optimize Ediliyor",
                detail = "Kararlı performans ve ADPF kare zamanlama ipucu yenileniyor",
            ),
            LaunchStep(
                title = "Hassasiyet Profili Panoya Kopyalanıyor",
                detail = if (state.sensitivity.gyroBoost500Enabled) {
                    "TPP/FPP, dürbün ve %${state.sensitivity.gyroBoostTarget} jiroskop hedefi hazırlandı"
                } else {
                    "TPP/FPP ve dürbün tepme azaltma tablosu hazırlandı"
                },
            ),
            LaunchStep(
                title = "Bellek ve Termal Durum Kontrol Ediliyor",
                detail = "Güncel RAM, pil ve ısı telemetrisi okunuyor",
            ),
        )
    }

    var isLaunching by remember { mutableStateOf(false) }
    var completedStepIndex by remember { mutableIntStateOf(-1) }
    var launchFinished by remember { mutableStateOf(false) }
    var pubgLaunchedSuccessfully by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(isLaunching) {
        if (!isLaunching) return@LaunchedEffect
        completedStepIndex = -1
        launchFinished = false
        pubgLaunchedSuccessfully = null

        onPrepareEngine()
        completedStepIndex = 0
        delay(450L)

        completedStepIndex = 1
        delay(480L)

        onCopySensitivity()
        completedStepIndex = 2
        delay(450L)

        completedStepIndex = 3
        delay(480L)

        val launched = onLaunchPubgDirect()
        pubgLaunchedSuccessfully = launched
        launchFinished = true
        isLaunching = false
    }

    val progress = when {
        launchFinished -> 1f
        completedStepIndex >= 0 -> (completedStepIndex + 1).toFloat() / launchSteps.size.toFloat()
        else -> 0f
    }

    val checkedCount = state.checklist.count { it.checked }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_tactical_1798662263732)
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        // Cinematic full-bleed subtle artwork backdrop
        AsyncImage(
            model = R.drawable.img_hero_tactical_1798662263732,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .align(Alignment.TopCenter),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianBg.copy(alpha = 0.62f),
                            ObsidianBg.copy(alpha = 0.94f),
                            ObsidianBg,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("launcher_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Geri dön",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                StatusPill(
                    text = if (isLaunching) "BAŞLATILIYOR" else if (launchFinished) "HAZIR" else "OYUN MOTORU",
                    accentColor = if (launchFinished) LockEmerald else if (isLaunching) RadarAmber else VoltCyan,
                )
                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Central Animated Game Engine Core Ring
            EngineCoreReactor(
                targetHz = state.stabilizer.targetHz,
                gyroLabel = if (state.sensitivity.gyroBoost500Enabled) "%${state.sensitivity.gyroBoostTarget}" else "STD",
                isLaunching = isLaunching,
                isReady = launchFinished,
                modifier = Modifier.size(210.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "PUBG Mobile Oyun Motoru",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (state.telemetry.pubgInstalledPackage != null) {
                    "Tüm ayarlar hazır · Paket: ${state.telemetry.pubgInstalledPackage}"
                } else {
                    "Tüm ayarlar hazır · Başlatınca hassasiyet panoya kopyalanır"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Active Configuration Summary Grid (2x2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EngineStatTile(
                    icon = Icons.Rounded.DisplaySettings,
                    label = "YENİLEME",
                    value = "${state.stabilizer.targetHz} Hz",
                    detail = "Aktif: ${state.fps.activeRefreshRate.roundToInt()} Hz",
                    accent = VoltCyan,
                    modifier = Modifier.weight(1f),
                )
                EngineStatTile(
                    icon = Icons.Rounded.Speed,
                    label = "FPS · SHİZUKU",
                    value = if (state.stabilizer.sustainedPerformance) "KARARLI" else "OTO",
                    detail = "Shizuku: ${state.shizuku.status.label}",
                    accent = if (state.shizuku.status == com.example.data.ShizukuStatus.CONNECTED) LockEmerald else VoltCyan,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EngineStatTile(
                    icon = Icons.Rounded.Tune,
                    label = "FPP / DÜRBÜN",
                    value = "-%${state.sensitivity.fppReductionPct} / -%${state.sensitivity.scopeReductionPct}",
                    detail = "Tepme: -%${state.sensitivity.recoilBalancePct}",
                    accent = RadarAmber,
                    modifier = Modifier.weight(1f),
                )
                EngineStatTile(
                    icon = Icons.Rounded.ScreenRotation,
                    label = "JİROSKOP",
                    value = if (state.sensitivity.gyroBoost500Enabled) "%${state.sensitivity.gyroBoostTarget}" else "STANDART",
                    detail = if (state.sensitivity.gyroBoost500Enabled) "Hedef mod" else "400% sınırı",
                    accent = if (state.sensitivity.gyroBoost500Enabled) RadarAmber else VoltCyan,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EngineStatTile(
                    icon = Icons.Rounded.Memory,
                    label = "RAM",
                    value = "%${state.telemetry.ramUsedPercent}",
                    detail = "${state.telemetry.ramUsedMb} / ${state.telemetry.ramTotalMb} MB",
                    accent = if (state.telemetry.ramUsedPercent > 82) SignalCoral else VoltCyan,
                    modifier = Modifier.weight(1f),
                )
                EngineStatTile(
                    icon = Icons.Rounded.Thermostat,
                    label = "SICAKLIK & PİL",
                    value = if (state.telemetry.batteryTempC > 0f) {
                        "${String.format("%.1f", state.telemetry.batteryTempC)}°C"
                    } else {
                        "%${state.telemetry.batteryLevel}"
                    },
                    detail = "Liste: $checkedCount/${state.checklist.size} hazır",
                    accent = if (state.telemetry.batteryTempC >= 41.5f) SignalCoral else LockEmerald,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Launch Preparation Checklist Sequence
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, HairlineBorder),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Motor Hazırlık Akışı",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "%${(progress * 100).roundToInt()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (launchFinished) LockEmerald else VoltCyan,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (launchFinished) LockEmerald else VoltCyan,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    launchSteps.forEachIndexed { idx, step ->
                        val done = idx <= completedStepIndex || launchFinished
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (done) LockEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (done) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (done) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = step.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = pubgLaunchedSuccessfully == false) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    color = RadarAmber.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, RadarAmber.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "Tüm ayarlar uygulandı ve hassasiyet tablosu panoya kopyalandı. PUBG Mobile bu cihazda algılanamadı; oyunu kuruluysa manuel açıp ayarları yapıştırabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RadarAmber,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Launch Trigger
            Button(
                onClick = { isLaunching = true },
                enabled = !isLaunching,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (launchFinished) LockEmerald else VoltCyan,
                    contentColor = ObsidianBg,
                    disabledContainerColor = VoltCyan.copy(alpha = 0.45f),
                    disabledContentColor = ObsidianBg,
                ),
                shape = MaterialTheme.shapes.large,
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("engine_start_pubg_button"),
            ) {
                Icon(
                    imageVector = if (launchFinished) Icons.Rounded.PlayArrow else Icons.Rounded.RocketLaunch,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isLaunching -> "MOTOR HAZIRLANIYOR..."
                        launchFinished -> "PUBG MOBİLE'I TEKRAR BAŞLAT"
                        else -> "MOTORU ÇALIŞTIR VE PUBG'YE GİR"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onCopySensitivity,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, HairlineBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = VoltCyan),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("engine_copy_sens_button"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ayarları Kopyala", style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = onOpenDisplaySettings,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, HairlineBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("engine_display_settings_button"),
                ) {
                    Icon(Icons.Rounded.DisplaySettings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sistem Hz", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun EngineCoreReactor(
    targetHz: Int,
    gyroLabel: String,
    isLaunching: Boolean,
    isReady: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "engine_reactor")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isLaunching) 1400 else 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "reactor_spin",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "reactor_pulse",
    )

    val coreColor = when {
        isReady -> LockEmerald
        isLaunching -> RadarAmber
        else -> VoltCyan
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = (size.minDimension / 2f) - 10.dp.toPx()

            // Soft radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(coreColor.copy(alpha = 0.28f * pulse), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = outerR * 1.05f,
                ),
                radius = outerR * 1.05f,
                center = Offset(cx, cy),
            )

            // Outer rotating dashed telemetry ring
            rotate(degrees = spin, pivot = Offset(cx, cy)) {
                drawCircle(
                    color = coreColor.copy(alpha = 0.45f),
                    radius = outerR,
                    center = Offset(cx, cy),
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 14f)),
                    ),
                )
            }

            // Counter-rotating dual power arcs
            rotate(degrees = -spin * 1.3f, pivot = Offset(cx, cy)) {
                val inset = 22.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val topLeft = Offset(inset, inset)
                drawArc(
                    color = coreColor,
                    startAngle = 0f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = RadarAmber.copy(alpha = 0.85f),
                    startAngle = 180f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Inner solid bezel
            drawCircle(
                color = ObsidianBg.copy(alpha = 0.85f),
                radius = outerR - 26.dp.toPx(),
                center = Offset(cx, cy),
            )
            drawCircle(
                color = HairlineBorder,
                radius = outerR - 26.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$targetHz",
                style = MaterialTheme.typography.displayLarge,
                color = coreColor,
            )
            Text(
                text = "HZ · JİRO $gyroLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(coreColor),
            )
        }
    }
}

@Composable
private fun EngineStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, HairlineBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
