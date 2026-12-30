package com.example.ui.ai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TaktikUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalCard
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LockEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RadarAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.VoltCyan

private val PLAY_STYLES = listOf("Yakın Mesafe (Rush)", "Dürbün / Sprey", "Jiroskop Odaklı")
private val QUICK_PROMPTS = listOf(
    "M416 6x spreyi için önerin nedir?",
    "Cihaz ısınınca FPS düşmemesi için ne yapayım?",
    "1. şahıs (FPP) hassasiyetini kaç yapmalıyım?",
    "Jiroskop 400% vs 500% farkı nedir?",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiCoachScreen(
    state: TaktikUiState,
    aiViewModel: AiCoachViewModel,
    onBack: () -> Unit,
    onApplyRecommendation: (TacticalRecommendation) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val chatState by aiViewModel.chatState.collectAsStateWithLifecycle()
    val recState by aiViewModel.recommendationState.collectAsStateWithLifecycle()

    var selectedStyle by remember { mutableStateOf(PLAY_STYLES.first()) }
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_coach_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri dön",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = VoltCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Taktik Koç",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Canlı cihaz verisiyle performans & tepme analizi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = aiViewModel::clearChat,
                        modifier = Modifier.testTag("ai_coach_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Sohbeti temizle",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Structured Optimizer Card
                    item {
                        TacticalCard(borderColor = VoltCyan.copy(alpha = 0.45f)) {
                            SectionHeader(
                                title = "Akıllı Ayar Optimizasyonu",
                                subtitle = "Cihaz sıcaklığı ve ekran Hz verisine göre özel ayar üretir",
                                trailing = {
                                    StatusPill(
                                        text = "${state.stabilizer.targetHz} Hz",
                                        accentColor = LockEmerald,
                                    )
                                },
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                PLAY_STYLES.forEach { style ->
                                    val selected = selectedStyle == style
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedStyle = style },
                                        label = {
                                            Text(
                                                text = style,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = VoltCyan.copy(alpha = 0.2f),
                                            selectedLabelColor = VoltCyan,
                                        ),
                                        modifier = Modifier.testTag("ai_style_${PLAY_STYLES.indexOf(style)}"),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    aiViewModel.generateTacticalOptimization(selectedStyle, state)
                                },
                                enabled = recState !is AiRecommendationState.Loading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoltCyan,
                                    contentColor = ObsidianBg,
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_optimize_button"),
                            ) {
                                if (recState is AiRecommendationState.Loading) {
                                    CircularProgressIndicator(
                                        color = ObsidianBg,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Analiz ediliyor...", style = MaterialTheme.typography.titleSmall)
                                } else {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Cihazıma Özel Ayar Öner",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            when (val current = recState) {
                                is AiRecommendationState.Error -> {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = current.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SignalCoral,
                                        modifier = Modifier.testTag("ai_optimize_error"),
                                    )
                                }
                                is AiRecommendationState.Success -> {
                                    val rec = current.recommendation
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
                                            .background(LockEmerald.copy(alpha = 0.08f))
                                            .border(1.dp, LockEmerald.copy(alpha = 0.4f), MaterialTheme.shapes.medium)
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = rec.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${rec.recommendedHz} Hz · FPP -%${rec.fppReductionPct} · Dürbün -%${rec.scopeReductionPct} · Tepme -%${rec.recoilBalancePct} · Jiro %${rec.gyroTarget}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = LockEmerald,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        rec.tips.forEach { tip ->
                                            Text(
                                                text = "• $tip",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Button(
                                            onClick = { onApplyRecommendation(rec) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = LockEmerald,
                                                contentColor = ObsidianBg,
                                            ),
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("ai_apply_recommendation_button"),
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Öneriyi Ayarlara Uygula", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }

                    // Chat Bubbles
                    items(messages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (msg.isUser) 16.dp else 4.dp,
                                    bottomEnd = if (msg.isUser) 4.dp else 16.dp,
                                ),
                                color = if (msg.isUser) {
                                    VoltCyan.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (msg.isUser) VoltCyan.copy(alpha = 0.45f) else HairlineBorder,
                                ),
                                modifier = Modifier.widthIn(max = 320.dp),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (!msg.isUser) {
                                        Text(
                                            text = if (msg.isStreaming) "Taktik Koç · yazıyor..." else "Taktik Koç",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RadarAmber,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    if (chatState is AiChatState.Loading) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 6.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = VoltCyan,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Taktik Koç düşünüyor...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (chatState is AiChatState.Error) {
                        item {
                            val err = (chatState as AiChatState.Error).message
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalCoral,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .background(SignalCoral.copy(alpha = 0.12f))
                                    .padding(10.dp)
                                    .testTag("ai_chat_error"),
                            )
                        }
                    }
                }

                // Quick Prompts Row
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(QUICK_PROMPTS) { prompt ->
                        SuggestionChip(
                            onClick = { aiViewModel.sendMessage(prompt, state) },
                            label = {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            border = BorderStroke(1.dp, HairlineBorder),
                        )
                    }
                }

                // Chat Input Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "Taktik Koç'a sor...",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VoltCyan,
                            unfocusedBorderColor = HairlineBorder,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    aiViewModel.sendMessage(inputText, state)
                                    inputText = ""
                                }
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input"),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                aiViewModel.sendMessage(inputText, state)
                                inputText = ""
                            }
                        },
                        enabled = inputText.isNotBlank() &&
                            chatState !is AiChatState.Loading &&
                            chatState !is AiChatState.Streaming,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(VoltCyan)
                            .testTag("ai_chat_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Mesaj gönder",
                            tint = ObsidianBg,
                        )
                    }
                }
            }
        }
    }
}
