package com.journet.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.navigation.NavHostController
import coil.compose.AsyncImage

// ───────────── Design tokens (đo từ ảnh gốc) ─────────────
private val Muted: Color get() = themed(0xFF73817C)
private val Hairline: Color get() = themed(0xFFE4E7DF)
private val Field: Color get() = themed(0xFFF0F2EC)
private val FieldBorder: Color get() = themed(0xFFE0E5DC)
private val HPad = 22.dp

// Liquid glass: nền trong suốt + viền sáng chuyển màu
private val GlassTop: Color get() = themedPair(0x59F6FAF6, 0x1AFFFFFF)
private val GlassBottom: Color get() = themedPair(0x33DCE8DE, 0x0DFFFFFF)
private val GlassEdgeTop: Color get() = themed(0xF2FFFFFF)
private val GlassEdgeBottom: Color get() = themed(0x80FFFFFF)
private val BarSelected: Color get() = themedPair(0x8CFFFFFF, 0x24FFFFFF)
private val BarIcon: Color get() = themed(0xFF183E36)
private val AddBg: Color get() = InkFill

// Menu nổi (liquid glass) – đậm hơn thanh bar một chút để chữ dễ đọc trên nội dung
private val MenuGlassTop: Color get() = themedPair(0xD9F6FAF6, 0x80303A48)
private val MenuGlassBottom: Color get() = themedPair(0xBFDCE8DE, 0x66222B38)

private object S {
    const val COMPOSER_HINT = "Chia sẻ của bạn"
    fun viewAll(n: Int) = "View all $n comments"

    // Menu nút +
    const val CREATE_POST = "Bài viết"
    const val CREATE_JOURNY = "Journy"
    const val CREATE_PHOTO = "Ảnh"
    const val CREATE_VIDEO = "Video"

    // Menu giữ nút Home
    const val FEED_SUGGESTED = "Đề xuất"
    const val FEED_FOLLOWING = "Đang theo dõi"
}

// ───────────── Model UI ─────────────
data class JournetPostUi(
    val id: Int,
    val authorName: String,
    val authorAvatar: Any?,
    val meta: String,
    val text: String,
    val images: List<String> = emptyList(),
    val likes: Int = 0,
    val comments: Int = 0,
    val liked: Boolean = false,
    val saved: Boolean = false,
)

// Gson có thể trả null cho field thiếu, nên đệm sẵn để không crash.
@Suppress("USELESS_ELVIS", "UNNECESSARY_SAFE_CALL")
fun Post.toUi() = JournetPostUi(
    id = id,
    authorName = author ?: "",
    authorAvatar = avatar,
    meta = listOfNotNull(location, time).joinToString(" · "),
    text = text ?: "",
    images = images ?: emptyList(),
    likes = likes,
    comments = comments,
    liked = liked,
    saved = saved,
)

// ───────────── Màn hình Home ─────────────
@Composable
fun JournetHomeScreen(vm: FeedViewModel, nav: NavHostController, unreadNotifs: Int = 0, postVm: PostDetailViewModel) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        JournetTopBar(
            hasUnreadNotif = unreadNotifs > 0,
            onNotif = { nav.navigate(Route.NOTIFICATIONS) },
            onSearch = { nav.navigate(Route.SEARCH) },
            onMenu = { nav.navigate(Route.MENU) }
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 120.dp)) {
            item {
                JournetComposer(
                    onCompose = { nav.navigate(Route.CREATE_POST) },
                    onAvatar = { nav.navigate(Route.PROFILE) }
                )
            }
            vm.error?.let { e ->
                item { Text(e, color = Color.Red, modifier = Modifier.padding(HPad)) }
            }
            items(vm.posts, key = { it.id }) { p ->
                JournetPostCard(
                    post = p.toUi(),
                    onLike = { vm.like(p) },
                    onSave = { vm.save(p) },
                    onAuthor = { nav.navigate(Route.PROFILE) },
                    // Bấm bình luận: Ở LẠI Home, chỉ hiện cửa sổ bình luận nổi (liquid glass)
                    onComment = { postVm.showComments(context, p) },
                    onShare = { postVm.sharePost(context, p) },
                    // Bấm ảnh / nội dung bài: mở trang Bài viết
                    onOpen = { nav.navigate(PostDetailRoutes.open(p.id)) },
                )
            }
        }
    }
}

// ───────────── Thanh trên ─────────────
@Composable
private fun JournetTopBar(hasUnreadNotif: Boolean, onNotif: () -> Unit, onSearch: () -> Unit, onMenu: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).padding(start = HPad, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Logo + chấm teal (nằm sát đường baseline như ảnh gốc)
        Row(Modifier.weight(1f)) {
            Text(
                "journet", color = Dark, fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.0).sp,
                modifier = Modifier.alignBy(LastBaseline)
            )
            Box(
                Modifier.alignBy { (it.measuredHeight * 0.3f).toInt() }
                    .padding(start = 12.dp).size(8.dp).clip(CircleShape).background(Teal)
            )
        }
        TopRoundButton(IcSprout, "Notifications", onNotif, badge = hasUnreadNotif)
        Spacer(Modifier.width(12.dp))
        TopRoundButton(IcSearch, "Search", onSearch)
        Spacer(Modifier.width(18.dp))
        Box(Modifier.size(46.dp).clip(CircleShape).clickable(onClick = onMenu), Alignment.Center) {
            Icon(IcMenu, "Menu", tint = Dark, modifier = Modifier.size(26.dp))
        }
    }
}

/** Nút tròn trắng có đổ bóng (dùng cho Thông báo và Tìm kiếm) */
@Composable
private fun TopRoundButton(icon: ImageVector, desc: String, onClick: () -> Unit, badge: Boolean = false) {
    Box(
        Modifier.size(46.dp)
            .shadow(8.dp, CircleShape, ambientColor = themed(0x14000000), spotColor = themed(0x26123D36))
            .clip(CircleShape).background(Surface).clickable(onClick = onClick),
        Alignment.Center
    ) {
        Icon(icon, desc, tint = Dark, modifier = Modifier.size(26.dp))
        // Chấm teal khi còn thông báo chưa đọc
        if (badge) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 11.dp)
                    .size(10.dp).clip(CircleShape).background(Teal)
                    .border(1.5.dp, Surface, CircleShape)
            )
        }
    }
}

// ───────────── Ô soạn bài ─────────────
@Composable
private fun JournetComposer(onCompose: () -> Unit, onAvatar: () -> Unit) {
    val pill = RoundedCornerShape(50)
    Row(
        Modifier.fillMaxWidth().padding(start = HPad, end = HPad, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        JournetAvatar(AV_SOFIA, "S", 38.dp, Modifier.clickable(onClick = onAvatar))
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier.weight(1f).height(40.dp).clip(pill).background(Field)
                .border(1.dp, FieldBorder, pill).clickable(onClick = onCompose)
                .padding(horizontal = 18.dp),
            Alignment.CenterStart
        ) { Text(S.COMPOSER_HINT, color = Muted, fontSize = 15.sp) }
    }
    Spacer(Modifier.height(18.dp))
    JournetDivider()
}

@Composable
private fun JournetDivider() {
    Box(Modifier.padding(horizontal = HPad).fillMaxWidth().height(1.dp).background(Hairline))
}

// ───────────── Avatar ─────────────
@Composable
fun JournetAvatar(model: Any?, name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(themed(0xFFD7E3DC)), Alignment.Center) {
        if (model == null || (model is String && model.isBlank())) {
            Text(
                name.take(1).uppercase(), color = Dark,
                fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.42f).sp
            )
        } else {
            AsyncImage(model, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

// ───────────── Thẻ bài viết ─────────────
@Composable
fun JournetPostCard(
    post: JournetPostUi,
    onComment: () -> Unit = {},
    onShare: () -> Unit = {},
    onMore: () -> Unit = {},
    onAuthor: () -> Unit = {},
    onLike: () -> Unit = {},
    onSave: () -> Unit = {},
    onOpen: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(15.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = HPad), verticalAlignment = Alignment.CenterVertically) {
            JournetAvatar(post.authorAvatar, post.authorName, 40.dp, Modifier.clickable(onClick = onAuthor))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(post.authorName, color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(post.meta, color = Muted, fontSize = 13.sp)
            }
            Box(
                Modifier.size(40.dp).offset(x = 8.dp).clip(CircleShape).clickable(onClick = onMore),
                Alignment.Center
            ) { Icon(IcMore, "More", tint = Dark, modifier = Modifier.size(26.dp)) }
        }

        if (post.images.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.clickable(onClick = onOpen)) { JournetGallery(post.images) }
            JournetActions(post, onLike, onComment, onShare, onSave)
            if (post.text.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Box(Modifier.clickable(onClick = onOpen)) { JournetBody(post.text) }
            }
        } else {
            if (post.text.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.clickable(onClick = onOpen)) { JournetBody(post.text) }
            }
            JournetActions(post, onLike, onComment, onShare, onSave)
        }

        if (post.comments > 0) {
            Text(
                S.viewAll(post.comments), color = Muted, fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = HPad).padding(top = 4.dp).clickable(onClick = onComment)
            )
        }
        Spacer(Modifier.height(14.dp))
        JournetDivider()
    }
}

@Composable
private fun JournetBody(text: String) {
    Text(
        text, color = Dark, fontSize = 15.sp, lineHeight = 22.sp,
        modifier = Modifier.padding(horizontal = HPad).fillMaxWidth()
    )
}

// ───────────── Ảnh bài viết ─────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun JournetGallery(images: List<String>) {
    val pager = rememberPagerState(pageCount = { images.size })
    Box(
        Modifier.padding(horizontal = HPad).fillMaxWidth().aspectRatio(1.28f)
            .clip(RoundedCornerShape(26.dp)).background(themed(0xFFDCE4DD))
    ) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            AsyncImage(
                model = images[page].ifBlank { null },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        if (images.size > 1) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 15.dp, end = 14.dp)
                    .clip(RoundedCornerShape(50)).background(themed(0x99596662))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    "${pager.currentPage + 1}/${images.size}", color = Color.White,
                    fontSize = 13.sp, fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

// ───────────── Hàng thao tác ─────────────
@Composable
private fun JournetActions(
    post: JournetPostUi,
    onLike: () -> Unit, onComment: () -> Unit, onShare: () -> Unit, onSave: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = HPad - 6.dp, end = HPad - 4.dp, top = 6.dp).height(46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionButton(
            if (post.liked) IcHeartFilled else IcHeart,
            if (post.liked) Teal else Dark, "Like", 26.dp, onLike
        )
        Spacer(Modifier.width(1.dp))
        ActionCount(post.likes)
        Spacer(Modifier.width(20.dp))
        ActionButton(IcComment, Dark, "Comment", 26.dp, onComment)
        Spacer(Modifier.width(3.dp))
        ActionCount(post.comments)
        Spacer(Modifier.width(22.dp))
        ActionButton(IcSend, Dark, "Share", 28.dp, onShare)
        Spacer(Modifier.weight(1f))
        ActionButton(
            if (post.saved) IcBookmarkFilled else IcBookmark,
            if (post.saved) Teal else Dark, "Save", 28.dp, onSave
        )
    }
}

@Composable
private fun ActionButton(icon: ImageVector, tint: Color, desc: String, iconSize: Dp, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick), Alignment.Center) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun ActionCount(n: Int) {
    Text(formatCount(n), color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
}

private fun formatCount(n: Int): String =
    if (n >= 1000) String.format("%.1fK", n / 1000f).replace(".0K", "K") else n.toString()

// ═════════════════════════════════════════════════════════════
//  THANH ĐIỀU HƯỚNG DƯỚI (đã gộp vào file Home)
// ═════════════════════════════════════════════════════════════
enum class CreateType { POST, JOURNY, PHOTO, VIDEO }
enum class HomeFeed { SUGGESTED, FOLLOWING }

/**
 * Thanh nổi dạng viên thuốc: Home · Cộng đồng · (+) · Chat · Hồ sơ
 * - Bấm (+): hiện menu Bài viết / Journy / Ảnh / Video → gọi [onCreate]
 * - Giữ nút Home: hiện menu Đề xuất / Đang theo dõi → gọi [onHomeFeedChange]
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JournetBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    onCreate: (CreateType) -> Unit = { onNavigate(Route.CREATE_POST) },
    onHomeFeedChange: (HomeFeed) -> Unit = {},
) {
    val shape = RoundedCornerShape(50)
    val haptic = LocalHapticFeedback.current
    var createMenu by remember { mutableStateOf(false) }
    var homeMenu by remember { mutableStateOf(false) }
    var feed by rememberSaveable { mutableStateOf(HomeFeed.SUGGESTED) }

    Row(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .shadow(if (JournetTheme.dark) 0.dp else 16.dp, shape, ambientColor = themed(0x14000000), spotColor = themed(0x33123D36))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(GlassTop, GlassBottom)))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Home: chạm = về Home, giữ = chọn Đề xuất / Đang theo dõi
        NavItem(
            selected = currentRoute == Route.HOME,
            onClick = { onNavigate(Route.HOME) },
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                homeMenu = true
            }
        ) {
            Icon(IcHome, "Home", tint = BarIcon, modifier = Modifier.size(28.dp))
            if (homeMenu) {
                GlassPopup(onDismiss = { homeMenu = false }) {
                    GlassMenuItem(IcSparkle, S.FEED_SUGGESTED, feed == HomeFeed.SUGGESTED) {
                        feed = HomeFeed.SUGGESTED
                        onHomeFeedChange(feed)
                        homeMenu = false
                        if (currentRoute != Route.HOME) onNavigate(Route.HOME)
                    }
                    GlassMenuItem(IcFollowing, S.FEED_FOLLOWING, feed == HomeFeed.FOLLOWING) {
                        feed = HomeFeed.FOLLOWING
                        onHomeFeedChange(feed)
                        homeMenu = false
                        if (currentRoute != Route.HOME) onNavigate(Route.HOME)
                    }
                }
            }
        }
        NavItem(currentRoute == Route.COMMUNITY, { onNavigate(Route.COMMUNITY) }) {
            Icon(IcCommunity, "Community", tint = BarIcon, modifier = Modifier.size(28.dp))
        }
        // Nút (+): mở menu tạo nội dung
        Box(Modifier.size(44.dp)) {
            Box(
                Modifier.fillMaxSize().clip(CircleShape).background(AddBg)
                    .clickable { createMenu = !createMenu },
                Alignment.Center
            ) {
                Icon(IcPlusCircle, "Create", tint = Color.White, modifier = Modifier.size(31.dp))
            }
            if (createMenu) {
                GlassPopup(onDismiss = { createMenu = false }) {
                    GlassMenuItem(IcPost, S.CREATE_POST) { createMenu = false; onCreate(CreateType.POST) }
                    GlassMenuItem(IcJourney, S.CREATE_JOURNY) { createMenu = false; onCreate(CreateType.JOURNY) }
                    GlassMenuItem(IcPhoto, S.CREATE_PHOTO) { createMenu = false; onCreate(CreateType.PHOTO) }
                    GlassMenuItem(IcVideo, S.CREATE_VIDEO) { createMenu = false; onCreate(CreateType.VIDEO) }
                }
            }
        }
        NavItem(currentRoute == Route.CHAT, { onNavigate(Route.CHAT) }) {
            Icon(IcChat, "Messages", tint = BarIcon, modifier = Modifier.size(28.dp))
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 8.dp)
                    .size(6.dp).clip(CircleShape).background(Teal)
            )
        }
        NavItem(currentRoute == Route.PROFILE, { onNavigate(Route.PROFILE) }) {
            JournetAvatar(AV_SOFIA, "S", 28.dp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NavItem(
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        Modifier.size(46.dp).clip(CircleShape)
            .background(if (selected) BarSelected else Color.Transparent)
            .then(
                if (onLongClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                else Modifier.clickable(onClick = onClick)
            ),
        Alignment.Center,
        content = content
    )
}

// ───────────── Menu nổi Liquid Glass ─────────────
/** Đặt popup nằm ngay trên phần tử gốc, canh giữa theo chiều ngang. */
private object AboveAnchorPositioner : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = maxOf(0, windowSize.width - popupContentSize.width)
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, maxX)
        val y = maxOf(0, anchorBounds.top - popupContentSize.height)
        return IntOffset(x, y)
    }
}

/** Khung menu bo tròn, trong suốt + viền sáng chuyển màu, bung ra từ đáy. */
@Composable
private fun GlassPopup(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    val shape = RoundedCornerShape(28.dp)
    Popup(
        popupPositionProvider = AboveAnchorPositioner,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn() + scaleIn(initialScale = 0.85f, transformOrigin = TransformOrigin(0.5f, 1f))
        ) {
            // Chừa chỗ cho bóng đổ + khoảng cách với thanh bar
            Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 26.dp)) {
                Column(
                    Modifier
                        .widthIn(min = 200.dp)
                        .shadow(20.dp, shape, ambientColor = themed(0x14000000), spotColor = themed(0x33123D36))
                        .clip(shape)
                        .background(Brush.verticalGradient(listOf(MenuGlassTop, MenuGlassBottom)))
                        .border(1.5.dp, Brush.verticalGradient(listOf(GlassEdgeTop, GlassEdgeBottom)), shape)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun GlassMenuItem(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) BarSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, label, tint = BarIcon, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = BarIcon, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (selected) {
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(7.dp).clip(CircleShape).background(Teal))
        }
    }
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (nét 1.8, đầu tròn) — không cần thư viện icons-extended
// ═════════════════════════════════════════════════════════════
private fun strokeIcon(
    name: String,
    join: StrokeJoin = StrokeJoin.Round,
    block: PathBuilder.() -> Unit
): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = join,
            pathBuilder = block
        )
    }.build()

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private fun PathBuilder.heart() {
    moveTo(12f, 20.8f)
    curveTo(6.5f, 17f, 2.6f, 13.8f, 2.6f, 9.2f)
    curveTo(2.6f, 6.3f, 4.8f, 4f, 7.7f, 4f)
    curveTo(9.5f, 4f, 11.1f, 4.9f, 12f, 6.4f)
    curveTo(12.9f, 4.9f, 14.5f, 4f, 16.3f, 4f)
    curveTo(19.2f, 4f, 21.4f, 6.3f, 21.4f, 9.2f)
    curveTo(21.4f, 13.8f, 17.5f, 17f, 12f, 20.8f)
    close()
}

private fun PathBuilder.bubble() {
    moveTo(7.9f, 20f)
    arcTo(9f, 9f, 0f, true, false, 4f, 16.1f)
    lineTo(2f, 22f)
    close()
}

private fun PathBuilder.bookmark() {
    moveTo(6.5f, 3.5f)
    lineTo(17.5f, 3.5f)
    lineTo(17.5f, 20.5f)
    lineTo(12f, 16.2f)
    lineTo(6.5f, 20.5f)
    close()
}

private val IcHome = strokeIcon("home") {
    moveTo(4f, 10.5f); lineTo(12f, 4f); lineTo(20f, 10.5f); lineTo(20f, 18.5f)
    quadTo(20f, 20.5f, 18f, 20.5f); lineTo(6f, 20.5f); quadTo(4f, 20.5f, 4f, 18.5f); close()
    moveTo(9.5f, 20.5f); lineTo(9.5f, 15.5f); quadTo(9.5f, 14f, 11f, 14f)
    lineTo(13f, 14f); quadTo(14.5f, 14f, 14.5f, 15.5f); lineTo(14.5f, 20.5f)
}

private val IcVideo = strokeIcon("video") {
    moveTo(7.5f, 3.5f); lineTo(16.5f, 3.5f); quadTo(20.5f, 3.5f, 20.5f, 7.5f)
    lineTo(20.5f, 16.5f); quadTo(20.5f, 20.5f, 16.5f, 20.5f); lineTo(7.5f, 20.5f)
    quadTo(3.5f, 20.5f, 3.5f, 16.5f); lineTo(3.5f, 7.5f); quadTo(3.5f, 3.5f, 7.5f, 3.5f); close()
    moveTo(10f, 8.5f); lineTo(15.5f, 12f); lineTo(10f, 15.5f); close()
}

/** Cộng đồng: 3 người (1 người ở giữa, 2 người hai bên) */
private val IcCommunity = strokeIcon("community") {
    // người ở giữa
    circle(12f, 8f, 3.2f)
    moveTo(6f, 20.5f); quadTo(6f, 14f, 12f, 14f); quadTo(18f, 14f, 18f, 20.5f); close()
    // hai người hai bên
    circle(4.6f, 9.5f, 2.3f)
    moveTo(2f, 17.5f); quadTo(2f, 13.6f, 4.8f, 13.6f)
    circle(19.4f, 9.5f, 2.3f)
    moveTo(22f, 17.5f); quadTo(22f, 13.6f, 19.2f, 13.6f)
}

private val IcPlusCircle = strokeIcon("plusCircle") {
    circle(12f, 12f, 10.2f)
    moveTo(12f, 7.5f); lineTo(12f, 16.5f)
    moveTo(7.5f, 12f); lineTo(16.5f, 12f)
}

private val IcChat = strokeIcon("chat") {
    bubble()
    moveTo(8.5f, 10.5f); lineTo(15.5f, 10.5f)
    moveTo(8.5f, 14.2f); lineTo(12.5f, 14.2f)
}

private val IcComment = strokeIcon("comment") { bubble() }

private val IcSearch = strokeIcon("search") {
    circle(11f, 11f, 6.5f)
    moveTo(16f, 16f); lineTo(20.5f, 20.5f)
}

private val IcMenu = strokeIcon("menu") {
    moveTo(4.5f, 7f); lineTo(19.5f, 7f)
    moveTo(4.5f, 12f); lineTo(19.5f, 12f)
    moveTo(4.5f, 17f); lineTo(19.5f, 17f)
}

private val IcSend = strokeIcon("send") {
    moveTo(21.5f, 3f); lineTo(14f, 21f); lineTo(10.5f, 13.5f); lineTo(3f, 10f); close()
    moveTo(21.5f, 3f); lineTo(10.5f, 13.5f)
}

private val IcHeart = strokeIcon("heart") { heart() }

private val IcHeartFilled: ImageVector =
    ImageVector.Builder("heartFilled", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
        ) { heart() }
    }.build()

private val IcBookmark = strokeIcon("bookmark", StrokeJoin.Miter) { bookmark() }

private val IcBookmarkFilled: ImageVector =
    ImageVector.Builder("bookmarkFilled", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Miter
        ) { bookmark() }
    }.build()

private val IcMore: ImageVector =
    ImageVector.Builder("more", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            circle(5.5f, 12f, 1.7f)
            circle(12f, 12f, 1.7f)
            circle(18.5f, 12f, 1.7f)
        }
    }.build()

/** Hạt mầm = Thông báo */
private val IcSprout = strokeIcon("sprout") {
    moveTo(12f, 21f); lineTo(12f, 11.5f)
    moveTo(8f, 21f); lineTo(16f, 21f)
    // lá trái
    moveTo(12f, 14.5f)
    curveTo(11.6f, 10.6f, 8.2f, 8f, 3.5f, 8.2f)
    curveTo(3.4f, 12.3f, 6.4f, 14.8f, 12f, 14.5f)
    close()
    // lá phải
    moveTo(12f, 11.5f)
    curveTo(12.3f, 7f, 15.8f, 3.8f, 20.5f, 3.8f)
    curveTo(20.7f, 8.6f, 17.3f, 11.8f, 12f, 11.5f)
    close()
}

private val IcPost = strokeIcon("post") {
    moveTo(6f, 3.5f); lineTo(14f, 3.5f); lineTo(18.5f, 8f); lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close()
    moveTo(14f, 3.5f); lineTo(14f, 8f); lineTo(18.5f, 8f)
    moveTo(9f, 12f); lineTo(15.5f, 12f)
    moveTo(9f, 16f); lineTo(13f, 16f)
}

/** Hành trình = đường đi nối hai điểm */
private val IcJourney = strokeIcon("journey") {
    circle(6f, 18f, 2.2f)
    circle(18f, 6f, 2.2f)
    moveTo(8.2f, 18f); lineTo(14f, 18f)
    curveTo(17f, 18f, 17f, 12f, 14f, 12f); lineTo(10f, 12f)
    curveTo(7f, 12f, 7f, 6f, 10f, 6f); lineTo(15.8f, 6f)
}

private val IcPhoto = strokeIcon("photo") {
    moveTo(7f, 3.5f); lineTo(17f, 3.5f); quadTo(20.5f, 3.5f, 20.5f, 7f)
    lineTo(20.5f, 17f); quadTo(20.5f, 20.5f, 17f, 20.5f); lineTo(7f, 20.5f)
    quadTo(3.5f, 20.5f, 3.5f, 17f); lineTo(3.5f, 7f); quadTo(3.5f, 3.5f, 7f, 3.5f); close()
    circle(9f, 9f, 1.6f)
    moveTo(3.8f, 17f); lineTo(9f, 12.5f); lineTo(13f, 16f); lineTo(15.5f, 14f); lineTo(20.2f, 18f)
}

/** Đề xuất = ngôi sao lấp lánh */
private val IcSparkle = strokeIcon("sparkle") {
    moveTo(12f, 3f); quadTo(12.8f, 10.2f, 21f, 12f)
    quadTo(12.8f, 13.8f, 12f, 21f); quadTo(11.2f, 13.8f, 3f, 12f)
    quadTo(11.2f, 10.2f, 12f, 3f); close()
}

/** Đang theo dõi = nhóm người */
private val IcFollowing = strokeIcon("following") {
    circle(9f, 8.5f, 3.3f)
    moveTo(3f, 20f); quadTo(3f, 14f, 9f, 14f); quadTo(15f, 14f, 15f, 20f)
    moveTo(16.5f, 5.5f); quadTo(19.5f, 5.8f, 19.5f, 8.8f); quadTo(19.5f, 11.8f, 16.5f, 12.1f)
    moveTo(17f, 14.3f); quadTo(21f, 14.8f, 21f, 19.5f)
}

// ───────────── Màu dùng chung (JournetHome.kt đang gọi Bg, Dark, Teal) ─────────────
val Bg: Color get() = themed(0xFFFAFBF7)
val Dark: Color get() = themed(0xFF183E36)
val Teal: Color get() = themed(0xFF2BA89A)

// Avatar mẫu: để rỗng thì hiện chữ cái đầu "S". Có link ảnh thì dán vào đây.
const val AV_SOFIA = ""

// ───────────── Route ─────────────
object Route {
    const val HOME = "home"
    const val COMMUNITY = "community"
    const val CHAT = "chat"
    const val PROFILE = "profile"
    const val CREATE_POST = "create_post"
    const val NOTIFICATIONS = "notifications"
    const val SEARCH = "search"
    const val MENU = "menu"
}

// ───────────── Model bài viết ─────────────
data class Post(
    val id: Int,
    val author: String? = "",
    val avatar: String? = null,
    val location: String? = null,
    val time: String? = null,
    val text: String? = "",
    val images: List<String>? = emptyList(),
    val likes: Int = 0,
    val comments: Int = 0,
    val liked: Boolean = false,
    val saved: Boolean = false,
    val followed: Boolean = false, // true = tác giả đang được theo dõi
)

// ───────────── ViewModel ─────────────
class FeedViewModel : ViewModel() {

    private var allPosts by mutableStateOf(samplePosts())

    var error by mutableStateOf<String?>(null)
        private set

    var feed by mutableStateOf(HomeFeed.SUGGESTED)
        private set

    /** Danh sách hiển thị: Đề xuất = tất cả, Đang theo dõi = chỉ người đã follow */
    val posts: List<Post>
        get() = if (feed == HomeFeed.FOLLOWING) allPosts.filter { it.followed } else allPosts

    /** Bài đã bấm dấu trang — dùng cho Menu → Đã lưu (MenuModulesScreen.kt) */
    val savedPosts: List<Post>
        get() = allPosts.filter { it.saved }

    /** Bài đã thích */
    val likedPosts: List<Post>
        get() = allPosts.filter { it.liked }

    fun selectFeed(f: HomeFeed) { feed = f }

    fun like(p: Post) {
        allPosts = allPosts.map {
            if (it.id == p.id) it.copy(liked = !it.liked, likes = it.likes + if (it.liked) -1 else 1) else it
        }
    }

    fun save(p: Post) {
        allPosts = allPosts.map { if (it.id == p.id) it.copy(saved = !it.saved) else it }
    }

    /** Đồng bộ số bình luận từ cửa sổ bình luận (PostDetailViewModel / Python). */
    fun setComments(id: Int, n: Int) {
        if (allPosts.any { it.id == id && it.comments != n }) {
            allPosts = allPosts.map { if (it.id == id) it.copy(comments = n) else it }
        }
    }

    /** Đăng bài từ popup "Bạn đang nghĩ gì?" (PostComposerScreen.kt) — bài mới nằm đầu bảng tin. */
    fun addPost(text: String, imageUri: String?, author: String, avatar: String?) {
        val id = (allPosts.maxOfOrNull { it.id } ?: 0) + 1
        val post = Post(
            id = id, author = author, avatar = avatar, time = "Vừa xong",
            text = text, images = listOfNotNull(imageUri), followed = true
        )
        allPosts = listOf(post) + allPosts
    }
}

private fun samplePosts() = listOf(
    Post(
        id = 1, author = "Sofia", location = "Đà Lạt", time = "2h",
        text = "Sáng nay sương mù dày đặc, uống cà phê ngắm đồi thông.",
        images = listOf("https://picsum.photos/seed/dalat/900/700", "https://picsum.photos/seed/pine/900/700"),
        likes = 128, comments = 12, followed = true
    ),
    Post(
        id = 2, author = "Minh", time = "2h",
        text = "Hạ Long thật sự là một nơi tuyệt vời... 💙",
        images = listOf("https://picsum.photos/seed/halong/900/500"), // ← thay bằng ảnh Hạ Long của bạn
        likes = 2400, comments = 87
    ),
    Post(
        id = 3, author = "Lan", time = "1d",
        text = "Chuyến đi tuần sau còn ai đi cùng không?",
        likes = 15, comments = 3, followed = true
    ),
)
