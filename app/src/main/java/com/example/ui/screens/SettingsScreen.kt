package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistItem
import com.example.data.TaktikUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LockEmerald
import com.example.ui.theme.RadarAmber
import com.example.ui.theme.VoltCyan

@Composable
fun SettingsScreen(
    state: TaktikUiState,
    onToggleChecklist: (ChecklistItem) -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onOpenDeveloperSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onLaunchPubg: () -> Unit,
    onSelectHz: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val completedCount = state.checklist.count { it.checked }
    val totalCount = state.checklist.size.coerceAtLeast(1)
    val progress = completedCount.toFloat() / totalCount.toFloat()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // System Shortcuts for True System-Wide Hz & FPS Stability
        item {
            TacticalCard {
                SectionHeader(
                    title = "Sistem Optimizasyon Kısayolları",
                    subtitle = "Ekran yenileme hızı ve pil kısıtlamalarını sistemden açın",
                )
                Spacer(modifier = Modifier.height(10.dp))
                ShortcutRow(
                    icon = Icons.Rounded.DisplaySettings,
                    title = "Ekran Yenileme Hızı (Hz) Ayarı",
                    subtitle = "Sistem genelinde 90Hz / 120Hz sabit yenileme seçin",
                    accentColor = VoltCyan,
                    testTag = "shortcut_display_settings",
                    onClick = onOpenDisplaySettings,
                )
                Spacer(modifier = Modifier.height(8.dp))
                ShortcutRow(
                    icon = Icons.Rounded.DeveloperMode,
                    title = "Geliştirici Seçenekleri",
                    subtitle = "Pencere animasyonlarını 0.5x yapın ve maksimum Hz kilitleyin",
                    accentColor = RadarAmber,
                    testTag = "shortcut_dev_settings",
                    onClick = onOpenDeveloperSettings,
                )
                Spacer(modifier = Modifier.height(8.dp))
                ShortcutRow(
                    icon = Icons.Rounded.BatterySaver,
                    title = "Pil Optimizasyonu İstisnası",
                    subtitle = "Arka plan kısıtlamaları nedeniyle oluşan takılmaları azaltın",
                    accentColor = LockEmerald,
                    testTag = "shortcut_battery_settings",
                    onClick = onOpenBatterySettings,
                )
                Spacer(modifier = Modifier.height(8.dp))
                ShortcutRow(
                    icon = Icons.Rounded.PlayArrow,
                    title = "PUBG Mobile Başlat",
                    subtitle = if (state.telemetry.pubgInstalledPackage != null) {
                        "Yüklü paket algılandı: ${state.telemetry.pubgInstalledPackage}"
                    } else {
                        "Cihazda PUBG Mobile algılanamadı"
                    },
                    accentColor = if (state.telemetry.pubgInstalledPackage != null) LockEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    testTag = "shortcut_launch_pubg",
                    onClick = onLaunchPubg,
                )
            }
        }

        // Pre-Game Anti-Lag Checklist
        item {
            TacticalCard {
                SectionHeader(
                    title = "Oyun Öncesi Kasma Önleme Listesi",
                    subtitle = "$completedCount / $totalCount adım tamamlandı",
                    trailing = {
                        StatusPill(
                            text = if (completedCount == totalCount) "HAZIR" else "%${(progress * 100).toInt()}",
                            accentColor = if (completedCount == totalCount) LockEmerald else VoltCyan,
                        )
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (completedCount == totalCount) LockEmerald else VoltCyan,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
            }
        }

        items(state.checklist, key = { it.id }) { item ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onToggleChecklist(item) }
                    .testTag("checklist_${item.id}"),
                shape = MaterialTheme.shapes.medium,
                color = if (item.checked) LockEmerald.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (item.checked) LockEmerald.copy(alpha = 0.45f) else HairlineBorder,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (item.checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (item.checked) "Tamamlandı" else "Bekliyor",
                        tint = if (item.checked) LockEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.impactLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.checked) LockEmerald else RadarAmber,
                    )
                }
            }
        }

        // Hardware Display Modes Table
        item {
            TacticalCard {
                SectionHeader(
                    title = "Desteklenen Ekran Modları",
                    subtitle = "Cihaz donanımından okunan gerçek panel modları",
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (state.supportedModes.isEmpty()) {
                    Text(
                        text = "Ekran modları okunuyor...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.supportedModes.forEach { mode ->
                            val isSelected = state.stabilizer.targetHz == mode.roundedHz
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(
                                        if (isSelected) VoltCyan.copy(alpha = 0.12f)
                                        else MaterialTheme.colorScheme.surfaceContainerLowest,
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) VoltCyan.copy(alpha = 0.55f) else HairlineBorder,
                                        MaterialTheme.shapes.medium,
                                    )
                                    .clickable { onSelectHz(mode.roundedHz) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = null,
                                        tint = if (isSelected) VoltCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${mode.width} × ${mode.height}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "${String.format("%.1f", mode.refreshRate)} Hz",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) LockEmerald else VoltCyan,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Honest Security & Ban-Free Compliance Card
        item {
            TacticalCard(
                borderColor = LockEmerald.copy(alpha = 0.4f),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = "Güvenli çalışma bilgisi",
                        tint = LockEmerald,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Güvenli Çalışma ve Ban Koruması",
                        style = MaterialTheme.typography.titleMedium,
                        color = LockEmerald,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "TaktikHz oyun dosyalarına, belleğe veya dokunmatik sürücüsüne müdahale etmez; yalnızca resmi Android Display, Kararlı Performans ve ADPF (PerformanceHintManager) API'lerini kullanır. Hesap yasaklanma (ban) riski taşımaz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ShortcutRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, HairlineBorder, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
