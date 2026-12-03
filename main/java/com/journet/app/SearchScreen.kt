package com.journet.app

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

// ═════════════════════════════════════════════════════════════
//  MÀN HÌNH TÌM KIẾM (nối với nút kính lúp ở Home → Route.SEARCH)
//  Liên kết:
//    • JournetHome.kt      : Route.SEARCH, JournetAvatar, Route.PROFILE
//    • ProfileScreen.kt    : PfChevronLeft (icon quay lại)
//    • GroupScreen/Community: CommunityRoutes.group(id) khi bấm 1 nhóm
//    • ChatScreen/Conversation: ConversationRoutes.open(...) khi bấm 1 tin nhắn
//    • MainActivity.kt     : composable(Route.SEARCH) { SearchScreen(searchVm, nav) }
//  Dữ liệu + logic: SearchModel.kt → search_backend.py
// ═════════════════════════════════════════════════════════════

// ───────────── Design tokens (đo từ ảnh) ─────────────
private val SrInk: Color get() = themed(0xFF161B4F)
private val SrMuted: Color get() = themed(0xFF6F78A3)
private val SrBlue: Color get() = themed(0xFF0B5CFF)
private val SrFollowBg: Color get() = themed(0xFFCADAFF)
private val SrHPad = 22.dp

// ───────────── Màn hình ─────────────
@Composable
fun SearchScreen(vm: SearchViewModel, nav: NavController) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current

    LaunchedEffect(Unit) { vm.start(context.applicationContext) }

    fun close() {
        focus.clearFocus()
        vm.leave()
        nav.popBackStack()
    }
    BackHandler { close() }

    fun open(item: SearchItemUi) {
        focus.clearFocus()
        vm.saveQuery(vm.query)
        when (item.target) {
            "group" -> nav.navigate(CommunityRoutes.group(item.targetId))
            "chat" -> nav.navigate(ConversationRoutes.open(item.targetId, item.name, item.avatar))
            else -> nav.navigate(Route.PROFILE) { launchSingleTop = true }
        }
    }

    Column(Modifier.fillMaxSize().srBackground().statusBarsPadding().imePadding()) {
        SearchTopBar(
            query = vm.query,
            onQuery = vm::updateQuery,
            onSubmit = { vm.submit(); focus.clearFocus() },
            onBack = ::close,
            onClear = { if (vm.query.isNotEmpty()) vm.updateQuery("") else focus.clearFocus() },
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (vm.query.isBlank()) {
                SearchHome(vm, onOpen = ::open)
            } else {
                SearchResults(vm, onOpen = ::open)
            }
        }

        if (vm.query.isBlank()) {
            NearbyBar(
                Modifier.navigationBarsPadding().padding(horizontal = 19.dp).padding(top = 6.dp, bottom = 10.dp)
            ) { Toast.makeText(context, "Tính năng \"Bạn bè quanh đây\" sắp ra mắt", Toast.LENGTH_SHORT).show() }
        }
    }
}

// ───────────── Thanh trên: Quay lại + ô tìm kiếm ─────────────
@Composable
private fun SearchTopBar(
    query: String,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(38.dp).srGlass(CircleShape).clickable(onClick = onBack),
            Alignment.Center
        ) { Icon(PfChevronLeft, "Quay lại", tint = SrInk, modifier = Modifier.size(22.dp)) }

        Spacer(Modifier.width(16.dp))

        Row(
            Modifier.weight(1f).height(44.dp).srGlass(RoundedCornerShape(50)).padding(start = 16.dp, end = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(SrIcSearch, null, tint = SrMuted, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = TextStyle(color = SrInk, fontSize = 16.sp),
                cursorBrush = SolidColor(SrBlue),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Tìm kiếm...", color = SrMuted, fontSize = 16.sp)
                        inner()
                    }
                }
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(28.dp).clip(CircleShape)
                    .background(glassWhite(0.75f)).clickable(onClick = onClear),
                Alignment.Center
            ) { Icon(SrIcClose, "Xóa", tint = SrInk, modifier = Modifier.size(14.dp)) }
        }
    }
}

// ───────────── Màn chính (chưa gõ gì) ─────────────
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchHome(vm: SearchViewModel, onOpen: (SearchItemUi) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
        // ── Tìm kiếm gần đây ──
        item {
            SearchHeader("Tìm kiếm gần đây", action = "Xóa tất cả", onAction = vm::clearHistory, top = 18.dp)
        }
        if (vm.history.isEmpty()) {
            item { SearchEmptyHistory() }
        } else {
            items(vm.history, key = { "h:$it" }) { h ->
                SearchHistoryRow(h, onClick = { vm.useSuggestion(h) }, onRemove = { vm.removeHistory(h) })
            }
        }

        // ── Gợi ý tìm kiếm (chip) ──
        item { SearchHeader("Gợi ý tìm kiếm", top = 26.dp) }
        item {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = SrHPad).padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                vm.suggestions.forEach { s -> SearchChip(s) { vm.useSuggestion(s) } }
            }
        }

        // ── Gợi ý tài khoản để theo dõi ──
        item {
            SearchHeader(
                "Gợi ý tài khoản để theo dõi",
                action = if (vm.hasMore || vm.expanded) (if (vm.expanded) "Thu gọn" else "Xem thêm") else null,
                chevron = !vm.expanded,
                onAction = vm::toggleMore,
                top = 26.dp,
            )
        }
        items(vm.accounts, key = { it.key }) { a ->
            SearchRow(a, onOpen = { onOpen(a) }, onFollow = { vm.toggleFollow(a) })
        }
    }
}

// ───────────── Kết quả (đang gõ) ─────────────
@Composable
private fun SearchResults(vm: SearchViewModel, onOpen: (SearchItemUi) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        vm.sections.forEach { s ->
            item(key = "sec:${s.key}") { SearchHeader(s.title, top = 18.dp) }
            items(s.items, key = { it.key }) { a ->
                SearchRow(a, onOpen = { onOpen(a) }, onFollow = { vm.toggleFollow(a) })
            }
        }
        if (vm.searched && vm.sections.isEmpty()) {
            item(key = "empty") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 80.dp, start = SrHPad, end = SrHPad),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SearchGlassIcon()
                    Spacer(Modifier.height(14.dp))
                    Text("Không tìm thấy kết quả", color = SrInk, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("Thử một từ khóa khác nhé", color = SrMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

// ───────────── Thành phần nhỏ ─────────────
@Composable
private fun SearchHeader(
    title: String,
    action: String? = null,
    chevron: Boolean = false,
    onAction: () -> Unit = {},
    top: Dp = 0.dp,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = SrHPad, end = 20.dp, top = top),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title, color = SrInk, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (action != null) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(action, color = SrBlue, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                if (chevron) Icon(SrIcChevronRight, null, tint = SrBlue, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Vòng kính tròn có kính lúp (trạng thái trống) */
@Composable
private fun SearchGlassIcon() {
    Box(Modifier.size(58.dp).srGlass(CircleShape), Alignment.Center) {
        Icon(SrIcSearch, null, tint = SrMuted, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun SearchEmptyHistory() {
    Column(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SearchGlassIcon()
        Spacer(Modifier.height(14.dp))
        Text("Chưa có lịch sử tìm kiếm", color = SrInk.copy(alpha = 0.8f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(3.dp))
        Text("Những gì bạn tìm sẽ xuất hiện ở đây", color = SrMuted, fontSize = 12.5.sp)
    }
}

@Composable
private fun SearchHistoryRow(text: String, onClick: () -> Unit, onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = SrHPad).height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(SrIcSearch, null, tint = SrMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            text, color = SrInk, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onRemove), Alignment.Center) {
            Icon(SrIcClose, "Xóa", tint = SrMuted, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun SearchChip(text: String, onClick: () -> Unit) {
    Row(
        Modifier.height(32.dp).srGlass(RoundedCornerShape(50)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(SrIcSearch, null, tint = SrMuted, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = SrInk, fontSize = 14.sp)
    }
}

/** 1 dòng tài khoản / nhóm / tin nhắn */
@Composable
private fun SearchRow(item: SearchItemUi, onOpen: () -> Unit, onFollow: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen)
            .padding(start = 23.dp, end = 18.dp).height(58.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SearchAvatar(item, 48.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.name, color = SrInk, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                item.subtitle, color = SrMuted, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (item.canFollow) {
            Spacer(Modifier.width(10.dp))
            FollowButton(item.following, onFollow)
        }
    }
}

@Composable
private fun FollowButton(following: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val mod = if (following) Modifier.srGlass(shape) else Modifier
        .shadow(6.dp, shape, ambientColor = themed(0x1A0B5CFF), spotColor = themed(0x330B5CFF))
        .clip(shape)
        .background(Brush.verticalGradient(listOf(themed(0xFFD9E5FF), SrFollowBg)))
        .border(1.dp, glassWhite(0.7f), shape)
    Box(
        mod.height(32.dp).clickable(onClick = onClick).padding(horizontal = 14.dp),
        Alignment.Center
    ) {
        Text(
            if (following) "Đang theo dõi" else "Theo dõi",
            color = if (following) SrMuted else SrBlue,
            fontSize = 14.sp, fontWeight = FontWeight.Medium
        )
    }
}

/** Thanh "Tìm bạn bè quanh đây" ở cuối màn */
@Composable
private fun NearbyBar(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(44.dp).srGlass(RoundedCornerShape(50)).clickable(onClick = onClick),
        Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(SrIcPeople, null, tint = SrInk, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Text("Tìm bạn bè quanh đây", color = SrInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Icon(
            SrIcChevronRight, null, tint = SrInk,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp).size(20.dp)
        )
    }
}

// ───────────── Avatar (ảnh · thuyền buồm · chữ cái đầu) + dấu tích xanh ─────────────
@Composable
private fun SearchAvatar(item: SearchItemUi, dia: Dp) {
    Box(Modifier.size(dia)) {
        when {
            item.avatar == "icon:sailboat" -> SailboatAvatar(dia)
            item.avatar.startsWith("icon:") -> JournetAvatar("", item.name, dia)
            else -> JournetAvatar(item.avatar, item.name, dia)
        }
        if (item.verified) {
            Box(
                Modifier.align(Alignment.BottomEnd).size(17.dp).clip(CircleShape).background(Surface)
                    .padding(1.5.dp).clip(CircleShape).background(SrBlue),
                Alignment.Center
            ) { Icon(SrIcCheck, null, tint = Color.White, modifier = Modifier.size(10.dp)) }
        }
    }
}

/** Logo CLB: nền xanh + thuyền buồm trắng (vẽ bằng Canvas, không cần file ảnh) */
@Composable
private fun SailboatAvatar(dia: Dp) {
    Canvas(Modifier.size(dia).clip(CircleShape)) {
        drawRect(Brush.verticalGradient(listOf(themed(0xFF4A86DA), themed(0xFF2D5DB6))))
        val w = this.size.width
        val h = this.size.height
        val big = Path().apply {
            moveTo(w * 0.48f, h * 0.15f); lineTo(w * 0.48f, h * 0.66f); lineTo(w * 0.24f, h * 0.66f); close()
        }
        val small = Path().apply {
            moveTo(w * 0.55f, h * 0.30f); lineTo(w * 0.55f, h * 0.66f); lineTo(w * 0.77f, h * 0.66f); close()
        }
        val hull = Path().apply {
            moveTo(w * 0.20f, h * 0.71f); lineTo(w * 0.80f, h * 0.71f)
            lineTo(w * 0.70f, h * 0.79f); lineTo(w * 0.30f, h * 0.79f); close()
        }
        drawPath(big, Color.White)
        drawPath(small, Color.White.copy(alpha = 0.92f))
        drawPath(hull, Color.White)
        drawLine(Color.White.copy(alpha = 0.7f), Offset(w * 0.26f, h * 0.86f), Offset(w * 0.74f, h * 0.86f), strokeWidth = h * 0.03f)
    }
}

// ───────────── Hiệu ứng kính mờ (liquid glass) + nền ─────────────
private fun Modifier.srGlass(shape: Shape): Modifier = this
    .shadow(8.dp, shape, ambientColor = themed(0x143A4FA8), spotColor = themed(0x223A4FA8))
    .clip(shape)
    .background(Brush.verticalGradient(listOf(glassWhite(0.72f), glassWhite(0.34f))))
    .border(
        1.dp,
        Brush.verticalGradient(listOf(glassWhite(0.95f), glassWhite(0.35f))),
        shape
    )

/** Nền xanh lam nhạt + vài đốm sáng mờ như ảnh */
private fun Modifier.srBackground(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(themed(0xFFEDF0FC), themed(0xFFE5EAFA), themed(0xFFEBEFFB))))
    fun blob(cx: Float, cy: Float, r: Float, c: Color) = drawCircle(
        Brush.radialGradient(listOf(c, Color.Transparent), Offset(cx, cy), r), r, Offset(cx, cy)
    )
    val w = size.width
    val h = size.height
    blob(w * 0.12f, h * 0.10f, w * 0.55f, themed(0x80FFFFFF))
    blob(w * 0.92f, h * 0.22f, w * 0.50f, themed(0x66C7D3F8))
    blob(w * 0.10f, h * 0.42f, w * 0.45f, themed(0x55C2CFF6))
    blob(w * 0.85f, h * 0.60f, w * 0.55f, themed(0x70FFFFFF))
    blob(w * 0.30f, h * 0.88f, w * 0.60f, themed(0x55C7D3F8))
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (không cần thư viện icons-extended)
// ═════════════════════════════════════════════════════════════
private fun srStroke(name: String, width: Float = 1.9f, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

private fun PathBuilder.srCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private val SrIcSearch = srStroke("srSearch", 2f) {
    srCircle(11f, 11f, 6.5f)
    moveTo(16f, 16f); lineTo(20.5f, 20.5f)
}

private val SrIcClose = srStroke("srClose", 2.4f) {
    moveTo(6f, 6f); lineTo(18f, 18f)
    moveTo(18f, 6f); lineTo(6f, 18f)
}

private val SrIcChevronRight = srStroke("srChevronRight", 2.4f) {
    moveTo(9.5f, 5.5f); lineTo(16f, 12f); lineTo(9.5f, 18.5f)
}

private val SrIcCheck = srStroke("srCheck", 3.2f) {
    moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
}

/** 3 người: 1 ở giữa, 2 hai bên (giống icon "Tìm bạn bè quanh đây") */
private val SrIcPeople = srStroke("srPeople", 1.8f) {
    srCircle(12f, 8f, 3.2f)
    moveTo(6f, 20.5f); quadTo(6f, 14f, 12f, 14f); quadTo(18f, 14f, 18f, 20.5f); close()
    srCircle(4.6f, 9.5f, 2.3f)
    moveTo(2f, 17.5f); quadTo(2f, 13.6f, 4.8f, 13.6f)
    srCircle(19.4f, 9.5f, 2.3f)
    moveTo(22f, 17.5f); quadTo(22f, 13.6f, 19.2f, 13.6f)
}
