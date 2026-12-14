package vn.nhacnho

import android.content.Context
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.BetaThinkingConfigAdaptive
import com.anthropic.models.beta.messages.MessageCreateParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Một tin nhắn trong cuộc trò chuyện với Claude. */
data class ChatMsg(val fromUser: Boolean, val text: String, val time: Long = System.currentTimeMillis()) {
    fun toJson(): JSONObject = JSONObject().put("u", fromUser).put("t", text).put("time", time)

    companion object {
        fun fromJson(o: JSONObject) = ChatMsg(o.optBoolean("u"), o.optString("t"), o.optLong("time"))
    }
}

/** Các model Claude chọn được trong app (mặc định Opus 5.5). */
val CLAUDE_MODELS = listOf(
    "claude-opus-5-5" to "Claude Opus 5.5",
    "claude-sonnet-5-5" to "Claude Sonnet 5.5",
    "claude-haiku-5-5" to "Claude Haiku 5.5",
)

/**
 * Chat với Claude (Anthropic API).
 *
 * API key do người dùng tự nhập trong app, chỉ lưu trong SharedPreferences riêng của app trên máy
 * (không có trong mã nguồn). Lịch sử trò chuyện cũng lưu trên máy.
 */
object AiChat {
    private const val PREFS = "ai_chat"
    private const val MAX_SAVED = 200

    private val _messages = MutableStateFlow<List<ChatMsg>>(emptyList())
    val messages: StateFlow<List<ChatMsg>> = _messages
    private var loaded = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val arr = runCatching { JSONArray(prefs(ctx).getString("messages", "[]")) }.getOrElse { JSONArray() }
        _messages.value = (0 until arr.length()).map { ChatMsg.fromJson(arr.getJSONObject(it)) }
    }

    fun apiKey(ctx: Context): String = prefs(ctx).getString("api_key", "").orEmpty()
    fun setApiKey(ctx: Context, key: String) = prefs(ctx).edit().putString("api_key", key.trim()).apply()

    fun model(ctx: Context): String =
        prefs(ctx).getString("model", CLAUDE_MODELS.first().first) ?: CLAUDE_MODELS.first().first
    fun setModel(ctx: Context, m: String) = prefs(ctx).edit().putString("model", m).apply()

    fun setMessages(ctx: Context, list: List<ChatMsg>) {
        _messages.value = list
        val saved = list.takeLast(MAX_SAVED)
        prefs(ctx).edit().putString("messages", JSONArray().apply { saved.forEach { put(it.toJson()) } }.toString()).apply()
    }

    fun clear(ctx: Context) = setMessages(ctx, emptyList())

    private fun systemPrompt(): String = tr(
        "Bạn là trợ lý thân thiện trong app \"Nhắc nhở\" của một sinh viên. Trả lời bằng tiếng Việt, " +
            "ngắn gọn, rõ ràng; dùng gạch đầu dòng khi liệt kê. App hiển thị văn bản thuần nên hạn chế bảng.",
        "You are a friendly assistant inside a student's \"Reminders\" app. Reply in English, " +
            "concisely and clearly; use bullet points for lists. The app shows plain text, so avoid tables.",
    )

    /**
     * Gửi [history] (tin cuối là của người dùng) và nhận câu trả lời dạng stream.
     * [onText] được gọi với toàn bộ văn bản đã nhận tới lúc đó. Chạy trên luồng nền (blocking).
     * Trả về câu trả lời cuối cùng, hoặc ném [ChatError] với thông báo dễ hiểu.
     */
    fun reply(apiKey: String, model: String, history: List<ChatMsg>, onText: (String) -> Unit): String {
        val client = AnthropicOkHttpClient.builder().apiKey(apiKey).build()
        val b = MessageCreateParams.builder()
            .model(model)
            .maxTokens(16000L)
            .system(systemPrompt())
            .thinking(BetaThinkingConfigAdaptive.builder().build())
            // Bị bộ lọc an toàn từ chối thì máy chủ tự chuyển sang model dự phòng
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            .fallbacksDefault()
        // API cần tin đầu tiên là của người dùng và hai bên xen kẽ nhau: gộp các tin liền nhau cùng phía.
        val merged = mutableListOf<ChatMsg>()
        history.dropWhile { !it.fromUser }.filter { it.text.isNotBlank() }.forEach { m ->
            val last = merged.lastOrNull()
            if (last != null && last.fromUser == m.fromUser) merged[merged.lastIndex] = last.copy(text = last.text + "\n\n" + m.text)
            else merged += m
        }
        merged.forEach { m -> if (m.fromUser) b.addUserMessage(m.text) else b.addAssistantMessage(m.text) }

        val sb = StringBuilder()
        var refused = false
        var cutOff = false
        try {
            client.beta().messages().createStreaming(b.build()).use { stream ->
                stream.stream().forEach { ev ->
                    ev.contentBlockDelta().flatMap { it.delta().text() }.ifPresent { t ->
                        sb.append(t.text())
                        onText(sb.toString())
                    }
                    ev.messageDelta().flatMap { it.delta().stopReason() }.ifPresent { r ->
                        if (r == BetaStopReason.REFUSAL) refused = true
                        if (r == BetaStopReason.MAX_TOKENS) cutOff = true
                    }
                }
            }
        } catch (e: UnauthorizedException) {
            throw ChatError(tr("API key không đúng. Kiểm tra lại key trong ⚙.", "Invalid API key. Check it in ⚙."))
        } catch (e: PermissionDeniedException) {
            throw ChatError(tr("Key này không có quyền dùng model đã chọn.", "This key can't use the selected model."))
        } catch (e: RateLimitException) {
            throw ChatError(tr("Gửi nhanh quá hoặc hết hạn mức, thử lại sau ít phút.", "Rate limited or out of quota, try again shortly."))
        } catch (e: AnthropicServiceException) {
            throw ChatError(tr("Lỗi từ máy chủ (${e.statusCode()}): ", "Server error (${e.statusCode()}): ") + (e.message ?: ""))
        } catch (e: AnthropicIoException) {
            throw ChatError(tr("Không kết nối được. Kiểm tra mạng nhé.", "Couldn't connect. Check your network."))
        } catch (e: com.anthropic.errors.AnthropicException) {
            throw ChatError(tr("Có lỗi: ", "Error: ") + (e.message ?: e.javaClass.simpleName))
        } finally {
            client.close()
        }
        if (refused && sb.isBlank()) {
            throw ChatError(tr("Claude không trả lời câu này.", "Claude declined to answer this."))
        }
        if (cutOff) sb.append(tr("\n\n(…câu trả lời quá dài nên bị cắt)", "\n\n(…reply was cut off)"))
        return sb.toString().trim()
    }
}

class ChatError(msg: String) : Exception(msg)
