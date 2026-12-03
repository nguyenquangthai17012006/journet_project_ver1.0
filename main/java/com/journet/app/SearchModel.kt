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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ═════════════════════════════════════════════════════════════
//  MODULE TÌM KIẾM — mở khi bấm kính lúp ở thanh trên của Home
//  (Route.SEARCH trong JournetHome.kt, đăng ký trong MainActivity.kt)
//  Kotlin chỉ giữ state + vẽ UI (SearchScreen.kt).
//  Toàn bộ logic (lịch sử, gợi ý, tìm không dấu, theo dõi, gộp kết quả từ
//  community_backend + chat_backend) nằm trong Python:
//      app/src/main/python/search_backend.py
// ═════════════════════════════════════════════════════════════

/**
 * 1 dòng kết quả / gợi ý.
 * avatar : link ảnh | "icon:sailboat" | "icon:..." | "" (hiện chữ cái đầu)
 * target : profile | group | chat   (màn sẽ mở khi bấm vào)
 * targetId: id nhóm (group) / id cuộc trò chuyện (chat)
 */
data class SearchItemUi(
    val key: String,
    val id: Int,
    val name: String,
    val subtitle: String,
    val avatar: String,
    val verified: Boolean,
    val following: Boolean,
    val canFollow: Boolean,
    val target: String,
    val targetId: Int,
)

/** 1 mục kết quả: Tài khoản / Nhóm / Tin nhắn */
data class SearchSectionUi(val key: String, val title: String, val items: List<SearchItemUi>)

class SearchViewModel : ViewModel() {

    var query by mutableStateOf("")
        private set

    /** Tìm kiếm gần đây (mới nhất trước) */
    var history by mutableStateOf<List<String>>(emptyList())
        private set

    /** Chip "Gợi ý tìm kiếm" */
    var suggestions by mutableStateOf<List<String>>(emptyList())
        private set

    /** "Gợi ý tài khoản để theo dõi" */
    var accounts by mutableStateOf<List<SearchItemUi>>(emptyList())
        private set
    var hasMore by mutableStateOf(false)
        private set
    var expanded by mutableStateOf(false)
        private set

    /** Kết quả khi đang gõ */
    var sections by mutableStateOf<List<SearchSectionUi>>(emptyList())
        private set

    /** true khi đã có kết quả cho đúng chuỗi đang gõ (tránh nháy "không tìm thấy") */
    var searched by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var appContext: Context? = null
    private var job: Job? = null
    private var homeJob: Job? = null
    private var started = false

    /** Gọi từ SearchScreen mỗi khi màn xuất hiện: khởi động Python rồi tải màn chính. */
    fun start(context: Context) {
        if (appContext == null) appContext = context.applicationContext
        homeJob?.cancel()
        homeJob = launchSafe {
            if (!started) {
                py("configure", checkNotNull(appContext).filesDir.absolutePath)
                started = true
            }
            loadHome()
            if (query.isNotBlank()) loadResults(query)
        }
    }

    /** Gõ chữ: chờ 250ms rồi nhờ Python tìm. */
    fun updateQuery(q: String) {
        query = q
        job?.cancel()
        if (q.isBlank()) {
            sections = emptyList()
            searched = false
            return
        }
        job = launchSafe {
            delay(250)
            loadResults(q)
        }
    }

    /** Bấm 1 chip / 1 dòng lịch sử → điền vào ô tìm kiếm. */
    fun useSuggestion(text: String) {
        updateQuery(text)
        saveQuery(text)
    }

    /** Nhấn Enter trên bàn phím. */
    fun submit() = saveQuery(query)

    /** Lưu 1 cụm vào lịch sử (Python tự bỏ trùng, giữ tối đa 8). */
    fun saveQuery(text: String) {
        if (text.isBlank()) return
        mutate { py("add_history", text.trim()) }
    }

    fun removeHistory(text: String) = mutate { py("remove_history", text) }

    fun clearHistory() = mutate { py("clear_history") }

    fun toggleFollow(item: SearchItemUi) = mutate { py("toggle_follow", item.id) }

    /** "Xem thêm" / "Thu gọn" danh sách gợi ý tài khoản. */
    fun toggleMore() {
        expanded = !expanded
        homeJob?.cancel()
        homeJob = launchSafe { loadHome() }
    }

    /** Rời màn tìm kiếm → xóa chữ đang gõ để lần mở sau ra màn trống. */
    fun leave() {
        job?.cancel()
        query = ""
        sections = emptyList()
        searched = false
    }

    // ───────────── Nội bộ ─────────────

    /** Gọi Python để thay đổi dữ liệu, rồi tải lại màn chính + kết quả. */
    private fun mutate(call: suspend () -> String) {
        launchSafe {
            call()
            loadHome()
            if (query.isNotBlank()) loadResults(query)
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

    private suspend fun loadHome() {
        val o = JSONObject(py("get_home", expanded))
        history = o.getJSONArray("history").strings()
        suggestions = o.getJSONArray("suggestions").strings()
        accounts = o.getJSONArray("accounts").items()
        hasMore = o.optBoolean("has_more", false)
        error = null
    }

    private suspend fun loadResults(q: String) {
        val o = JSONObject(py("search", q))
        if (q != query) return                       // người dùng đã gõ tiếp → bỏ kết quả cũ
        val secs = o.getJSONArray("sections")
        sections = List(secs.length()) { i ->
            val s = secs.getJSONObject(i)
            SearchSectionUi(s.getString("key"), s.getString("title"), s.getJSONArray("items").items())
        }
        searched = true
        error = null
    }

    /** Cầu nối Kotlin → Python (chạy ngoài luồng chính). */
    private suspend fun py(fn: String, vararg args: Any): String = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(appContext) { "SearchViewModel.start() chưa được gọi" }
        // Khóa để 2 lệnh gọi đầu tiên chạy song song không cùng gọi Python.start()
        synchronized(Python::class.java) {
            if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
        }
        Python.getInstance().getModule("search_backend").callAttr(fn, *args).toString()
    }
}

// ───────────── Tiện ích parse JSON ─────────────

private fun JSONArray.strings(): List<String> = List(length()) { i -> getString(i) }

private fun JSONArray.items(): List<SearchItemUi> = List(length()) { i ->
    val o = getJSONObject(i)
    SearchItemUi(
        key = o.getString("key"),
        id = o.getInt("id"),
        name = o.getString("name"),
        subtitle = o.optString("subtitle", ""),
        avatar = o.optString("avatar", ""),
        verified = o.optBoolean("verified", false),
        following = o.optBoolean("following", false),
        canFollow = o.optBoolean("can_follow", false),
        target = o.optString("target", "profile"),
        targetId = o.optInt("target_id", 0),
    )
}
