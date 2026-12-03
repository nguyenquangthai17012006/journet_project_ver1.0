package com.journet.app

import android.os.Build
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.dialog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ═════════════════════════════════════════════════════════════
//  MÀN MENU (nút 3 gạch ở Home → nav.navigate(Route.MENU))
//  Cửa sổ kính bật xuống từ trên, cao 2/3 màn hình; nền Home vẫn thấy mờ phía sau.
//  Đăng ký trong MainActivity:  menuDestination(nav, menuVm, profileVm)
// ═════════════════════════════════════════════════════════════

// Màu riêng của menu (đều qua themed() nên tự đổi theo chế độ sáng / tối)
private val MnInk: Color get() = themed(0xFF1B2250)
private val MnSub: Color get() = themed(0xFF5A6390)
private val MnCard: Color get() = themed(0x59FFFFFF)
private val MnDivider: Color get() = themedPair(0x221B2250, 0x22FFFFFF)
private val MnEdgeTop: Color get() = themedPair(0xE6FFFFFF, 0x40FFFFFF)
private val MnEdgeBottom: Color get() = themedPair(0x80FFFFFF, 0x14FFFFFF)

fun NavGraphBuilder.menuDestination(nav: NavController, vm: MenuViewModel, profileVm: ProfileViewModel) {
    dialog(
        Route.MENU,
        dialogProperties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        )
    ) {
        val context = LocalContext.current
        // Kính mờ thật: làm mờ chính màn Home phía sau cửa sổ (Android 12+), giảm lớp tối
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.setDimAmount(0.10f)
            if (Build.VERSION.SDK_INT >= 31) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = 40 }
            }
        }
        MenuSheet(
            vm = vm,
            profile = profileVm.profile,
            onDismiss = { nav.popBackStack() },
            onOpen = { route ->
                nav.navigate(route) {
                    popUpTo(Route.MENU) { inclusive = true }
                    launchSingleTop = true
                }
            },
            onLogout = {
                vm.logout {
                    Toast.makeText(context, "Đã đăng xuất", Toast.LENGTH_SHORT).show()
                    nav.navigate(Route.HOME) { popUpTo(Route.HOME) { inclusive = false }; launchSingleTop = true }
                }
            },
        )
    }
}

@Composable
private fun MenuSheet(
    vm: MenuViewModel,
    profile: ProfileUi,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    onLogout: () -> Unit,
) {
    val dark = JournetTheme.dark
    val icons = remember(dark) { menuIcons() }
    val screenH = LocalConfiguration.current.screenHeightDp
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    var confirmLogout by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(34.dp)
    val noRipple = remember { MutableInteractionSource() }

    // Chạm ra ngoài cửa sổ = đóng menu
    Box(Modifier.fillMaxSize().clickable(noRipple, null, onClick = onDismiss)) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.9f, transformOrigin = TransformOrigin(0.5f, 0f)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .height((screenH * 2 / 3).dp)                       // chiếm 2/3 chiều cao màn hình
                    .shadow(24.dp, shape, ambientColor = Color(0x1A000000), spotColor = Color(0x403A4FA8))
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(themed(0x8CF2F0FD), themed(0x80E4E8FA), themed(0x8CEDE6F8))
                        )
                    )
                    .drawBehind {
                        // đốm màu mềm (hồng / xanh) tạo cảm giác kính mờ như ảnh thiết kế
                        drawCircle(
                            Brush.radialGradient(
                                listOf(themed(0x59F6C6DD), Color.Transparent),
                                center = Offset(size.width * 0.95f, size.height * 0.95f), radius = size.width * 0.7f
                            ),
                            radius = size.width * 0.7f, center = Offset(size.width * 0.95f, size.height * 0.95f)
                        )
                        drawCircle(
                            Brush.radialGradient(
                                listOf(themed(0x59B9C7FF), Color.Transparent),
                                center = Offset(size.width * 0.05f, size.height * 0.05f), radius = size.width * 0.6f
                            ),
                            radius = size.width * 0.6f, center = Offset(size.width * 0.05f, size.height * 0.05f)
                        )
                    }
                    .border(1.5.dp, Brush.verticalGradient(listOf(MnEdgeTop, MnEdgeBottom)), shape)
                    .clickable(noRipple, null) { /* nuốt chạm để không đóng menu */ }
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                // ── Hàng đầu: avatar + tên + công tắc sáng/tối (cố định, không cuộn) ──
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { onOpen(Route.PROFILE) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            JournetAvatar(profile.avatar, profile.name, 56.dp)
                            Box(
                                Modifier.align(Alignment.BottomEnd).size(15.dp)
                                    .clip(CircleShape).background(Color(0xFF34C759))
                                    .border(2.dp, Surface, CircleShape)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    profile.name, color = MnInk, fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 1
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(icons.chevronDown, null, tint = MnInk, modifier = Modifier.size(16.dp))
                            }
                            Text(vm.profileLabel, color = MnSub, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    ThemeToggle(dark = dark, icons = icons, onChange = { vm.setDark(it) })
                }

                Spacer(Modifier.height(14.dp))

                // ── Danh sách cuộn (phòng khi máy thấp hơn nội dung) ──
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    vm.sections.forEachIndexed { index, items ->
                        MenuCard {
                            items.forEachIndexed { i, item ->
                                MenuRow(item, icons, showDivider = i < items.lastIndex) {
                                    MenuRoutes.routeFor(item.key)?.let(onOpen)
                                }
                            }
                        }
                        if (index < vm.sections.lastIndex) Spacer(Modifier.height(12.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    LogoutButton(vm.logoutLabel, icons) { confirmLogout = true }
                }
            }
        }
    }

    if (confirmLogout) {
        LogoutConfirm(
            onCancel = { confirmLogout = false },
            onConfirm = { confirmLogout = false; onLogout() }
        )
    }
}

// ───────────── Thành phần ─────────────

/** Viên thuốc 2 nút: mặt trời (sáng) · mặt trăng (tối). Bấm → đổi màu toàn app. */
@Composable
private fun ThemeToggle(dark: Boolean, icons: MenuIcons, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(themed(0x4DFFFFFF)).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToggleHalf(icons.sun, selected = !dark, tint = if (!dark) Color(0xFFF59E0B) else MnSub) { onChange(false) }
        ToggleHalf(icons.moon, selected = dark, tint = if (dark) Color(0xFFBFC8FF) else MnSub) { onChange(true) }
    }
}

@Composable
private fun ToggleHalf(icon: ImageVector, selected: Boolean, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.width(44.dp).height(34.dp).clip(RoundedCornerShape(50))
            .then(if (selected) Modifier.background(Surface) else Modifier)
            .clickable(onClick = onClick),
        Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
}

@Composable
private fun MenuCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = Color(0x143A4FA8), spotColor = Color(0x223A4FA8))
            .clip(shape).background(MnCard)
            .border(1.dp, Brush.verticalGradient(listOf(MnEdgeTop, MnEdgeBottom)), shape)
    ) { content() }
}

@Composable
private fun MenuRow(item: MenuItemUi, icons: MenuIcons, showDivider: Boolean, onClick: () -> Unit) {
    val big = item.subtitle.isNotBlank()
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = if (big) 10.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icons.byName(item.icon), null, tint = Color.Unspecified, modifier = Modifier.size(if (big) 38.dp else 30.dp))
            Spacer(Modifier.width(if (big) 14.dp else 16.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, color = MnInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
                if (big) Text(item.subtitle, color = MnSub, fontSize = 11.5.sp, lineHeight = 15.sp)
            }
            Icon(icons.chevronRight, null, tint = MnInk, modifier = Modifier.size(18.dp))
        }
        if (showDivider) {
            Box(
                Modifier.padding(start = if (big) 66.dp else 60.dp, end = 14.dp)
                    .fillMaxWidth().height(1.dp).background(MnDivider)
            )
        }
    }
}

@Composable
private fun LogoutButton(label: String, icons: MenuIcons, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(shape)
            .background(themedPair(0x80F8C3CB, 0x80522027))
            .border(1.dp, themedPair(0x99FFFFFF, 0x22FFFFFF), shape)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icons.logout, null, tint = Color.Unspecified, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = themedPair(0xFFE5484D, 0xFFFF8A90), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LogoutConfirm(onCancel: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onCancel) {
        val shape = RoundedCornerShape(26.dp)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Bg)
                .border(1.dp, ProfileHairline, shape).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Đăng xuất khỏi Journet?", color = Dark, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Bạn có thể đăng nhập lại bất cứ lúc nào.", color = ProfileMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(50)).background(ProfileField)
                        .clickable(onClick = onCancel), Alignment.Center
                ) { Text("Hủy", color = Dark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(50)).background(ProfileError)
                        .clickable(onClick = onConfirm), Alignment.Center
                ) { Text("Đăng xuất", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════
//  ICON TỰ VẼ (vector, nhiều màu) — không cần thư viện icons-extended
// ═════════════════════════════════════════════════════════════
internal class MenuIcons(
    val community: ImageVector, val saved: ImageVector, val activity: ImageVector,
    val screentime: ImageVector, val settings: ImageVector, val help: ImageVector,
    val about: ImageVector, val feedback: ImageVector, val logout: ImageVector,
    val chevronRight: ImageVector, val chevronDown: ImageVector, val sun: ImageVector, val moon: ImageVector,
) {
    fun byName(n: String): ImageVector = when (n) {
        "community" -> community
        "saved" -> saved
        "activity" -> activity
        "screentime" -> screentime
        "settings" -> settings
        "help" -> help
        "about" -> about
        "feedback" -> feedback
        else -> about
    }
}

private fun mnIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

private fun ImageVector.Builder.fillPath(color: Color, evenOdd: Boolean = false, b: PathBuilder.() -> Unit) =
    path(
        fill = SolidColor(color),
        pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
        pathBuilder = b
    )

private fun ImageVector.Builder.strokePath(color: Color, width: Float = 1.9f, b: PathBuilder.() -> Unit) =
    path(
        fill = null, stroke = SolidColor(color), strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = b
    )

private fun PathBuilder.mnCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcTo(r, r, 0f, false, true, cx + r, cy)
    arcTo(r, r, 0f, false, true, cx - r, cy)
    close()
}

/** Bánh răng: [teeth] răng, bán kính ngoài [ro], bán kính trong [ri]. */
private fun PathBuilder.mnGear(cx: Float, cy: Float, ro: Float, ri: Float, teeth: Int) {
    val step = 2 * PI / teeth
    var first = true
    for (i in 0 until teeth) {
        val a = i * step
        val pts = listOf(
            a - step * 0.30 to ri, a - step * 0.18 to ro, a + step * 0.18 to ro, a + step * 0.30 to ri
        )
        for ((ang, r) in pts) {
            val x = (cx + r * cos(ang)).toFloat()
            val y = (cy + r * sin(ang)).toFloat()
            if (first) { moveTo(x, y); first = false } else lineTo(x, y)
        }
    }
    close()
}

private fun menuIcons(): MenuIcons {
    val blue = Color(0xFF3B6FE0)
    val purple = Color(0xFF7B5CF5)
    val orange = Color(0xFFF5A524)
    val brown = Color(0xFFB45309)
    val navy = themedPair(0xFF3B4A6B, 0xFFC4CCE8)
    val onNavy = themedPair(0xFFFFFFFF, 0xFF1B2250)
    val red = themedPair(0xFFE5484D, 0xFFFF8A90)
    val ink = Color.Black   // được tô lại bằng tint

    return MenuIcons(
        community = mnIcon("mnCommunity") {
            fillPath(blue) {
                mnCircle(12f, 7.6f, 3.3f)
                moveTo(5.8f, 20.5f); quadTo(5.8f, 13.6f, 12f, 13.6f); quadTo(18.2f, 13.6f, 18.2f, 20.5f); close()
                mnCircle(4.6f, 9.4f, 2.3f)
                moveTo(1.4f, 18.5f); quadTo(1.4f, 14f, 4.6f, 14f); quadTo(5.5f, 14f, 6.2f, 14.4f)
                quadTo(4.6f, 15.8f, 4.4f, 18.5f); close()
                mnCircle(19.4f, 9.4f, 2.3f)
                moveTo(22.6f, 18.5f); quadTo(22.6f, 14f, 19.4f, 14f); quadTo(18.5f, 14f, 17.8f, 14.4f)
                quadTo(19.4f, 15.8f, 19.6f, 18.5f); close()
            }
        },
        saved = mnIcon("mnSaved") {
            fillPath(purple) {
                moveTo(7f, 2.8f); lineTo(17f, 2.8f); quadTo(19.2f, 2.8f, 19.2f, 5f)
                lineTo(19.2f, 21.2f); lineTo(12f, 16.6f); lineTo(4.8f, 21.2f); lineTo(4.8f, 5f)
                quadTo(4.8f, 2.8f, 7f, 2.8f); close()
            }
            fillPath(Color.White) {
                moveTo(8.4f, 7f); lineTo(15.6f, 7f); lineTo(15.6f, 8.7f); lineTo(8.4f, 8.7f); close()
                moveTo(8.4f, 10.6f); lineTo(13f, 10.6f); lineTo(13f, 12.3f); lineTo(8.4f, 12.3f); close()
            }
        },
        activity = mnIcon("mnActivity") {
            fillPath(blue) { mnCircle(12f, 12f, 10.4f) }
            strokePath(Color.White, 2f) {
                moveTo(12f, 6.5f); lineTo(12f, 12f); lineTo(15.8f, 14.2f)
            }
        },
        screentime = mnIcon("mnScreenTime") {
            fillPath(orange) {
                moveTo(7f, 3f); lineTo(17f, 3f); lineTo(17f, 6f)
                quadTo(17f, 9.2f, 14f, 12f); quadTo(17f, 14.8f, 17f, 18f); lineTo(17f, 21f)
                lineTo(7f, 21f); lineTo(7f, 18f); quadTo(7f, 14.8f, 10f, 12f)
                quadTo(7f, 9.2f, 7f, 6f); close()
            }
            fillPath(brown) {
                moveTo(5.2f, 1.9f); lineTo(18.8f, 1.9f); lineTo(18.8f, 3.6f); lineTo(5.2f, 3.6f); close()
                moveTo(5.2f, 20.4f); lineTo(18.8f, 20.4f); lineTo(18.8f, 22.1f); lineTo(5.2f, 22.1f); close()
            }
        },
        settings = mnIcon("mnSettings") {
            fillPath(navy, evenOdd = true) {
                mnGear(12f, 12f, 10.4f, 7.7f, 8)
                mnCircle(12f, 12f, 3.3f)
            }
        },
        help = mnIcon("mnHelp") {
            fillPath(navy) { mnCircle(12f, 12f, 10.4f) }
            strokePath(onNavy, 2.1f) {
                moveTo(9.2f, 9.4f); quadTo(9.2f, 6.8f, 12f, 6.8f); quadTo(14.9f, 6.8f, 14.9f, 9.3f)
                quadTo(14.9f, 11f, 12f, 12.2f); lineTo(12f, 13.4f)
            }
            fillPath(onNavy) { mnCircle(12f, 16.6f, 1.2f) }
        },
        about = mnIcon("mnAbout") {
            fillPath(navy) { mnCircle(12f, 12f, 10.4f) }
            fillPath(onNavy) {
                mnCircle(12f, 7.7f, 1.3f)
                moveTo(10.9f, 10.6f); lineTo(13.1f, 10.6f); lineTo(13.1f, 17.2f); lineTo(10.9f, 17.2f); close()
            }
        },
        feedback = mnIcon("mnFeedback") {
            fillPath(navy) {
                moveTo(5.5f, 2.8f); lineTo(18.5f, 2.8f); quadTo(21.2f, 2.8f, 21.2f, 5.5f)
                lineTo(21.2f, 14.5f); quadTo(21.2f, 17.2f, 18.5f, 17.2f); lineTo(10.5f, 17.2f)
                lineTo(5.5f, 21.4f); lineTo(5.5f, 17.2f); quadTo(2.8f, 17.2f, 2.8f, 14.5f)
                lineTo(2.8f, 5.5f); quadTo(2.8f, 2.8f, 5.5f, 2.8f); close()
            }
            fillPath(onNavy) {
                moveTo(10.9f, 6f); lineTo(13.1f, 6f); lineTo(13f, 11.4f); lineTo(11f, 11.4f); close()
                mnCircle(12f, 13.9f, 1.15f)
            }
        },
        logout = mnIcon("mnLogout") {
            strokePath(red, 2f) {
                moveTo(10f, 4f); lineTo(5.5f, 4f); quadTo(4f, 4f, 4f, 5.5f); lineTo(4f, 18.5f)
                quadTo(4f, 20f, 5.5f, 20f); lineTo(10f, 20f)
                moveTo(9f, 12f); lineTo(20f, 12f)
                moveTo(16f, 8f); lineTo(20f, 12f); lineTo(16f, 16f)
            }
        },
        chevronRight = mnIcon("mnChevR") {
            strokePath(ink, 2.2f) { moveTo(9f, 5.5f); lineTo(15.5f, 12f); lineTo(9f, 18.5f) }
        },
        chevronDown = mnIcon("mnChevD") {
            strokePath(ink, 2.4f) { moveTo(5.5f, 9f); lineTo(12f, 15.5f); lineTo(18.5f, 9f) }
        },
        sun = mnIcon("mnSun") {
            strokePath(ink, 1.9f) {
                mnCircle(12f, 12f, 4.2f)
                for (i in 0 until 8) {
                    val a = i * PI / 4
                    moveTo((12 + 6.8 * cos(a)).toFloat(), (12 + 6.8 * sin(a)).toFloat())
                    lineTo((12 + 9.2 * cos(a)).toFloat(), (12 + 9.2 * sin(a)).toFloat())
                }
            }
        },
        moon = mnIcon("mnMoon") {
            fillPath(ink) {
                moveTo(20.5f, 14.6f)
                arcTo(8.8f, 8.8f, 0f, true, true, 9.4f, 3.5f)
                arcTo(6.9f, 6.9f, 0f, false, false, 20.5f, 14.6f)
                close()
            }
        },
    )
}
