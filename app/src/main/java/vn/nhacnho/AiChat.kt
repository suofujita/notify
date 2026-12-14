package vn.nhacnho

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Một tin nhắn trong cuộc trò chuyện với AI. */
data class ChatMsg(val fromUser: Boolean, val text: String, val time: Long = System.currentTimeMillis()) {
    fun toJson(): JSONObject = JSONObject().put("u", fromUser).put("t", text).put("time", time)

    companion object {
        fun fromJson(o: JSONObject) = ChatMsg(o.optBoolean("u"), o.optString("t"), o.optLong("time"))
    }
}

/** Model Gemini gợi ý sẵn (đều có trong gói miễn phí của Google AI Studio). Mặc định: model đầu tiên. */
val GEMINI_MODELS = listOf(
    "gemini-3.8-flash" to "Gemini 3.8 Flash",
    "gemini-3.6-flash" to "Gemini 3.6 Flash",
    "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite",
)

/**
 * Chat với Gemini (Google AI Studio, gói miễn phí).
 *
 * API key do người dùng tự nhập trong app (lấy ở aistudio.google.com), chỉ lưu trong
 * SharedPreferences riêng của app trên máy, không có trong mã nguồn. Lịch sử chat cũng lưu trên máy.
 * Gọi thẳng REST API `streamGenerateContent` (SSE) bằng HttpURLConnection, không cần thư viện thêm.
 */
object AiChat {
    private const val PREFS = "ai_chat"
    private const val MAX_SAVED = 200
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta"

    private val _messages = MutableStateFlow<List<ChatMsg>>(emptyList())
    val messages: StateFlow<List<ChatMsg>> = _messages
    private var loaded = false
    @Volatile private var current: HttpURLConnection? = null

    /** Dừng câu trả lời đang nhận (bấm "Dừng"). */
    fun cancel() { current?.disconnect() }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val arr = runCatching { JSONArray(prefs(ctx).getString("messages", "[]")) }.getOrElse { JSONArray() }
        _messages.value = (0 until arr.length()).map { ChatMsg.fromJson(arr.getJSONObject(it)) }
        // Key Claude cũ (bản trước dùng Anthropic) không dùng được cho Gemini → xoá khỏi máy
        prefs(ctx).edit().remove("api_key").remove("model").apply()
    }

    fun apiKey(ctx: Context): String = prefs(ctx).getString("gemini_key", "").orEmpty()
    fun setApiKey(ctx: Context, key: String) = prefs(ctx).edit().putString("gemini_key", key.trim()).apply()

    fun model(ctx: Context): String =
        prefs(ctx).getString("gemini_model", null)?.takeIf { it.isNotBlank() } ?: GEMINI_MODELS.first().first
    fun setModel(ctx: Context, m: String) = prefs(ctx).edit().putString("gemini_model", m.trim()).apply()

    fun setMessages(ctx: Context, list: List<ChatMsg>) {
        _messages.value = list
        val saved = list.takeLast(MAX_SAVED)
        prefs(ctx).edit().putString("messages", JSONArray().apply { saved.forEach { put(it.toJson()) } }.toString()).apply()
    }

    fun clear(ctx: Context) = setMessages(ctx, emptyList())

    private fun systemPrompt(): String = tr(
        "Bạn là trợ lý thân thiện trong app \"Nhắc nhở\" của một sinh viên. Trả lời bằng tiếng Việt, " +
            "ngắn gọn, rõ ràng; dùng gạch đầu dòng khi liệt kê. App hiển thị văn bản thuần nên đừng dùng " +
            "định dạng Markdown như **in đậm**, # tiêu đề hay bảng.",
        "You are a friendly assistant inside a student's \"Reminders\" app. Reply in English, " +
            "concisely and clearly; use bullet points for lists. The app shows plain text, so don't use " +
            "Markdown formatting such as **bold**, # headings or tables.",
    )

    /** Danh sách model của key này có thể chat (generateContent), dạng "gemini-…". Chạy trên luồng nền. */
    fun listModels(apiKey: String): List<String> {
        val conn = open("$BASE/models?pageSize=200", apiKey, "GET")
        try {
            val body = readBody(conn)
            val arr = JSONObject(body).optJSONArray("models") ?: JSONArray()
            return (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { m ->
                    val methods = m.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                    (0 until methods.length()).any { methods.getString(it) == "generateContent" }
                }
                .map { it.optString("name").removePrefix("models/") }
                .filter { it.startsWith("gemini") && !it.contains("embedding") && !it.contains("image") && !it.contains("tts") }
                .sortedWith(compareBy({ !it.contains("flash") }, { it }))
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Gửi [history] (tin cuối là của người dùng) và nhận câu trả lời dạng stream.
     * [onText] được gọi với toàn bộ văn bản đã nhận tới lúc đó. Chạy trên luồng nền (blocking).
     * Trả về câu trả lời cuối cùng, hoặc ném [ChatError] với thông báo dễ hiểu.
     */
    fun reply(apiKey: String, model: String, history: List<ChatMsg>, onText: (String) -> Unit): String {
        // Gemini cần tin đầu là của người dùng, hai bên xen kẽ: gộp các tin liền nhau cùng phía.
        val merged = mutableListOf<ChatMsg>()
        history.dropWhile { !it.fromUser }.filter { it.text.isNotBlank() }.forEach { m ->
            val last = merged.lastOrNull()
            if (last != null && last.fromUser == m.fromUser) merged[merged.lastIndex] = last.copy(text = last.text + "\n\n" + m.text)
            else merged += m
        }
        val contents = JSONArray()
        merged.forEach { m ->
            contents.put(
                JSONObject()
                    .put("role", if (m.fromUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", m.text))),
            )
        }
        val req = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt()))))
            .put("contents", contents)

        val sb = StringBuilder()
        var blocked: String? = null
        var finish = ""
        val conn = open("$BASE/models/${model.trim()}:streamGenerateContent?alt=sse", apiKey, "POST")
        current = conn
        try {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.outputStream.use { it.write(req.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) throw errorFor(code, conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty())
            conn.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    if (!line.startsWith("data:")) return@forEach
                    val o = runCatching { JSONObject(line.removePrefix("data:").trim()) }.getOrNull() ?: return@forEach
                    o.optJSONObject("promptFeedback")?.optString("blockReason")?.takeIf { it.isNotEmpty() }?.let { blocked = it }
                    val cand = o.optJSONArray("candidates")?.optJSONObject(0) ?: return@forEach
                    cand.optString("finishReason").takeIf { it.isNotEmpty() }?.let { finish = it }
                    val parts = cand.optJSONObject("content")?.optJSONArray("parts") ?: return@forEach
                    var added = false
                    for (i in 0 until parts.length()) {
                        val p = parts.getJSONObject(i)
                        if (p.optBoolean("thought")) continue // phần "suy nghĩ" của model, không hiện
                        val t = p.optString("text")
                        if (t.isNotEmpty()) { sb.append(t); added = true }
                    }
                    if (added) onText(sb.toString())
                }
            }
        } catch (e: ChatError) {
            throw e
        } catch (e: IOException) {
            throw ChatError(tr("Không kết nối được. Kiểm tra mạng nhé.", "Couldn't connect. Check your network."))
        } finally {
            current = null
            conn.disconnect()
        }
        if (sb.isBlank()) {
            throw ChatError(
                when {
                    blocked != null || finish == "SAFETY" || finish == "PROHIBITED_CONTENT" ->
                        tr("Gemini không trả lời câu này (bộ lọc an toàn).", "Gemini declined to answer this (safety filter).")
                    else -> tr("Gemini không trả lời gì, thử hỏi lại nhé.", "Gemini returned nothing, try again.")
                },
            )
        }
        if (finish == "MAX_TOKENS") sb.append(tr("\n\n(…câu trả lời quá dài nên bị cắt)", "\n\n(…reply was cut off)"))
        return sb.toString().trim()
    }

    private fun open(url: String, apiKey: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 120_000
            // Gửi key qua header (không để trong URL)
            setRequestProperty("x-goog-api-key", apiKey.trim())
        }

    private fun readBody(conn: HttpURLConnection): String {
        val code = try { conn.responseCode } catch (e: IOException) {
            throw ChatError(tr("Không kết nối được. Kiểm tra mạng nhé.", "Couldn't connect. Check your network."))
        }
        if (code !in 200..299) throw errorFor(code, conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty())
        return conn.inputStream.bufferedReader().use { it.readText() }
    }

    /** Lỗi HTTP → câu dễ hiểu. */
    private fun errorFor(code: Int, body: String): ChatError {
        val err = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()
        val msg = err?.optString("message").orEmpty()
        val status = err?.optString("status").orEmpty()
        return ChatError(
            when {
                code == 400 && (msg.contains("API key", true) || status == "INVALID_ARGUMENT" && msg.contains("key", true)) ->
                    tr("API key không đúng. Kiểm tra lại key trong ⚙.", "Invalid API key. Check it in ⚙.")
                code == 401 || code == 403 ->
                    tr("Key không có quyền dùng Gemini API (hoặc khu vực chưa hỗ trợ). ", "This key can't use the Gemini API (or region unsupported). ") + msg
                code == 404 ->
                    tr("Không tìm thấy model này. Vào ⚙ → \"Tải danh sách model\" để chọn model khác.", "Model not found. Open ⚙ → \"Load model list\" to pick another.")
                code == 429 ->
                    tr("Hết lượt miễn phí tạm thời (giới hạn mỗi phút/ngày). Đợi một lúc hoặc đổi sang model Flash-Lite.", "Free quota reached for now (per-minute/day limit). Wait a bit or switch to Flash-Lite.")
                code >= 500 ->
                    tr("Máy chủ Gemini đang bận, thử lại sau ít phút.", "Gemini servers are busy, try again shortly.")
                else -> tr("Lỗi ($code): ", "Error ($code): ") + msg
            },
        )
    }
}

class ChatError(msg: String) : Exception(msg)
