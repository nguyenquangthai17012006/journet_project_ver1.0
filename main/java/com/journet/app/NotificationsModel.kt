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
//  MODULE THÔNG BÁO — mở khi bấm "hạt mầm" ở thanh trên của Home
//  (Route.NOTIFICATIONS trong JournetHome.kt)
//  Kotlin chỉ giữ state + vẽ UI (NotificationsScreen.kt).
//  Toàn bộ logic (lọc tab, tìm kiếm, nhóm theo ngày, định dạng giờ, đánh dấu đã đọc, xóa)
//  nằm trong Python: app/src/main/python/notifications_backend.py
// ═════════════════════════════════════════════════════════════

/** Các chip lọc: key gửi sang Python chính là tên enum (ALL | LIKES | MENTIONS | COMMENTS) */
enum class NotifTab(val label: String) {
    ALL("Tất cả"),
    LIKES("Lượt thích"),
    MENTIONS("Nhắc đến"),
    COMMENTS("Bình luận"),
}

/**
 * type   : like | mention | comment | follow | share  (quyết định icon trên avatar)
 * target : profile | home | group | community        (màn sẽ mở khi bấm vào)
 * targetId: id nhóm khi target == "group"
 */
data class NotifItemUi(
    val id: Int,
    val type: String,
    val actor: String,
    val avatar: String,
    val text: String,
    val time: String,
    val unread: Boolean,
    val target: String,
    val targetId: Int,
)

/** 1 mục ngày: Today / Yesterday / Earlier this week / Earlier */
data class NotifSectionUi(
    val key: String,
    val title: String,
    val newLabel: String,      // vd "2 new" (rỗng = không có thông báo mới)
    val items: List<NotifItemUi>,
)

class NotificationsViewModel : ViewModel() {

    var sections by mutableStateOf<List<NotifSectionUi>>(emptyList())
        private set
    var tab by mutableStateOf(NotifTab.ALL)
        private set
    var query by mutableStateOf("")
        private set

    /** Tổng số chưa đọc (không phụ thuộc tab) — dùng cho chấm trên hạt mầm ở Home */
    var unreadCount by mutableStateOf(0)
        private set

    /** false cho tới khi tải xong lần đầu (tránh nháy màn "trống") */
    var loaded by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var appContext: Context? = null
    private var job: Job? = null

    /**
     * Gọi từ JournetApp (lúc mở app, để Home có chấm báo) và từ NotificationsScreen
     * (mỗi lần màn xuất hiện): khởi động Python rồi tải lại danh sách.
     */
    fun start(context: Context) {
        if (appContext == null) appContext = context.applicationContext
        reload()
    }

    fun selectTab(t: NotifTab) { tab = t; reload() }

    fun updateQuery(q: String) { query = q; reload() }

    /** Bấm vào 1 thông báo → Python đánh dấu đã đọc (việc mở màn đích do NotificationsScreen làm). */
    fun open(n: NotifItemUi) = mutate { py("mark_read", n.id) }

    /** Giữ vào 1 dòng → Đánh dấu đã đọc / chưa đọc. */
    fun toggleRead(n: NotifItemUi) = mutate { py("toggle_read", n.id) }

    fun delete(n: NotifItemUi) = mutate { py("delete", n.id) }

    /** Nút "Mark all read". */
    fun markAllRead() = mutate { py("mark_all_read") }

    // ───────────── Nội bộ ─────────────

    private fun reload() {
        job?.cancel()
        job = launchSafe { load() }
    }

    /** Gọi Python để thay đổi dữ liệu, rồi tải lại danh sách. */
    private fun mutate(call: suspend () -> String) {
        launchSafe {
            call()
            load()
        }
    }

    private fun launchSafe(block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            error = "Python: ${e.message}"
        }
    }

    private suspend fun load() {
        val o = JSONObject(py("get_notifications", tab.name, query))
        val secs = o.getJSONArray("sections")
        sections = List(secs.length()) { i ->
            val s = secs.getJSONObject(i)
            val arr = s.getJSONArray("items")
            NotifSectionUi(
                key = s.getString("key"),
                title = s.getString("title"),
                newLabel = s.optString("new_label", ""),
                items = List(arr.length()) { j ->
                    val n = arr.getJSONObject(j)
                    NotifItemUi(
                        id = n.getInt("id"),
                        type = n.getString("type"),
                        actor = n.getString("actor"),
                        avatar = n.optString("avatar", ""),
                        text = n.getString("text"),
                        time = n.optString("time", ""),
                        unread = n.optBoolean("unread", false),
                        target = n.optString("target", "home"),
                        targetId = n.optInt("target_id", 0),
                    )
                },
            )
        }
        unreadCount = o.getInt("unread")
        loaded = true
        error = null
    }

    /** Cầu nối Kotlin → Python (chạy ngoài luồng chính). */
    private suspend fun py(fn: String, vararg args: Any): String = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(appContext) { "NotificationsViewModel.start() chưa được gọi" }
        // Khóa để 2 lệnh gọi đầu tiên chạy song song không cùng gọi Python.start()
        synchronized(Python::class.java) {
            if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
        }
        Python.getInstance().getModule("notifications_backend").callAttr(fn, *args).toString()
    }
}
