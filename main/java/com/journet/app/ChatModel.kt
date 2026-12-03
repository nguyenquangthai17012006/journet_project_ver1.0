package com.journet.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

// ═════════════════════════════════════════════════════════════
//  MODULE TIN NHẮN — Kotlin chỉ giữ state + vẽ UI.
//  Toàn bộ logic (lọc tab, tìm kiếm, sắp xếp, định dạng giờ, đánh dấu đã đọc)
//  nằm trong Python: app/src/main/python/chat_backend.py
// ═════════════════════════════════════════════════════════════

enum class ChatTab { ALL, UNREAD, GROUP, FRIENDS }

/** avatar: link ảnh | "icon:group" | "icon:discord" | "" (hiện chữ cái đầu) */
data class ChatUi(
    val id: Int,
    val name: String,
    val preview: String,
    val time: String,
    val unread: Int,
    val online: Boolean,
    val avatar: String,
    val pinned: Boolean = false,
    val muted: Boolean = false,
)

data class ChatMessageUi(val text: String, val me: Boolean, val sender: String)

/** key: toggle_read | toggle_pin | toggle_mute | delete */
data class ChatActionUi(val key: String, val label: String, val danger: Boolean)

/** Dữ liệu cửa sổ xem trước khi giữ vào 1 cuộc trò chuyện */
data class ChatPreviewUi(
    val id: Int,
    val name: String,
    val avatar: String,
    val online: Boolean,
    val subtitle: String,
    val messages: List<ChatMessageUi>,
    val actions: List<ChatActionUi>,
)

data class ChatTabsUi(
    val allDot: Boolean = false,
    val unreadCount: Int = 0,
    val friendsDot: Boolean = false,
)

class ChatViewModel : ViewModel() {

    var chats by mutableStateOf<List<ChatUi>>(emptyList())
        private set
    var tabs by mutableStateOf(ChatTabsUi())
        private set
    var tab by mutableStateOf(ChatTab.ALL)
        private set
    var query by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var preview by mutableStateOf<ChatPreviewUi?>(null)
        private set

    private var appContext: Context? = null
    private var job: Job? = null

    /** Gọi 1 lần từ ChatScreen: khởi động Python rồi tải danh sách. */
    fun start(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        reload()
    }

    /** Tải lại danh sách (gọi khi quay về từ màn hội thoại để thấy tin vừa nhắn). */
    fun refresh() = reload()

    fun selectTab(t: ChatTab) { tab = t; reload() }

    fun updateQuery(q: String) { query = q; reload() }

    /** Bấm vào 1 cuộc trò chuyện → Python đánh dấu đã đọc. */
    fun open(chat: ChatUi) {
        viewModelScope.launch {
            try {
                py("mark_read", chat.id)
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = "Python: ${e.message}"
            }
        }
    }

    /** Giữ vào 1 dòng → Python trả về vài tin gần nhất + menu hành động (chưa đánh dấu đã đọc). */
    fun showPreview(chat: ChatUi) {
        viewModelScope.launch {
            try {
                val o = JSONObject(withConversation("decorate_preview", py("get_preview", chat.id)))
                if (!o.optBoolean("found", true)) return@launch
                val ms = o.getJSONArray("messages")
                val acts = o.getJSONArray("actions")
                preview = ChatPreviewUi(
                    id = o.getInt("id"),
                    name = o.getString("name"),
                    avatar = o.getString("avatar"),
                    online = o.getBoolean("online"),
                    subtitle = o.getString("subtitle"),
                    messages = List(ms.length()) { i ->
                        val m = ms.getJSONObject(i)
                        ChatMessageUi(m.getString("text"), m.getBoolean("me"), m.optString("sender", ""))
                    },
                    actions = List(acts.length()) { i ->
                        val a = acts.getJSONObject(i)
                        ChatActionUi(a.getString("key"), a.getString("label"), a.optBoolean("danger", false))
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = "Python: ${e.message}"
            }
        }
    }

    fun closePreview() { preview = null }

    /** Chạm vào khung xem trước → mở cuộc trò chuyện (đánh dấu đã đọc). */
    fun openFromPreview() {
        val id = preview?.id ?: return
        preview = null
        viewModelScope.launch {
            try {
                py("mark_read", id)
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = "Python: ${e.message}"
            }
        }
    }

    /** Chọn 1 mục trong menu: đọc/chưa đọc, ghim, tắt thông báo, xóa. */
    fun runAction(key: String) {
        val id = preview?.id ?: return
        preview = null
        viewModelScope.launch {
            try {
                py("do_action", id, key)
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = "Python: ${e.message}"
            }
        }
    }

    /** Nút soạn tin: Python tạo cuộc trò chuyện mới. */
    fun newChat() {
        viewModelScope.launch {
            try {
                py("new_chat")
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = "Python: ${e.message}"
            }
        }
    }

    private fun reload() {
        job?.cancel()
        job = viewModelScope.launch {
            try {
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = "Python: ${e.message}"
            }
        }
    }

    private suspend fun load() {
        val json = withConversation("decorate_chats", py("get_chats", tab.name, query))
        val o = JSONObject(json)
        val arr = o.getJSONArray("chats")
        chats = List(arr.length()) { i ->
            val c = arr.getJSONObject(i)
            ChatUi(
                id = c.getInt("id"),
                name = c.getString("name"),
                preview = c.getString("preview"),
                time = c.getString("time"),
                unread = c.getInt("unread"),
                online = c.getBoolean("online"),
                avatar = c.getString("avatar"),
                pinned = c.optBoolean("pinned", false),
                muted = c.optBoolean("muted", false),
            )
        }
        val t = o.getJSONObject("tabs")
        tabs = ChatTabsUi(
            allDot = t.getBoolean("all_dot"),
            unreadCount = t.getInt("unread_count"),
            friendsDot = t.getBoolean("friends_dot"),
        )
        error = null
    }

    /**
     * Cho JSON của chat_backend đi qua conversation_backend để ghi đè tin mới nhất / giờ gửi
     * của những cuộc trò chuyện đã nhắn trong màn hội thoại. Lỗi → dùng lại JSON gốc.
     */
    private suspend fun withConversation(fn: String, json: String): String = try {
        withContext(Dispatchers.IO) {
            val ctx = checkNotNull(appContext) { "ChatViewModel.start() chưa được gọi" }
            if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
            Python.getInstance().getModule("conversation_backend").callAttr(fn, json).toString()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        json
    }

    /** Cầu nối Kotlin → Python (chạy ngoài luồng chính). */
    private suspend fun py(fn: String, vararg args: Any): String = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(appContext) { "ChatViewModel.start() chưa được gọi" }
        if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
        Python.getInstance().getModule("chat_backend").callAttr(fn, *args).toString()
    }
}
