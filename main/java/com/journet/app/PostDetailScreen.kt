package com.journet.app

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import coil.compose.AsyncImage

// ═════════════════════════════════════════════════════════════
//  MÀN HÌNH "BÀI VIẾT" — bình luận là cửa sổ nổi Liquid Glass
//  Liên kết:
//    • JournetHome.kt  : Bg · Dark · Teal · Surface(InkFill) · JournetAvatar · Post · FeedViewModel
//    • ThemeModel.kt   : themed() · themedPair() · glassWhite() → tự đổi theo chế độ sáng/tối
//    • ProfileModel    : profileVm.profile (tên + avatar người bình luận)
//    • PostDetailModel : PostDetailViewModel ↔ post_detail_backend.py
//  Đăng ký trong MainActivity:  postDetailDestination(nav, postVm, feedVm, profileVm)
// ═════════════════════════════════════════════════════════════

private val PdMuted: Color get() = themed(0xFF73817C)
private val PdHairline: Color get() = themed(0xFFE4E7DF)
private val PdHPad = 16.dp

// Kính: nền trong suốt chuyển màu (sáng: trắng-xanh nhạt · tối: xám-xanh đậm) + viền sáng + vệt phản chiếu
private val PdGlassTop: Color get() = themedPair(0xEBF6FAF6, 0xF0252E3B)
private val PdGlassBottom: Color get() = themedPair(0xE0DCE8DE, 0xF01A222D)

/** Thêm màn vào NavHost: 1 dòng trong MainActivity. */
fun NavGraphBuilder.postDetailDestination(
    nav: NavController,
    vm: PostDetailViewModel,
    feedVm: FeedViewModel,
    profileVm: ProfileViewModel,
) {
    composable(PostDetailRoutes.PATTERN, arguments = PostDetailRoutes.ARGS) { entry ->
        val id = entry.arguments?.getInt(PostDetailRoutes.ARG_ID) ?: return@composable
        val openComments = entry.arguments?.getBoolean(PostDetailRoutes.ARG_COMMENTS) ?: false
        PostDetailScreen(id, openComments, vm, feedVm, profileVm, nav)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostDetailScreen(
    id: Int,
    openComments: Boolean,
    vm: PostDetailViewModel,
    feedVm: FeedViewModel,
    profileVm: ProfileViewModel,
    nav: NavController,
) {
    val context = LocalContext.current
    val feedPost = feedVm.posts.firstOrNull { it.id == id }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(id) { vm.open(context, id, feedPost, openComments) }
    LaunchedEffect(vm.error) {
        vm.error?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show(); vm.clearError() }
    }

    val p = vm.post

    // Thích / lưu: Python giữ trạng thái chi tiết, đồng thời báo Home để 2 màn luôn khớp nhau
    val onLike = { vm.like(); feedPost?.let(feedVm::like); Unit }
    val onSave = { vm.save(); feedPost?.let(feedVm::save); Unit }

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PdTopBar(
                onBack = { nav.popBackStack() },
                menuOpen = menuOpen,
                onMenu = { menuOpen = it },
                saved = p?.saved == true,
                onSave = onSave,
                onCopy = { vm.copyLink(context) },
                onShare = { vm.share(context) },
            )

            if (p == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                    Text(
                        if (vm.loading) "Đang tải…" else "Không tìm thấy bài viết",
                        color = PdMuted, fontSize = 15.sp
                    )
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    // ── Tác giả ──
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = PdHPad).padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        JournetAvatar(p.avatar.ifBlank { null }, p.author, 46.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.author, color = Dark, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(p.time, color = PdMuted, fontSize = 15.sp)
                                Text("  ·  ", color = PdMuted, fontSize = 15.sp)
                                Icon(PdIcGlobe, "Công khai", tint = PdMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                        Box(
                            Modifier.size(40.dp).offset(x = 8.dp).clip(CircleShape).clickable { menuOpen = true },
                            Alignment.Center
                        ) { Icon(PdIcMore, "Thêm", tint = Dark, modifier = Modifier.size(26.dp)) }
                    }

                    if (p.text.isNotBlank()) {
                        Text(
                            p.text, color = Dark, fontSize = 17.sp, lineHeight = 24.sp,
                            modifier = Modifier.padding(horizontal = PdHPad).padding(top = 14.dp).fillMaxWidth()
                        )
                    }

                    if (p.images.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        PdGallery(p.images)
                    }

                    // ── Hàng thao tác ──
                    Row(
                        Modifier.fillMaxWidth().padding(start = PdHPad - 6.dp, end = PdHPad - 4.dp, top = 8.dp).height(46.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PdActionButton(if (p.liked) PdIcHeartFilled else PdIcHeart, if (p.liked) Teal else Dark, "Thích", 28.dp, onLike)
                        Text(p.likesLabel, color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(18.dp))
                        PdActionButton(PdIcComment, Dark, "Bình luận", 28.dp) { vm.openComments() }
                        Text(p.commentsLabel, color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(18.dp))
                        PdActionButton(PdIcSend, Dark, "Chia sẻ", 30.dp) { vm.share(context) }
                        Spacer(Modifier.weight(1f))
                        PdActionButton(if (p.saved) PdIcBookmarkFilled else PdIcBookmark, if (p.saved) Teal else Dark, "Lưu", 30.dp, onSave)
                    }

                    // ── Tiêu đề "Bình luận 87 ⌄" → mở cửa sổ nổi ──
                    Row(
                        Modifier.padding(top = 22.dp).clickable(
                            interactionSource = remember { MutableInteractionSource() }, indication = null
                        ) { vm.openComments() }
                            .padding(horizontal = PdHPad, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bình luận", color = Dark, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text(p.commentsLabel, color = PdMuted, fontSize = 21.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(10.dp))
                        Icon(PdIcDown, "Mở bình luận", tint = Dark, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }

            // ── Thanh nhập bình luận (chạm → mở cửa sổ nổi và gõ luôn) ──
            PdCommentBar(onClick = { vm.openComments(focus = true) }, enabled = p != null)
        }
    }
}

// ───────────── Thanh trên ─────────────
@Composable
private fun PdTopBar(
    onBack: () -> Unit,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    saved: Boolean,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).size(44.dp).clip(CircleShape).clickable(onClick = onBack),
            Alignment.Center
        ) { Icon(PdIcBack, "Quay lại", tint = Dark, modifier = Modifier.size(30.dp)) }

        Text(
            "Bài viết", color = Dark, fontSize = 21.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Center)
        )

        Box(Modifier.align(Alignment.CenterEnd).size(44.dp)) {
            Box(
                Modifier.fillMaxSize().clip(CircleShape).clickable { onMenu(true) },
                Alignment.Center
            ) { Icon(PdIcMore, "Thêm", tint = Dark, modifier = Modifier.size(28.dp)) }
            if (menuOpen) {
                Popup(
                    popupPositionProvider = BelowEndPositioner,
                    onDismissRequest = { onMenu(false) },
                    properties = PopupProperties(focusable = true)
                ) {
                    Box(Modifier.padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 24.dp)) {
                        Column(
                            Modifier.widthIn(min = 210.dp).pdGlass(RoundedCornerShape(26.dp)).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PdMenuItem(if (saved) PdIcBookmarkFilled else PdIcBookmark, if (saved) "Bỏ lưu bài viết" else "Lưu bài viết") { onMenu(false); onSave() }
                            PdMenuItem(PdIcSend, "Chia sẻ") { onMenu(false); onShare() }
                            PdMenuItem(PdIcComment, "Sao chép liên kết") { onMenu(false); onCopy() }
                        }
                    }
                }
            }
        }
    }
}

private object BelowEndPositioner : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize
    ): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width).coerceAtLeast(0)
        return IntOffset(x, anchorBounds.bottom)
    }
}

@Composable
private fun PdMenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = Dark, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

// ───────────── Ảnh bài viết ─────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PdGallery(images: List<String>) {
    val pager = rememberPagerState(pageCount = { images.size })
    Box(
        Modifier.padding(horizontal = PdHPad).fillMaxWidth().aspectRatio(1.84f)
            .clip(RoundedCornerShape(26.dp)).background(themed(0xFFDCE4DD))
    ) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            AsyncImage(
                model = images[page].ifBlank { null }, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
        }
        if (images.size > 1) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 14.dp)
                    .clip(RoundedCornerShape(50)).background(themed(0x99596662))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("${pager.currentPage + 1}/${images.size}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun PdActionButton(icon: ImageVector, tint: Color, desc: String, iconSize: Dp, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onClick), Alignment.Center) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(iconSize))
    }
}

// ───────────── Thanh nhập (dưới cùng của trang) ─────────────
@Composable
private fun PdCommentBar(onClick: () -> Unit, enabled: Boolean) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(PdIcPlus, "Thêm", tint = Dark, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(14.dp))
        Box(Modifier.width(2.dp).height(30.dp).background(Teal))
        Spacer(Modifier.width(12.dp))
        Text("Viết bình luận…", color = PdMuted.copy(alpha = 0.85f), fontSize = 18.sp, modifier = Modifier.weight(1f))
        Icon(PdIcSend, "Gửi", tint = Dark, modifier = Modifier.size(32.dp))
    }
}

// ═════════════════════════════════════════════════════════════
//  CỬA SỔ BÌNH LUẬN NỔI — LIQUID GLASS
//  • Android 12+: làm mờ thật phần nền phía sau cửa sổ (blur-behind)
//  • Thẻ kính: nền trong suốt chuyển màu + vệt phản chiếu + viền sáng; chế độ tối tự đổi màu
// ═════════════════════════════════════════════════════════════
/**
 * Đặt 1 lần ở JournetApp (MainActivity) → cửa sổ bình luận nổi trên MỌI màn (Home, Bài viết…).
 * Bấm bình luận ở Home chỉ hiện cửa sổ này, vẫn ở lại Home.
 */
@Composable
fun PostCommentsHost(vm: PostDetailViewModel, profileVm: ProfileViewModel, feedVm: FeedViewModel) {
    val me = profileVm.profile
    val p = vm.post
    // số bình luận đổi (thêm / xóa) → cập nhật thẻ bài ở Home
    LaunchedEffect(p?.id, p?.comments) { p?.let { feedVm.setComments(it.id, it.comments) } }

    if (vm.commentsOpen) {
        CommentsGlassPopup(
            data = vm.comments,
            expanded = vm.expanded,
            replyTo = vm.replyTo,
            focusInput = vm.focusInput,
            onExpand = { vm.expand(it) },
            onSort = { vm.setSort(it) },
            onDismiss = { vm.closeComments() },
            onMore = { vm.loadMore() },
            onLike = { vm.toggleCommentLike(it) },
            onReply = { vm.reply(it) },
            onCancelReply = { vm.cancelReply() },
            onDelete = { vm.deleteComment(it) },
            onRetry = { vm.retryFailed() },
            onSend = { t, uri, type -> vm.sendComment(t, uri, type, me.name, me.avatar) },
        )
    }
}

@Composable
private fun CommentsGlassPopup(
    data: PdCommentsUi,
    expanded: Boolean,
    replyTo: PdCommentUi?,
    focusInput: Boolean,
    onExpand: (Boolean) -> Unit,
    onSort: (String) -> Unit,
    onDismiss: () -> Unit,
    onMore: () -> Unit,
    onLike: (PdCommentUi) -> Unit,
    onReply: (PdCommentUi) -> Unit,
    onCancelReply: () -> Unit,
    onDelete: (PdCommentUi) -> Unit,
    onRetry: () -> Unit,
    onSend: (String, Uri?, String) -> Unit,
) {
    val shape = RoundedCornerShape(32.dp)
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.72f).dp
    val fullH = (LocalConfiguration.current.screenHeightDp * 0.90f).dp
    val drag = remember { floatArrayOf(0f) }
    var draft by rememberSaveable { mutableStateOf("") }
    var mediaRow by remember { mutableStateOf(false) }
    var attach by rememberSaveable { mutableStateOf<Uri?>(null) }
    var attachType by rememberSaveable { mutableStateOf("") }

    // Bộ chọn ảnh / video gốc của Android (Photo Picker) — không cần xin quyền
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { attach = uri; attachType = "image"; mediaRow = false }
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { attach = uri; attachType = "video"; mediaRow = false }
    }
    val pickGif = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { attach = uri; attachType = "gif"; mediaRow = false }
    }
    val requester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val canSend = draft.isNotBlank() || attach != null

    LaunchedEffect(focusInput, replyTo?.id) {
        if (focusInput || replyTo != null) runCatching { requester.requestFocus() }
    }
    // Có bình luận mới của mình (luôn nằm đầu danh sách) → cuộn lên đầu
    LaunchedEffect(data.items.firstOrNull()?.id) { runCatching { listState.animateScrollToItem(0) } }

    fun send() {
        if (!canSend) return
        onSend(draft.trim(), attach, attachType)
        draft = ""
        attach = null
        attachType = ""
        mediaRow = false
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PdBlurBehind()
        Box(
            Modifier.fillMaxSize().pdNoRipple(onDismiss).navigationBarsPadding().imePadding(),
            Alignment.BottomCenter
        ) {
            Column(
                Modifier.padding(12.dp).fillMaxWidth().animateContentSize()
                    .then(if (expanded) Modifier.height(fullH) else Modifier.heightIn(max = maxH))
                    .pdGlass(shape).pdNoRipple { }
                    .padding(top = 10.dp, bottom = 12.dp)
            ) {
                // tay nắm: chạm hoặc vuốt lên = mở rộng (tất cả bình luận + tùy chọn) · vuốt xuống = thu gọn / đóng
                Box(
                    Modifier.align(Alignment.CenterHorizontally).width(140.dp).height(28.dp)
                        .pointerInput(expanded) {
                            detectVerticalDragGestures(
                                onDragStart = { drag[0] = 0f },
                                onDragEnd = {
                                    if (drag[0] < -24f) onExpand(true)
                                    else if (drag[0] > 24f) { if (expanded) onExpand(false) else onDismiss() }
                                },
                                onVerticalDrag = { _, dy -> drag[0] += dy }
                            )
                        }
                        .pdNoRipple { onExpand(!expanded) },
                    Alignment.Center
                ) {
                    Box(
                        Modifier.width(46.dp).height(5.dp)
                            .clip(RoundedCornerShape(50)).background(Dark.copy(alpha = 0.30f))
                    )
                }
                // tiêu đề + nút đóng
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (expanded) "Tất cả bình luận" else "Bình luận", color = Dark, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(data.totalLabel, color = PdMuted, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.size(36.dp).pdGlassChip(CircleShape).clickable(onClick = onDismiss),
                        Alignment.Center
                    ) { Icon(PdIcClose, "Đóng", tint = Dark, modifier = Modifier.size(18.dp)) }
                }

                // tùy chọn liquid glass (chỉ khi mở rộng): sắp xếp bình luận
                if (expanded && data.sorts.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        data.sorts.forEach { s ->
                            val sel = s.key == data.sort
                            Box(
                                Modifier.height(36.dp).clip(RoundedCornerShape(50))
                                    .then(if (sel) Modifier.background(InkFill) else Modifier.pdGlassChip(RoundedCornerShape(50)))
                                    .clickable { onSort(s.key) }.padding(horizontal = 16.dp),
                                Alignment.Center
                            ) {
                                Text(
                                    s.label, color = if (sel) Color.White else Dark,
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // danh sách
                if (data.items.isEmpty()) {
                    Text(
                        "Chưa có bình luận nào. Hãy bắt đầu cuộc trò chuyện.", color = PdMuted, fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)
                    )
                } else {
                    LazyColumn(
                        Modifier.weight(1f, fill = expanded),
                        state = listState,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 6.dp)
                    ) {
                        items(data.items, key = { it.id }) { c ->
                            PdCommentRow(c, onLike = { onLike(c) }, onReply = { onReply(c) }, onDelete = { onDelete(c) }, onRetry = onRetry)
                        }
                        if (data.moreLabel.isNotBlank()) {
                            item {
                                Row(
                                    Modifier.padding(start = 58.dp, top = 4.dp, bottom = 10.dp)
                                        .clip(RoundedCornerShape(8.dp)).clickable(onClick = onMore)
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(data.moreLabel, color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.width(8.dp))
                                    Icon(PdIcDown, null, tint = Dark, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // đang trả lời…
                if (replyTo != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Đang trả lời ${replyTo.author}", color = PdMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Box(Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onCancelReply), Alignment.Center) {
                            Icon(PdIcClose, "Hủy", tint = PdMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // tệp đang đính kèm (xem trước + nút gỡ)
                if (attach != null) {
                    Box(Modifier.padding(start = 22.dp, bottom = 8.dp).size(84.dp)) {
                        PdMediaThumb(attach.toString(), attachType, Modifier.fillMaxSize())
                        Box(
                            Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).size(24.dp)
                                .clip(CircleShape).background(themed(0xCC183E36))
                                .clickable { attach = null; attachType = "" },
                            Alignment.Center
                        ) { Icon(PdIcClose, "Gỡ tệp", tint = Color.White, modifier = Modifier.size(12.dp)) }
                    }
                }

                // nút + → chọn Ảnh · Video · GIF
                if (mediaRow) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PdMediaOption("Ảnh", PdIcPhoto, Modifier.weight(1f)) {
                            pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        PdMediaOption("Video", PdIcVideo, Modifier.weight(1f)) {
                            pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                        PdMediaOption("GIF", null, Modifier.weight(1f)) {
                            pickGif.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.SingleMimeType("image/gif")))
                        }
                    }
                }

                // ô nhập: + · Viết bình luận… · gửi
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).clickable { mediaRow = !mediaRow },
                        Alignment.Center
                    ) { Icon(PdIcPlus, "Thêm ảnh, video, GIF", tint = if (mediaRow) Teal else Dark, modifier = Modifier.size(28.dp)) }
                    Spacer(Modifier.width(6.dp))
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it.take(300) },
                        singleLine = true,
                        textStyle = TextStyle(color = Dark, fontSize = 17.sp),
                        cursorBrush = SolidColor(Teal),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        modifier = Modifier.weight(1f).height(46.dp).focusRequester(requester)
                            .pdGlassChip(RoundedCornerShape(50)).padding(horizontal = 18.dp),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (draft.isEmpty()) Text("Viết bình luận…", color = PdMuted.copy(alpha = 0.85f), fontSize = 17.sp)
                                inner()
                            }
                        }
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable(enabled = canSend) { send() },
                        Alignment.Center
                    ) {
                        Icon(PdIcSend, "Gửi", tint = if (canSend) Teal else PdMuted, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PdCommentRow(
    c: PdCommentUi,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        JournetAvatar(c.avatar.ifBlank { null }, c.author, 44.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(c.author, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (c.text.isNotBlank()) Text(c.text, color = Dark, fontSize = 17.sp, lineHeight = 23.sp)
            if (c.mediaUri.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                PdMediaThumb(c.mediaUri, c.mediaType, Modifier.widthIn(max = 220.dp).fillMaxWidth().aspectRatio(1.4f))
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (c.status == "sending") "Đang gửi…" else c.time,
                    color = PdMuted, fontSize = 14.sp
                )
                if (c.status == "failed") {
                    Text(
                        "Gửi lỗi · Thử lại", color = themedPair(0xFFC0392B, 0xFFFF8A80), fontSize = 14.sp,
                        modifier = Modifier.padding(start = 14.dp).clickable(onClick = onRetry)
                    )
                } else if (c.status == "sent") {
                    Text(
                        "Trả lời", color = PdMuted, fontSize = 14.sp,
                        modifier = Modifier.padding(start = 14.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onReply)
                    )
                    if (c.mine) {
                        Text(
                            "Xóa", color = PdMuted, fontSize = 14.sp,
                            modifier = Modifier.padding(start = 14.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onDelete)
                        )
                    }
                }
            }
        }
        Row(
            Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onLike).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (c.liked) PdIcHeartFilled else PdIcHeart, "Thích",
                tint = if (c.liked) Teal else Dark, modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(c.likesLabel, color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

// ───────────── Tệp đính kèm (ảnh / video / GIF) ─────────────
/** Ô chọn loại tệp ở hàng dưới nút +. icon = null → vẽ chữ "GIF". */
@Composable
private fun PdMediaOption(label: String, icon: ImageVector?, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(42.dp).pdGlassChip(RoundedCornerShape(50)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, label, tint = Dark, modifier = Modifier.size(22.dp))
        } else {
            Text("GIF", color = Dark, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(8.dp))
        Text(label, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/** Ảnh / GIF: hiện ảnh (+ nhãn GIF). Video: khung tối có nút phát (không cần thêm thư viện giải mã video). */
@Composable
private fun PdMediaThumb(uri: String, type: String, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.clip(shape).background(themed(0xFFDCE4DD)), Alignment.Center) {
        if (type == "video") {
            Box(Modifier.fillMaxSize().background(themed(0xFF183E36)))
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)),
                Alignment.Center
            ) {
                Icon(PdIcPlay, "Phát video", tint = Color(0xFF183E36), modifier = Modifier.size(22.dp))
            }
        } else {
            AsyncImage(
                model = uri.ifBlank { null }, contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
            if (type == "gif") {
                Text(
                    "GIF", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                        .clip(RoundedCornerShape(6.dp)).background(themed(0x99596662))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

// ───────────── Hiệu ứng kính ─────────────
/** Thẻ kính lớn: đổ bóng mềm → nền trong suốt → vệt phản chiếu góc trên → viền sáng chuyển màu. */
private fun Modifier.pdGlass(shape: Shape): Modifier = this
    .shadow(
        if (JournetTheme.dark) 0.dp else 24.dp, shape,
        ambientColor = themed(0x14000000), spotColor = themed(0x33123D36)
    )
    .clip(shape)
    .background(Brush.verticalGradient(listOf(PdGlassTop, PdGlassBottom)))
    .drawBehind {
        drawRect(
            Brush.radialGradient(
                listOf(glassWhite(0.55f), Color.Transparent),
                center = Offset(size.width * 0.18f, 0f), radius = size.width * 0.75f
            )
        )
    }
    .border(1.5.dp, Brush.verticalGradient(listOf(glassWhite(1f), glassWhite(0.35f))), shape)

/** Nút / ô nhập kính nhỏ nằm trong thẻ kính. */
private fun Modifier.pdGlassChip(shape: Shape): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(glassWhite(0.75f), glassWhite(0.35f))))
    .border(1.dp, Brush.verticalGradient(listOf(glassWhite(0.95f), glassWhite(0.35f))), shape)

@Composable
private fun Modifier.pdNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)

/** Phủ lớp tối nhẹ phía sau cửa sổ. Việc làm mờ trang phía sau do JournetApp (MainActivity) làm bằng Modifier.blur. */
@Composable
private fun PdBlurBehind() {
    val view = LocalView.current
    val dark = JournetTheme.dark
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.setDimAmount(if (dark) 0.35f else 0.15f)
    }
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (nét 1.8, đầu tròn) — cùng bộ với JournetHome.kt
// ═════════════════════════════════════════════════════════════
private fun pdIcon(name: String, join: StrokeJoin = StrokeJoin.Round, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = join, pathBuilder = block
        )
    }.build()

private fun PathBuilder.pdCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private fun PathBuilder.pdHeart() {
    moveTo(12f, 20.8f)
    curveTo(6.5f, 17f, 2.6f, 13.8f, 2.6f, 9.2f)
    curveTo(2.6f, 6.3f, 4.8f, 4f, 7.7f, 4f)
    curveTo(9.5f, 4f, 11.1f, 4.9f, 12f, 6.4f)
    curveTo(12.9f, 4.9f, 14.5f, 4f, 16.3f, 4f)
    curveTo(19.2f, 4f, 21.4f, 6.3f, 21.4f, 9.2f)
    curveTo(21.4f, 13.8f, 17.5f, 17f, 12f, 20.8f)
    close()
}

private fun PathBuilder.pdBookmark() {
    moveTo(6.5f, 3.5f); lineTo(17.5f, 3.5f); lineTo(17.5f, 20.5f); lineTo(12f, 16.2f); lineTo(6.5f, 20.5f); close()
}

private val PdIcBack = pdIcon("back") { moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f) }
private val PdIcDown = pdIcon("down") { moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f) }
private val PdIcPlus = pdIcon("plus") { moveTo(12f, 4.5f); lineTo(12f, 19.5f); moveTo(4.5f, 12f); lineTo(19.5f, 12f) }
private val PdIcClose = pdIcon("close") { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }
private val PdIcHeart = pdIcon("heart") { pdHeart() }
private val PdIcComment = pdIcon("comment") {
    moveTo(7.9f, 20f); arcTo(9f, 9f, 0f, true, false, 4f, 16.1f); lineTo(2f, 22f); close()
}
private val PdIcSend = pdIcon("send") {
    moveTo(21.5f, 3f); lineTo(14f, 21f); lineTo(10.5f, 13.5f); lineTo(3f, 10f); close()
    moveTo(21.5f, 3f); lineTo(10.5f, 13.5f)
}
private val PdIcBookmark = pdIcon("bookmark", StrokeJoin.Miter) { pdBookmark() }
private val PdIcPhoto = pdIcon("photo") {
    moveTo(7f, 3.5f); lineTo(17f, 3.5f); quadTo(20.5f, 3.5f, 20.5f, 7f)
    lineTo(20.5f, 17f); quadTo(20.5f, 20.5f, 17f, 20.5f); lineTo(7f, 20.5f)
    quadTo(3.5f, 20.5f, 3.5f, 17f); lineTo(3.5f, 7f); quadTo(3.5f, 3.5f, 7f, 3.5f); close()
    pdCircle(9f, 9f, 1.6f)
    moveTo(3.8f, 17f); lineTo(9f, 12.5f); lineTo(13f, 16f); lineTo(15.5f, 14f); lineTo(20.2f, 18f)
}
private val PdIcVideo = pdIcon("video") {
    moveTo(7.5f, 3.5f); lineTo(16.5f, 3.5f); quadTo(20.5f, 3.5f, 20.5f, 7.5f)
    lineTo(20.5f, 16.5f); quadTo(20.5f, 20.5f, 16.5f, 20.5f); lineTo(7.5f, 20.5f)
    quadTo(3.5f, 20.5f, 3.5f, 16.5f); lineTo(3.5f, 7.5f); quadTo(3.5f, 3.5f, 7.5f, 3.5f); close()
    moveTo(10f, 8.5f); lineTo(15.5f, 12f); lineTo(10f, 15.5f); close()
}
private val PdIcPlay = pdIcon("play") { moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close() }
private val PdIcGlobe = pdIcon("globe") {
    pdCircle(12f, 12f, 9f)
    moveTo(3f, 12f); lineTo(21f, 12f)
    moveTo(12f, 3f); curveTo(8f, 7.5f, 8f, 16.5f, 12f, 21f)
    moveTo(12f, 3f); curveTo(16f, 7.5f, 16f, 16.5f, 12f, 21f)
}

private val PdIcHeartFilled: ImageVector =
    ImageVector.Builder("heartFilled", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ) { pdHeart() }
    }.build()

private val PdIcBookmarkFilled: ImageVector =
    ImageVector.Builder("bookmarkFilled", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter
        ) { pdBookmark() }
    }.build()

private val PdIcMore: ImageVector =
    ImageVector.Builder("more", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            pdCircle(5.5f, 12f, 1.7f); pdCircle(12f, 12f, 1.7f); pdCircle(18.5f, 12f, 1.7f)
        }
    }.build()
