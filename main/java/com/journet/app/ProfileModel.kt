package com.journet.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import java.util.Locale

// ═════════════════════════════════════════════════════════════
//  MODULE HỒ SƠ — dữ liệu, ViewModel, tiện ích chia sẻ
//  (dùng chung bởi ProfileScreen.kt và EditProfileScreen.kt)
// ═════════════════════════════════════════════════════════════

/** Route riêng của module hồ sơ (Route.PROFILE vẫn nằm trong JournetHome.kt) */
object ProfileRoutes {
    const val EDIT = "edit_profile"
}

// ───────────── Design tokens (đo từ ảnh) ─────────────
internal val ProfileHPad = 22.dp
internal val ProfileMuted: Color get() = themed(0xFF73817C)
internal val ProfileHairline: Color get() = themed(0xFFE4E7DF)
internal val ProfileField: Color get() = themed(0xFFF0F2EC)
internal val ProfileFieldBorder: Color get() = themed(0xFFE0E5DC)
internal val ProfileShareBg: Color get() = themed(0xFFEAEEE8)
internal val ProfilePlaceholder: Color get() = themed(0xFFDCE4DD)
internal val ProfileError: Color get() = themed(0xFFC94A4A)

// ───────────── Model UI ─────────────
/**
 * avatar / cover / photos nhận: URL (String), Uri, hoặc @DrawableRes Int — Coil đều hiểu.
 */
data class ProfileUi(
    val name: String,
    val username: String,
    val bio: String,
    val xHandle: String,
    val website: String,
    val followers: Int,
    val following: Int,
    val avatar: Any?,
    val cover: Any?,
    val photos: List<Any>,
)

// ───────────── ViewModel ─────────────
class ProfileViewModel : ViewModel() {

    var profile by mutableStateOf(sampleProfile())
        private set

    /** Lưu thông tin từ màn Edit profile. Dữ liệu đang nằm trong bộ nhớ (chưa có backend/DB). */
    fun save(
        name: String,
        username: String,
        bio: String,
        xHandle: String,
        website: String,
        avatar: Any?,
        cover: Any?,
    ) {
        profile = profile.copy(
            name = name.trim(),
            username = username.trim().removePrefix("@"),
            bio = bio.trim(),
            xHandle = xHandle.trim().removePrefix("@"),
            website = website.trim(),
            avatar = avatar,
            cover = cover,
        )
    }
}

// Ảnh mẫu (picsum). Thay bằng link thật hoặc R.drawable.xxx của bạn.
private fun sampleProfile() = ProfileUi(
    name = "Sofia Chen",
    username = "sofia.chen",
    bio = "Collecting places, not things.\nSlow days & little detours. \uD83C\uDF3F",
    xHandle = "sofiaonroad",
    website = "sofiachen.co",
    followers = 2481,
    following = 386,
    avatar = "https://picsum.photos/seed/sofia-avatar/400/400",
    cover = "https://picsum.photos/seed/amalfi-cover/1200/480",
    photos = listOf(
        "https://picsum.photos/seed/amalfi-coast/600/600",
        "https://picsum.photos/seed/italian-alley/600/600",
        "https://picsum.photos/seed/cafe-table/600/600",
        "https://picsum.photos/seed/cliff-trail/600/600",
        "https://picsum.photos/seed/blue-bay/600/600",
        "https://picsum.photos/seed/wildflowers/600/600",
    ),
)

// ───────────── Tiện ích ─────────────
fun formatProfileCount(n: Int): String = String.format(Locale.US, "%,d", n)

/** Link hồ sơ (giả định). Đổi domain thật của app khi có. */
fun profileLink(p: ProfileUi): String = "https://journet.app/@${p.username}"

/** "sofiachen.co" -> "https://sofiachen.co" */
fun String.toWebUrl(): String =
    trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }

/**
 * Mở bảng chia sẻ GỐC của Android (Share sheet): Messages, Zalo, Gmail, Copy, Nearby Share…
 */
fun shareProfile(context: Context, p: ProfileUi) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${p.name} on Journet")
        putExtra(Intent.EXTRA_TEXT, "${p.name} (@${p.username}) on Journet\n${profileLink(p)}")
    }
    val chooser = Intent.createChooser(send, "Share profile")
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

/** Sao chép link hồ sơ vào clipboard. */
fun copyProfileLink(context: Context, p: ProfileUi) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Profile link", profileLink(p)))
    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
}
