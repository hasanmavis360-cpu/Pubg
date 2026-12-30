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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ComputedSensitivityEntry
import com.example.data.ProPreset
import com.example.data.SavedProfile
import com.example.data.ScopeSlot
import com.example.data.SensitivityCalculator
import com.example.data.SensitivityCategory
import com.example.data.TaktikUiState
import com.example.firebase.CloudProfile
import com.example.firebase.CloudUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LockEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RadarAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.VoltCyan
import kotlin.math.roundToInt

@Composable
fun SensitivityScreen(
    state: TaktikUiState,
    onApplyPreset: (ProPreset) -> Unit,
    onUpdateSliders: (global: Int?, tpp: Int?, fpp: Int?, scope: Int?, recoil: Int?) -> Unit,
    onSelectCategory: (SensitivityCategory) -> Unit,
    onToggleGyro: (Boolean) -> Unit,
    onToggleGyroBoost500: (Boolean) -> Unit,
    onChangeGyroTarget: (Int) -> Unit,
    onApplyGyro500All: () -> Unit,
    onAdjustBase: (SensitivityCategory, ScopeSlot, Int) -> Unit,
    onResetDefaults: () -> Unit,
    onSaveProfile: (String) -> Unit,
    onLoadProfile: (SavedProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onCopyTable: () -> Unit,
    onShareTable: () -> Unit,
    onOpenGameLauncher: () -> Unit,
    cloudProfilesState: CloudUiState<List<CloudProfile>> = CloudUiState.Loading,
    isCloudSyncing: Boolean = false,
    onSyncAllToCloud: () -> Unit = {},
    onLoadCloudProfile: (CloudProfile) -> Unit = {},
    onDeleteCloudProfile: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val config = state.sensitivity
    val entries = remember(config) {
        SensitivityCalculator.computeAllForCategory(config, config.activeCategory)
    }
    val avgStability = remember(entries) {
        if (entries.isNotEmpty()) entries.map { it.stabilityScore }.average().roundToInt() else 70
    }
    var showSaveDialog by remember { mutableStateOf(false) }
    var profileNameInput by remember { mutableStateOf("") }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Profili Kaydet", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text(
                        text = "TPP, 1. Şahıs (FPP) ve dürbün tepme azaltma ayarlarınıza isim verin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = profileNameInput,
                        onValueChange = { if (it.length <= 24) profileNameInput = it },
                        singleLine = true,
                        label = { Text("Profil adı (ör. M416 6x)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (profileNameInput.isNotBlank()) {
                            onSaveProfile(profileNameInput)
                            profileNameInput = ""
                            showSaveDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_save_profile_button"),
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("İptal")
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Quick Actions
        item {
            TacticalCard(
                borderColor = RadarAmber.copy(alpha = 0.4f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tepme Azaltıcı & Dengeleyici",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Hem 1. şahıs (TPP/FPP) hem dürbünde kayma ve sekme kontrolü",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = SensitivityCalculator.stabilityLabel(avgStability),
                        accentColor = if (avgStability >= 80) LockEmerald else RadarAmber,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onCopyTable,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoltCyan,
                            contentColor = ObsidianBg,
                        ),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_sensitivity_button"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kopyala", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onShareTable,
                        border = BorderStroke(1.dp, VoltCyan.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VoltCyan),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_sensitivity_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paylaş", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showSaveDialog = true },
                        border = BorderStroke(1.dp, RadarAmber.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RadarAmber),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_profile_button"),
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kaydet", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                }
            }
        }

        // Pro Presets Carousel
        item {
            SectionHeader(
                title = "Hazır Tepme Profilleri",
                subtitle = "Tek dokunuşla dengelenmiş ayar kombinasyonları",
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(SensitivityCalculator.proPresets) { preset ->
                    val active = config.activePresetId == preset.id
                    Surface(
                        modifier = Modifier
                            .width(176.dp)
                            .clip(MaterialTheme.shapes.large)
                            .clickable { onApplyPreset(preset) }
                            .testTag("preset_${preset.id}_card"),
                        shape = MaterialTheme.shapes.large,
                        color = if (active) VoltCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (active) VoltCyan else HairlineBorder),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = preset.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) VoltCyan else RadarAmber,
                                )
                                if (active) {
                                    Icon(
                                        imageVector = Icons.Rounded.TrackChanges,
                                        contentDescription = "Seçili profil",
                                        tint = VoltCyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "FPP -%${preset.fppReductionPct} · Dürbün -%${preset.scopeReductionPct}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Master Reduction & Recoil Balancing Sliders
        item {
            TacticalCard {
                SectionHeader(
                    title = "Azaltma ve Dengeleme Ayarları",
                    subtitle = "1. şahıs, 3. şahıs ve dürbünleri ayrı ayrı kısın",
                    trailing = {
                        IconButton(
                            onClick = onResetDefaults,
                            modifier = Modifier.testTag("reset_sensitivity_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Hassasiyetleri sıfırla",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))

                ReductionSliderRow(
                    title = "1. Şahıs (FPP) Azaltma",
                    subtitle = "Birinci şahıs dürbünsüz bakış ve nişan kontrolü",
                    value = config.fppReductionPct,
                    range = 0..55,
                    accentColor = RadarAmber,
                    testTag = "slider_fpp_reduction",
                    onValueChange = { onUpdateSliders(null, null, it, null, null) },
                )
                ReductionSliderRow(
                    title = "Dürbün (Lazer / 2x–8x) Azaltma",
                    subtitle = "Dürbün açıkken yüksek yakınlaştırmalı mikro kontrol",
                    value = config.scopeReductionPct,
                    range = 0..60,
                    accentColor = VoltCyan,
                    testTag = "slider_scope_reduction",
                    onValueChange = { onUpdateSliders(null, null, null, it, null) },
                )
                ReductionSliderRow(
                    title = "3. Şahıs (TPP) Azaltma",
                    subtitle = "Omuz kamerasında ani savrulmaları yumuşatır",
                    value = config.tppReductionPct,
                    range = 0..55,
                    accentColor = VoltCyan,
                    testTag = "slider_tpp_reduction",
                    onValueChange = { onUpdateSliders(null, it, null, null, null) },
                )
                ReductionSliderRow(
                    title = "Mermi Tepme Dengeleme Gücü",
                    subtitle = "Ateş (ADS) sırasında dikey sıçramayı bastırır",
                    value = config.recoilBalancePct,
                    range = 0..50,
                    accentColor = LockEmerald,
                    testTag = "slider_recoil_balance",
                    onValueChange = { onUpdateSliders(null, null, null, null, it) },
                )
                ReductionSliderRow(
                    title = "Genel Düşürme Çarpanı",
                    subtitle = "Tüm modlara yumuşak taban sönümleme uygular",
                    value = config.globalReductionPct,
                    range = 0..50,
                    accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    testTag = "slider_global_reduction",
                    onValueChange = { onUpdateSliders(it, null, null, null, null) },
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Jiroskop Hassasiyetini Dahil Et",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = config.gyroEnabled,
                        onCheckedChange = onToggleGyro,
                        modifier = Modifier.testTag("gyro_include_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = VoltCyan,
                        ),
                    )
                }
            }
        }

        // Dedicated 500% Gyroscope Boost Card
        item {
            TacticalCard(
                borderColor = if (config.gyroBoost500Enabled) RadarAmber.copy(alpha = 0.65f) else HairlineBorder,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "500% Jiroskop Modu",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (config.gyroBoost500Enabled) RadarAmber else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Hedef jiroskop hızını %400–%500 aralığına yükseltir",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = config.gyroBoost500Enabled,
                        onCheckedChange = onToggleGyroBoost500,
                        modifier = Modifier.testTag("gyro_500_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = RadarAmber,
                        ),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Jiroskop Tavan Hedefi",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "%${config.gyroBoostTarget}",
                        style = MaterialTheme.typography.labelLarge,
                        color = RadarAmber,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(RadarAmber.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Slider(
                    value = config.gyroBoostTarget.toFloat(),
                    onValueChange = { onChangeGyroTarget(it.roundToInt()) },
                    valueRange = 400f..500f,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = RadarAmber,
                        activeTrackColor = RadarAmber,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.testTag("gyro_target_slider"),
                )
                Button(
                    onClick = onApplyGyro500All,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RadarAmber,
                        contentColor = ObsidianBg,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("apply_gyro_500_button"),
                ) {
                    Text(
                        text = "Jiroskobu %500 Yap",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Not: PUBG Mobile resmi oyun içi kaydırıcısı en fazla %400 destekler. Oyun dosyalarına müdahale ban riski taşıdığı için %500 gerçek sensör tepkisini \"Test Alanı\" sekmesindeki canlı jiroskop modunda deneyebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Category Tabs
        item {
            val visibleCategories = if (config.gyroEnabled) {
                SensitivityCategory.entries
            } else {
                listOf(SensitivityCategory.CAMERA, SensitivityCategory.ADS)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, HairlineBorder, MaterialTheme.shapes.medium)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                visibleCategories.forEach { cat ->
                    val selected = config.activeCategory == cat
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (selected) VoltCyan else Color.Transparent)
                            .clickable { onSelectCategory(cat) }
                            .testTag("cat_${cat.name.lowercase()}_tab"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cat.shortLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) ObsidianBg else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Computed Scope & TPP/FPP Table
        items(entries, key = { "${config.activeCategory.name}_${it.slot.id}" }) { entry ->
            SensitivitySlotCard(
                entry = entry,
                onDecrease = {
                    val step = if (config.activeCategory == SensitivityCategory.GYRO) -10 else -2
                    onAdjustBase(config.activeCategory, entry.slot, step)
                },
                onIncrease = {
                    val step = if (config.activeCategory == SensitivityCategory.GYRO) 10 else 2
                    onAdjustBase(config.activeCategory, entry.slot, step)
                },
            )
        }

        // Saved User Profiles (Cloud + Local)
        item {
            TacticalCard(
                borderColor = VoltCyan.copy(alpha = 0.35f),
            ) {
                SectionHeader(
                    title = "Bulut Profillerim",
                    subtitle = when (cloudProfilesState) {
                        is CloudUiState.Loading -> "Bulut senkronize ediliyor..."
                        is CloudUiState.Error -> cloudProfilesState.message
                        is CloudUiState.Success -> "${cloudProfilesState.data.size} profil hesabınızda yedekli"
                    },
                    trailing = {
                        StatusPill(
                            text = if (isCloudSyncing) "EŞİTLENİYOR" else "BULUT",
                            accentColor = if (cloudProfilesState is CloudUiState.Error) SignalCoral else VoltCyan,
                        )
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                when (cloudProfilesState) {
                    is CloudUiState.Loading -> {
                        Text(
                            text = "Bulut profilleri yükleniyor...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is CloudUiState.Error -> {
                        Text(
                            text = cloudProfilesState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SignalCoral,
                        )
                    }
                    is CloudUiState.Success -> {
                        val cloudList = cloudProfilesState.data
                        if (cloudList.isEmpty()) {
                            Text(
                                text = "Hesabınızda henüz yedeklenmiş profil yok. Yeni kaydettiğiniz profiller otomatik olarak buraya eklenir.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                cloudList.forEach { profile ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
                                            .background(VoltCyan.copy(alpha = 0.06f))
                                            .border(1.dp, VoltCyan.copy(alpha = 0.28f), MaterialTheme.shapes.medium)
                                            .clickable { onLoadCloudProfile(profile) }
                                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp)
                                            .testTag("cloud_profile_${profile.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CloudDone,
                                            contentDescription = null,
                                            tint = VoltCyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = profile.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "${profile.targetHz} Hz · FPP -%${profile.fppReductionPct} · Dürbün -%${profile.scopeReductionPct}" +
                                                    if (profile.gyroBoost500) " · %${profile.gyroBoostTarget} Jiro" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteCloudProfile(profile.id) },
                                            modifier = Modifier.testTag("delete_cloud_profile_${profile.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Bulut profilini sil",
                                                tint = SignalCoral,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (state.savedProfiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onSyncAllToCloud,
                        enabled = !isCloudSyncing,
                        border = BorderStroke(1.dp, VoltCyan.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VoltCyan),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_all_profiles_button"),
                    ) {
                        Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Yerel Profilleri Buluta Yedekle", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item {
            TacticalCard {
                SectionHeader(
                    title = "Kayıtlı Profillerim (Cihaz)",
                    subtitle = "${state.savedProfiles.size} özel profil cihazda saklanıyor",
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (state.savedProfiles.isEmpty()) {
                    Text(
                        text = "Henüz özel profil kaydetmediniz. Ayarlarınızı düzenleyip üstteki \"Kaydet\" düğmesiyle saklayabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.savedProfiles.forEach { profile ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .border(1.dp, HairlineBorder, MaterialTheme.shapes.medium)
                                    .clickable { onLoadProfile(profile) }
                                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "TPP -%${profile.tppReductionPct} · FPP -%${profile.fppReductionPct} · Dürbün -%${profile.scopeReductionPct}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteProfile(profile.id) },
                                    modifier = Modifier.testTag("delete_profile_${profile.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Profili sil",
                                        tint = SignalCoral,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Proceed to Game Engine Launcher after configuring settings
        item {
            Button(
                onClick = onOpenGameLauncher,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LockEmerald,
                    contentColor = ObsidianBg,
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sens_open_engine_button"),
            ) {
                Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Ayarları Tamamla · Oyun Motorunu Aç",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ReductionSliderRow(
    title: String,
    subtitle: String,
    value: Int,
    range: IntRange,
    accentColor: Color,
    testTag: String,
    onValueChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "-%$value",
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun SensitivitySlotCard(
    entry: ComputedSensitivityEntry,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val highlightColor = when {
        entry.slot.isFpp -> RadarAmber
        entry.slot.isTpp -> VoltCyan
        else -> LockEmerald
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (entry.slot.isFpp) RadarAmber.copy(alpha = 0.45f) else HairlineBorder,
        ),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(highlightColor.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = entry.slot.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = highlightColor,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = entry.slot.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (entry.deltaPercent > 0) "+${entry.deltaPercent}%" else "${entry.deltaPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (entry.deltaPercent > 0) RadarAmber else LockEmerald,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Base value adjustment steppers (48dp touch targets!)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDecrease,
                        modifier = Modifier.testTag("dec_${entry.slot.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Temel değeri azalt",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "TEMEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "%${entry.baseValue}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onIncrease,
                        modifier = Modifier.testTag("inc_${entry.slot.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Temel değeri artır",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Target Balanced Reduced Value
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "ÖNERİLEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = highlightColor,
                    )
                    Text(
                        text = "%${entry.balancedValue}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = highlightColor,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (entry.stabilityScore / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = if (entry.stabilityScore >= 82) LockEmerald else VoltCyan,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        }
    }
}
