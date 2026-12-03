package com.journet.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import coil.compose.AsyncImage
import java.util.Locale

// ═════════════════════════════════════════════════════════════
//  MÀN HÌNH CỘNG ĐỒNG (tab Community của thanh bar dưới)
//  Dữ liệu + logic: CommunityModel.kt  →  community_backend.py (Python)
//  Dùng lại từ các file cũ: Bg / Dark / Teal / JournetAvatar (JournetHome.kt),
//  ProfileViewModel + ProfileRoundButton + PfChevronLeft (ProfileModel/ProfileScreen),
//  ProfileField / ProfileFieldBorder (ProfileModel.kt).
//  Thanh bar dưới do MainActivity vẽ (JournetBottomBar) → màn này chỉ chừa chỗ 120dp.
// ═════════════════════════════════════════════════════════════

internal val CmMuted: Color get() = themed(0xFF73817C)
internal val CmHairline: Color get() = themed(0xFFE4E7DF)
internal val CmChipIdle: Color get() = themed(0xFFE8ECE4)
internal val CmChipText: Color get() = themed(0xFF3F5750)
internal val CmPlaceholder: Color get() = themed(0xFFDCE4DD)
internal val CmSurface: Color get() = themed(0xFFF4F7F3)
internal val CmPad = 20.dp

/** Nền: xanh nhạt rất nhẹ để thẻ trắng nổi lên (như ảnh thiết kế) */
internal fun Modifier.cmBackground(): Modifier =
    this.background(Brush.verticalGradient(listOf(themed(0xFFF0F4F0), themed(0xFFF6F8F4), themed(0xFFF8FAF6))))

/** Thẻ trắng bo tròn + đổ bóng mềm */
internal fun Modifier.cmCard(shape: Shape): Modifier = this
    .shadow(6.dp, shape, ambientColor = themed(0x0F000000), spotColor = themed(0x1A123D36))
    .clip(shape)
    .background(Surface)

// ───────────── Màn hình chính ─────────────
@Composable
fun CommunityScreen(vm: CommunityViewModel, profileVm: ProfileViewModel, nav: NavController) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.start(context.applicationContext) }
    val me = profileVm.profile

    var composeOpen by rememberSaveable { mutableStateOf(false) }
    var autoPick by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().cmBackground().statusBarsPadding()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            // chừa chỗ cho thanh bar nổi ở dưới
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            item { CommunityHeader(onSearch = { nav.navigate(CommunityRoutes.GROUPS) }) }

            item {
                Column {
                    Spacer(Modifier.height(22.dp))
                    CmSectionTitle("Nhóm của bạn", "Xem tất cả") { nav.navigate(CommunityRoutes.GROUPS) }
                    Spacer(Modifier.height(4.dp))
                    CmGroupRow(vm.groups) { nav.navigate(CommunityRoutes.group(it.id)) }
                }
            }

            item {
                Column {
                    Spacer(Modifier.height(18.dp))
                    CmSectionTitle("Từ cộng đồng của bạn")
                    Spacer(Modifier.height(12.dp))
                    CmChips(vm.chips, vm.category) { vm.selectCategory(it) }
                    Spacer(Modifier.height(14.dp))
                    CmComposer(
                        avatar = me.avatar, name = me.name,
                        onCompose = { autoPick = false; composeOpen = true },
                        onPhoto = { autoPick = true; composeOpen = true },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            vm.error?.let { e ->
                item { Text(e, color = Color.Red, fontSize = 13.sp, modifier = Modifier.padding(CmPad)) }
            }

            if (vm.posts.isEmpty() && vm.error == null) {
                item {
                    Text(
                        "Chưa có bài viết nào. Hãy là người đầu tiên chia sẻ khoảnh khắc.", color = CmMuted, fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 28.dp, start = CmPad, end = CmPad),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }

            items(vm.posts, key = { it.id }) { p ->
                CommunityPostCard(
                    post = p,
                    showGroup = true,
                    onGroup = { nav.navigate(CommunityRoutes.group(p.groupId)) },
                    onLike = { vm.like(p.id) },
                    onComment = { vm.openComments(p.id) },
                    onHide = { vm.hidePost(p.id) },
                )
            }
        }
    }

    if (composeOpen) {
        CommunityComposeDialog(
            groups = vm.groups.filter { it.joined },
            initialGroupId = null,
            autoPickImage = autoPick,
            me = me,
            onDismiss = { composeOpen = false },
            onPost = { gid, text, img ->
                vm.createPost(gid, text, img, me.name, me.avatar)
                composeOpen = false
            },
        )
    }
    vm.comments?.let { c ->
        CommunityCommentsDialog(
            data = c,
            onDismiss = { vm.closeComments() },
            onSend = { vm.addComment(it, me.name, me.avatar) },
        )
    }
}

// ───────────── Tiêu đề + nút tìm kiếm ─────────────
@Composable
private fun CommunityHeader(onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = CmPad, end = CmPad - 4.dp, top = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Cộng đồng", color = Dark, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp
            )
            Spacer(Modifier.height(3.dp))
            Text("Tìm người đồng điệu. Chia sẻ hành trình của bạn.", color = CmMuted, fontSize = 14.sp)
        }
        CmRoundButton(CmIcSearch, "Tìm kiếm", onSearch, Modifier.padding(top = 2.dp))
    }
}

/** Nút tròn trắng có đổ bóng (cùng kiểu nút ở thanh trên của Home) */
@Composable
internal fun CmRoundButton(icon: ImageVector, desc: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(42.dp)
            .shadow(8.dp, CircleShape, ambientColor = themed(0x14000000), spotColor = themed(0x26123D36))
            .clip(CircleShape).background(Surface).clickable(onClick = onClick),
        Alignment.Center
    ) { Icon(icon, desc, tint = Dark, modifier = Modifier.size(22.dp)) }
}

@Composable
internal fun CmSectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = CmPad), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text, color = Dark, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp, modifier = Modifier.weight(1f)
        )
        if (action != null) {
            Text(
                action, color = Teal, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onAction)
                    .padding(vertical = 4.dp)
            )
        }
    }
}

// ───────────── Hàng "Your groups" (3 thẻ vừa khít màn hình, nhiều hơn thì vuốt ngang) ─────────────
@Composable
private fun CmGroupRow(groups: List<CmGroupUi>, onOpen: (CmGroupUi) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 8.dp
        val cardW = (maxWidth - CmPad * 2 - gap * 2) / 3
        LazyRow(
            contentPadding = PaddingValues(horizontal = CmPad, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            items(groups, key = { it.id }) { g -> CmGroupCard(g, cardW) { onOpen(g) } }
        }
    }
}

@Composable
private fun CmGroupCard(g: CmGroupUi, width: Dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.width(width).cmCard(shape).clickable(onClick = onClick)) {
        Box {
            AsyncImage(
                model = g.cover.ifBlank { null }, contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.47f).background(CmPlaceholder),
                contentScale = ContentScale.Crop
            )
            if (g.joined) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp)
                        .clip(CircleShape).background(Surface),
                    Alignment.Center
                ) { Icon(CmIcCheck, "Đã tham gia", tint = Dark, modifier = Modifier.size(13.dp)) }
            }
        }
        Column(Modifier.padding(start = 9.dp, end = 9.dp, top = 9.dp, bottom = 11.dp)) {
            Text(
                g.name, color = Dark, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                g.newLabel, color = if (g.newPosts > 0) Teal else CmMuted, fontSize = 12.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ───────────── Chip lọc: All groups · Travel · Food & coffee ─────────────
@Composable
private fun CmChips(chips: List<CmChipUi>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = CmPad),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        chips.forEach { c ->
            val on = c.key == selected
            Box(
                Modifier.height(32.dp).clip(CircleShape)
                    .background(if (on) InkFill else CmChipIdle)
                    .clickable { onSelect(c.key) }
                    .padding(horizontal = 16.dp),
                Alignment.Center
            ) {
                Text(
                    c.label, color = if (on) Color.White else CmChipText,
                    fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1
                )
            }
        }
    }
}

// ───────────── Ô "Share a moment with your groups..." ─────────────
@Composable
internal fun CmComposer(avatar: Any?, name: String, onCompose: () -> Unit, onPhoto: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = CmPad)
            .cmCard(RoundedCornerShape(16.dp))
            .clickable(onClick = onCompose)
            .height(54.dp).padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        JournetAvatar(avatar, name, 34.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            "Chia sẻ khoảnh khắc với các nhóm...", color = CmMuted, fontSize = 13.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Box(Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onPhoto), Alignment.Center) {
            Icon(CmIcImage, "Thêm ảnh", tint = Dark, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(4.dp))
        // Nút Đăng: bấm để mở hộp soạn bài và đăng
        Box(
            Modifier.height(34.dp).clip(CircleShape).background(InkFill)
                .clickable(onClick = onCompose).padding(horizontal = 16.dp),
            Alignment.Center
        ) { Text("Đăng", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    }
}

// ───────────── Thẻ bài viết (dùng ở Community và trang nhóm) ─────────────
/**
 * showGroup = true : header hiện ảnh vuông + tên NHÓM, dòng phụ "Tác giả · thời gian" (màn Community)
 * showGroup = false: header hiện avatar + tên TÁC GIẢ (trang nhóm)
 */
@Composable
internal fun CommunityPostCard(
    post: CmPostUi,
    showGroup: Boolean,
    onGroup: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onHide: () -> Unit,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = CmPad, vertical = 5.dp)
            .cmCard(RoundedCornerShape(16.dp))
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp)
    ) {
        // ── Header ──
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showGroup) {
                AsyncImage(
                    model = post.groupAvatar.ifBlank { null }, contentDescription = null,
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp))
                        .background(CmPlaceholder).clickable(onClick = onGroup),
                    contentScale = ContentScale.Crop
                )
            } else {
                JournetAvatar(post.authorAvatar.ifBlank { null }, post.author, 36.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (showGroup) post.groupName else post.author,
                    color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = if (showGroup) Modifier.clickable(onClick = onGroup) else Modifier
                )
                Text(
                    when {
                        showGroup -> "${post.author} · ${post.time}"
                        post.isNew -> "${post.time} · Mới"
                        else -> post.time
                    },
                    color = CmMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).clickable { menu = true },
                    Alignment.Center
                ) { Icon(CmIcMore, "Thêm", tint = Dark, modifier = Modifier.size(24.dp)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Sao chép liên kết") },
                        onClick = { menu = false; cmCopyLink(context, cmPostLink(post), "Liên kết bài viết") }
                    )
                    DropdownMenuItem(
                        text = { Text("Ẩn bài viết") },
                        onClick = { menu = false; onHide() }
                    )
                }
            }
        }

        // ── Nội dung ──
        if (post.text.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(post.text, color = Dark, fontSize = 14.sp, lineHeight = 20.sp)
        }
        if (post.image.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            AsyncImage(
                model = post.image, contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(2.2f)
                    .clip(RoundedCornerShape(14.dp)).background(CmPlaceholder),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(4.dp))
        } else {
            if (post.tag.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    post.tag.uppercase(), color = Teal, fontSize = 10.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(CmHairline))
        }

        // ── Hàng thao tác: tim · bình luận · ... · chia sẻ ──
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            CmAction(
                if (post.liked) CmIcHeartFilled else CmIcHeart,
                if (post.liked) Teal else Dark, "Thích", onLike
            )
            Text(cmCount(post.likes), color = Dark, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(18.dp))
            CmAction(CmIcComment, Dark, "Bình luận", onComment)
            Text(cmCount(post.comments), color = Dark, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            CmAction(CmIcShare, Dark, "Chia sẻ") { cmSharePost(context, post) }
        }
    }
}

@Composable
private fun CmAction(icon: ImageVector, tint: Color, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onClick), Alignment.Center) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(22.dp))
    }
}

// ───────────── Hộp soạn bài "Bài viết mới" (liquid glass) ─────────────
private val CmGlassInk: Color get() = themed(0xFF161B4F)
private val CmGlassMuted: Color get() = themed(0xFF6F78A3)
private val CmGreenTop: Color get() = themed(0xFF45C2B1)       // xanh lá chủ đạo (Teal) — sáng hơn ở đỉnh
private val CmGreenBottom: Color get() = themed(0xFF2BA89A)    // = Teal

/** Kính mờ (liquid glass) cho nút / chip: nền trong suốt chuyển màu + viền sáng + bóng mềm */
internal fun Modifier.cmGlass(shape: Shape, strong: Boolean = false): Modifier = this
    .shadow(6.dp, shape, ambientColor = themed(0x143A4FA8), spotColor = themed(0x223A4FA8))
    .clip(shape)
    .background(
        Brush.verticalGradient(
            if (strong) listOf(glassWhite(0.95f), glassWhite(0.65f))
            else listOf(glassWhite(0.75f), glassWhite(0.35f))
        )
    )
    .border(1.dp, Brush.verticalGradient(listOf(glassWhite(0.95f), glassWhite(0.35f))), shape)

@Composable
internal fun CommunityComposeDialog(
    groups: List<CmGroupUi>,
    initialGroupId: Int?,
    autoPickImage: Boolean,
    me: ProfileUi,
    onDismiss: () -> Unit,
    onPost: (Int, String, Uri?) -> Unit,
) {
    var groupId by rememberSaveable { mutableStateOf(initialGroupId ?: groups.firstOrNull()?.id ?: -1) }
    var draft by rememberSaveable { mutableStateOf("") }
    var image by rememberSaveable { mutableStateOf<Uri?>(null) }

    // Bộ chọn ảnh gốc của Android (Photo Picker) — không cần xin quyền
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) image = uri
    }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    LaunchedEffect(Unit) { if (autoPickImage) pick.launch(imageOnly) }

    val canPost = groupId != -1 && (draft.isNotBlank() || image != null)
    val card = RoundedCornerShape(32.dp)
    val field = RoundedCornerShape(24.dp)
    val pill = RoundedCornerShape(50)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 12.dp).fillMaxWidth()
                .shadow(18.dp, card, ambientColor = themed(0x223A4FA8), spotColor = themed(0x333A4FA8))
                .clip(card)
                .background(Brush.verticalGradient(listOf(themed(0xFAF4F7FF), themed(0xF2E6ECFB))))
                .border(1.dp, Brush.verticalGradient(listOf(glassWhite(1f), glassWhite(0.4f))), card)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            // ── Tiêu đề: avatar · "Bài viết mới" · đóng ──
            Row(verticalAlignment = Alignment.CenterVertically) {
                JournetAvatar(me.avatar, me.name, 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Bài viết mới", color = CmGlassInk, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier.size(38.dp).cmGlass(CircleShape).clickable(onClick = onDismiss),
                    Alignment.Center
                ) { Icon(CmIcClose, "Đóng", tint = CmGlassInk, modifier = Modifier.size(18.dp)) }
            }

            if (groups.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Hãy tham gia một nhóm trước khi chia sẻ.", color = CmGlassMuted, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
            } else {
                // ── Chọn nhóm: chip kính; nhóm đang chọn = xanh lá ──
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groups.forEach { g ->
                        val on = g.id == groupId
                        Box(
                            (if (on) Modifier
                                .shadow(6.dp, pill, ambientColor = themed(0x332BA89A), spotColor = themed(0x552BA89A))
                                .clip(pill)
                                .background(Brush.verticalGradient(listOf(CmGreenTop, CmGreenBottom)))
                                .border(1.dp, glassWhite(0.55f), pill)
                            else Modifier.cmGlass(pill))
                                .height(34.dp)
                                .clickable { groupId = g.id }
                                .padding(horizontal = 16.dp),
                            Alignment.Center
                        ) {
                            Text(
                                g.name, color = if (on) Color.White else CmGlassInk,
                                fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1
                            )
                        }
                    }
                }

                // ── Ô nhập nội dung ──
                Spacer(Modifier.height(8.dp))
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.take(500) },
                    textStyle = TextStyle(color = CmGlassInk, fontSize = 15.sp, lineHeight = 22.sp),
                    cursorBrush = SolidColor(CmGreenBottom),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp)
                        .clip(field)
                        .background(Brush.verticalGradient(listOf(glassWhite(0.55f), glassWhite(0.25f))))
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(glassWhite(0.95f), glassWhite(0.3f))),
                            field
                        )
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    decorationBox = { inner ->
                        Box {
                            if (draft.isEmpty()) {
                                Text(
                                    "Chia sẻ khoảnh khắc với các nhóm...",
                                    color = CmGlassMuted, fontSize = 15.sp, lineHeight = 22.sp
                                )
                            }
                            inner()
                        }
                    }
                )

                image?.let { uri ->
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(2.2f).clip(RoundedCornerShape(22.dp))
                            .border(1.dp, glassWhite(0.8f), RoundedCornerShape(22.dp))
                            .background(CmPlaceholder)
                    ) {
                        AsyncImage(uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp)
                                .clip(CircleShape).background(themed(0x99183E36)).clickable { image = null },
                            Alignment.Center
                        ) { Icon(CmIcClose, "Xóa ảnh", tint = Color.White, modifier = Modifier.size(16.dp)) }
                    }
                }

                // ── Hàng dưới: Ảnh · Đăng ──
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.height(40.dp).cmGlass(pill, strong = image != null)
                            .clickable { pick.launch(imageOnly) }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            CmIcImage, "Thêm ảnh", tint = if (image != null) CmGreenBottom else CmGlassInk,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Ảnh", color = CmGlassInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.height(40.dp)
                            .alpha(if (canPost) 1f else 0.45f)
                            .shadow(8.dp, pill, ambientColor = themed(0x332BA89A), spotColor = themed(0x552BA89A))
                            .clip(pill)
                            .background(Brush.verticalGradient(listOf(CmGreenTop, CmGreenBottom)))
                            .border(1.dp, glassWhite(0.55f), pill)
                            .clickable(enabled = canPost) { onPost(groupId, draft.trim(), image) }
                            .padding(horizontal = 26.dp),
                        Alignment.Center
                    ) { Text("Đăng", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// ───────────── Hộp bình luận ─────────────
@Composable
internal fun CommunityCommentsDialog(data: CmCommentsUi, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    val shape = RoundedCornerShape(26.dp)
    val canSend = draft.isNotBlank()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(horizontal = 18.dp).fillMaxWidth().heightIn(max = 560.dp)
                .clip(shape).background(Bg).padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Bình luận", color = Dark, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onDismiss), Alignment.Center) {
                    Icon(CmIcClose, "Đóng", tint = Dark, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(8.dp))

            if (data.items.isEmpty()) {
                Text(
                    "Chưa có bình luận nào. Hãy bắt đầu cuộc trò chuyện.", color = CmMuted, fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(data.items, key = { it.id }) { c ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            JournetAvatar(c.avatar.ifBlank { null }, c.author, 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.author, color = Dark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(8.dp))
                                    Text(c.time, color = CmMuted, fontSize = 12.sp)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(c.text, color = Dark, fontSize = 14.sp, lineHeight = 20.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it.take(300) },
                    singleLine = true,
                    textStyle = TextStyle(color = Dark, fontSize = 15.sp),
                    cursorBrush = SolidColor(Teal),
                    modifier = Modifier.weight(1f).height(44.dp)
                        .clip(CircleShape).background(ProfileField)
                        .border(1.dp, ProfileFieldBorder, CircleShape)
                        .padding(horizontal = 18.dp),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (draft.isEmpty()) {
                                Text("Viết bình luận...", color = CmMuted.copy(alpha = 0.7f), fontSize = 15.sp)
                            }
                            inner()
                        }
                    }
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .background(InkFill.copy(alpha = if (canSend) 1f else 0.35f))
                        .clickable(enabled = canSend) { onSend(draft.trim()); draft = "" },
                    Alignment.Center
                ) { Icon(CmIcShare, "Gửi", tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
        }
    }
}

// ───────────── Tiện ích chia sẻ / sao chép ─────────────
internal fun cmCount(n: Int): String =
    if (n >= 1000) String.format(Locale.US, "%.1fK", n / 1000f).replace(".0K", "K") else n.toString()

/** Link bài viết / nhóm (giả định). Đổi domain thật của app khi có. */
internal fun cmPostLink(p: CmPostUi): String = "https://journet.app/g/${p.groupId}/p/${p.id}"

internal fun cmGroupLink(g: CmGroupUi): String = "https://journet.app/g/${g.id}"

/** Mở bảng chia sẻ GỐC của Android. */
internal fun cmShareText(context: Context, subject: String, body: String, title: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    val chooser = Intent.createChooser(send, title)
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

internal fun cmSharePost(context: Context, p: CmPostUi) {
    val quote = if (p.text.isBlank()) "" else "${p.text}\n\n"
    cmShareText(context, "${p.author} trong ${p.groupName} trên Journet", quote + cmPostLink(p), "Chia sẻ bài viết")
}

internal fun cmShareGroup(context: Context, g: CmGroupUi) {
    cmShareText(context, "${g.name} trên Journet", "Tham gia ${g.name} trên Journet\n${cmGroupLink(g)}", "Chia sẻ nhóm")
}

internal fun cmCopyLink(context: Context, link: String, label: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, link))
    Toast.makeText(context, "Đã sao chép liên kết", Toast.LENGTH_SHORT).show()
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (nét 1.8, đầu tròn) — không cần thư viện icons-extended
// ═════════════════════════════════════════════════════════════
private fun cmStroke(name: String, width: Float = 1.8f, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

private fun PathBuilder.cmCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private fun PathBuilder.cmHeart() {
    moveTo(12f, 20.8f)
    curveTo(6.5f, 17f, 2.6f, 13.8f, 2.6f, 9.2f)
    curveTo(2.6f, 6.3f, 4.8f, 4f, 7.7f, 4f)
    curveTo(9.5f, 4f, 11.1f, 4.9f, 12f, 6.4f)
    curveTo(12.9f, 4.9f, 14.5f, 4f, 16.3f, 4f)
    curveTo(19.2f, 4f, 21.4f, 6.3f, 21.4f, 9.2f)
    curveTo(21.4f, 13.8f, 17.5f, 17f, 12f, 20.8f)
    close()
}

internal val CmIcSearch = cmStroke("cmSearch") {
    cmCircle(11f, 11f, 6.5f)
    moveTo(16f, 16f); lineTo(20.5f, 20.5f)
}

internal val CmIcHeart = cmStroke("cmHeart") { cmHeart() }

internal val CmIcHeartFilled: ImageVector =
    ImageVector.Builder("cmHeartFilled", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ) { cmHeart() }
    }.build()

internal val CmIcComment = cmStroke("cmComment") {
    moveTo(7.9f, 20f)
    arcTo(9f, 9f, 0f, true, false, 4f, 16.1f)
    lineTo(2f, 22f)
    close()
}

/** Chia sẻ = mũi tên cong "chuyển tiếp" như ảnh thiết kế */
internal val CmIcShare = cmStroke("cmShare", 1.9f) {
    moveTo(14f, 5f); lineTo(21f, 11.5f); lineTo(14f, 18f); lineTo(14f, 14.5f)
    quadTo(6.5f, 14.5f, 3.5f, 19.5f)
    quadTo(4f, 10f, 14f, 9f)
    close()
}

internal val CmIcMore: ImageVector =
    ImageVector.Builder("cmMore", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            cmCircle(5.5f, 12f, 1.6f)
            cmCircle(12f, 12f, 1.6f)
            cmCircle(18.5f, 12f, 1.6f)
        }
    }.build()

internal val CmIcImage = cmStroke("cmImage") {
    moveTo(7f, 3.5f); lineTo(17f, 3.5f); quadTo(20.5f, 3.5f, 20.5f, 7f)
    lineTo(20.5f, 17f); quadTo(20.5f, 20.5f, 17f, 20.5f); lineTo(7f, 20.5f)
    quadTo(3.5f, 20.5f, 3.5f, 17f); lineTo(3.5f, 7f); quadTo(3.5f, 3.5f, 7f, 3.5f); close()
    cmCircle(9f, 9f, 1.6f)
    moveTo(3.8f, 17f); lineTo(9f, 12.5f); lineTo(13f, 16f); lineTo(15.5f, 14f); lineTo(20.2f, 18f)
}

internal val CmIcCheck = cmStroke("cmCheck", 2.6f) {
    moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
}

internal val CmIcClose = cmStroke("cmClose", 2.2f) {
    moveTo(6f, 6f); lineTo(18f, 18f)
    moveTo(18f, 6f); lineTo(6f, 18f)
}
