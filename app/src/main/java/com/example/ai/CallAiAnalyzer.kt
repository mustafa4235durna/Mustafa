package com.example.ai

import android.util.Log
import com.example.data.CallRecording
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

data class CallAnalysisResult(
    val suggestedTitle: String,
    val summary: String,
    val actionItems: List<String>,
    val keyHighlights: String
)

sealed interface AiAnalysisUiState {
    data object Idle : AiAnalysisUiState
    data class Loading(val recording: CallRecording) : AiAnalysisUiState
    data class Success(
        val recording: CallRecording,
        val result: CallAnalysisResult
    ) : AiAnalysisUiState
    data class Error(
        val recording: CallRecording,
        val message: String
    ) : AiAnalysisUiState
}

class CallAiAnalyzer {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "suggestedTitle" to Schema.string(
                description = "Kısa ve açıklayıcı Türkçe görüşme başlığı (en fazla 40 karakter)"
            ),
            "summary" to Schema.string(
                description = "Ses kaydının net ve anlaşılır Türkçe özeti"
            ),
            "actionItems" to Schema.array(
                items = Schema.string(),
                description = "Görüşmede geçen yapılacak işler, randevular veya hatırlatmalar listesi"
            ),
            "keyHighlights" to Schema.string(
                description = "Görüşmeden öne çıkan önemli cümleler veya konuşma dökümü özeti"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = analysisSchema
            }
        )
    }

    suspend fun analyzeRecording(recording: CallRecording): CallAnalysisResult {
        val file = File(recording.filePath)
        if (!file.exists() || file.length() == 0L) {
            throw IllegalStateException("Ses dosyası cihazda bulunamadı veya boş.")
        }
        if (file.length() > MAX_INLINE_AUDIO_BYTES) {
            throw IllegalStateException("Ses dosyası 20 MB sınırını aşıyor.")
        }

        val audioBytes = withContext(Dispatchers.IO) {
            file.readBytes()
        }

        val prompt = """
            Sen Mumu Kaydedici uygulamasının akıllı çağrı analiz asistanısın.
            Ekteki telefon görüşmesi / ses kaydını dikkatlice dinle ve Türkçe olarak analiz et.
            - suggestedTitle: Konuşmanın konusunu özetleyen kısa bir başlık yaz.
            - summary: Görüşmede nelerin konuşulduğunu 2-4 cümleyle özetle.
            - actionItems: Varsa verilen sözler, tarihler veya yapılacak adımları maddeler halinde çıkar (yoksa boş liste döndür).
            - keyHighlights: Önemli detayları veya kısa konuşma dökümünü ekle.
            Sadece ses kaydında gerçekten duyduğun bilgilere dayan.
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        inlineData(audioBytes, "audio/mp4")
                        text(prompt)
                    }
                )
            }

            val jsonText = response.text
                ?: throw IllegalStateException("Gemini boş bir yanıt döndürdü.")

            val json = JSONObject(jsonText)
            val suggestedTitle = json.optString("suggestedTitle", recording.title)
                .ifBlank { recording.title }
            val summary = json.optString("summary", "")
            val keyHighlights = json.optString("keyHighlights", "")
            val itemsArray = json.optJSONArray("actionItems")
            val actionItems = if (itemsArray != null) {
                (0 until itemsArray.length())
                    .map { itemsArray.optString(it).trim() }
                    .filter { it.isNotEmpty() }
            } else {
                emptyList()
            }

            CallAnalysisResult(
                suggestedTitle = suggestedTitle,
                summary = summary,
                actionItems = actionItems,
                keyHighlights = keyHighlights
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini audio analysis timed out", e)
            throw IllegalStateException("Analiz 60 saniye içinde tamamlanamadı. Lütfen tekrar deneyin.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini audio analysis failed", e)
            throw e
        }
    }

    companion object {
        private const val TAG = "CallAiAnalyzer"
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val MAX_INLINE_AUDIO_BYTES = 19L * 1024L * 1024L
    }
}
