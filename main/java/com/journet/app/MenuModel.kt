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
import org.json.JSONArray
import org.json.JSONObject

// ═════════════════════════════════════════════════════════════
//  MODULE MENU — mở khi bấm nút 3 gạch ở thanh trên của Home (Route.MENU)
//  Kotlin chỉ giữ state + vẽ UI (MenuScreen.kt, MenuModulesScreen.kt).
//  Toàn bộ logic (danh sách menu, chế độ sáng/tối, đã lưu, hoạt động, thời gian sử dụng,
//  cài đặt, trợ giúp, giới thiệu, góp ý, đăng xuất) nằm trong Python:
//      app/src/main/python/menu_backend.py
// ═════════════════════════════════════════════════════════════

/** Route của các module con mở từ menu (Route.MENU / COMMUNITY / PROFILE nằm trong JournetHome.kt) */
object MenuRoutes {
    const val SAVED = "menu_saved"
    const val ACTIVITY = "menu_activity"
    const val SCREEN_TIME = "menu_screen_time"
    const val SETTINGS = "menu_settings"
    const val HELP = "menu_help"
    const val ABOUT = "menu_about"
    const val FEEDBACK = "menu_feedback"

    /** key do Python trả về → route sẽ mở */
    fun routeFor(key: String): String? = when (key) {
        "community" -> Route.COMMUNITY
        "saved" -> SAVED
        "activity" -> ACTIVITY
        "screentime" -> SCREEN_TIME
        "settings" -> SETTINGS
        "help" -> HELP
        "about" -> ABOUT
        "feedback" -> FEEDBACK
        else -> null
    }
}

// ───────────── Model UI ─────────────
data class MenuItemUi(val key: String, val icon: String, val title: String, val subtitle: String)

data class MnActivityTab(val key: String, val label: String)
data class MnActivityItem(val id: Int, val type: String, val text: String, val time: String)
data class MnActivitySection(val title: String, val items: List<MnActivityItem>)

data class MnDay(val label: String, val minutes: Float, val today: Boolean)
data class MnScreenTime(
    val today: String = "",
    val average: String = "",
    val days: List<MnDay> = emptyList(),
    val limitMin: Int = 0,
    val limitLabel: String = "",
    val limitOptions: List<Int> = emptyList(),
    val reminder: Boolean = true,
    val over: Boolean = false,
    val note: String = "",
)

data class MnSettingRow(val key: String, val title: String, val subtitle: String, val on: Boolean)
data class MnSettingGroup(val title: String, val rows: List<MnSettingRow>)

data class MnFaq(val q: String, val a: String)
data class MnAbout(
    val name: String = "", val tagline: String = "", val description: String = "",
    val rows: List<Pair<String, String>> = emptyList(), val links: List<String> = emptyList(),
)

class MenuViewModel : ViewModel() {

    // Menu chính
    var sections by mutableStateOf<List<List<MenuItemUi>>>(emptyList())
        private set
    var profileLabel by mutableStateOf("Xem trang cá nhân của bạn")
        private set
    var logoutLabel by mutableStateOf("Đăng xuất")
        private set

    // Đã lưu
    var savedIds by mutableStateOf<List<Int>>(emptyList())
        private set
    var savedEmpty by mutableStateOf("")
        private set

    // Hoạt động
    var activityTab by mutableStateOf("ALL")
        private set
    var activityTabs by mutableStateOf<List<MnActivityTab>>(emptyList())
        private set
    var activity by mutableStateOf<List<MnActivitySection>>(emptyList())
        private set

    // Thời gian sử dụng
    var screenTime by mutableStateOf(MnScreenTime())
        private set

    // Cài đặt
    var settings by mutableStateOf<List<MnSettingGroup>>(emptyList())
        private set
    var language by mutableStateOf("Tiếng Việt")
        private set

    // Trợ giúp
    var faq by mutableStateOf<List<MnFaq>>(emptyList())
        private set
    var helpContact by mutableStateOf("")
        private set
    var helpEmpty by mutableStateOf("")
        private set

    // Giới thiệu
    var about by mutableStateOf(MnAbout())
        private set

    // Góp ý
    var topics by mutableStateOf<List<MnActivityTab>>(emptyList())
        private set
    var feedbackMsg by mutableStateOf<String?>(null)
        private set
    var feedbackOk by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    private var appContext: Context? = null
    private var started = false

    /** Gọi từ JournetApp lúc mở app: khởi động Python, nạp chế độ sáng/tối đã lưu, tải menu. */
    fun start(context: Context) {
        if (appContext == null) appContext = context.applicationContext
        if (started) return
        started = true
        launchSafe {
            py("configure", checkNotNull(appContext).filesDir.absolutePath)
            JournetTheme.set(JSONObject(py("get_theme")).getBoolean("dark"))
            loadMenu()
        }
    }

    // ───────────── Giao diện sáng / tối ─────────────
    /** Đổi màu toàn app NGAY (state Compose), rồi nhờ Python lưu lại. */
    fun setDark(dark: Boolean) {
        JournetTheme.set(dark)
        launchSafe { py("set_theme", dark) }
    }

    // ───────────── Thời gian sử dụng: đếm lúc app ở màn hình ─────────────
    fun sessionStart() { if (appContext != null) launchSafe { py("session_start") } }
    fun sessionEnd() { if (appContext != null) launchSafe { py("session_end") } }

    // ───────────── Menu ─────────────
    fun loadMenu() = launchSafe { loadMenuNow() }

    fun logout(onDone: () -> Unit) {
        launchSafe {
            py("logout")
            onDone()
        }
    }

    // ───────────── Đã lưu ─────────────
    /** Gửi danh sách bài đã lưu (từ FeedViewModel) + ô tìm cho Python lọc. */
    fun filterSaved(posts: List<Post>, query: String) {
        val arr = JSONArray()
        posts.forEach {
            arr.put(JSONObject().put("id", it.id).put("text", it.text ?: "").put("author", it.author ?: ""))
        }
        launchSafe {
            val o = JSONObject(py("filter_saved", arr.toString(), query))
            val items = o.getJSONArray("items")
            savedIds = List(items.length()) { items.getJSONObject(it).getInt("id") }
            savedEmpty = o.optString("empty", "")
        }
    }

    // ───────────── Hoạt động ─────────────
    fun loadActivity(tab: String = activityTab) {
        activityTab = tab
        launchSafe {
            val o = JSONObject(py("get_activity", tab))
            activityTabs = o.getJSONArray("tabs").objs { MnActivityTab(it.getString("key"), it.getString("label")) }
            activity = o.getJSONArray("sections").objs { s ->
                MnActivitySection(
                    s.getString("title"),
                    s.getJSONArray("items").objs {
                        MnActivityItem(it.getInt("id"), it.getString("type"), it.getString("text"), it.optString("time", ""))
                    }
                )
            }
        }
    }

    // ───────────── Thời gian sử dụng ─────────────
    fun loadScreenTime() = launchSafe { screenTime = parseScreenTime(py("get_screen_time")) }
    fun setLimit(min: Int) = launchSafe { screenTime = parseScreenTime(py("set_limit", min)) }
    fun setReminder(on: Boolean) = launchSafe { screenTime = parseScreenTime(py("set_reminder", on)) }

    // ───────────── Cài đặt ─────────────
    fun loadSettings() = launchSafe { applySettings(py("get_settings")) }

    fun setSetting(key: String, on: Boolean) {
        if (key == "dark") JournetTheme.set(on)          // đổi màu ngay, không chờ Python
        launchSafe { applySettings(py("set_setting", key, on)) }
    }

    // ───────────── Trợ giúp ─────────────
    fun loadHelp(query: String = "") = launchSafe {
        val o = JSONObject(py("get_help", query))
        faq = o.getJSONArray("items").objs { MnFaq(it.getString("q"), it.getString("a")) }
        helpContact = o.optString("contact", "")
        helpEmpty = o.optString("empty", "")
    }

    // ───────────── Giới thiệu ─────────────
    fun loadAbout() = launchSafe {
        val o = JSONObject(py("get_about"))
        about = MnAbout(
            name = o.getString("name"),
            tagline = o.optString("tagline", ""),
            description = o.optString("description", ""),
            rows = o.getJSONArray("rows").objs { it.getString("label") to it.getString("value") },
            links = o.getJSONArray("links").let { a -> List(a.length()) { a.getString(it) } },
        )
    }

    // ───────────── Góp ý ─────────────
    fun loadFeedbackForm() = launchSafe {
        val o = JSONObject(py("get_feedback_form"))
        topics = o.getJSONArray("topics").objs { MnActivityTab(it.getString("key"), it.getString("label")) }
        feedbackMsg = null
    }

    fun sendFeedback(topic: String, text: String) = launchSafe {
        val o = JSONObject(py("send_feedback", topic, text))
        feedbackOk = o.optBoolean("ok", false)
        feedbackMsg = if (feedbackOk) o.optString("message") else o.optString("error")
    }

    fun clearFeedbackMsg() { feedbackMsg = null; feedbackOk = false }

    // ───────────── Nội bộ ─────────────
    private suspend fun loadMenuNow() {
        val o = JSONObject(py("get_menu"))
        JournetTheme.set(o.getBoolean("dark"))
        profileLabel = o.optString("profile_label", profileLabel)
        logoutLabel = o.optString("logout", logoutLabel)
        val secs = o.getJSONArray("sections")
        sections = List(secs.length()) { i ->
            secs.getJSONArray(i).objs {
                MenuItemUi(it.getString("key"), it.getString("icon"), it.getString("title"), it.optString("subtitle", ""))
            }
        }
        error = null
    }

    private fun parseScreenTime(json: String): MnScreenTime {
        val o = JSONObject(json)
        val opts = o.getJSONArray("limit_options")
        return MnScreenTime(
            today = o.getString("today"),
            average = o.getString("average"),
            days = o.getJSONArray("days").objs {
                MnDay(it.getString("label"), it.getDouble("minutes").toFloat(), it.getBoolean("today"))
            },
            limitMin = o.getInt("limit_min"),
            limitLabel = o.getString("limit_label"),
            limitOptions = List(opts.length()) { opts.getInt(it) },
            reminder = o.getBoolean("reminder"),
            over = o.getBoolean("over"),
            note = o.optString("note", ""),
        )
    }

    private fun applySettings(json: String) {
        val o = JSONObject(json)
        language = o.optString("language", language)
        settings = o.getJSONArray("groups").objs { g ->
            MnSettingGroup(
                g.getString("title"),
                g.getJSONArray("rows").objs {
                    MnSettingRow(it.getString("key"), it.getString("title"), it.optString("subtitle", ""), it.getBoolean("on"))
                }
            )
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

    /** Cầu nối Kotlin → Python (chạy ngoài luồng chính). */
    private suspend fun py(fn: String, vararg args: Any): String = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(appContext) { "MenuViewModel.start() chưa được gọi" }
        synchronized(Python::class.java) {
            if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
        }
        Python.getInstance().getModule("menu_backend").callAttr(fn, *args).toString()
    }
}

private fun <T> JSONArray.objs(f: (JSONObject) -> T): List<T> = List(length()) { f(getJSONObject(it)) }
