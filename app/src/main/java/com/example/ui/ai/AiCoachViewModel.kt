package com.example.ui.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TaktikUiState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiCoachViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class CoachChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
)

data class TacticalRecommendation(
    val summary: String,
    val recommendedHz: Int,
    val globalReductionPct: Int,
    val tppReductionPct: Int,
    val fppReductionPct: Int,
    val scopeReductionPct: Int,
    val recoilBalancePct: Int,
    val gyroTarget: Int,
    val tips: List<String>,
)

sealed interface AiRecommendationState {
    data object Idle : AiRecommendationState
    data object Loading : AiRecommendationState
    data class Success(val recommendation: TacticalRecommendation) : AiRecommendationState
    data class Error(val message: String) : AiRecommendationState
}

sealed interface AiChatState {
    data object Idle : AiChatState
    data object Loading : AiChatState
    data object Streaming : AiChatState
    data class Error(val message: String) : AiChatState
}

class AiCoachViewModel : ViewModel() {

    private val systemPrompt: Content = content {
        text(
            "Sen TaktikHz adlı PUBG Mobile performans ve hassasiyet uygulamasının uzman Türkçe taktik koçusun. " +
                "Kısa, net, uygulanabilir ve tamamen Türkçe yanıt ver. " +
                "Ekran yenileme hızı (Hz), FPS kararlılığı, cihaz ısınması (thermal throttling), " +
                "1. şahıs (FPP), 3. şahıs (TPP), dürbün hassasiyeti azaltma ve mermi tepmesi dengeleme konularında yardımcı ol. " +
                "Önemli güvenlik kuralı: Asla hile, config dosyası düzenleme, bellek müdahalesi veya ban riski taşıyan yöntemler önerme. " +
                "PUBG Mobile resmi oyun içi jiroskop kaydırıcısının en fazla %400 desteklediğini, %500 hedef modunun yalnızca uygulama içi test ve kalibrasyon amaçlı olduğunu dürüstçe belirt.",
        )
    }

    private val recommendationSchema: Schema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Kısa Türkçe optimizasyon özeti"),
            "recommendedHz" to Schema.integer(description = "Önerilen ekran yenileme hızı (60, 90 veya 120)"),
            "globalReductionPct" to Schema.integer(description = "Genel azaltma yüzdesi (0-50)"),
            "tppReductionPct" to Schema.integer(description = "3. şahıs TPP azaltma yüzdesi (0-55)"),
            "fppReductionPct" to Schema.integer(description = "1. şahıs FPP azaltma yüzdesi (0-55)"),
            "scopeReductionPct" to Schema.integer(description = "Dürbün azaltma yüzdesi (0-60)"),
            "recoilBalancePct" to Schema.integer(description = "Mermi tepme dengeleme yüzdesi (0-50)"),
            "gyroTarget" to Schema.integer(description = "Hedef jiroskop değeri (400-500)"),
            "tips" to Schema.array(
                items = Schema.string(description = "Kısa Türkçe öneri maddesi"),
                description = "3 adet pratik taktik ipucu",
            ),
        ),
    )

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun createOptimizerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = recommendationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }
    private val primaryOptimizerModel by lazy {
        createOptimizerModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackOptimizerModel by lazy {
        createOptimizerModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val conversationHistory = mutableListOf<Content>()

    private val _messages = MutableStateFlow<List<CoachChatMessage>>(
        listOf(
            CoachChatMessage(
                isUser = false,
                text = "Merhaba! Cihaz sıcaklığın, ekran Hz değerin, FPP/dürbün tepme kontrolün veya 500% jiroskop kalibrasyonun hakkında bana her şeyi sorabilirsin.",
            ),
        ),
    )
    val messages: StateFlow<List<CoachChatMessage>> = _messages.asStateFlow()

    private val _chatState = MutableStateFlow<AiChatState>(AiChatState.Idle)
    val chatState: StateFlow<AiChatState> = _chatState.asStateFlow()

    private val _recommendationState = MutableStateFlow<AiRecommendationState>(AiRecommendationState.Idle)
    val recommendationState: StateFlow<AiRecommendationState> = _recommendationState.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildDeviceContextSummary(state: TaktikUiState): String {
        val t = state.telemetry
        val s = state.stabilizer
        val c = state.sensitivity
        return "Cihaz: ${t.modelName.ifBlank { "Bilinmiyor" }} (Android ${t.androidVersion}), " +
            "Ekran desteklenen Hz: ${state.availableHzOptions.joinToString("/")}, " +
            "Hedef Hz: ${s.targetHz}, Canlı FPS: ${"%.1f".format(state.fps.currentFps)}, " +
            "Sıcaklık: ${"%.1f".format(t.batteryTempC)}°C (${t.thermalState.label}), " +
            "RAM: %${t.ramUsedPercent} dolu, Shizuku: ${state.shizuku.status.label}, " +
            "Mevcut hassasiyet azaltma -> Genel:%${c.globalReductionPct}, TPP:%${c.tppReductionPct}, " +
            "FPP:%${c.fppReductionPct}, Dürbün:%${c.scopeReductionPct}, Tepme:%${c.recoilBalancePct}, " +
            "Jiroskop 500% Modu: ${if (c.gyroBoost500Enabled) "Açık (%${c.gyroBoostTarget})" else "Kapalı"}."
    }

    fun sendMessage(userText: String, state: TaktikUiState) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _chatState.value is AiChatState.Loading || _chatState.value is AiChatState.Streaming) {
            return
        }

        val userMsg = CoachChatMessage(isUser = true, text = trimmed)
        val assistantMsgId = UUID.randomUUID().toString()
        _messages.update { it + userMsg }
        _chatState.value = AiChatState.Loading

        val promptWithContext = if (conversationHistory.isEmpty()) {
            "[Cihaz Durumu]\n${buildDeviceContextSummary(state)}\n\n[Oyuncu Sorusu]\n$trimmed"
        } else {
            trimmed
        }

        viewModelScope.launch {
            try {
                val replyText = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                    _chatState.value = AiChatState.Loading
                    val chat = model.startChat(history = conversationHistory.toList())
                    val accumulated = StringBuilder()
                    var placeholderAdded = false

                    chat.sendMessageStream(promptWithContext).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            val snapshot = accumulated.toString()
                            if (!placeholderAdded) {
                                placeholderAdded = true
                                _chatState.value = AiChatState.Streaming
                                _messages.update {
                                    it + CoachChatMessage(
                                        id = assistantMsgId,
                                        isUser = false,
                                        text = snapshot,
                                        isStreaming = true,
                                    )
                                }
                            } else {
                                _messages.update { list ->
                                    list.map { m ->
                                        if (m.id == assistantMsgId) m.copy(text = snapshot) else m
                                    }
                                }
                            }
                        }
                    }
                    accumulated.toString()
                }

                if (replyText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(promptWithContext) })
                    conversationHistory.add(content("model") { text(replyText) })
                    _messages.update { list ->
                        val exists = list.any { it.id == assistantMsgId }
                        if (exists) {
                            list.map { m ->
                                if (m.id == assistantMsgId) m.copy(text = replyText, isStreaming = false) else m
                            }
                        } else {
                            list + CoachChatMessage(id = assistantMsgId, isUser = false, text = replyText)
                        }
                    }
                    _chatState.value = AiChatState.Idle
                } else {
                    _chatState.value = AiChatState.Error("Koç boş yanıt döndürdü. Lütfen tekrar deneyin.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat streaming timed out after fallback", e)
                _chatState.value = AiChatState.Error("Yanıt süresi doldu. Lütfen tekrar deneyin.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatState.value = AiChatState.Error(
                    e.localizedMessage ?: "Yanıt alınamadı. Bağlantınızı kontrol edin.",
                )
            }
        }
    }

    fun generateTacticalOptimization(playStyle: String, state: TaktikUiState) {
        if (_recommendationState.value is AiRecommendationState.Loading) return
        _recommendationState.value = AiRecommendationState.Loading

        val prompt = buildString {
            appendLine("Aşağıdaki cihaz ve oyuncu verilerine göre en stabil, az tepmeli PUBG Mobile ayarlarını JSON olarak üret:")
            appendLine(buildDeviceContextSummary(state))
            appendLine("Oyun tarzı: $playStyle")
            appendLine("Önerilen Hz değerini cihazın desteklediği Hz listesine uygun seç (60, 90 veya 120).")
        }

        viewModelScope.launch {
            try {
                val jsonString = runWithFallback(primaryOptimizerModel, fallbackOptimizerModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                }

                if (jsonString.isBlank()) {
                    _recommendationState.value = AiRecommendationState.Error("Optimizasyon verisi boş döndü.")
                    return@launch
                }

                val json = JSONObject(jsonString)
                val tipsJson = json.optJSONArray("tips")
                val tips = buildList {
                    if (tipsJson != null) {
                        for (i in 0 until tipsJson.length()) {
                            val item = tipsJson.optString(i).trim()
                            if (item.isNotEmpty()) add(item)
                        }
                    }
                }
                val recommendation = TacticalRecommendation(
                    summary = json.optString("summary", "Cihazınıza uygun dengeli ayar profili hazır."),
                    recommendedHz = json.optInt("recommendedHz", state.stabilizer.targetHz).coerceIn(60, 165),
                    globalReductionPct = json.optInt("globalReductionPct", 12).coerceIn(0, 50),
                    tppReductionPct = json.optInt("tppReductionPct", 18).coerceIn(0, 55),
                    fppReductionPct = json.optInt("fppReductionPct", 26).coerceIn(0, 55),
                    scopeReductionPct = json.optInt("scopeReductionPct", 30).coerceIn(0, 60),
                    recoilBalancePct = json.optInt("recoilBalancePct", 24).coerceIn(0, 50),
                    gyroTarget = json.optInt("gyroTarget", 400).coerceIn(400, 500),
                    tips = tips,
                )
                _recommendationState.value = AiRecommendationState.Success(recommendation)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Optimization timed out after fallback", e)
                _recommendationState.value = AiRecommendationState.Error("Analiz süresi doldu. Lütfen tekrar deneyin.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Optimization generation failed", e)
                _recommendationState.value = AiRecommendationState.Error(
                    e.localizedMessage ?: "Optimizasyon hesaplanamadı.",
                )
            }
        }
    }

    fun clearChat() {
        conversationHistory.clear()
        _messages.value = listOf(
            CoachChatMessage(
                isUser = false,
                text = "Sohbet temizlendi. Yeni bir soru sorabilir veya üstten otomatik ayar analizi başlatabilirsin.",
            ),
        )
        _chatState.value = AiChatState.Idle
    }
}
