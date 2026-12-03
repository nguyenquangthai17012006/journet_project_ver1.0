package com.journet.app

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlin.math.ceil

// ═════════════════════════════════════════════════════════════
//  MÀN HÌNH HỘI THOẠI 1-1  (theo ảnh thiết kế "Nguyễn Minh Anh")
//  Dữ liệu + logic: ConversationModel.kt → conversation_backend.py (Python)
//  Dùng lại từ file khác: JournetAvatar (JournetHome.kt). Không dùng thứ gì private của file khác.
//  Nối vào NavHost: gọi conversationDestination(nav) trong MainActivity.kt.
// ═════════════════════════════════════════════════════════════

private val ConvInk: Color get() = themed(0xFF1B2250)
private val ConvSub: Color get() = themed(0xFF6B7391)
private val ConvBlue: Color get() = themed(0xFF2F80ED)
private val ConvBlueDeep: Color get() = themed(0xFF2B4FB8)
private val ConvMineTint: Color get() = themed(0xFF5B9BFF)

// ═════════════════════════════════════════════════════════════
//  LIQUID GLASS
//  Compose không có sẵn "backdrop blur", nên kính được dựng bằng nhiều lớp:
//  thân trong suốt chuyển màu + vệt sáng phản chiếu nửa trên + đốm specular góc trái
//  + ánh sáng viền dưới + viền sáng chuyển màu + bóng màu mềm + nảy nhẹ khi chạm.
// ═════════════════════════════════════════════════════════════

/** Viền kính: sáng ở góc trên-trái, mờ ở giữa, ánh nhẹ ở góc dưới-phải */
private val ConvRim = Brush.linearGradient(
    0f to Color(0xF2FFFFFF), 0.45f to Color(0x40FFFFFF), 0.75f to Color(0x59FFFFFF), 1f to Color(0xCCFFFFFF)
)

/** body: độ đặc của thân kính (0 = trong veo, 1 = đặc). tint: màu của kính. */
private fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = themedPair(0xFFFFFFFF, 0xFF2B3552),
    body: Float = 0.40f,
    elevation: Dp = 10.dp,
): Modifier = this
    .shadow(elevation, shape, ambientColor = themed(0x14000000), spotColor = themed(0x403B5BDB))
    .clip(shape)
    .background(
        Brush.verticalGradient(
            listOf(
                tint.copy(alpha = (body + 0.18f).coerceIn(0f, 1f)),
                tint.copy(alpha = (body * 0.65f).coerceIn(0f, 1f))
            )
        )
    )
    .drawBehind {
        // vệt sáng phản chiếu ở nửa trên
        drawRect(
            Brush.verticalGradient(
                0f to themed(0x80FFFFFF), 0.5f to themed(0x14FFFFFF), 1f to Color.Transparent,
                startY = 0f, endY = size.height
            )
        )
        // đốm sáng specular ở góc trên-trái
        val c = Offset(size.width * 0.18f, 0f)
        val r = size.minDimension * 0.9f
        drawCircle(
            brush = Brush.radialGradient(listOf(themed(0x99FFFFFF), Color.Transparent), center = c, radius = r),
            radius = r, center = c
        )
        // ánh sáng viền dưới (rim light)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent, 1f to themed(0x40FFFFFF),
                startY = size.height * 0.7f, endY = size.height
            )
        )
    }
    .border(1.2.dp, ConvRim, shape)

/**
 * Bấm vào thì "nảy" nhỏ lại rồi bật về như giọt chất lỏng; không gợn sóng ripple.
 * onLongClick (tuỳ chọn): giữ lâu → rung nhẹ rồi gọi.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.glassClickable(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val haptic = LocalHapticFeedback.current
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 420f),
        label = "glassPress"
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = source, indication = null, enabled = enabled,
            onLongClick = onLongClick?.let { cb ->
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    cb()
                }
            },
            onClick = onClick
        )
}

/** 6 cảm xúc thả vào tin nhắn (giống Messenger) */
private val ConvReactionEmojis = listOf("❤️", "😂", "😮", "😢", "😡", "👍")

private val ConvEmojis = listOf("😀", "😂", "😍", "🥰", "😎", "👍", "❤️", "🙏", "🎉", "☕")

/** Thêm màn hội thoại vào NavHost: gọi 1 dòng conversationDestination(nav) trong MainActivity. */
fun NavGraphBuilder.conversationDestination(nav: NavController, onClose: () -> Unit = {}) {
    composable(ConversationRoutes.PATTERN, arguments = ConversationRoutes.ARGS) { entry ->
        val a = entry.arguments
        ConversationScreen(
            chatId = a?.getInt(ConversationRoutes.ARG_ID) ?: -1,
            name = a?.getString(ConversationRoutes.ARG_NAME).orEmpty(),
            avatar = a?.getString(ConversationRoutes.ARG_AVATAR).orEmpty(),
            nav = nav,
            onClose = onClose,
        )
    }
}

@Composable
fun ConversationScreen(chatId: Int, name: String, avatar: String, nav: NavController, onClose: () -> Unit = {}) {
    val vm: ConversationViewModel = viewModel(key = "conv_$chatId")
    val context = LocalContext.current
    LaunchedEffect(chatId) { vm.start(context.applicationContext, chatId, name) }
    // Rời màn hội thoại → báo cho sảnh tin nhắn tải lại (hiện tin mới nhất + giờ gửi)
    DisposableEffect(Unit) { onDispose { onClose() } }

    // avatar kiểu "icon:group" / "icon:discord" / "" → JournetAvatar hiện chữ cái đầu
    val avatarModel: Any? = if (avatar.isBlank() || avatar.startsWith("icon:")) null else avatar

    var draft by rememberSaveable { mutableStateOf("") }
    var showEmoji by rememberSaveable { mutableStateOf(false) }
    // Key của tin đang được giữ lâu để chọn cảm xúc (null = không mở)
    var pickerKey by rememberSaveable { mutableStateOf<String?>(null) }
    val pickerItem = vm.items.firstOrNull { it.key == pickerKey && it.kind == "msg" }

    // Bộ chọn ảnh gốc của Android (không cần xin quyền)
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.sendImage(uri)
    }

    val listState = rememberLazyListState()
    val total = vm.items.size + if (vm.typing) 1 else 0
    LaunchedEffect(total) {
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    fun send() {
        if (draft.isBlank()) return
        vm.sendText(draft)
        draft = ""
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().convBackground()
            .statusBarsPadding().navigationBarsPadding().imePadding()
    ) {
        ConvHeader(
            name = name,
            avatarModel = avatarModel,
            ai = vm.aiOn,
            onBack = { nav.popBackStack() },
            onCall = { Toast.makeText(context, "Tính năng gọi thoại chưa được làm", Toast.LENGTH_SHORT).show() },
            onVideo = { Toast.makeText(context, "Tính năng gọi video chưa được làm", Toast.LENGTH_SHORT).show() },
            onInfo = { Toast.makeText(context, "Thông tin cuộc trò chuyện chưa được làm", Toast.LENGTH_SHORT).show() },
        )

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            vm.error?.let { e ->
                item(key = "error") { Text(e, color = Color.Red, fontSize = 13.sp) }
            }
            items(vm.items, key = { it.key }) { item ->
                if (item.kind == "date") {
                    ConvDateChip(item.label)
                } else {
                    ConvMessageRow(
                        item = item,
                        name = name,
                        avatarModel = avatarModel,
                        onForward = { shareConvText(context, item.imageUrl.ifBlank { item.text }) },
                        onLongPress = { pickerKey = item.key },
                    )
                }
            }
            if (vm.typing) {
                item(key = "typing") { ConvTypingRow(name, avatarModel) }
            }
        }

        if (showEmoji) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ConvEmojis.forEach { e ->
                    Box(
                        Modifier.size(42.dp).glassClickable { draft += e }
                            .liquidGlass(CircleShape, body = 0.40f, elevation = 5.dp),
                        Alignment.Center
                    ) { Text(e, fontSize = 22.sp) }
                }
            }
        }

        ConvInputBar(
            value = draft,
            onChange = { draft = it },
            emojiOpen = showEmoji,
            onToggleEmoji = { showEmoji = !showEmoji },
            onPlus = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onSend = { send() },
        )
    }

    // Giữ lâu 1 tin → lớp phủ chọn cảm xúc
    pickerItem?.let { it ->
        key(it.key) {
            ConvReactionOverlay(
                item = it,
                onPick = { emoji ->
                    vm.react(it.id, emoji)
                    pickerKey = null
                },
                onDismiss = { pickerKey = null },
                onForward = { shareConvText(context, it.imageUrl.ifBlank { it.text }) },
            )
        }
    }
    }
}

/** Nền nhiều đốm màu pastel (xanh, tím, cyan, đào) để lớp kính có cái mà "khúc xạ" */
private fun Modifier.convBackground(): Modifier =
    this
        .background(Brush.verticalGradient(listOf(themed(0xFFF3F7FD), themed(0xFFE6EEFB), themed(0xFFF1F4FD))))
        .drawBehind {
            fun blob(cx: Float, cy: Float, r: Float, c: Color) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(c, Color.Transparent), center = Offset(cx, cy), radius = r),
                    radius = r, center = Offset(cx, cy)
                )
            }
            blob(size.width * 0.05f, size.height * 0.10f, size.width * 0.70f, themed(0x667FB2FF))
            blob(size.width * 1.00f, size.height * 0.30f, size.width * 0.65f, themed(0x55C3A6FF))
            blob(size.width * 0.00f, size.height * 0.60f, size.width * 0.60f, themed(0x557FE0F0))
            blob(size.width * 0.95f, size.height * 0.78f, size.width * 0.65f, themed(0x44FFC9A8))
            blob(size.width * 0.35f, size.height * 1.00f, size.width * 0.70f, themed(0x667FB2FF))
        }

// ───────────── Header: Quay lại · avatar + tên · Gọi / Video ─────────────
@Composable
private fun ConvHeader(
    name: String,
    avatarModel: Any?,
    ai: Boolean,
    onBack: () -> Unit,
    onCall: () -> Unit,
    onVideo: () -> Unit,
    onInfo: () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
            .liquidGlass(RoundedCornerShape(34.dp), body = 0.30f, elevation = 14.dp)
            .padding(horizontal = 12.dp).padding(top = 10.dp, bottom = 12.dp)
    ) {
        ConvCircleButton(ConvIcBack, "Quay lại", onBack, Modifier.align(Alignment.TopStart).padding(top = 8.dp))

        Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            JournetAvatar(avatarModel, name, 58.dp)
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onInfo)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    name, color = ConvInk, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 190.dp)
                )
                if (ai) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "AI", color = ConvBlueDeep, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .liquidGlass(CircleShape, tint = ConvMineTint, body = 0.45f, elevation = 2.dp)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Icon(ConvIcChevronRight, null, tint = ConvSub, modifier = Modifier.size(16.dp))
            }
        }

        Row(
            Modifier.align(Alignment.TopEnd).padding(top = 4.dp)
                .liquidGlass(CircleShape, body = 0.30f, elevation = 6.dp)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ConvCircleButton(ConvIcPhone, "Gọi thoại", onCall, size = 40.dp)
            ConvCircleButton(ConvIcVideo, "Gọi video", onVideo, size = 40.dp)
        }
    }
}

@Composable
private fun ConvCircleButton(
    icon: ImageVector,
    desc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 42.dp,
    tint: Color = ConvInk,
) {
    Box(
        modifier.size(size)
            .glassClickable(onClick = onClick)
            .liquidGlass(CircleShape, body = 0.48f, elevation = 6.dp),
        Alignment.Center
    ) { Icon(icon, desc, tint = tint, modifier = Modifier.size(size * 0.5f)) }
}

// ───────────── Nhãn ngày giờ ─────────────
@Composable
private fun ConvDateChip(label: String) {
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Text(
            label, color = ConvSub, fontSize = 13.sp,
            modifier = Modifier.liquidGlass(CircleShape, body = 0.22f, elevation = 3.dp)
                .padding(horizontal = 18.dp, vertical = 7.dp)
        )
    }
}

// ───────────── 1 tin nhắn (chữ / ảnh / thoại) ─────────────
@Composable
private fun ConvMessageRow(
    item: ConvItemUi, name: String, avatarModel: Any?,
    onForward: () -> Unit, onLongPress: () -> Unit,
) {
    // Chạm vào tin để hiện/ẩn giờ gửi; giữ lâu để thả cảm xúc
    var tapped by remember(item.key) { mutableStateOf(false) }
    val timeVisible = item.showTime || tapped
    val toggle = { tapped = !tapped }

    if (item.me) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            ConvMessageBody(item, onForward, toggle, onLongPress)
            if (timeVisible) {
                ConvMetaRow(item.time, status = item.status, showTicks = true, modifier = Modifier.padding(top = 4.dp, end = 6.dp))
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            JournetAvatar(avatarModel, name, 38.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                ConvMessageBody(item, onForward, toggle, onLongPress)
                if (timeVisible) {
                    ConvMetaRow(item.time, status = "", showTicks = false, modifier = Modifier.padding(top = 4.dp, start = 6.dp))
                }
            }
        }
    }
}

/** Phần thân tin nhắn (dùng cả ở danh sách lẫn ở lớp phủ chọn cảm xúc) */
@Composable
private fun ConvMessageBody(item: ConvItemUi, onForward: () -> Unit, onClick: () -> Unit, onLongPress: () -> Unit) {
    when (item.type) {
        "image" -> ConvImageMessage(item.imageUrl, item.me, item.reactions, onForward, onClick, onLongPress)
        "voice" -> ConvBubble(item.me, onClick, onLongPress, item.reactions) { ConvVoiceContent(item) }
        else -> ConvBubble(item.me, onClick, onLongPress, item.reactions) {
            Text(item.text, color = ConvInk, fontSize = 16.sp, lineHeight = 22.sp)
        }
    }
}

@Composable
private fun ConvMetaRow(time: String, status: String, showTicks: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(time, color = ConvSub, fontSize = 13.sp)
        if (showTicks) {
            Spacer(Modifier.width(5.dp))
            val seen = status == "seen"
            Icon(
                if (seen) ConvIcDoubleCheck else ConvIcCheck, if (seen) "Đã xem" else "Đã gửi",
                tint = if (seen) ConvBlue else ConvSub, modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Bóng chat liquid glass: trắng trong cho người kia, kính xanh cho bạn. Cảm xúc hiện ở góc dưới. */
@Composable
private fun ConvBubble(
    me: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    reactions: List<ConvReactionUi> = emptyList(),
    content: @Composable () -> Unit,
) {
    // chừa chỗ dưới bong bóng để chip cảm xúc đè lên mép dưới
    Box(Modifier.padding(bottom = if (reactions.isEmpty()) 0.dp else 14.dp)) {
        Box(
            Modifier.widthIn(max = 280.dp)
                .glassClickable(onLongClick = onLongClick, onClick = onClick)
                .liquidGlass(
                    RoundedCornerShape(26.dp),
                    tint = if (me) ConvMineTint else Color.White,
                    body = if (me) 0.62f else 0.40f,
                    elevation = 8.dp
                )
                .padding(horizontal = 20.dp, vertical = 11.dp)
        ) { content() }
        if (reactions.isNotEmpty()) {
            ConvReactionChip(
                reactions, onLongClick,
                Modifier.align(if (me) Alignment.BottomStart else Alignment.BottomEnd).padding(horizontal = 12.dp)
            )
        }
    }
}

/** Chip kính nhỏ hiện các cảm xúc đã thả (kèm tổng số nếu > 1). Chạm vào để mở bảng chọn. */
@Composable
private fun ConvReactionChip(reactions: List<ConvReactionUi>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val total = reactions.sumOf { it.count }
    val mine = reactions.any { it.mine }
    Row(
        modifier.glassClickable(onClick = onClick)
            .liquidGlass(
                CircleShape, tint = if (mine) ConvMineTint else Color.White,
                body = 0.75f, elevation = 4.dp
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        reactions.take(3).forEach { Text(it.emoji, fontSize = 14.sp) }
        if (total > 1) Text(total.toString(), color = ConvInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ConvImageMessage(
    url: String, me: Boolean, reactions: List<ConvReactionUi>,
    onForward: () -> Unit, onClick: () -> Unit, onLongClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Nút chuyển tiếp nằm bên cạnh ảnh (phía trong), giống thiết kế
        if (me) {
            ConvCircleButton(ConvIcForward, "Chuyển tiếp", onForward, size = 38.dp)
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.padding(bottom = if (reactions.isEmpty()) 0.dp else 14.dp)) {
            Box(
                Modifier.width(240.dp).aspectRatio(1.5f)
                    .glassClickable(onLongClick = onLongClick, onClick = onClick)
                    .shadow(10.dp, shape, ambientColor = themed(0x14000000), spotColor = themed(0x403B5BDB))
                    .clip(shape).background(themed(0xFFD7E3F5))
            ) {
                AsyncImage(
                    model = url, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // viền kính phủ lên trên ảnh
                Box(Modifier.fillMaxSize().border(1.5.dp, ConvRim, shape))
            }
            if (reactions.isNotEmpty()) {
                ConvReactionChip(
                    reactions, onLongClick,
                    Modifier.align(if (me) Alignment.BottomStart else Alignment.BottomEnd).padding(horizontal = 12.dp)
                )
            }
        }
        if (!me) {
            Spacer(Modifier.width(10.dp))
            ConvCircleButton(ConvIcForward, "Chuyển tiếp", onForward, size = 38.dp)
        }
    }
}

// ───────────── Lớp phủ chọn cảm xúc (giữ lâu 1 tin) ─────────────
@Composable
private fun ConvReactionOverlay(
    item: ConvItemUi,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    onForward: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(
        Modifier.fillMaxSize().background(themed(0x59122040))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            modifier = Modifier.align(Alignment.Center).fillMaxWidth()
        ) {
            Column(
                Modifier.statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = if (item.me) Alignment.End else Alignment.Start
            ) {
                ConvReactionPicker(selected = item.reactions.firstOrNull { it.mine }?.emoji, onPick = onPick)
                // bản sao tin nhắn để người dùng thấy mình đang thả cảm xúc vào tin nào
                ConvMessageBody(item, onForward = onForward, onClick = {}, onLongPress = {})
            }
        }
    }
}

/** Thanh 6 cảm xúc dạng kính nổi; emoji đang chọn được tô sáng, chạm lại để gỡ. */
@Composable
private fun ConvReactionPicker(selected: String?, onPick: (String) -> Unit) {
    Row(
        Modifier.liquidGlass(CircleShape, body = 0.55f, elevation = 16.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ConvReactionEmojis.forEach { e ->
            val on = e == selected
            Box(
                Modifier.size(46.dp).glassClickable { onPick(e) }
                    .clip(CircleShape)
                    .background(if (on) ConvBlue.copy(alpha = 0.22f) else Color.Transparent),
                Alignment.Center
            ) { Text(e, fontSize = if (on) 28.sp else 24.sp) }
        }
    }
}

/** Tin thoại: nút phát + sóng âm + thời lượng. Hiện chỉ mô phỏng tiến trình (chưa có file âm thanh). */
@Composable
private fun ConvVoiceContent(item: ConvItemUi) {
    var playing by remember(item.key) { mutableStateOf(false) }
    var progress by remember(item.key) { mutableStateOf(0f) }

    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        val totalMs = item.voiceSec.coerceAtLeast(1) * 1000L
        val step = 50L
        if (progress >= 1f) progress = 0f
        while (progress < 1f) {
            delay(step)
            progress = (progress + step.toFloat() / totalMs).coerceAtMost(1f)
        }
        playing = false
        progress = 0f
    }

    val shownSec = if (playing) ceil(item.voiceSec * (1f - progress)).toInt() else item.voiceSec
    val bars = item.wave.ifEmpty { List(18) { 4 } }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (playing) ConvIcPause else ConvIcPlay, if (playing) "Tạm dừng" else "Phát",
            tint = ConvBlueDeep,
            modifier = Modifier.size(28.dp).clip(CircleShape).clickable { playing = !playing }
        )
        Spacer(Modifier.width(12.dp))
        Row(Modifier.height(30.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            bars.forEachIndexed { i, v ->
                val played = progress > 0f && (i.toFloat() / bars.size) < progress
                Box(
                    Modifier.width(3.dp).height((4 + v.coerceIn(0, 10) * 2.4f).dp)
                        .clip(CircleShape)
                        .background(if (played) ConvBlue else ConvBlueDeep.copy(alpha = 0.55f))
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(
            "${shownSec / 60}:${(shownSec % 60).toString().padStart(2, '0')}",
            color = ConvSub, fontSize = 14.sp
        )
    }
}

@Composable
private fun ConvTypingRow(name: String, avatarModel: Any?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        JournetAvatar(avatarModel, name, 38.dp)
        Spacer(Modifier.width(10.dp))
        ConvBubble(me = false, onClick = {}) {
            Text("• • •", color = ConvSub, fontSize = 16.sp, textAlign = TextAlign.Center)
        }
    }
}

// ───────────── Thanh nhập tin ─────────────
@Composable
private fun ConvInputBar(
    value: String,
    onChange: (String) -> Unit,
    emojiOpen: Boolean,
    onToggleEmoji: () -> Unit,
    onPlus: () -> Unit,
    onSend: () -> Unit,
) {
    val capsule = CircleShape
    val canSend = value.isNotBlank()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
            .liquidGlass(capsule, body = 0.30f, elevation = 14.dp)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ConvCircleButton(ConvIcPlus, "Thêm ảnh", onPlus, size = 46.dp)
        Spacer(Modifier.width(8.dp))

        BasicTextField(
            value = value, onValueChange = onChange, maxLines = 4,
            textStyle = TextStyle(color = ConvInk, fontSize = 16.sp, lineHeight = 22.sp),
            cursorBrush = SolidColor(ConvBlue),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(CircleShape)
                        .background(themed(0x33FFFFFF)).padding(horizontal = 16.dp),
                    Alignment.CenterStart
                ) {
                    if (value.isEmpty()) Text("Nhập tin nhắn...", color = ConvSub, fontSize = 16.sp)
                    inner()
                }
            }
        )

        Spacer(Modifier.width(6.dp))
        ConvCircleButton(
            ConvIcSmile, "Biểu tượng cảm xúc", onToggleEmoji, size = 42.dp,
            tint = if (emojiOpen) ConvBlue else ConvInk
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(46.dp)
                .glassClickable(enabled = canSend, onClick = onSend)
                .liquidGlass(CircleShape, tint = ConvBlue, body = if (canSend) 1f else 0.5f, elevation = 8.dp),
            Alignment.Center
        ) { Icon(ConvIcSend, "Gửi", tint = Color.White, modifier = Modifier.size(24.dp)) }
    }
}

/** Chuyển tiếp: mở bảng chia sẻ gốc của Android. */
private fun shareConvText(context: Context, text: String) {
    if (text.isBlank()) return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, "Chuyển tiếp")
    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (không cần thư viện icons-extended)
// ═════════════════════════════════════════════════════════════
private fun cvStroke(name: String, width: Float = 1.9f, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

/** Icon đặc từ chuỗi SVG path (viewport 24x24) */
private fun cvFill(name: String, svgPath: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = PathParser().parsePathString(svgPath).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()

private fun PathBuilder.cvCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private val ConvIcBack = cvStroke("cvBack", 2.2f) {
    moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
}

private val ConvIcChevronRight = cvStroke("cvChevronRight", 2.2f) {
    moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
}

private val ConvIcPlus = cvStroke("cvPlus", 2.2f) {
    moveTo(12f, 5f); lineTo(12f, 19f)
    moveTo(5f, 12f); lineTo(19f, 12f)
}

private val ConvIcPhone = cvFill(
    "cvPhone",
    "M6.62 10.79c1.44 2.83 3.76 5.14 6.59 6.59l2.2-2.2c.27-.27.67-.36 1.02-.24 1.12.37 2.33.57 3.57.57" +
        ".55 0 1 .45 1 1V20c0 .55-.45 1-1 1-9.39 0-17-7.61-17-17 0-.55.45-1 1-1h3.5c.55 0 1 .45 1 1 0 1.25" +
        ".2 2.45.57 3.57.11.35.03.74-.25 1.02l-2.2 2.2z"
)

private val ConvIcVideo = cvFill(
    "cvVideo",
    "M17 10.5V7c0-.55-.45-1-1-1H4c-.55 0-1 .45-1 1v10c0 .55.45 1 1 1h12c.55 0 1-.45 1-1v-3.5l4 4v-11l-4 4z"
)

private val ConvIcPlay = cvFill("cvPlay", "M8 5v14l11-7z")

private val ConvIcPause = cvFill("cvPause", "M6 5h4v14H6zM14 5h4v14h-4z")

private val ConvIcSmile = cvStroke("cvSmile") {
    cvCircle(12f, 12f, 9f)
    moveTo(8.3f, 14f); quadTo(12f, 18f, 15.7f, 14f)
    moveTo(9f, 9.6f); lineTo(9f, 9.7f)
    moveTo(15f, 9.6f); lineTo(15f, 9.7f)
}

/** Máy bay giấy (gửi) */
private val ConvIcSend = cvStroke("cvSend") {
    moveTo(20.5f, 3.5f); lineTo(3.5f, 10.5f); lineTo(10.5f, 13.5f); lineTo(13.5f, 20.5f); close()
    moveTo(20.5f, 3.5f); lineTo(10.5f, 13.5f)
}

/** Mũi tên cong (chuyển tiếp) */
private val ConvIcForward = cvStroke("cvForward") {
    moveTo(15f, 5.5f); lineTo(20.5f, 10.5f); lineTo(15f, 15.5f)
    moveTo(20.5f, 10.5f); lineTo(12f, 10.5f); quadTo(5f, 10.5f, 5f, 17.5f); lineTo(5f, 19f)
}

private val ConvIcCheck = cvStroke("cvCheck", 2.2f) {
    moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
}

private val ConvIcDoubleCheck = cvStroke("cvDoubleCheck", 2.2f) {
    moveTo(1.5f, 12.5f); lineTo(6.5f, 17.5f); lineTo(15.5f, 7f)
    moveTo(10.5f, 15.5f); lineTo(12.5f, 17.5f); lineTo(22f, 7f)
}
