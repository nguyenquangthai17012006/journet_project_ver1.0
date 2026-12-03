package com.journet.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage

// ═════════════════════════════════════════════════════════════
//  MÀN HÌNH HỒ SƠ — khớp ảnh thiết kế
//  Dùng lại Bg / Dark / Teal / JournetAvatar từ JournetHome.kt
// ═════════════════════════════════════════════════════════════

private enum class ProfileTab(val label: String, val icon: ImageVector) {
    PHOTOS("Photos", PfGrid),
    REPOSTS("Reposts", PfRepeat),
    STATUS("Status", PfChat),
}

@Composable
fun ProfileScreen(vm: ProfileViewModel, nav: NavController) {
    val p = vm.profile
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var tab by rememberSaveable { mutableStateOf(ProfileTab.PHOTOS) }
    val rows = remember(p.photos) { p.photos.chunked(3) }

    // Chừa đáy 120dp để lưới ảnh cuộn lên được phía trên thanh nav nổi
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        item {
            ProfileHeader(
                p = p,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate(ProfileRoutes.EDIT) },
                onShare = { shareProfile(context, p) },
                onCopyLink = { copyProfileLink(context, p) },
                onOpenX = { runCatching { uriHandler.openUri("https://x.com/${p.xHandle}") } },
                onOpenSite = { runCatching { uriHandler.openUri(p.website.toWebUrl()) } },
            )
        }
        item { ProfileTabs(selected = tab, onSelect = { tab = it }) }

        when (tab) {
            ProfileTab.PHOTOS -> items(rows.size) { i -> PhotoRow(rows[i], first = i == 0) }
            ProfileTab.REPOSTS -> item {
                ProfileEmptyState(PfRepeat, "No reposts yet", "Posts you repost will show up here.")
            }
            ProfileTab.STATUS -> item {
                ProfileEmptyState(PfChat, "No status yet", "Short updates you share will show up here.")
            }
        }
    }
}

// ───────────── Phần đầu: ảnh bìa, avatar, tên, bio, số liệu, nút, link ─────────────
@Composable
private fun ProfileHeader(
    p: ProfileUi,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenX: () -> Unit,
    onOpenSite: () -> Unit,
) {
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val coverHeight = 140.dp + statusTop
    var menu by remember { mutableStateOf(false) }
    val pill = RoundedCornerShape(50)

    Column(Modifier.fillMaxWidth()) {
        // ── Ảnh bìa (tràn lên dưới status bar) + mờ dần xuống nền ──
        Box(Modifier.fillMaxWidth().height(coverHeight)) {
            AsyncImage(
                model = p.cover,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().background(ProfilePlaceholder),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0f to Color.Transparent, 0.55f to Color.Transparent, 1f to Bg)
                )
            )
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 18.dp, top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ProfileRoundButton(PfChevronLeft, "Back", onBack)
                Box {
                    ProfileRoundButton(PfMore, "More", { menu = true })
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Share profile") }, onClick = { menu = false; onShare() })
                        DropdownMenuItem(text = { Text("Copy link") }, onClick = { menu = false; onCopyLink() })
                    }
                }
            }
            // Avatar: viền trắng, đáy lòi xuống dưới ảnh bìa 50dp
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp)
                    .offset(y = 50.dp)
                    .size(90.dp)
                    .shadow(8.dp, CircleShape, ambientColor = themed(0x14000000), spotColor = themed(0x33123D36))
                    .clip(CircleShape)
                    .border(3.dp, Surface, CircleShape)
            ) {
                JournetAvatar(p.avatar, p.name, 90.dp)
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(10.dp))
            // Chừa chỗ bên phải cho avatar (không đè lên tên dài)
            Text(
                "@${p.username}", color = ProfileMuted, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 104.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                p.name, color = Dark, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 104.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(p.bio, color = Dark, fontSize = 14.sp, lineHeight = 22.sp)

            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(43.dp)) {
                StatItem(formatProfileCount(p.followers), "Followers")
                StatItem(formatProfileCount(p.following), "Following")
            }

            Spacer(Modifier.height(31.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(42.dp).clip(pill).background(InkFill).clickable(onClick = onEdit),
                    Alignment.Center
                ) {
                    Text("Edit profile", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    Modifier.weight(1f).height(42.dp).clip(pill).background(ProfileShareBg).clickable(onClick = onShare),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(PfShare, null, tint = Dark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share profile", color = Dark, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            val hasX = p.xHandle.isNotBlank()
            val hasSite = p.website.isNotBlank()
            if (hasX || hasSite) {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasX) ProfileLink(PfX, p.xHandle, onOpenX)
                    if (hasX && hasSite) {
                        Text(
                            "·", color = ProfileMuted, fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    if (hasSite) {
                        ProfileLink(
                            PfLink,
                            p.website.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                            onOpenSite
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatItem(value: String, label: String) {
    Column {
        Text(value, color = Dark, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, color = ProfileMuted, fontSize = 12.sp)
    }
}

@Composable
private fun ProfileLink(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Dark, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Dark, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Nút tròn trắng (Quay lại / Thêm) — dùng chung với màn Edit profile */
@Composable
internal fun ProfileRoundButton(
    icon: ImageVector,
    desc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(40.dp)
            .shadow(6.dp, CircleShape, ambientColor = themed(0x14000000), spotColor = themed(0x26123D36))
            .clip(CircleShape).background(themed(0xF2FFFFFF)).clickable(onClick = onClick),
        Alignment.Center
    ) { Icon(icon, desc, tint = Dark, modifier = Modifier.size(22.dp)) }
}

// ───────────── Tab: Photos · Reposts · Status ─────────────
@Composable
private fun ProfileTabs(selected: ProfileTab, onSelect: (ProfileTab) -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 17.dp).height(48.dp)) {
        // Đường kẻ mảnh chạy suốt chiều ngang
        Box(
            Modifier.align(Alignment.BottomStart).padding(horizontal = 22.dp)
                .fillMaxWidth().height(1.dp).background(ProfileHairline)
        )
        Row(Modifier.fillMaxSize().padding(end = 37.dp)) {
            ProfileTab.values().forEach { t ->
                val isSel = t == selected
                Box(Modifier.weight(1f), Alignment.Center) {
                    Row(
                        Modifier
                            .height(48.dp)
                            .clickable { onSelect(t) }
                            .drawBehind {
                                // Gạch chân teal ở tab đang chọn
                                if (isSel) {
                                    val h = 2.dp.toPx()
                                    drawRect(Teal, Offset(0f, size.height - h), Size(size.width, h))
                                }
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            t.icon, t.label, modifier = Modifier.size(20.dp),
                            tint = if (isSel) Dark else ProfileMuted
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            t.label, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                            color = if (isSel) Dark else ProfileMuted
                        )
                    }
                }
            }
        }
    }
}

// ───────────── Lưới ảnh 3 cột, ô vuông bo 18dp ─────────────
@Composable
private fun PhotoRow(photos: List<Any>, first: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = if (first) 14.dp else 7.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        photos.forEach { model ->
            Box(
                Modifier.weight(1f).aspectRatio(1f)
                    .clip(RoundedCornerShape(18.dp)).background(ProfilePlaceholder)
            ) {
                AsyncImage(model, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        // Hàng cuối thiếu ô thì giữ chỗ để ô không bị kéo giãn
        repeat(3 - photos.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun ProfileEmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 72.dp, start = 22.dp, end = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = ProfileMuted, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = ProfileMuted, fontSize = 14.sp)
    }
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (không cần thư viện icons-extended)
// ═════════════════════════════════════════════════════════════
private fun pfStroke(name: String, width: Float = 1.8f, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

private fun PathBuilder.pfCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

private fun PathBuilder.pfBubble() {
    moveTo(7.9f, 20f)
    arcTo(9f, 9f, 0f, true, false, 4f, 16.1f)
    lineTo(2f, 22f)
    close()
}

internal val PfChevronLeft = pfStroke("chevronLeft", 2.2f) {
    moveTo(14.5f, 5.5f); lineTo(8f, 12f); lineTo(14.5f, 18.5f)
}

private val PfMore: ImageVector =
    ImageVector.Builder("moreDots", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            pfCircle(5.5f, 12f, 1.8f)
            pfCircle(12f, 12f, 1.8f)
            pfCircle(18.5f, 12f, 1.8f)
        }
    }.build()

/** Khay + mũi tên lên (Share profile) */
private val PfShare = pfStroke("share", 1.9f) {
    moveTo(12f, 15.5f); lineTo(12f, 4f)
    moveTo(7.5f, 8.2f); lineTo(12f, 3.7f); lineTo(16.5f, 8.2f)
    moveTo(4.5f, 14f); lineTo(4.5f, 18f); quadTo(4.5f, 20f, 6.5f, 20f)
    lineTo(17.5f, 20f); quadTo(19.5f, 20f, 19.5f, 18f); lineTo(19.5f, 14f)
}

/** Logo X (tô đặc, even-odd để khoét nét chéo) */
private val PfX: ImageVector =
    ImageVector.Builder("xLogo", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M18.901 1.153h3.68l-8.04 9.19L24 22.846h-7.406l-5.8-7.584-6.638 7.584H.474l8.6-9.83L0 1.154h7.594l5.243 6.932ZM17.61 20.644h2.039L6.486 3.24H4.298Z"
            ).toNodes(),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black)
        )
    }.build()

/** Hai mắt xích nối nhau (website) */
private val PfLink = pfStroke("link", 1.9f) {
    moveTo(10f, 8f); lineTo(7.5f, 8f); arcTo(4f, 4f, 0f, false, false, 7.5f, 16f); lineTo(10f, 16f)
    moveTo(14f, 8f); lineTo(16.5f, 8f); arcTo(4f, 4f, 0f, false, true, 16.5f, 16f); lineTo(14f, 16f)
    moveTo(8.5f, 12f); lineTo(15.5f, 12f)
}

/** Photos: khung vuông chia ô */
private val PfGrid = pfStroke("photosTab") {
    moveTo(7f, 3.5f); lineTo(17f, 3.5f); quadTo(20.5f, 3.5f, 20.5f, 7f)
    lineTo(20.5f, 17f); quadTo(20.5f, 20.5f, 17f, 20.5f); lineTo(7f, 20.5f)
    quadTo(3.5f, 20.5f, 3.5f, 17f); lineTo(3.5f, 7f); quadTo(3.5f, 3.5f, 7f, 3.5f); close()
    moveTo(9.5f, 3.5f); lineTo(9.5f, 20.5f)
    moveTo(9.5f, 11f); lineTo(20.5f, 11f)
}

/** Reposts: hai mũi tên vòng */
private val PfRepeat = pfStroke("repeat") {
    moveTo(17f, 3f); lineTo(20.5f, 6.5f); lineTo(17f, 10f)
    moveTo(3.5f, 11f); lineTo(3.5f, 10f); quadTo(3.5f, 6.5f, 7f, 6.5f); lineTo(20.5f, 6.5f)
    moveTo(7f, 21f); lineTo(3.5f, 17.5f); lineTo(7f, 14f)
    moveTo(20.5f, 13f); lineTo(20.5f, 14f); quadTo(20.5f, 17.5f, 17f, 17.5f); lineTo(3.5f, 17.5f)
}

/** Status: bong bóng chat tròn */
private val PfChat = pfStroke("statusTab") { pfBubble() }
