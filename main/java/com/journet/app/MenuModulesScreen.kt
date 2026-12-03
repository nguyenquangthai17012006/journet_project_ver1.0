package com.journet.app

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

// ═════════════════════════════════════════════════════════════
//  CÁC MODULE MỞ TỪ MENU — mỗi dòng trong menu dẫn tới 1 màn riêng:
//  Đã lưu · Hoạt động · Thời gian sử dụng · Cài đặt · Trợ giúp · Giới thiệu · Góp ý
//  Dữ liệu + logic: MenuViewModel → Python (menu_backend.py)
//  Đăng ký trong MainActivity:  menuModuleDestinations(nav, menuVm, feedVm)
// ═════════════════════════════════════════════════════════════

private val MmPad = 22.dp

fun NavGraphBuilder.menuModuleDestinations(nav: NavController, vm: MenuViewModel, feedVm: FeedViewModel) {
    composable(MenuRoutes.SAVED) { SavedScreen(vm, feedVm, nav) }
    composable(MenuRoutes.ACTIVITY) { ActivityScreen(vm, nav) }
    composable(MenuRoutes.SCREEN_TIME) { ScreenTimeScreen(vm, nav) }
    composable(MenuRoutes.SETTINGS) { SettingsScreen(vm, nav) }
    composable(MenuRoutes.HELP) { HelpScreen(vm, nav) }
    composable(MenuRoutes.ABOUT) { AboutScreen(vm, nav) }
    composable(MenuRoutes.FEEDBACK) { FeedbackScreen(vm, nav) }
}

// ───────────── Khung chung ─────────────
@Composable
private fun MmPage(title: String, nav: NavController, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 18.dp)) {
            ProfileRoundButton(PfChevronLeft, "Quay lại", { nav.popBackStack() }, Modifier.align(Alignment.CenterStart))
            Text(
                title, color = Dark, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        content()
    }
}

@Composable
private fun MmSearch(value: String, onChange: (String) -> Unit, hint: String) {
    val pill = RoundedCornerShape(50)
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = TextStyle(color = Dark, fontSize = 15.sp),
        cursorBrush = SolidColor(Teal),
        modifier = Modifier.padding(horizontal = MmPad, vertical = 6.dp).fillMaxWidth().height(42.dp)
            .clip(pill).background(ProfileField).border(1.dp, ProfileFieldBorder, pill)
            .padding(horizontal = 18.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint, color = ProfileMuted, fontSize = 15.sp)
                inner()
            }
        }
    )
}

@Composable
private fun MmChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (on) InkFill else ProfileField)
            .border(1.dp, if (on) InkFill else ProfileFieldBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp)
    ) { Text(label, color = if (on) Color.White else Dark, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun MmSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (on) 20.dp else 0.dp, label = "knob")
    Box(
        Modifier.width(48.dp).height(28.dp).clip(RoundedCornerShape(50))
            .background(if (on) Teal else themed(0xFFCBD3CC))
            .clickable { onChange(!on) }.padding(3.dp)
    ) {
        Box(Modifier.offset(x = x).size(22.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
private fun MmCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(ProfileField)
            .border(1.dp, ProfileFieldBorder, shape),
        content = content
    )
}

// ═════════════════════════════════════════════════════════════
//  1) ĐÃ LƯU — bài viết đã bấm dấu trang ở Home (FeedViewModel.savedPosts)
// ═════════════════════════════════════════════════════════════
@Composable
fun SavedScreen(vm: MenuViewModel, feedVm: FeedViewModel, nav: NavController) {
    var query by rememberSaveable { mutableStateOf("") }
    val saved = feedVm.savedPosts
    LaunchedEffect(saved, query) { vm.filterSaved(saved, query) }
    val shown = vm.savedIds.mapNotNull { id -> saved.firstOrNull { it.id == id } }

    MmPage("Đã lưu", nav) {
        MmSearch(query, { query = it }, "Tìm trong bài đã lưu")
        if (shown.isEmpty()) {
            MmEmpty(vm.savedEmpty.ifBlank { "Chưa có bài viết nào được lưu" })
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 40.dp)) {
                items(shown, key = { it.id }) { p ->
                    JournetPostCard(
                        post = p.toUi(),
                        onLike = { feedVm.like(p) },
                        onSave = { feedVm.save(p) },            // bấm lại dấu trang = bỏ lưu
                        onAuthor = { nav.navigate(Route.PROFILE) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.MmEmpty(text: String) {
    Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
        Text(text, color = ProfileMuted, fontSize = 15.sp)
    }
}

// ═════════════════════════════════════════════════════════════
//  2) HOẠT ĐỘNG CỦA BẠN
// ═════════════════════════════════════════════════════════════
@Composable
fun ActivityScreen(vm: MenuViewModel, nav: NavController) {
    LaunchedEffect(Unit) { vm.loadActivity() }
    MmPage("Hoạt động của bạn", nav) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = MmPad, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            vm.activityTabs.forEach { t -> MmChip(t.label, vm.activityTab == t.key) { vm.loadActivity(t.key) } }
        }
        if (vm.activity.isEmpty()) {
            MmEmpty("Chưa có hoạt động nào")
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 40.dp)) {
                vm.activity.forEach { sec ->
                    item(key = "h_" + sec.title) {
                        Text(
                            sec.title, color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = MmPad, top = 16.dp, bottom = 6.dp)
                        )
                    }
                    items(sec.items, key = { "a_" + it.id }) { a ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = MmPad, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(ProfileShareBg), Alignment.Center) {
                                Text(activityEmoji(a.type), fontSize = 18.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(a.text, color = Dark, fontSize = 14.5.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(10.dp))
                            Text(a.time, color = ProfileMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun activityEmoji(type: String) = when (type) {
    "like" -> "❤️"
    "comment" -> "💬"
    "follow" -> "👤"
    "post" -> "📝"
    "join" -> "👥"
    else -> "•"
}

// ═════════════════════════════════════════════════════════════
//  3) QUẢN LÝ THỜI GIAN SỬ DỤNG ỨNG DỤNG
// ═════════════════════════════════════════════════════════════
@Composable
fun ScreenTimeScreen(vm: MenuViewModel, nav: NavController) {
    LaunchedEffect(Unit) { vm.loadScreenTime() }
    val st = vm.screenTime
    MmPage("Thời gian sử dụng", nav) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = MmPad)) {
            Spacer(Modifier.height(8.dp))
            MmCard {
                Column(Modifier.padding(18.dp)) {
                    Text("Hôm nay", color = ProfileMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(st.today, color = Dark, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Trung bình 7 ngày: ${st.average}", color = ProfileMuted, fontSize = 13.sp)
                    if (st.note.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(st.note, color = ProfileError, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(18.dp))
                    val maxMin = maxOf(30f, st.days.maxOfOrNull { it.minutes } ?: 0f)
                    Row(
                        Modifier.fillMaxWidth().height(120.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        st.days.forEach { d ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.width(22.dp).height((90 * (d.minutes / maxMin)).coerceAtLeast(4f).dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (d.today) Teal else themed(0xFFD3DDD6))
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    d.label, fontSize = 12.sp,
                                    color = if (d.today) Dark else ProfileMuted,
                                    fontWeight = if (d.today) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("Giới hạn mỗi ngày", color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(st.limitLabel, color = ProfileMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                st.limitOptions.forEach { m ->
                    MmChip(if (m == 0) "Tắt" else if (m < 60) "$m phút" else "${m / 60} giờ", st.limitMin == m) { vm.setLimit(m) }
                }
            }

            Spacer(Modifier.height(18.dp))
            MmCard {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Nhắc nhở nghỉ ngơi", color = Dark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Báo khi bạn dùng quá giới hạn", color = ProfileMuted, fontSize = 12.5.sp)
                    }
                    MmSwitch(st.reminder) { vm.setReminder(it) }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

// ═════════════════════════════════════════════════════════════
//  4) CÀI ĐẶT & QUYỀN RIÊNG TƯ
// ═════════════════════════════════════════════════════════════
@Composable
fun SettingsScreen(vm: MenuViewModel, nav: NavController) {
    LaunchedEffect(Unit) { vm.loadSettings() }
    MmPage("Cài đặt & quyền riêng tư", nav) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = MmPad)) {
            vm.settings.forEach { g ->
                Text(
                    g.title, color = ProfileMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
                )
                MmCard {
                    g.rows.forEachIndexed { i, r ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(r.title, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                if (r.subtitle.isNotBlank()) Text(r.subtitle, color = ProfileMuted, fontSize = 12.5.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            MmSwitch(r.on) { vm.setSetting(r.key, it) }
                        }
                        if (i < g.rows.lastIndex) Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(ProfileHairline))
                    }
                }
            }
            Text(
                "Ngôn ngữ", color = ProfileMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp)
            )
            MmCard {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text("Ngôn ngữ ứng dụng", color = Dark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(vm.language, color = ProfileMuted, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

// ═════════════════════════════════════════════════════════════
//  5) TRỢ GIÚP & HỖ TRỢ
// ═════════════════════════════════════════════════════════════
@Composable
fun HelpScreen(vm: MenuViewModel, nav: NavController) {
    var query by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf(-1) }
    LaunchedEffect(query) { vm.loadHelp(query) }
    MmPage("Trợ giúp & hỗ trợ", nav) {
        MmSearch(query, { query = it; open = -1 }, "Tìm câu hỏi thường gặp")
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = MmPad, end = MmPad, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (vm.faq.isEmpty()) item { Text(vm.helpEmpty, color = ProfileMuted, fontSize = 15.sp, modifier = Modifier.padding(top = 24.dp)) }
            items(vm.faq.size) { i ->
                val f = vm.faq[i]
                MmCard(Modifier.clickable { open = if (open == i) -1 else i }) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(f.q, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        AnimatedVisibility(open == i) {
                            Text(f.a, color = ProfileMuted, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                Text(vm.helpContact, color = ProfileMuted, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(InkFill)
                        .clickable { nav.navigate(MenuRoutes.FEEDBACK) }
                        .padding(horizontal = 22.dp, vertical = 11.dp)
                ) { Text("Gửi góp ý", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════
//  6) GIỚI THIỆU VỀ JOURNET
// ═════════════════════════════════════════════════════════════
@Composable
fun AboutScreen(vm: MenuViewModel, nav: NavController) {
    LaunchedEffect(Unit) { vm.loadAbout() }
    val a = vm.about
    val context = LocalContext.current
    MmPage("Giới thiệu về Journet", nav) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = MmPad),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("journet", color = Dark, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                Box(Modifier.padding(start = 6.dp, bottom = 10.dp).size(9.dp).clip(CircleShape).background(Teal))
            }
            Text(a.tagline, color = ProfileMuted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(20.dp))
            Text(a.description, color = Dark, fontSize = 15.sp, lineHeight = 22.sp)
            Spacer(Modifier.height(22.dp))
            MmCard {
                a.rows.forEachIndexed { i, (k, v) ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp)) {
                        Text(k, color = ProfileMuted, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text(v, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (i < a.rows.lastIndex) Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(ProfileHairline))
                }
            }
            Spacer(Modifier.height(14.dp))
            MmCard {
                a.links.forEachIndexed { i, l ->
                    Text(
                        l, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth()
                            .clickable { Toast.makeText(context, "Sắp có", Toast.LENGTH_SHORT).show() }
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                    if (i < a.links.lastIndex) Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(ProfileHairline))
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

// ═════════════════════════════════════════════════════════════
//  7) GÓP Ý
// ═════════════════════════════════════════════════════════════
@Composable
fun FeedbackScreen(vm: MenuViewModel, nav: NavController) {
    LaunchedEffect(Unit) { vm.loadFeedbackForm() }
    var topic by rememberSaveable { mutableStateOf("IDEA") }
    var text by rememberSaveable { mutableStateOf("") }
    val shape = RoundedCornerShape(18.dp)
    val msg = vm.feedbackMsg
    LaunchedEffect(msg) { if (vm.feedbackOk) text = "" }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().imePadding()) {
        Box(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 18.dp)) {
            ProfileRoundButton(PfChevronLeft, "Quay lại", { nav.popBackStack() }, Modifier.align(Alignment.CenterStart))
            Text("Góp ý", color = Dark, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = MmPad)) {
            Spacer(Modifier.height(8.dp))
            Text("Bạn muốn góp ý về điều gì?", color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                vm.topics.forEach { t -> MmChip(t.label, topic == t.key) { topic = t.key } }
            }
            Spacer(Modifier.height(16.dp))
            BasicTextField(
                value = text, onValueChange = { if (it.length <= 500) { text = it; vm.clearFeedbackMsg() } },
                textStyle = TextStyle(color = Dark, fontSize = 15.sp, lineHeight = 22.sp),
                cursorBrush = SolidColor(Teal),
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp)
                    .clip(shape).background(ProfileField).border(1.dp, ProfileFieldBorder, shape)
                    .padding(16.dp),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) Text("Mô tả chi tiết để chúng tôi cải thiện Journet…", color = ProfileMuted, fontSize = 15.sp)
                        inner()
                    }
                }
            )
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, end = 4.dp), horizontalArrangement = Arrangement.End) {
                Text("${text.length}/500", color = ProfileMuted, fontSize = 12.sp)
            }
            if (msg != null) {
                Text(
                    msg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    color = if (vm.feedbackOk) Teal else ProfileError,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(50))
                    .background(InkFill.copy(alpha = if (text.isNotBlank()) 1f else 0.35f))
                    .clickable(enabled = text.isNotBlank()) { vm.sendFeedback(topic, text) },
                Alignment.Center
            ) { Text("Gửi góp ý", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}
