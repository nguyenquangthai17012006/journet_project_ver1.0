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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ═════════════════════════════════════════════════════════════
//  MODULE CỘNG ĐỒNG (tab Community của thanh bar dưới)
//  Kotlin chỉ giữ state + vẽ UI (CommunityScreen.kt, GroupScreen.kt).
//  Toàn bộ logic (lọc chủ đề, nhóm, bài viết, like, tham gia nhóm, bình luận, đếm bài mới)
//  nằm trong Python: app/src/main/python/community_backend.py
// ═════════════════════════════════════════════════════════════

/** Route riêng của module (Route.COMMUNITY vẫn nằm trong JournetHome.kt) */
object CommunityRoutes {
    const val ARG_ID = "groupId"

    /** Danh sách tất cả nhóm ("See all" + nút tìm kiếm) */
    const val GROUPS = "community_groups"

    /** Trang 1 nhóm */
    const val GROUP_PATTERN = "community_group/{$ARG_ID}"

    val GROUP_ARGS = listOf(navArgument(ARG_ID) { type = NavType.IntType })

    /** Dùng: nav.navigate(CommunityRoutes.group(g.id)) */
    fun group(id: Int): String = "community_group/$id"
}

// ───────────── Model UI ─────────────

/** Chip lọc chủ đề: key = ALL | TRAVEL | FOOD */
data class CmChipUi(val key: String, val label: String)

data class CmGroupUi(
    val id: Int,
    val name: String,
    val cover: String,
    val avatar: String,
    val category: String,
    val categoryLabel: String,
    val description: String,
    val members: String,        // vd "12.5K members"
    val joined: Boolean,
    val newPosts: Int,
    val newLabel: String,       // vd "2 new posts"
)

data class CmPostUi(
    val id: Int,
    val groupId: Int,
    val groupName: String,
    val groupAvatar: String,
    val author: String,
    val authorAvatar: String,
    val time: String,           // vd "24 min"
    val text: String,
    val image: String,
    val tag: String,            // vd "Discussion" (rỗng = không có nhãn)
    val likes: Int,
    val comments: Int,
    val liked: Boolean,
    val isNew: Boolean,
)

data class CmMemberUi(val name: String, val avatar: String, val role: String)

data class CmCommentUi(val id: Int, val author: String, val avatar: String, val text: String, val time: String)

data class CmDetailUi(
    val group: CmGroupUi,
    val posts: List<CmPostUi>,
    val members: List<CmMemberUi>,
    val rules: List<String>,
)

data class CmCommentsUi(val postId: Int, val items: List<CmCommentUi>)

class CommunityViewModel : ViewModel() {

    var chips by mutableStateOf<List<CmChipUi>>(emptyList())
        private set
    var category by mutableStateOf("ALL")
        private set
    /** Các nhóm đã tham gia (hàng "Your groups") */
    var groups by mutableStateOf<List<CmGroupUi>>(emptyList())
        private set
    /** Bài viết ở "From your communities" */
    var posts by mutableStateOf<List<CmPostUi>>(emptyList())
        private set
    /** Màn "See all": mọi nhóm (đã tham gia + gợi ý) */
    var allGroups by mutableStateOf<List<CmGroupUi>>(emptyList())
        private set
    /** Trang nhóm đang mở */
    var detail by mutableStateOf<CmDetailUi?>(null)
        private set
    /** Hộp bình luận đang mở (null = đóng) */
    var comments by mutableStateOf<CmCommentsUi?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var appContext: Context? = null
    private var homeJob: Job? = null
    private var allJob: Job? = null
    private var detailId: Int? = null
    private var allQuery: String? = null

    // ───────────── Trang chủ Community ─────────────

    /** Gọi từ CommunityScreen mỗi khi màn xuất hiện: khởi động Python rồi tải lại dữ liệu. */
    fun start(context: Context) {
        attach(context)
        reloadHome()
    }

    fun attach(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    fun selectCategory(key: String) {
        category = key
        reloadHome()
    }

    fun like(postId: Int) = mutate { py("toggle_like", postId) }

    fun toggleJoin(groupId: Int) = mutate { py("toggle_join", groupId) }

    fun hidePost(postId: Int) = mutate { py("hide_post", postId) }

    fun createPost(groupId: Int, text: String, image: Uri?, authorName: String, authorAvatar: Any?) {
        val av = cmAvatarString(authorAvatar)
        mutate { py("create_post", groupId, text, image?.toString() ?: "", authorName, av) }
    }

    // ───────────── Trang nhóm ─────────────

    fun openGroup(context: Context, id: Int) {
        attach(context)
        if (detail?.group?.id != id) detail = null
        detailId = id
        launchSafe {
            loadDetail(id)
            // Đánh dấu đã xem SAU khi tải, để trang nhóm vẫn còn nhãn "New" ở các bài mới
            py("mark_seen", id)
        }
    }

    /** Rời trang nhóm → tải lại trang chủ để số "new posts" cập nhật. */
    fun closeGroup() {
        detailId = null
        detail = null
        reloadHome()
    }

    // ───────────── Màn "See all" ─────────────

    fun searchGroups(context: Context, query: String) {
        attach(context)
        allQuery = query
        allJob?.cancel()
        allJob = launchSafe { loadAll(query) }
    }

    fun closeAllGroups() {
        allQuery = null
        reloadHome()
    }

    // ───────────── Bình luận ─────────────

    fun openComments(postId: Int) {
        launchSafe { comments = parseComments(py("get_comments", postId)) }
    }

    fun closeComments() {
        comments = null
    }

    fun addComment(text: String, author: String, avatar: Any?) {
        val pid = comments?.postId ?: return
        if (text.isBlank()) return
        val av = cmAvatarString(avatar)
        launchSafe {
            comments = parseComments(py("add_comment", pid, text, author, av))
            loadHome()                        // cập nhật số bình luận ở thẻ bài viết
            detailId?.let { loadDetail(it) }
        }
    }

    // ───────────── Nội bộ ─────────────

    private fun reloadHome() {
        homeJob?.cancel()
        homeJob = launchSafe { loadHome() }
    }

    /** Gọi Python để thay đổi dữ liệu, rồi tải lại mọi màn đang mở. */
    private fun mutate(call: suspend () -> String) {
        launchSafe {
            val e = JSONObject(call()).optString("error", "")
            loadHome()
            detailId?.let { loadDetail(it) }
            allQuery?.let { loadAll(it) }
            error = e.ifBlank { null }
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
        val o = JSONObject(py("get_home", category))
        chips = o.getJSONArray("chips").mapObjects { CmChipUi(it.getString("key"), it.getString("label")) }
        groups = o.getJSONArray("groups").mapObjects { it.toCmGroup() }
        posts = o.getJSONArray("posts").mapObjects { it.toCmPost() }
        error = null
    }

    private suspend fun loadAll(query: String) {
        val o = JSONObject(py("get_all_groups", query))
        allGroups = o.getJSONArray("groups").mapObjects { it.toCmGroup() }
    }

    private suspend fun loadDetail(id: Int) {
        val o = JSONObject(py("get_group", id))
        if (!o.optBoolean("found", true)) return
        val rules = o.getJSONArray("rules")
        detail = CmDetailUi(
            group = o.getJSONObject("group").toCmGroup(),
            posts = o.getJSONArray("posts").mapObjects { it.toCmPost() },
            members = o.getJSONArray("members").mapObjects {
                CmMemberUi(it.getString("name"), it.optString("avatar", ""), it.optString("role", "Member"))
            },
            rules = List(rules.length()) { i -> rules.getString(i) },
        )
    }

    private fun parseComments(json: String): CmCommentsUi {
        val o = JSONObject(json)
        return CmCommentsUi(
            postId = o.getInt("post_id"),
            items = o.getJSONArray("items").mapObjects {
                CmCommentUi(
                    id = it.getInt("id"),
                    author = it.getString("author"),
                    avatar = it.optString("avatar", ""),
                    text = it.getString("text"),
                    time = it.optString("time", ""),
                )
            },
        )
    }

    /** Cầu nối Kotlin → Python (chạy ngoài luồng chính). */
    private suspend fun py(fn: String, vararg args: Any): String = withContext(Dispatchers.IO) {
        val ctx = checkNotNull(appContext) { "CommunityViewModel.start() chưa được gọi" }
        if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
        Python.getInstance().getModule("community_backend").callAttr(fn, *args).toString()
    }
}

// ───────────── Tiện ích parse JSON ─────────────

private fun <T> JSONArray.mapObjects(f: (JSONObject) -> T): List<T> =
    List(length()) { i -> f(getJSONObject(i)) }

private fun JSONObject.toCmGroup() = CmGroupUi(
    id = getInt("id"),
    name = getString("name"),
    cover = optString("cover", ""),
    avatar = optString("avatar", ""),
    category = optString("category", ""),
    categoryLabel = optString("category_label", ""),
    description = optString("description", ""),
    members = optString("members", ""),
    joined = optBoolean("joined", false),
    newPosts = optInt("new_posts", 0),
    newLabel = optString("new_label", ""),
)

private fun JSONObject.toCmPost() = CmPostUi(
    id = getInt("id"),
    groupId = getInt("group_id"),
    groupName = getString("group_name"),
    groupAvatar = optString("group_avatar", ""),
    author = getString("author"),
    authorAvatar = optString("author_avatar", ""),
    time = optString("time", ""),
    text = optString("text", ""),
    image = optString("image", ""),
    tag = optString("tag", ""),
    likes = optInt("likes", 0),
    comments = optInt("comments", 0),
    liked = optBoolean("liked", false),
    isNew = optBoolean("is_new", false),
)

/** Avatar có thể là String / Uri / @DrawableRes Int → chỉ gửi sang Python dạng chuỗi link. */
private fun cmAvatarString(a: Any?): String = when (a) {
    is String -> a
    is Uri -> a.toString()
    else -> ""
}
