package com.journet.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController

// ═════════════════════════════════════════════════════════════
//  MÀN HÌNH THÔNG BÁO — khớp ảnh thiết kế
//  Mở bằng "hạt mầm" ở Home: nav.navigate(Route.NOTIFICATIONS) (đã có sẵn trong JournetHome.kt)
//  Dùng lại Bg / Dark / JournetAvatar (JournetHome.kt). Dữ liệu: NotificationsModel.kt → notifications_backend.py
//  Bấm 1 dòng → đánh dấu đã đọc + mở màn đích:
//     profile   → ProfileScreen        (Route.PROFILE)
//     home      → JournetHomeScreen    (Route.HOME)
//     group     → GroupScreen          (CommunityRoutes.group(id) trong CommunityModel.kt)
//     community → CommunityScreen      (Route.COMMUNITY)
//  Giữ 1 dòng → menu: đánh dấu đã đọc/chưa đọc, xóa.
// ═════════════════════════════════════════════════════════════

private val NfMuted: Color get() = themed(0xFF73817C)
private val NfAccent: Color get() = themed(0xFF0E8577)
private val NfChipIdle: Color get() = themed(0xFFEBEFE8)
private val NfUnreadBg: Color get() = themed(0xFFE7EEE5)
private val NfPillBg: Color get() = themed(0xFFDCE9E1)
private val NfField: Color get() = themed(0xFFF0F2EC)
private val NfFieldBorder: Color get() = themed(0xFFE0E5DC)
private val NfDanger: Color get() = themed(0xFFD64545)
private val NfPad = 20.dp

@Composable
fun NotificationsScreen(vm: NotificationsViewModel, nav: NavController) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.start(context.applicationContext) }
    var searching by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        NfHeader(
            unread = vm.unreadCount,
            onSearch = {
                searching = !searching
                if (!searching) vm.updateQuery("")
            },
            onMenu = { nav.navigate(Route.MENU) },
            onMarkAll = { vm.markAllRead() },
        )
        if (searching) {
            Spacer(Modifier.height(8.dp))
            NfSearchField(vm.query) { vm.updateQuery(it) }
        }
        Spacer(Modifier.height(14.dp))
        NfTabs(vm.tab) { vm.selectTab(it) }

        LazyColumn(
            Modifier.weight(1f),
            // chừa chỗ cho thanh bar nổi ở dưới
            contentPadding = PaddingValues(top = 4.dp, bottom = 120.dp),
        ) {
            vm.error?.let { e ->
                item(key = "error") {
                    Text(e, color = Color.Red, fontSize = 13.sp, modifier = Modifier.padding(NfPad))
                }
            }
            if (vm.loaded && vm.sections.isEmpty()) {
                item(key = "empty") {
                    NfEmpty(filtered = vm.tab != NotifTab.ALL || vm.query.isNotBlank())
                }
            }
            vm.sections.forEach { s ->
                item(key = "h_${s.key}") { NfSectionHeader(s.title, s.newLabel) }
                items(s.items, key = { "n_${it.id}" }) { n ->
                    NfRow(
                        n = n,
                        onClick = {
                            vm.open(n)
                            openNotificationTarget(nav, n)
                        },
                        onToggleRead = { vm.toggleRead(n) },
                        onDelete = { vm.delete(n) },
                    )
                }
            }
        }
    }
}

/** Mở màn đích của thông báo — dùng các route có sẵn của app. */
private fun openNotificationTarget(nav: NavController, n: NotifItemUi) {
    when (n.target) {
        "profile" -> nav.navigate(Route.PROFILE)
        "group" -> nav.navigate(
            if (n.targetId > 0) CommunityRoutes.group(n.targetId) else Route.COMMUNITY
        )
        "community" -> nav.navigate(Route.COMMUNITY)
        // "home": quay về Home (đang nằm dưới trong back stack); nếu không có thì mở mới
        else -> if (!nav.popBackStack(Route.HOME, false)) nav.navigate(Route.HOME)
    }
}

// ───────────── Tiêu đề + 2 nút tròn + "Đọc tất cả" ─────────────
@Composable
private fun NfHeader(unread: Int, onSearch: () -> Unit, onMenu: () -> Unit, onMarkAll: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = NfPad, end = 11.dp, top = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(Modifier.weight(1f).padding(top = 4.dp)) {
            Text(
                "Thông báo", color = Dark, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Những khoảnh khắc kết nối nhỏ của bạn.", color = NfMuted, fontSize = 12.5.sp,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (unread > 0) {
                    Spacer(Modifier.width(8.dp))
                    NfCountPill(unread)
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NfRoundButton(NfIcSearch, "Tìm kiếm", onSearch)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(46.dp).clip(CircleShape).clickable(onClick = onMenu), Alignment.Center) {
                    Icon(NfIcMenu, "Menu", tint = Dark, modifier = Modifier.size(26.dp))
                }
            }
            Text(
                "Đọc tất cả",
                color = if (unread > 0) NfAccent else NfMuted.copy(alpha = 0.6f),
                fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(end = 10.dp, top = 2.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = unread > 0, onClick = onMarkAll)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun NfCountPill(n: Int) {
    Box(
        Modifier.defaultMinSize(minWidth = 24.dp, minHeight = 22.dp)
            .clip(RoundedCornerShape(50)).background(NfPillBg).padding(horizontal = 8.dp),
        Alignment.Center
    ) {
        Text(n.toString(), color = NfAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** Nút tròn trắng có đổ bóng — cùng kiểu với nút Thông báo / Tìm kiếm ở Home */
@Composable
private fun NfRoundButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp)
            .shadow(8.dp, CircleShape, ambientColor = themed(0x14000000), spotColor = themed(0x26123D36))
            .clip(CircleShape).background(Surface).clickable(onClick = onClick),
        Alignment.Center
    ) { Icon(icon, desc, tint = Dark, modifier = Modifier.size(24.dp)) }
}

// ───────────── Ô tìm kiếm (hiện khi bấm kính lúp) ─────────────
@Composable
private fun NfSearchField(value: String, onChange: (String) -> Unit) {
    val pill = RoundedCornerShape(50)
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = Dark, fontSize = 15.sp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = NfPad).height(42.dp)
            .clip(pill).background(NfField).border(1.dp, NfFieldBorder, pill)
            .padding(horizontal = 16.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxSize()) {
                if (value.isEmpty()) Text("Tìm kiếm thông báo", color = NfMuted, fontSize = 15.sp)
                inner()
            }
        }
    )
}

// ───────────── Chip lọc: Tất cả · Lượt thích · Nhắc đến · Bình luận ─────────────
@Composable
private fun NfTabs(selected: NotifTab, onSelect: (NotifTab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = NfPad),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        NotifTab.values().forEach { t ->
            val on = t == selected
            Box(
                Modifier.height(38.dp).clip(RoundedCornerShape(50))
                    .background(if (on) InkFill else NfChipIdle)
                    .clickable { onSelect(t) }
                    .padding(horizontal = 18.dp),
                Alignment.Center
            ) {
                Text(
                    t.label, color = if (on) Color.White else Dark, fontSize = 14.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1
                )
            }
        }
    }
}

// ───────────── Tiêu đề mục ngày: "Hôm nay ........ 2 mới" ─────────────
@Composable
private fun NfSectionHeader(title: String, newLabel: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = NfPad, end = NfPad, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (newLabel.isNotBlank()) {
            Text(newLabel, color = NfAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ───────────── 1 dòng thông báo ─────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NfRow(n: NotifItemUi, onClick: () -> Unit, onToggleRead: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)

    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(shape)
                .background(if (n.unread) NfUnreadBg else Color.Transparent)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    }
                )
                .padding(start = 8.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            NfAvatar(n, ring = if (n.unread) NfUnreadBg else Bg)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).padding(end = 24.dp)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(n.actor) }
                        append(" ")
                        append(n.text)
                    },
                    color = Dark, fontSize = 14.sp, lineHeight = 20.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(n.time, color = NfMuted, fontSize = 12.sp)
            }
            if (n.unread) {
                Box(Modifier.padding(top = 4.dp).size(8.dp).clip(CircleShape).background(NfAccent))
            }
        }

        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(if (n.unread) "Đánh dấu đã đọc" else "Đánh dấu chưa đọc", color = Dark) },
                onClick = { menu = false; onToggleRead() }
            )
            DropdownMenuItem(
                text = { Text("Xóa", color = NfDanger) },
                onClick = { menu = false; onDelete() }
            )
        }
    }
}

/** Avatar + huy hiệu tròn góc dưới phải (tim / @ / bình luận / dấu + / máy bay giấy) */
@Composable
private fun NfAvatar(n: NotifItemUi, ring: Color) {
    Box(Modifier.size(52.dp)) {
        JournetAvatar(n.avatar, n.actor, 46.dp, Modifier.align(Alignment.TopStart))
        Box(
            Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(ring),
            Alignment.Center
        ) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(NfAccent), Alignment.Center) {
                Icon(nfBadgeIcon(n.type), null, tint = Color.White, modifier = Modifier.size(11.dp))
            }
        }
    }
}

private fun nfBadgeIcon(type: String): ImageVector = when (type) {
    "like" -> NfIcHeartFilled
    "mention" -> NfIcAt
    "comment" -> NfIcBubble
    "follow" -> NfIcPlus
    else -> NfIcSend // share
}

// ───────────── Trạng thái trống ─────────────
@Composable
private fun NfEmpty(filtered: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(top = 72.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(NfPillBg), Alignment.Center) {
            Icon(NfIcSprout, null, tint = NfAccent, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (filtered) "Chưa có gì ở đây" else "Bạn đã xem hết rồi",
            color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (filtered) "Hãy thử bộ lọc hoặc từ khóa khác." else "Khoảnh khắc kết nối mới sẽ xuất hiện ở đây.",
            color = NfMuted, fontSize = 13.sp, textAlign = TextAlign.Center
        )
    }
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (không cần thư viện icons-extended)
// ═════════════════════════════════════════════════════════════
private fun nfStroke(name: String, width: Float = 1.8f, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

private fun PathBuilder.nfCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private fun PathBuilder.nfHeart() {
    moveTo(12f, 20.8f)
    curveTo(6.5f, 17f, 2.6f, 13.8f, 2.6f, 9.2f)
    curveTo(2.6f, 6.3f, 4.8f, 4f, 7.7f, 4f)
    curveTo(9.5f, 4f, 11.1f, 4.9f, 12f, 6.4f)
    curveTo(12.9f, 4.9f, 14.5f, 4f, 16.3f, 4f)
    curveTo(19.2f, 4f, 21.4f, 6.3f, 21.4f, 9.2f)
    curveTo(21.4f, 13.8f, 17.5f, 17f, 12f, 20.8f)
    close()
}

private val NfIcSearch = nfStroke("nfSearch") {
    nfCircle(11f, 11f, 6.5f)
    moveTo(16f, 16f); lineTo(20.5f, 20.5f)
}

private val NfIcMenu = nfStroke("nfMenu") {
    moveTo(4.5f, 7f); lineTo(19.5f, 7f)
    moveTo(4.5f, 12f); lineTo(19.5f, 12f)
    moveTo(4.5f, 17f); lineTo(19.5f, 17f)
}

private val NfIcHeartFilled: ImageVector =
    ImageVector.Builder("nfHeartFilled", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ) { nfHeart() }
    }.build()

/** "@" */
private val NfIcAt = nfStroke("nfAt", 2.6f) {
    nfCircle(12f, 12f, 4f)
    moveTo(16f, 8f); lineTo(16f, 13f)
    arcTo(3f, 3f, 0f, false, false, 22f, 13f)
    lineTo(22f, 12f)
    arcTo(10f, 10f, 0f, true, false, 18.08f, 19.94f)
}

private val NfIcBubble = nfStroke("nfBubble", 2.6f) {
    moveTo(7.9f, 20f)
    arcTo(9f, 9f, 0f, true, false, 4f, 16.1f)
    lineTo(2f, 22f)
    close()
}

private val NfIcPlus = nfStroke("nfPlus", 3f) {
    moveTo(12f, 5f); lineTo(12f, 19f)
    moveTo(5f, 12f); lineTo(19f, 12f)
}

private val NfIcSend = nfStroke("nfSend", 2.4f) {
    moveTo(21.5f, 3f); lineTo(14f, 21f); lineTo(10.5f, 13.5f); lineTo(3f, 10f); close()
    moveTo(21.5f, 3f); lineTo(10.5f, 13.5f)
}

/** Hạt mầm (cho màn trống) — cùng hình với nút Thông báo ở Home */
private val NfIcSprout = nfStroke("nfSprout") {
    moveTo(12f, 21f); lineTo(12f, 11.5f)
    moveTo(8f, 21f); lineTo(16f, 21f)
    moveTo(12f, 14.5f)
    curveTo(11.6f, 10.6f, 8.2f, 8f, 3.5f, 8.2f)
    curveTo(3.4f, 12.3f, 6.4f, 14.8f, 12f, 14.5f)
    close()
    moveTo(12f, 11.5f)
    curveTo(12.3f, 7f, 15.8f, 3.8f, 20.5f, 3.8f)
    curveTo(20.7f, 8.6f, 17.3f, 11.8f, 12f, 11.5f)
    close()
}
