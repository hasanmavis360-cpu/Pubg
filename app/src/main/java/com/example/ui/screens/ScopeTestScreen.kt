package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ScopeSlot
import com.example.data.SensitivityCalculator
import com.example.data.SensitivityCategory
import com.example.data.TaktikUiState
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LockEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RadarAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.VoltCyan
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun ScopeTestScreen(
    state: TaktikUiState,
    onSelectSlot: (ScopeSlot) -> Unit,
    onToggleBalanced: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slot = state.selectedTestSlot
    val computed = remember(state.sensitivity, slot) {
        SensitivityCalculator.computeSlot(state.sensitivity, SensitivityCategory.ADS, slot)
    }
    val sensitivityMultiplier = remember(state.compareBalancedInLab, computed) {
        if (state.compareBalancedInLab) {
            (computed.balancedValue.toFloat() / computed.baseValue.coerceAtLeast(1).toFloat())
                .coerceIn(0.32f, 1.0f)
        } else {
            1.0f
        }
    }

    var reticleX by remember { mutableFloatStateOf(0f) }
    var reticleY by remember { mutableFloatStateOf(0f) }
    var recoilSimActive by remember { mutableStateOf(false) }
    var liveGyroEnabled by remember { mutableStateOf(false) }
    var gyroRateX by remember { mutableFloatStateOf(0f) }
    var gyroRateY by remember { mutableFloatStateOf(0f) }
    val shotMarks = remember { mutableStateListOf<Offset>() }

    val context = LocalContext.current
    val sensorManager = remember(context) { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val gyroSensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) }
    val gyroGain = remember(state.sensitivity.gyroBoost500Enabled, state.sensitivity.gyroBoostTarget) {
        if (state.sensitivity.gyroBoost500Enabled) state.sensitivity.gyroBoostTarget / 100f else 3.0f
    }

    DisposableEffect(liveGyroEnabled, gyroSensor, gyroGain) {
        if (!liveGyroEnabled || gyroSensor == null || sensorManager == null) {
            gyroRateX = 0f
            gyroRateY = 0f
            onDispose {}
        } else {
            val displayManager = context.getSystemService(DisplayManager::class.java)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val rot = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                    val rx = event.values[0]
                    val ry = event.values[1]
                    val (dx, dy) = when (rot) {
                        Surface.ROTATION_90 -> rx to -ry
                        Surface.ROTATION_180 -> -ry to -rx
                        Surface.ROTATION_270 -> -rx to ry
                        else -> ry to rx
                    }
                    gyroRateX = dx
                    gyroRateY = dy
                    val scale = gyroGain * 1.9f
                    reticleX = (reticleX + dx * scale).coerceIn(-120f, 120f)
                    reticleY = (reticleY + dy * scale).coerceIn(-120f, 120f)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    // Simulated vertical spray kick so users can practice pulling down & feel reduced drift
    LaunchedEffect(recoilSimActive, sensitivityMultiplier, slot) {
        if (!recoilSimActive) return@LaunchedEffect
        val random = Random(System.currentTimeMillis())
        while (recoilSimActive) {
            val baseKickY = (5.2f + slot.zoomFactor * 1.15f)
            val dampedKickY = baseKickY * (if (state.compareBalancedInLab) 0.56f else 1.0f)
            val kickX = (random.nextFloat() - 0.5f) * (if (state.compareBalancedInLab) 2.2f else 5.2f)
            reticleX = (reticleX + kickX).coerceIn(-120f, 120f)
            reticleY = (reticleY - dampedKickY).coerceIn(-120f, 120f)
            if (shotMarks.size >= 28) shotMarks.removeAt(0)
            shotMarks.add(Offset(reticleX, reticleY))
            delay(95L)
        }
    }

    val distanceFromCenter = hypot(reticleX, reticleY)
    val accuracyPct = (100f - (distanceFromCenter * 0.72f)).roundToInt().coerceIn(0, 100)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            TacticalCard {
                SectionHeader(
                    title = "1. Şahıs & Dürbün Test Alanı",
                    subtitle = "Parmağınızla sürükleyerek normal ve azaltılmış hassasiyeti hissedin",
                    trailing = {
                        IconButton(
                            onClick = {
                                reticleX = 0f
                                reticleY = 0f
                                shotMarks.clear()
                                recoilSimActive = false
                            },
                            modifier = Modifier.testTag("lab_reset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Nişangahı merkeze al",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Mode Comparison Toggle: Normal vs Reduced Balanced
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, HairlineBorder, MaterialTheme.shapes.medium)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (!state.compareBalancedInLab) RadarAmber else Color.Transparent)
                            .clickable { onToggleBalanced(false) }
                            .testTag("lab_mode_normal_tab"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Normal (%${computed.baseValue})",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (!state.compareBalancedInLab) ObsidianBg else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (state.compareBalancedInLab) LockEmerald else Color.Transparent)
                            .clickable { onToggleBalanced(true) }
                            .testTag("lab_mode_balanced_tab"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Dengelenmiş (%${computed.balancedValue})",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (state.compareBalancedInLab) ObsidianBg else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scope & TPP/FPP Selector Strip
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ScopeSlot.entries) { item ->
                        val selected = slot == item
                        val chipColor = when {
                            item.isFpp -> RadarAmber
                            item.isTpp -> VoltCyan
                            else -> LockEmerald
                        }
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    onSelectSlot(item)
                                    reticleX = 0f
                                    reticleY = 0f
                                    shotMarks.clear()
                                }
                                .testTag("lab_slot_${item.id}_chip"),
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) chipColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, if (selected) chipColor else HairlineBorder),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            ) {
                                Text(
                                    text = item.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) chipColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Hardware Gyroscope 500% Test Switch
        item {
            TacticalCard(
                borderColor = if (liveGyroEnabled) RadarAmber.copy(alpha = 0.6f) else HairlineBorder,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = null,
                            tint = if (liveGyroEnabled) RadarAmber else VoltCyan,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Canlı Jiroskop Sensörü (${(gyroGain * 100).roundToInt()}%)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = when {
                                    gyroSensor == null -> "Bu cihazda donanım jiroskop sensörü algılanamadı."
                                    liveGyroEnabled -> "X: ${String.format("%.2f", gyroRateX)} · Y: ${String.format("%.2f", gyroRateY)} rad/s"
                                    else -> "Telefonu eğerek %${(gyroGain * 100).roundToInt()} hassasiyeti gerçek sensörle deneyin."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (gyroSensor == null) SignalCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = liveGyroEnabled && gyroSensor != null,
                        onCheckedChange = { if (gyroSensor != null) liveGyroEnabled = it },
                        enabled = gyroSensor != null,
                        modifier = Modifier.testTag("lab_live_gyro_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = RadarAmber,
                        ),
                    )
                }
            }
        }

        // Interactive Drag Reticle & Spray Recoil Canvas
        item {
            val activeAccent = if (state.compareBalancedInLab) LockEmerald else RadarAmber
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                border = BorderStroke(1.5.dp, activeAccent.copy(alpha = 0.55f)),
                color = ObsidianBg,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (slot.isScope) Icons.Rounded.CenterFocusStrong else Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = slot.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        StatusPill(
                            text = if (state.compareBalancedInLab) "${computed.deltaPercent}% HASSASİYET" else "HAM HASSASİYET",
                            accentColor = activeAccent,
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(MaterialTheme.shapes.large)
                            .background(Color(0xFF070A0F))
                            .border(1.dp, HairlineBorder, MaterialTheme.shapes.large)
                            .pointerInput(sensitivityMultiplier, state.compareBalancedInLab) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val factor = sensitivityMultiplier * 0.85f
                                    reticleX = (reticleX + dragAmount.x * factor).coerceIn(-120f, 120f)
                                    reticleY = (reticleY + dragAmount.y * factor).coerceIn(-120f, 120f)
                                }
                            }
                            .testTag("scope_practice_canvas"),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val minDim = size.minDimension

                            // Subtle tactical rangefinder grid
                            val gridStep = 36.dp.toPx()
                            var gx = gridStep
                            while (gx < size.width) {
                                drawLine(
                                    color = HairlineBorder.copy(alpha = 0.25f),
                                    start = Offset(gx, 0f),
                                    end = Offset(gx, size.height),
                                    strokeWidth = 1f,
                                )
                                gx += gridStep
                            }
                            var gy = gridStep
                            while (gy < size.height) {
                                drawLine(
                                    color = HairlineBorder.copy(alpha = 0.25f),
                                    start = Offset(0f, gy),
                                    end = Offset(size.width, gy),
                                    strokeWidth = 1f,
                                )
                                gy += gridStep
                            }

                            // Target bullseye rings
                            listOf(0.42f, 0.28f, 0.14f).forEachIndexed { idx, frac ->
                                drawCircle(
                                    color = if (idx == 2) VoltCyan.copy(alpha = 0.55f) else HairlineBorder.copy(alpha = 0.65f),
                                    radius = minDim * frac,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = if (idx == 2) 2.dp.toPx() else 1.2.dp.toPx()),
                                )
                            }
                            // Fixed center target dot
                            drawCircle(
                                color = VoltCyan.copy(alpha = 0.65f),
                                radius = 4.dp.toPx(),
                                center = Offset(cx, cy),
                            )

                            // Bullet spray marks
                            shotMarks.forEachIndexed { idx, offset ->
                                val alpha = ((idx + 1).toFloat() / shotMarks.size.coerceAtLeast(1)) * 0.75f
                                drawCircle(
                                    color = SignalCoral.copy(alpha = alpha),
                                    radius = 3.dp.toPx(),
                                    center = Offset(cx + offset.x.dp.toPx(), cy + offset.y.dp.toPx()),
                                )
                            }

                            // Active Crosshair / Scope Lens
                            val rx = cx + reticleX.dp.toPx()
                            val ry = cy + reticleY.dp.toPx()
                            val reticleCenter = Offset(rx, ry)

                            if (slot.isScope) {
                                val lensRadius = if (slot == ScopeSlot.RED_DOT) 36.dp.toPx() else 58.dp.toPx()
                                drawCircle(
                                    color = activeAccent.copy(alpha = 0.8f),
                                    radius = lensRadius,
                                    center = reticleCenter,
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                                drawCircle(
                                    color = activeAccent.copy(alpha = 0.22f),
                                    radius = lensRadius + 10.dp.toPx(),
                                    center = reticleCenter,
                                    style = Stroke(
                                        width = 1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                                    ),
                                )
                                // Crosshair stadia lines
                                drawLine(activeAccent, Offset(rx - lensRadius + 6f, ry), Offset(rx - 10f, ry), strokeWidth = 1.5.dp.toPx())
                                drawLine(activeAccent, Offset(rx + 10f, ry), Offset(rx + lensRadius - 6f, ry), strokeWidth = 1.5.dp.toPx())
                                drawLine(activeAccent, Offset(rx, ry - lensRadius + 6f), Offset(rx, ry - 10f), strokeWidth = 1.5.dp.toPx())
                                drawLine(activeAccent, Offset(rx, ry + 10f), Offset(rx, ry + lensRadius - 6f), strokeWidth = 1.5.dp.toPx())
                            } else {
                                // TPP / 1st Person (FPP) tactical hipfire crosshair
                                val arm = 20.dp.toPx()
                                val gap = if (slot.isFpp) 7.dp.toPx() else 11.dp.toPx()
                                drawLine(activeAccent, Offset(rx - gap - arm, ry), Offset(rx - gap, ry), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                drawLine(activeAccent, Offset(rx + gap, ry), Offset(rx + gap + arm, ry), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                drawLine(activeAccent, Offset(rx, ry - gap - arm), Offset(rx, ry - gap), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                drawLine(activeAccent, Offset(rx, ry + gap), Offset(rx, ry + gap + arm), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                            }
                            // Center bright aiming dot
                            drawCircle(color = activeAccent, radius = 3.5.dp.toPx(), center = reticleCenter)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (!recoilSimActive) shotMarks.clear()
                            recoilSimActive = !recoilSimActive
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (recoilSimActive) SignalCoral else activeAccent,
                            contentColor = ObsidianBg,
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_recoil_sim_button"),
                    ) {
                        Icon(
                            imageVector = if (recoilSimActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (recoilSimActive) "Ateş Tepme Testini Durdur" else "Mermi Tepme Testini Başlat (Aşağı Çek)",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Live Precision Readout Tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricMiniTile(
                    label = "MERKEZ İSABETİ",
                    value = "%$accuracyPct",
                    subtitle = "Hedef tutuşu",
                    accentColor = if (accuracyPct >= 75) LockEmerald else if (accuracyPct >= 45) RadarAmber else SignalCoral,
                    modifier = Modifier.weight(1f),
                )
                MetricMiniTile(
                    label = "KAYMA MESAFESİ",
                    value = "${distanceFromCenter.roundToInt()}px",
                    subtitle = "Sapma",
                    accentColor = VoltCyan,
                    modifier = Modifier.weight(1f),
                )
                MetricMiniTile(
                    label = "HASSASİYET",
                    value = "x${String.format("%.2f", sensitivityMultiplier)}",
                    subtitle = if (state.compareBalancedInLab) "Dengelenmiş" else "Normal",
                    accentColor = if (state.compareBalancedInLab) LockEmerald else RadarAmber,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
