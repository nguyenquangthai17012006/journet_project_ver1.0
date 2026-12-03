package com.journet.app

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.dialog
import coil.compose.AsyncImage

// ═════════════════════════════════════════════════════════════
//  POP-UP "BẠN ĐANG NGHĨ GÌ?" (mở khi bấm ô "What's on your mind?" ở Home)
//  Liên kết:
//    • JournetHome.kt   : onCompose = nav.navigate(Route.CREATE_POST) (giữ nguyên) +
//                         FeedViewModel.addPost(...) để bài mới lên đầu bảng tin
//    • ProfileModel.kt  : ProfileViewModel.profile → tên + avatar người đăng
//    • MainActivity.kt  : postComposerDestination(nav, feedVm, profileVm) thay cho
//                         PlaceholderScreen ở Route.CREATE_POST (nút + ở thanh bar cũng mở popup này)
//  Là "dialog destination": Home vẫn hiện phía sau lớp mờ.
// ═════════════════════════════════════════════════════════════

private val PcInk: Color get() = themed(0xFF161B4F)
private val PcMuted: Color get() = themed(0xFF6F78A3)
private val PcGreenTop: Color get() = themed(0xFF45C2B1)      // xanh lá chủ đạo (Teal của app, sáng hơn ở đỉnh)
private val PcGreenBottom: Color get() = themed(0xFF2BA89A)   // = Teal

private val Audiences = listOf("Công khai", "Bạn bè", "Chỉ mình tôi")
private val QuickEmojis = listOf("😀", "😂", "😍", "🥰", "😎", "👍", "❤️", "🙏", "🎉", "☕")

/** Thêm popup vào NavHost: 1 dòng trong MainActivity (thay composable(Route.CREATE_POST)). */
fun NavGraphBuilder.postComposerDestination(
    nav: NavController,
    feedVm: FeedViewModel,
    profileVm: ProfileViewModel,
    postVm: PostDetailViewModel,
) {
    dialog(
        route = Route.CREATE_POST,
        dialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    ) { PostComposerDialog(feedVm, profileVm, postVm, nav) }
}

@Composable
fun PostComposerDialog(feedVm: FeedViewModel, profileVm: ProfileViewModel, postVm: PostDetailViewModel, nav: NavController) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }

    var text by rememberSaveable { mutableStateOf("") }
    var audience by rememberSaveable { mutableStateOf(Audiences[1]) }   // mặc định "Bạn bè" như ảnh
    var image by rememberSaveable { mutableStateOf<Uri?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var emojiOpen by remember { mutableStateOf(false) }

    val me = profileVm.profile
    val canPost = text.isNotBlank() || image != null

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) image = uri
    }

    fun soon() = Toast.makeText(context, "Tính năng sắp ra mắt", Toast.LENGTH_SHORT).show()

    fun post() {
        if (!canPost) return
        focus.clearFocus()
        val avatar = when (val a = me.avatar) {
            is String -> a
            is Uri -> a.toString()
            else -> null
        }
        // Python kiểm tra + làm sạch rồi đăng ngầm; nhận xong thì bài lên đầu Home
        postVm.publish(context, text.trim(), image, me.name, me.avatar, audience) { clean ->
            feedVm.addPost(clean, image?.toString(), me.name, avatar)
            nav.popBackStack()
        }
    }

    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }

    val card = RoundedCornerShape(32.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .shadow(18.dp, card, ambientColor = themed(0x223A4FA8), spotColor = themed(0x333A4FA8))
            .clip(card)
            .background(Brush.verticalGradient(listOf(themed(0xFAF4F7FF), themed(0xF2E6ECFB))))
            .border(1.dp, Brush.verticalGradient(listOf(glassWhite(1f), glassWhite(0.4f))), card)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        // ── Hàng trên: X · tiêu đề · Đăng ──
        Box(Modifier.fillMaxWidth().height(44.dp)) {
            Box(
                Modifier.align(Alignment.CenterStart).size(40.dp).pcGlass(CircleShape)
                    .clickable { focus.clearFocus(); nav.popBackStack() },
                Alignment.Center
            ) { Icon(PcIcClose, "Đóng", tint = PcInk, modifier = Modifier.size(18.dp)) }

            Text(
                "Bạn đang nghĩ gì?", color = PcInk, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )

            // Nút Đăng: xanh lá chủ đạo của app
            val pill = RoundedCornerShape(50)
            Box(
                Modifier.align(Alignment.CenterEnd).height(38.dp)
                    .alpha(if (canPost) 1f else 0.45f)
                    .shadow(8.dp, pill, ambientColor = themed(0x332BA89A), spotColor = themed(0x552BA89A))
                    .clip(pill)
                    .background(Brush.verticalGradient(listOf(PcGreenTop, PcGreenBottom)))
                    .border(1.dp, glassWhite(0.55f), pill)
                    .clickable(enabled = canPost) { post() }
                    .padding(horizontal = 24.dp),
                Alignment.Center
            ) { Text("Đăng", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }

        // ── Người đăng + đối tượng ──
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            JournetAvatar(me.avatar, me.name, 56.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(me.name, color = PcInk, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Box {
                    Row(
                        Modifier.height(30.dp).pcGlass(RoundedCornerShape(50))
                            .clickable { menuOpen = true }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(audienceIcon(audience), null, tint = PcInk, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(audience, color = PcInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(2.dp))
                        Icon(PcIcChevronDown, null, tint = PcInk, modifier = Modifier.size(16.dp))
                    }
                    if (menuOpen) {
                        AudiencePopup(
                            selected = audience,
                            onSelect = { audience = it; menuOpen = false },
                            onDismiss = { menuOpen = false },
                        )
                    }
                }
            }
        }

        // ── Ô nhập nội dung ──
        Spacer(Modifier.height(14.dp))
        val box = RoundedCornerShape(26.dp)
        Column(
            Modifier.fillMaxWidth().heightIn(min = 160.dp).clip(box)
                .background(Brush.verticalGradient(listOf(glassWhite(0.55f), glassWhite(0.25f))))
                .border(1.dp, Brush.verticalGradient(listOf(glassWhite(0.95f), glassWhite(0.3f))), box)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it.take(2000) },
                textStyle = TextStyle(color = PcInk, fontSize = 16.sp, lineHeight = 23.sp),
                cursorBrush = SolidColor(PcGreenBottom),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp).focusRequester(requester),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) Text("Chia sẻ suy nghĩ của bạn...", color = PcMuted, fontSize = 16.sp)
                        inner()
                    }
                }
            )
            image?.let { uri ->
                Spacer(Modifier.height(10.dp))
                Box(Modifier.size(84.dp)) {
                    AsyncImage(
                        model = uri, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(16.dp))
                    )
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape)
                            .background(themed(0xB3183E36)).clickable { image = null },
                        Alignment.Center
                    ) { Icon(PcIcClose, "Bỏ ảnh", tint = Color.White, modifier = Modifier.size(11.dp)) }
                }
            }
        }

        // ── Dải emoji (hiện khi bấm nút mặt cười) ──
        if (emojiOpen) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                QuickEmojis.forEach { e ->
                    Text(
                        e, fontSize = 22.sp,
                        modifier = Modifier.clip(CircleShape).clickable { text += e }.padding(3.dp)
                    )
                }
            }
        }

        // ── Hàng công cụ: Ảnh · Video · Emoji · Vị trí · Lịch · Thêm ──
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolButton(PcIcImage, "Ảnh", Modifier.weight(1f), selected = image != null) {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            ToolButton(PcIcVideo, "Video", Modifier.weight(1f)) { soon() }
            ToolButton(PcIcSmile, "Emoji", Modifier.weight(1f), selected = emojiOpen) { emojiOpen = !emojiOpen }
            ToolButton(PcIcPin, "Vị trí", Modifier.weight(1f)) { soon() }
            ToolButton(PcIcCalendar, "Lên lịch", Modifier.weight(1f)) { soon() }
            ToolButton(PcIcMore, "Thêm", Modifier.weight(1f)) { soon() }
        }
    }
}

private fun audienceIcon(a: String): ImageVector = when (a) {
    "Công khai" -> PcIcGlobe
    "Chỉ mình tôi" -> PcIcLock
    else -> PcIcPeople
}

/** Menu chọn đối tượng: kính mờ (liquid glass), bo tròn góc, mục đang chọn có nền xanh lá + dấu tích */
@Composable
private fun AudiencePopup(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val density = LocalDensity.current
    val pad = 14.dp                      // chừa chỗ cho bóng đổ không bị cắt
    val offset = with(density) { IntOffset((-pad).roundToPx(), (30.dp + 6.dp - pad).roundToPx()) }
    val panel = RoundedCornerShape(26.dp)
    Popup(
        alignment = Alignment.TopStart,
        offset = offset,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(Modifier.padding(pad)) {
            Column(
                Modifier.width(212.dp)
                    .shadow(16.dp, panel, ambientColor = themed(0x223A4FA8), spotColor = themed(0x403A4FA8))
                    .clip(panel)
                    .background(Brush.verticalGradient(listOf(themed(0xF7FAFBFF), themed(0xEBE9EFFC))))
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(glassWhite(1f), glassWhite(0.4f))),
                        panel
                    )
                    .padding(6.dp)
            ) {
                Audiences.forEach { a ->
                    val on = a == selected
                    val row = RoundedCornerShape(20.dp)
                    Row(
                        Modifier.fillMaxWidth().height(46.dp).clip(row)
                            .background(if (on) PcGreenBottom.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable { onSelect(a) }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(audienceIcon(a), null, tint = if (on) PcGreenBottom else PcInk, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            a, color = if (on) PcGreenBottom else PcInk, fontSize = 15.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        if (on) Icon(PcIcCheck, null, tint = PcGreenBottom, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    desc: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.height(40.dp).pcGlass(shape, strong = selected).clickable(onClick = onClick),
        Alignment.Center
    ) { Icon(icon, desc, tint = if (selected) PcGreenBottom else PcInk, modifier = Modifier.size(21.dp)) }
}

/** Kính mờ (liquid glass) cho nút / chip trong popup */
private fun Modifier.pcGlass(shape: Shape, strong: Boolean = false): Modifier = this
    .shadow(6.dp, shape, ambientColor = themed(0x143A4FA8), spotColor = themed(0x223A4FA8))
    .clip(shape)
    .background(
        Brush.verticalGradient(
            if (strong) listOf(glassWhite(0.95f), glassWhite(0.65f))
            else listOf(glassWhite(0.75f), glassWhite(0.35f))
        )
    )
    .border(1.dp, Brush.verticalGradient(listOf(glassWhite(0.95f), glassWhite(0.35f))), shape)

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ
// ═════════════════════════════════════════════════════════════
private fun pcStroke(name: String, width: Float = 1.8f, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

private fun PathBuilder.pcCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private fun PathBuilder.pcRoundRect(l: Float, t: Float, r: Float, b: Float, c: Float) {
    moveTo(l + c, t); lineTo(r - c, t); quadTo(r, t, r, t + c)
    lineTo(r, b - c); quadTo(r, b, r - c, b); lineTo(l + c, b)
    quadTo(l, b, l, b - c); lineTo(l, t + c); quadTo(l, t, l + c, t); close()
}

private val PcIcClose = pcStroke("pcClose", 2.4f) {
    moveTo(6f, 6f); lineTo(18f, 18f)
    moveTo(18f, 6f); lineTo(6f, 18f)
}

private val PcIcChevronDown = pcStroke("pcChevronDown", 2.2f) {
    moveTo(6.5f, 9.5f); lineTo(12f, 15f); lineTo(17.5f, 9.5f)
}

private val PcIcPeople = pcStroke("pcPeople", 1.8f) {
    pcCircle(12f, 8f, 3.2f)
    moveTo(6f, 20.5f); quadTo(6f, 14f, 12f, 14f); quadTo(18f, 14f, 18f, 20.5f); close()
    pcCircle(4.6f, 9.5f, 2.3f)
    moveTo(2f, 17.5f); quadTo(2f, 13.6f, 4.8f, 13.6f)
    pcCircle(19.4f, 9.5f, 2.3f)
    moveTo(22f, 17.5f); quadTo(22f, 13.6f, 19.2f, 13.6f)
}

private val PcIcImage = pcStroke("pcImage") {
    pcRoundRect(3.5f, 3.5f, 20.5f, 20.5f, 4f)
    pcCircle(9f, 9f, 1.6f)
    moveTo(3.8f, 17f); lineTo(9f, 12.5f); lineTo(13f, 16f); lineTo(15.5f, 14f); lineTo(20.2f, 18f)
}

private val PcIcVideo = pcStroke("pcVideo") {
    pcRoundRect(3.5f, 3.5f, 20.5f, 20.5f, 4f)
    moveTo(10f, 8.5f); lineTo(15.5f, 12f); lineTo(10f, 15.5f); close()
}

private val PcIcSmile = pcStroke("pcSmile") {
    pcCircle(12f, 12f, 9f)
    pcCircle(9f, 10f, 0.6f)
    pcCircle(15f, 10f, 0.6f)
    moveTo(8f, 14.2f); quadTo(12f, 18f, 16f, 14.2f)
}

private val PcIcPin = pcStroke("pcPin") {
    moveTo(12f, 21f)
    curveTo(7f, 15.5f, 5.5f, 12.5f, 5.5f, 9.5f)
    arcTo(6.5f, 6.5f, 0f, false, true, 18.5f, 9.5f)
    curveTo(18.5f, 12.5f, 17f, 15.5f, 12f, 21f)
    close()
    pcCircle(12f, 9.5f, 2.3f)
}

private val PcIcCalendar = pcStroke("pcCalendar") {
    pcRoundRect(3.5f, 5f, 20.5f, 20.5f, 3.5f)
    moveTo(3.5f, 10f); lineTo(20.5f, 10f)
    moveTo(8f, 3f); lineTo(8f, 7f)
    moveTo(16f, 3f); lineTo(16f, 7f)
    moveTo(8f, 14f); lineTo(8.1f, 14f)
    moveTo(12f, 14f); lineTo(12.1f, 14f)
    moveTo(16f, 14f); lineTo(16.1f, 14f)
    moveTo(8f, 17.2f); lineTo(8.1f, 17.2f)
    moveTo(12f, 17.2f); lineTo(12.1f, 17.2f)
}

private val PcIcMore: ImageVector =
    ImageVector.Builder("pcMore", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            pcCircle(5.5f, 12f, 1.8f)
            pcCircle(12f, 12f, 1.8f)
            pcCircle(18.5f, 12f, 1.8f)
        }
    }.build()

private val PcIcCheck = pcStroke("pcCheck", 2.6f) {
    moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
}

/** Công khai = quả địa cầu */
private val PcIcGlobe = pcStroke("pcGlobe") {
    pcCircle(12f, 12f, 9f)
    moveTo(3f, 12f); lineTo(21f, 12f)
    moveTo(12f, 3f); quadTo(6.5f, 12f, 12f, 21f)
    moveTo(12f, 3f); quadTo(17.5f, 12f, 12f, 21f)
}

/** Chỉ mình tôi = ổ khóa */
private val PcIcLock = pcStroke("pcLock") {
    pcRoundRect(5f, 10.5f, 19f, 20.5f, 3f)
    moveTo(8f, 10.5f); lineTo(8f, 8f)
    arcTo(4f, 4f, 0f, false, true, 16f, 8f)
    lineTo(16f, 10.5f)
}
