package com.journet.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ═════════════════════════════════════════════════════════════
//  MODULE BÀI VIẾT (chi tiết 1 bài + cửa sổ bình luận nổi liquid glass)
//  Kotlin chỉ giữ state + vẽ UI (PostDetailScreen.kt).
//  Toàn bộ logic (thích, lưu, đếm, phân trang bình luận, chống spam,
//  hàng đợi ĐĂNG BÀI / GỬI BÌNH LUẬN chạy ngầm) nằm trong Python:
//      app/src/main/python/post_detail_backend.py
//  Liên kết: FeedViewModel (Home) · ProfileViewModel (tên + avatar) · JournetTheme (sáng/tối)
// ═════════════════════════════════════════════════════════════

object PostDetailRoutes {
    const val ARG_ID = "postId"
    const val ARG_COMMENTS = "comments"

    const val PATTERN = "post_detail/{$ARG_ID}?$ARG_COMMENTS={$ARG_COMMENTS}"

    val ARGS = listOf(
        navArgument(ARG_ID) { type = NavType.IntType },
        navArgument(ARG_COMMENTS) { type = NavType.BoolType; defaultValue = false },
    )

    /** Dùng: nav.navigate(PostDetailRoutes.open(p.id)) · comments = true → mở sẵn cửa sổ bình luận */
    fun open(id: Int, comments: Boolean = false): String = "post_detail/$id?$ARG_COMMENTS=$comments"
}

// ───────────── Model UI ─────────────
data class PdPostUi(
    val id: Int,
    val author: String,
    val avatar: String,
    val time: String,            // vd "2 giờ trước"
    val text: String,
    val images: List<String>,
    val likesLabel: String,      // vd "2,4K"
    val comments: Int,           // số bình luận (đồng bộ ngược về Home)
    val commentsLabel: String,   // vd "87"
    val liked: Boolean,
    val saved: Boolean,
)

/** status: sent | sending | failed */
data class PdCommentUi(
    val id: Int,
    val author: String,
    val avatar: String,
    val text: String,
    val time: String,
    val likesLabel: String,
    val liked: Boolean,
    val mine: Boolean,
    val status: String,
    val mediaUri: String = "",    // tệp đính kèm từ nút +
    val mediaType: String = "",   // image | video | gif
)

data class PdSortUi(val key: String, val label: String)

data class PdCommentsUi(
    val sort: String = "top",
    val sorts: List<PdSortUi> = emptyList(),   // các kiểu sắp xếp (hiện khi mở rộng)
    val total: Int = 0,
    val totalLabel: String = "0",
    val items: List<PdCommentUi> = emptyList(),
    val moreLabel: String = "",   // rỗng = hết bình luận
)

class PostDetailViewModel : ViewModel() {

    var post by mutableStateOf<PdPostUi?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var comments by mutableStateOf(PdCommentsUi())
        private set

    /** Cửa sổ bình luận nổi đang mở? */
    var commentsOpen by mutableStateOf(false)
        private set
    /** true = mở cửa sổ và đưa con trỏ vào ô nhập luôn */
    var focusInput by mutableStateOf(false)
        private set
    var replyTo by mutableStateOf<PdCommentUi?>(null)
        private set
    /** Cửa sổ đã kéo lên: hiện TẤT CẢ bình luận + các tùy chọn sắp xếp */
    var expanded by mutableStateOf(false)
        private set

    /** Số việc ngầm đang chờ (đăng bài / gửi bình luận) */
    var pending by mutableStateOf(0)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var appContext: Context? = null
    private var configured = false
    private var postId = -1
    private var limit = FIRST_PAGE
    private var watchJob: Job? = null

    // ───────────── Mở màn ─────────────
    /** base = bài đang có ở Home (nếu tìm thấy) để Python đồng bộ thích / lưu / số liệu. */
    fun open(context: Context, id: Int, base: Post?, openComments: Boolean) {
        attach(context)
        if (postId != id) {
            post = null; comments = PdCommentsUi(); limit = FIRST_PAGE; loading = true
        }
        postId = id
        replyTo = null
        expanded = false
        limit = FIRST_PAGE
        commentsOpen = openComments
        focusInput = false
        launchSafe {
            val o = JSONObject(py("get_post", id, baseJson(base)))
            post = if (o.optBoolean("found", false)) parsePost(o.getJSONObject("post")) else null
            loading = false
            loadComments()
        }
    }

    fun attach(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    // ───────────── Bài viết ─────────────
    fun like() = launchSafe { applyPost(py("toggle_like", postId)) }
    fun save() = launchSafe { applyPost(py("toggle_save", postId)) }

    /** Chia sẻ 1 bài ngay từ Home (không cần mở màn Bài viết). */
    fun sharePost(context: Context, base: Post) {
        attach(context)
        launchSafe {
            py("get_post", base.id, baseJson(base))
            val o = JSONObject(py("share_payload", base.id))
            if (o.optBoolean("found", false)) shareIntent(context, o.getString("subject"), o.getString("body"))
        }
    }

    /** Bấm bình luận ở Home: ở lại Home, chỉ hiện cửa sổ bình luận nổi. */
    fun showComments(context: Context, base: Post) = open(context, base.id, base, openComments = true)

    private fun shareIntent(context: Context, subject: String, body: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(send, "Chia sẻ bài viết").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(chooser) }
    }

    fun share(context: Context) = withShare(context) { subject, body -> shareIntent(context, subject, body) }

    fun copyLink(context: Context) = withShare(context) { _, body ->
        val link = body.substringAfterLast('\n')
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Journet", link))
        Toast.makeText(context, "Đã sao chép liên kết", Toast.LENGTH_SHORT).show()
    }

    // ───────────── Cửa sổ bình luận ─────────────
    fun openComments(focus: Boolean = false) { commentsOpen = true; focusInput = focus }

    fun closeComments() {
        commentsOpen = false; focusInput = false; replyTo = null
        expanded = false; limit = FIRST_PAGE
    }

    /** Chạm / vuốt tay nắm: mở rộng = tải tất cả bình luận; thu gọn = về 3 bình luận đầu. */
    fun expand(on: Boolean) {
        if (expanded == on) return
        expanded = on
        limit = if (on) ALL else FIRST_PAGE
        launchSafe { loadComments() }
    }

    fun setSort(key: String) = launchSafe {
        comments = parseComments(JSONObject(py("set_comment_sort", postId, key, limit)))
    }

    fun loadMore() { limit += MORE_PAGE; launchSafe { loadComments() } }

    fun reply(c: PdCommentUi) { replyTo = c; focusInput = true }

    fun cancelReply() { replyTo = null }

    /** mediaType: image | video | gif (rỗng nếu không đính kèm). Gửi được cả khi chỉ có tệp, không có chữ. */
    fun sendComment(text: String, media: Uri?, mediaType: String, author: String, avatar: Any?) {
        if (text.isBlank() && media == null) return
        val rep = replyTo?.id ?: 0
        launchSafe {
            val o = JSONObject(
                py(
                    "add_comment", postId, text, author, pdAvatarString(avatar), rep, limit,
                    media?.toString() ?: "", if (media == null) "" else mediaType
                )
            )
            limit += 1
            comments = parseComments(o)
            replyTo = null
            refreshPost()
            watch()
        }
    }

    fun toggleCommentLike(c: PdCommentUi) = launchSafe {
        comments = parseComments(JSONObject(py("toggle_comment_like", postId, c.id, limit)))
    }

    fun deleteComment(c: PdCommentUi) = launchSafe {
        comments = parseComments(JSONObject(py("delete_comment", postId, c.id, limit)))
        refreshPost()
    }

    fun retryFailed() = launchSafe {
        py("retry_failed")
        loadComments()
        watch()
    }

    // ───────────── Đăng bài (tác vụ ngầm) ─────────────
    /**
     * Python kiểm tra + làm sạch nội dung rồi đưa vào hàng đợi gửi nền.
     * onAccepted(textĐãLàmSạch) được gọi ngay khi nhận → đưa bài lên Home (FeedViewModel.addPost).
     */
    fun publish(
        context: Context, text: String, image: Uri?, author: String, avatar: Any?,
        audience: String, onAccepted: (String) -> Unit,
    ) {
        attach(context)
        launchSafe {
            val o = JSONObject(
                py("publish_post", text, image?.toString() ?: "", author, pdAvatarString(avatar), audience)
            )
            if (o.optBoolean("ok", false)) {
                onAccepted(o.getString("text"))
                watch()
            } else {
                error = o.optString("error", "Không đăng được bài viết")
            }
        }
    }

    fun clearError() { error = null }

    // ───────────── Nội bộ ─────────────
    /** Theo dõi hàng đợi nền: xong thì tải lại bình luận; có bài đăng lỗi thì báo. */
    private fun watch() {
        watchJob?.cancel()
        watchJob = launchSafe {
            repeat(15) {
                val st = JSONObject(py("outbox_status"))
                pending = st.getInt("pending")
                if (st.getInt("failed_posts") > 0) error = "Có bài đăng chưa gửi được, sẽ thử lại sau"
                if (pending == 0) {
                    if (postId != -1) loadComments()
                    return@launchSafe
                }
                loadComments()
                delay(700)
            }
        }
    }

    private suspend fun loadComments() {
        if (postId == -1) return
        comments = parseComments(JSONObject(py("get_comments", postId, limit)))
    }

    private suspend fun refreshPost() = applyPost(py("get_post", postId, ""))

    private fun applyPost(json: String) {
        val o = JSONObject(json)
        if (o.optBoolean("found", false)) post = parsePost(o.getJSONObject("post"))
    }

    private fun withShare(context: Context, block: (subject: String, body: String) -> Unit) {
        attach(context)
        launchSafe {
            val o = JSONObject(py("share_payload", postId))
            if (o.optBoolean("found", false)) block(o.getString("subject"), o.getString("body"))
        }
    }

    private fun baseJson(p: Post?): String {
        if (p == null) return ""
        return JSONObject()
            .put("id", p.id).put("author", p.author ?: "").put("avatar", p.avatar ?: "")
            .put("time", p.time ?: "").put("text", p.text ?: "")
            .put("images", JSONArray(p.images ?: emptyList<String>()))
            .put("likes", p.likes).put("comments", p.comments)
            .put("liked", p.liked).put("saved", p.saved)
            .toString()
    }

    private fun parsePost(o: JSONObject): PdPostUi {
        val imgs = o.getJSONArray("images")
        return PdPostUi(
            id = o.getInt("id"),
            author = o.getString("author"),
            avatar = o.optString("avatar", ""),
            time = o.optString("time", ""),
            text = o.optString("text", ""),
            images = List(imgs.length()) { imgs.getString(it) },
            likesLabel = o.getString("likes_label"),
            comments = o.getInt("comments"),
            commentsLabel = o.getString("comments_label"),
            liked = o.getBoolean("liked"),
            saved = o.getBoolean("saved"),
        )
    }

    private fun parseComments(o: JSONObject): PdCommentsUi {
        val err = o.optString("error", "")
        if (err.isNotBlank()) error = err
        val arr = o.getJSONArray("items")
        return PdCommentsUi(
            sort = o.optString("sort", "top"),
            sorts = o.optJSONArray("sorts")?.let { a ->
                List(a.length()) { PdSortUi(a.getJSONObject(it).getString("key"), a.getJSONObject(it).getString("label")) }
            } ?: emptyList(),
            total = o.getInt("total"),
            totalLabel = o.getString("total_label"),
            items = List(arr.length()) { i ->
                val c = arr.getJSONObject(i)
                PdCommentUi(
                    id = c.getInt("id"),
                    author = c.getString("author"),
                    avatar = c.optString("avatar", ""),
                    text = c.getString("text"),
                    time = c.optString("time", ""),
                    likesLabel = c.getString("likes_label"),
                    liked = c.getBoolean("liked"),
                    mine = c.optBoolean("mine", false),
                    status = c.optString("status", "sent"),
                    mediaUri = c.optString("media_uri", ""),
                    mediaType = c.optString("media_type", ""),
                )
            },
            moreLabel = o.optString("more_label", ""),
        )
    }

    private fun launchSafe(block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            loading = false
            error = "Python: ${e.message}"
        }
    }

    /** Cầu nối Kotlin → Python (chạy ngoài luồng chính). */
    private suspend fun py(fn: String, vararg args: Any): String = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(appContext) { "PostDetailViewModel.attach() chưa được gọi" }
        synchronized(Python::class.java) {
            if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
        }
        val mod = Python.getInstance().getModule("post_detail_backend")
        synchronized(this@PostDetailViewModel) {
            if (!configured) {
                mod.callAttr("configure", ctx.filesDir.absolutePath)
                configured = true
            }
        }
        mod.callAttr(fn, *args).toString()
    }

    private companion object {
        const val ALL = 1000
        const val FIRST_PAGE = 3
        const val MORE_PAGE = 12
    }
}

/** Avatar có thể là String / Uri → chỉ gửi sang Python dạng chuỗi link. */
internal fun pdAvatarString(a: Any?): String = when (a) {
    is String -> a
    is Uri -> a.toString()
    else -> ""
}
