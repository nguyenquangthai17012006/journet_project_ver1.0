package com.journet.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.blur
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

// ═════════════════════════════════════════════════════════════
//  MÀN HÌNH TIN NHẮN (tab Chat của thanh bar dưới)
//  Dữ liệu + logic: ChatModel.kt  →  chat_backend.py (Python)
//  Dùng lại từ JournetHome.kt: Dark/Teal không cần, chỉ dùng JournetAvatar.
// ═════════════════════════════════════════════════════════════

private val ChatInk: Color get() = themed(0xFF1F3A47)
private val ChatSub: Color get() = themed(0xFF6E7B93)
private val ChatTabIdle: Color get() = themed(0xFF6E7B93)
private val ChatBlue: Color get() = themed(0xFF2F80ED)
private val ChatGroupBg: Color get() = themed(0xFFD3E5FB)
private val ChatGroupFg: Color get() = themed(0xFF3B82E6)
private val ChatDiscord: Color get() = themed(0xFF5865F2)
private val ChatGreen: Color get() = themed(0xFF5FCB3C)
private val ChatHairline: Color get() = themed(0xFFE4E8E4)
private val ChatSelected: Color get() = themed(0xE6FFFFFF)
private val ChatGlassTop: Color get() = themed(0x99F6FAF6)
private val ChatGlassBottom: Color get() = themed(0x66DCE8DE)
private val ChatEdgeTop: Color get() = themed(0xF2FFFFFF)
private val ChatEdgeBottom: Color get() = themed(0x80FFFFFF)

private val ChatPad = 17.dp

@Composable
fun ChatScreen(vm: ChatViewModel, nav: NavController) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.start(context.applicationContext) }
    var searching by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize()
                // làm mờ nền khi đang xem trước (Android 12+; máy cũ chỉ tối đi)
                .then(if (vm.preview != null) Modifier.blur(18.dp) else Modifier)
                .chatBackground().statusBarsPadding()
        ) {
            ChatHeader(
                onSearch = {
                    searching = !searching
                    if (!searching) vm.updateQuery("")
                },
                onCompose = { vm.newChat() },
            )
            if (searching) {
                ChatSearchField(vm.query) { vm.updateQuery(it) }
                Spacer(Modifier.height(10.dp))
            }
            ChatTabsBar(vm.tab, vm.tabs) { vm.selectTab(it) }

            LazyColumn(
                Modifier.weight(1f),
                // chừa chỗ cho thanh bar nổi ở dưới
                contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp),
            ) {
                vm.error?.let { e ->
                    item { Text(e, color = Color.Red, fontSize = 13.sp, modifier = Modifier.padding(ChatPad)) }
                }
                if (vm.chats.isEmpty() && vm.error == null) {
                    item {
                        Text(
                            "Không có cuộc trò chuyện nào", color = ChatSub, fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                itemsIndexed(vm.chats, key = { _, c -> c.id }) { i, c ->
                    ChatRow(c, showDivider = i < vm.chats.lastIndex, onLongPress = { vm.showPreview(c) }) {
                        vm.open(c)
                        nav.navigate(ConversationRoutes.open(c.id, c.name, c.avatar))
                    }
                }
            }
        }

        vm.preview?.let { p ->
            key(p.id) {
                ChatPreviewOverlay(
                    p,
                    onDismiss = { vm.closePreview() },
                    onOpen = {
                        vm.openFromPreview()
                        nav.navigate(ConversationRoutes.open(p.id, p.name, p.avatar))
                    },
                    onAction = { vm.runAction(it) },
                )
            }
        }
    }
}

/** Nền: gradient xanh nhạt + vài đốm mờ như ảnh gốc */
private fun Modifier.chatBackground(): Modifier =
    this
        .background(Brush.verticalGradient(listOf(themed(0xFFEEF3F1), themed(0xFFF6F9F5), themed(0xFFFAFBF7))))
        .drawBehind {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(themed(0x40C4DCD3), Color.Transparent),
                    center = Offset(size.width * 0.95f, size.height * 0.04f), radius = size.width * 0.6f
                ),
                radius = size.width * 0.6f, center = Offset(size.width * 0.95f, size.height * 0.04f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(themed(0x33CDE3D4), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.9f), radius = size.width * 0.7f
                ),
                radius = size.width * 0.7f, center = Offset(size.width * 0.2f, size.height * 0.9f)
            )
        }

// ───────────── Tiêu đề + 2 nút tròn ─────────────
@Composable
private fun ChatHeader(onSearch: () -> Unit, onCompose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(start = 18.dp, end = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Tin nhắn", color = ChatInk, fontSize = 26.sp, fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f)
        )
        ChatRoundButton(ChIcSearch, "Search", onSearch)
        Spacer(Modifier.width(8.dp))
        ChatRoundButton(ChIcCompose, "New chat", onCompose)
    }
}

@Composable
private fun ChatRoundButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp)
            .shadow(8.dp, CircleShape, ambientColor = themed(0x14000000), spotColor = themed(0x26123D36))
            .clip(CircleShape)
            .background(themed(0xCCFFFFFF))
            .border(1.dp, themed(0xE6FFFFFF), CircleShape)
            .clickable(onClick = onClick),
        Alignment.Center
    ) { Icon(icon, desc, tint = ChatInk, modifier = Modifier.size(22.dp)) }
}

// ───────────── Ô tìm kiếm (hiện khi bấm kính lúp) ─────────────
@Composable
private fun ChatSearchField(value: String, onChange: (String) -> Unit) {
    val pill = CircleShape
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = ChatInk, fontSize = 15.sp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = ChatPad).height(42.dp)
            .clip(pill).background(themed(0xB3FFFFFF)).border(1.dp, themed(0xFFE0E5DC), pill)
            .padding(horizontal = 16.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text("Tìm kiếm", color = ChatSub, fontSize = 15.sp)
                inner()
            }
        }
    )
}

// ───────────── Thanh tab (cuộn ngang) ─────────────
@Composable
private fun ChatTabsBar(selected: ChatTab, tabs: ChatTabsUi, onSelect: (ChatTab) -> Unit) {
    val shape = CircleShape
    Row(
        Modifier.padding(horizontal = ChatPad).fillMaxWidth().height(36.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(ChatGlassTop, ChatGlassBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(ChatEdgeTop, ChatEdgeBottom)), shape)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 3.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatTabItem(ChIcChat, "Tất cả", selected == ChatTab.ALL, dot = tabs.allDot) { onSelect(ChatTab.ALL) }
        ChatTabItem(ChIcBell, "Chưa đọc", selected == ChatTab.UNREAD, badge = tabs.unreadCount) { onSelect(ChatTab.UNREAD) }
        ChatTabItem(ChIcGroup, "Nhóm", selected == ChatTab.GROUP) { onSelect(ChatTab.GROUP) }
        ChatTabItem(ChIcPerson, "Bạn bè", selected == ChatTab.FRIENDS, dot = tabs.friendsDot) { onSelect(ChatTab.FRIENDS) }
    }
}

@Composable
private fun ChatTabItem(
    icon: ImageVector, label: String, selected: Boolean,
    dot: Boolean = false, badge: Int = 0, onClick: () -> Unit,
) {
    val tint = if (selected) ChatInk else ChatTabIdle
    Row(
        Modifier.height(30.dp).clip(CircleShape)
            .background(if (selected) ChatSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            label, color = tint, fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1
        )
        if (badge > 0) {
            Spacer(Modifier.width(6.dp))
            ChatBadge(badge, size = 18, textSize = 10)
        }
        if (dot) {
            Spacer(Modifier.width(5.dp))
            Box(Modifier.size(6.dp).clip(CircleShape).background(ChatGreen))
        }
    }
}

@Composable
private fun ChatBadge(n: Int, size: Int, textSize: Int, color: Color = ChatBlue) {
    Box(
        Modifier.defaultMinSize(size.dp, size.dp).clip(CircleShape).background(color)
            .padding(horizontal = 5.dp),
        Alignment.Center
    ) {
        Text(n.toString(), color = Color.White, fontSize = textSize.sp, fontWeight = FontWeight.Bold)
    }
}

// ───────────── 1 dòng cuộc trò chuyện ─────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(chat: ChatUi, showDivider: Boolean, onLongPress: () -> Unit, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier.fillMaxWidth().height(74.dp).combinedClickable(
            onClick = onClick,
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onLongPress()
            }
        )
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = ChatPad), verticalAlignment = Alignment.CenterVertically) {
            ChatAvatar(chat.avatar, chat.name, chat.online)
            Spacer(Modifier.width(15.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    chat.name, color = ChatInk, fontSize = 15.5.sp, lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    chat.preview, color = ChatSub, fontSize = 13.sp, lineHeight = 20.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Box(Modifier.height(20.dp), Alignment.CenterEnd) {
                    Text(chat.time, color = ChatSub, fontSize = 13.sp, maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.height(20.dp), Alignment.CenterEnd) {
                    if (chat.unread > 0) {
                        ChatBadge(chat.unread, size = 20, textSize = 11, color = if (chat.muted) themed(0xFFB4BECC) else ChatBlue)
                    } else if (chat.pinned) {
                        Icon(ChIcPin, "Pinned", tint = ChatSub, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
        if (showDivider) {
            Box(
                Modifier.align(Alignment.BottomEnd).fillMaxWidth()
                    .padding(start = 88.dp, end = ChatPad).height(1.dp).background(ChatHairline)
            )
        }
    }
}

@Composable
private fun ChatAvatar(avatar: String, name: String, online: Boolean, size: Dp = 56.dp) {
    Box(Modifier.size(size)) {
        Box(Modifier.fillMaxSize().clip(CircleShape), Alignment.Center) {
            when (avatar) {
                "icon:group" -> Box(Modifier.fillMaxSize().background(ChatGroupBg), Alignment.Center) {
                    Icon(ChIcGroup, null, tint = ChatGroupFg, modifier = Modifier.size(size * 0.54f))
                }
                "icon:discord" -> Box(Modifier.fillMaxSize().background(ChatDiscord), Alignment.Center) {
                    Icon(ChIcDiscord, null, tint = Color.White, modifier = Modifier.size(size * 0.57f))
                }
                else -> JournetAvatar(avatar.ifBlank { null }, name, size)
            }
        }
        if (online) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(x = 1.dp, y = (-1).dp)
                    .size(size * 0.27f).clip(CircleShape).background(Surface)
                    .padding(size * 0.045f).clip(CircleShape).background(ChatGreen)
            )
        }
    }
}

// ═════════════════════════════════════════════════════════════
//  XEM TRƯỚC KHI GIỮ (giống Messenger trên iPhone)
//  Nền mờ + khung tin nhắn gần nhất + menu hành động. Dữ liệu do Python trả về.
// ═════════════════════════════════════════════════════════════
private val ChatCardBg: Color get() = themed(0xF5FAFBF7)
private val ChatDanger: Color get() = themed(0xFFD64545)
private val ChatMenuGlassTop: Color get() = themed(0xD9F6FAF6)
private val ChatMenuGlassBottom: Color get() = themed(0xBFDCE8DE)
private val ChatGlassInk: Color get() = themed(0xFF183E36)

@Composable
private fun ChatPreviewOverlay(
    p: ChatPreviewUi,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onAction: (String) -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(
        Modifier.fillMaxSize().background(themed(0x66122620))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Column(
                Modifier.statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChatPreviewCard(p, onOpen)
                ChatActionMenu(p.actions, onAction)
            }
        }
    }
}

@Composable
private fun ChatPreviewCard(p: ChatPreviewUi, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth()
            .shadow(24.dp, shape, ambientColor = themed(0x1A000000), spotColor = themed(0x40123D36))
            .clip(shape).background(ChatCardBg)
            .border(1.dp, themed(0xCCFFFFFF), shape)
            .clickable(onClick = onOpen)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ChatAvatar(p.avatar, p.name, p.online, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, color = ChatInk, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(p.subtitle, color = ChatSub, fontSize = 12.sp, maxLines = 1)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(ChatHairline))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (p.messages.isEmpty()) {
                Text(
                    "Chưa có tin nhắn", color = ChatSub, fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            p.messages.forEach { ChatPreviewBubble(it) }
        }
    }
}

@Composable
private fun ChatPreviewBubble(m: ChatMessageUi) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (m.me) Alignment.End else Alignment.Start
    ) {
        if (!m.me && m.sender.isNotBlank()) {
            Text(m.sender, color = ChatSub, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp, bottom = 2.dp))
        }
        Box(
            Modifier.widthIn(max = 260.dp).clip(RoundedCornerShape(18.dp))
                .background(if (m.me) ChatBlue else themed(0xFFE8EDEF))
                .padding(horizontal = 13.dp, vertical = 8.dp)
        ) {
            Text(m.text, color = if (m.me) Color.White else ChatInk, fontSize = 14.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun ChatActionMenu(actions: List<ChatActionUi>, onAction: (String) -> Unit) {
    // Liquid glass: nền trong suốt chuyển màu + viền sáng chuyển màu + bóng mềm
    val shape = RoundedCornerShape(28.dp)
    val itemShape = RoundedCornerShape(20.dp)
    Column(
        Modifier.width(252.dp)
            .shadow(24.dp, shape, ambientColor = themed(0x14000000), spotColor = themed(0x40123D36))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(ChatMenuGlassTop, ChatMenuGlassBottom)))
            .border(1.5.dp, Brush.verticalGradient(listOf(ChatEdgeTop, ChatEdgeBottom)), shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        actions.forEach { a ->
            val tint = if (a.danger) ChatDanger else ChatGlassInk
            Row(
                Modifier.fillMaxWidth().clip(itemShape)
                    .clickable { onAction(a.key) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(a.label, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Icon(chActionIcon(a.key), null, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
    }
}

private fun chActionIcon(key: String): ImageVector = when (key) {
    "toggle_read" -> ChIcCheck
    "toggle_pin" -> ChIcPin
    "toggle_mute" -> ChIcMute
    else -> ChIcTrash
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (không cần thư viện icons-extended)
// ═════════════════════════════════════════════════════════════
private fun chStroke(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

private fun chFill(name: String, evenOdd: Boolean = false, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
            pathBuilder = block
        )
    }.build()

private fun PathBuilder.chCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private val ChIcSearch = chStroke("chSearch") {
    chCircle(11f, 11f, 6.5f)
    moveTo(16f, 16f); lineTo(20.5f, 20.5f)
}

/** Ô vuông + bút (soạn tin mới) */
private val ChIcCompose = chStroke("chCompose") {
    moveTo(11f, 4.5f); lineTo(7f, 4.5f); quadTo(4.5f, 4.5f, 4.5f, 7f)
    lineTo(4.5f, 17f); quadTo(4.5f, 19.5f, 7f, 19.5f)
    lineTo(17f, 19.5f); quadTo(19.5f, 19.5f, 19.5f, 17f); lineTo(19.5f, 13f)
    moveTo(9.5f, 14.5f); lineTo(10f, 11.5f); lineTo(17.5f, 4f)
    quadTo(18.5f, 3.2f, 19.6f, 4.3f); quadTo(20.7f, 5.4f, 19.8f, 6.4f)
    lineTo(12.5f, 14f); close()
}

/** Bóng chat đặc, 3 chấm trắng (khoét lỗ bằng EvenOdd) */
private val ChIcChat = chFill("chChat", evenOdd = true) {
    moveTo(7.9f, 20f)
    arcTo(9f, 9f, 0f, true, false, 4f, 16.1f)
    lineTo(2f, 22f)
    close()
    chCircle(8.3f, 12f, 1.2f)
    chCircle(12f, 12f, 1.2f)
    chCircle(15.7f, 12f, 1.2f)
}

private val ChIcBell = chFill("chBell") {
    moveTo(12f, 3f)
    curveTo(8f, 3f, 6f, 6f, 6f, 9.5f)
    lineTo(6f, 13.5f); quadTo(6f, 15f, 4.5f, 16.5f); lineTo(4.5f, 18f)
    lineTo(19.5f, 18f); lineTo(19.5f, 16.5f); quadTo(18f, 15f, 18f, 13.5f)
    lineTo(18f, 9.5f)
    curveTo(18f, 6f, 16f, 3f, 12f, 3f)
    close()
    moveTo(9.5f, 19.5f); lineTo(14.5f, 19.5f)
    quadTo(14.5f, 22f, 12f, 22f); quadTo(9.5f, 22f, 9.5f, 19.5f)
    close()
}

/** 3 người (nhóm) */
private val ChIcGroup = chFill("chGroup") {
    chCircle(12f, 8f, 3.2f)
    moveTo(6f, 19.5f); quadTo(6f, 13.5f, 12f, 13.5f); quadTo(18f, 13.5f, 18f, 19.5f); close()
    chCircle(5.3f, 9.5f, 2.3f)
    moveTo(1.5f, 18.5f); quadTo(1.5f, 14f, 5f, 14f); quadTo(5.8f, 14f, 6.6f, 14.3f)
    quadTo(4.8f, 15.8f, 4.8f, 18.5f); close()
    chCircle(18.7f, 9.5f, 2.3f)
    moveTo(22.5f, 18.5f); quadTo(22.5f, 14f, 19f, 14f); quadTo(18.2f, 14f, 17.4f, 14.3f)
    quadTo(19.2f, 15.8f, 19.2f, 18.5f); close()
}

private val ChIcPerson = chFill("chPerson") {
    chCircle(12f, 8f, 4f)
    moveTo(4.5f, 20f); quadTo(4.5f, 14f, 12f, 14f); quadTo(19.5f, 14f, 19.5f, 20f); close()
}

/** Logo kiểu Discord (đơn giản hoá) */
private val ChIcDiscord = chFill("chDiscord", evenOdd = true) {
    moveTo(7f, 5.5f); quadTo(12f, 3.5f, 17f, 5.5f)
    quadTo(20.5f, 8f, 21.5f, 17f)
    quadTo(18.5f, 19.5f, 16.5f, 19f); lineTo(15.5f, 17.5f)
    quadTo(12f, 18.5f, 8.5f, 17.5f); lineTo(7.5f, 19f)
    quadTo(5.5f, 19.5f, 2.5f, 17f)
    quadTo(3.5f, 8f, 7f, 5.5f)
    close()
    chCircle(8.8f, 12.2f, 2f)
    chCircle(15.2f, 12.2f, 2f)
}

private val ChIcCheck = chStroke("chCheck") {
    chCircle(12f, 12f, 9f)
    moveTo(8f, 12.5f); lineTo(11f, 15.5f); lineTo(16.5f, 9f)
}

private val ChIcPin = chStroke("chPin") {
    moveTo(9f, 4f); lineTo(15f, 4f); lineTo(14f, 10f); lineTo(17.5f, 14f)
    lineTo(6.5f, 14f); lineTo(10f, 10f); close()
    moveTo(12f, 14f); lineTo(12f, 20f)
}

private val ChIcMute = chStroke("chMute") {
    moveTo(6f, 16f); lineTo(6f, 11f); quadTo(6f, 5.5f, 12f, 5.5f); quadTo(18f, 5.5f, 18f, 11f)
    lineTo(18f, 16f); lineTo(19.5f, 17.5f); lineTo(4.5f, 17.5f); close()
    moveTo(10f, 20.5f); quadTo(12f, 22f, 14f, 20.5f)
    moveTo(4f, 3.5f); lineTo(20f, 21f)
}

private val ChIcTrash = chStroke("chTrash") {
    moveTo(4.5f, 7f); lineTo(19.5f, 7f)
    moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f)
    moveTo(6.5f, 7f); lineTo(7.5f, 19.5f); quadTo(7.6f, 20.5f, 8.6f, 20.5f)
    lineTo(15.4f, 20.5f); quadTo(16.4f, 20.5f, 16.5f, 19.5f); lineTo(17.5f, 7f)
}
