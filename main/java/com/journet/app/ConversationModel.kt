package com.journet.app

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

// ═════════════════════════════════════════════════════════════
//  MODULE HỘI THOẠI 1-1 (mở khi bấm 1 dòng ở tab Tin nhắn)
//  Kotlin chỉ giữ state + vẽ UI (ConversationScreen.kt).
//  Logic nằm trong Python: app/src/main/python/conversation_backend.py
// ═════════════════════════════════════════════════════════════

/**
 * Cấu hình AI. API_KEY rỗng + API_URL mặc định = tắt AI (đối phương trả lời bằng câu mẫu).
 * CẢNH BÁO: key để trong app có thể bị trích ra từ file APK. Chỉ dùng để thử.
 * Khi phát hành: dựng 1 server trung gian giữ key, rồi đặt API_URL = địa chỉ server đó và để API_KEY rỗng.
 */
object AiConfig {
    const val API_KEY = ""
    const val API_URL = "https://api.anthropic.com/v1/messages"
    const val MODEL = "claude-haiku-5-5"
}

/** Route riêng của module hội thoại. Tên + avatar đi kèm route để màn luôn có dữ liệu header. */
object ConversationRoutes {
    const val ARG_ID = "id"
    const val ARG_NAME = "name"
    const val ARG_AVATAR = "avatar"

    const val PATTERN = "conversation/{$ARG_ID}?$ARG_NAME={$ARG_NAME}&$ARG_AVATAR={$ARG_AVATAR}"

    val ARGS = listOf(
        navArgument(ARG_ID) { type = NavType.IntType },
        navArgument(ARG_NAME) { type = NavType.StringType; defaultValue = "" },
        navArgument(ARG_AVATAR) { type = NavType.StringType; defaultValue = "" },
    )

    /** Dùng: nav.navigate(ConversationRoutes.open(chat.id, chat.name, chat.avatar)) */
    fun open(id: Int, name: String, avatar: String): String =
        "conversation/$id?$ARG_NAME=${Uri.encode(name)}&$ARG_AVATAR=${Uri.encode(avatar)}"
}

/** Cảm xúc đã gộp theo emoji: count = số người thả, mine = có bạn trong đó */
data class ConvReactionUi(val emoji: String, val count: Int, val mine: Boolean)

/**
 * 1 phần tử trong danh sách hội thoại.
 * kind = "date": chỉ dùng [label] (vd "Hôm nay, 14:32")
 * kind = "msg" : type = text | image | voice
 */
data class ConvItemUi(
    val key: String,
    val id: Int = 0,               // id tin nhắn trong Python (dùng khi thả cảm xúc)
    val kind: String,
    val label: String = "",
    val type: String = "text",
    val text: String = "",
    val me: Boolean = false,
    val time: String = "",
    val showTime: Boolean = false,
    val status: String = "sent",   // sent | seen
    val imageUrl: String = "",
    val voiceSec: Int = 0,
    val wave: List<Int> = emptyList(),
    val reactions: List<ConvReactionUi> = emptyList(),
)

class ConversationViewModel : ViewModel() {

    var items by mutableStateOf<List<ConvItemUi>>(emptyList())
        private set
    var typing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** true khi đã cấu hình AI → header hiện nhãn "AI" */
    var aiOn by mutableStateOf(false)
        private set

    private var appContext: Context? = null
    private var chatId: Int = -1
    private var chatName: String = ""

    /** Gọi 1 lần từ ConversationScreen: khởi động Python rồi tải hội thoại. */
    fun start(context: Context, id: Int, name: String) {
        if (appContext != null) return
        appContext = context.applicationContext
        chatId = id
        chatName = name
        viewModelScope.launch {
            try {
                py("configure", AiConfig.API_KEY, AiConfig.API_URL, AiConfig.MODEL)
                applyPayload(py("get_messages", id))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = "Python: ${e.message}"
            }
        }
    }

    fun sendText(text: String) {
        if (text.isBlank()) return
        call(fn = "send_text", args = arrayOf(chatId, text), replyAfter = true)
    }

    /** Thả cảm xúc vào 1 tin. Chọn lại đúng emoji đang thả = gỡ; chọn emoji khác = đổi. */
    fun react(msgId: Int, emoji: String) {
        call(fn = "react", args = arrayOf(chatId, msgId, emoji))
    }

    fun sendImage(uri: Uri) {
        call(fn = "send_image", args = arrayOf(chatId, uri.toString()), replyAfter = true)
    }

    /** Gọi Python, cập nhật UI; nếu replyAfter thì hiện "đang nhập…" rồi nhận câu trả lời demo. */
    private fun call(fn: String, args: Array<Any>, replyAfter: Boolean = false) {
        viewModelScope.launch {
            try {
                applyPayload(py(fn, *args))
                if (replyAfter) {
                    typing = true
                    if (!aiOn) delay(1300)   // có AI thật thì độ trễ mạng đã đủ tự nhiên
                    applyPayload(py("auto_reply", chatId, chatName))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = "Python: ${e.message}"
            } finally {
                if (replyAfter) typing = false
            }
        }
    }

    private fun applyPayload(json: String) {
        val o = JSONObject(json)
        val arr = o.getJSONArray("items")
        items = List(arr.length()) { i ->
            val m = arr.getJSONObject(i)
            if (m.getString("kind") == "date") {
                ConvItemUi(key = m.getString("key"), kind = "date", label = m.getString("label"))
            } else {
                val w = m.optJSONArray("wave")
                val rs = m.optJSONArray("reactions")
                ConvItemUi(
                    key = m.getString("key"),
                    id = m.optInt("id", 0),
                    kind = "msg",
                    type = m.getString("type"),
                    text = m.optString("text", ""),
                    me = m.getBoolean("me"),
                    time = m.optString("time", ""),
                    showTime = m.optBoolean("show_time", false),
                    status = m.optString("status", "sent"),
                    imageUrl = m.optString("image", ""),
                    voiceSec = m.optInt("voice_sec", 0),
                    wave = if (w == null) emptyList() else List(w.length()) { j -> w.getInt(j) },
                    reactions = if (rs == null) emptyList() else List(rs.length()) { j ->
                        val r = rs.getJSONObject(j)
                        ConvReactionUi(r.getString("emoji"), r.getInt("count"), r.getBoolean("mine"))
                    },
                )
            }
        }
        aiOn = o.optBoolean("ai", false)
        val aiErr = o.optString("ai_error", "")
        error = if (aiErr.isBlank()) null else "AI lỗi, dùng câu trả lời mẫu → $aiErr"
    }

    /** Cầu nối Kotlin → Python (chạy ngoài luồng chính). */
    private suspend fun py(fn: String, vararg args: Any): String = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(appContext) { "ConversationViewModel.start() chưa được gọi" }
        if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
        Python.getInstance().getModule("conversation_backend").callAttr(fn, *args).toString()
    }
}
