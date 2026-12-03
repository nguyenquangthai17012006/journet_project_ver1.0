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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import coil.compose.AsyncImage

// ═════════════════════════════════════════════════════════════
//  GIAO DIỆN NHÓM
//   • GroupScreen          : trang 1 nhóm (ảnh bìa, tham gia/rời, tab Posts · About · Members)
//   • CommunityGroupsScreen: danh sách mọi nhóm (nút "See all" + kính lúp ở Community)
//  Dữ liệu + logic: CommunityModel.kt → community_backend.py
//  Đăng ký route: gọi communityDestinations(nav, communityVm, profileVm) trong NavHost (MainActivity).
// ═════════════════════════════════════════════════════════════

/** Thêm 2 màn nhóm vào NavHost: 1 dòng trong MainActivity. */
fun NavGraphBuilder.communityDestinations(
    nav: NavController,
    vm: CommunityViewModel,
    profileVm: ProfileViewModel,
) {
    composable(CommunityRoutes.GROUPS) { CommunityGroupsScreen(vm, nav) }
    composable(CommunityRoutes.GROUP_PATTERN, arguments = CommunityRoutes.GROUP_ARGS) { entry ->
        GroupScreen(
            groupId = entry.arguments?.getInt(CommunityRoutes.ARG_ID) ?: -1,
            vm = vm, profileVm = profileVm, nav = nav,
        )
    }
}

// ───────────── Trang 1 nhóm ─────────────
@Composable
fun GroupScreen(groupId: Int, vm: CommunityViewModel, profileVm: ProfileViewModel, nav: NavController) {
    val context = LocalContext.current
    LaunchedEffect(groupId) { vm.openGroup(context.applicationContext, groupId) }
    // Rời trang nhóm → báo cho Community tải lại (số "new posts" về 0)
    DisposableEffect(Unit) { onDispose { vm.closeGroup() } }

    val me = profileVm.profile
    val d = vm.detail?.takeIf { it.group.id == groupId }
    var tab by rememberSaveable { mutableStateOf(0) }
    var composeOpen by rememberSaveable { mutableStateOf(false) }
    var autoPick by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(CmSurface)) {
        if (d == null) {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)) {
                ProfileRoundButton(PfChevronLeft, "Quay lại", { nav.popBackStack() })
                Spacer(Modifier.height(24.dp))
                Text(
                    vm.error ?: "Đang tải nhóm...",
                    color = if (vm.error != null) Color.Red else CmMuted, fontSize = 14.sp
                )
            }
        } else {
            val g = d.group
            LazyColumn(
                Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                // ── Ảnh bìa + thông tin nhóm ──
                item {
                    Box(Modifier.fillMaxWidth()) {
                        // Ảnh bìa + nút Quay lại / Chia sẻ
                        Box(Modifier.fillMaxWidth().height(220.dp)) {
                            AsyncImage(
                                model = g.cover.ifBlank { null }, contentDescription = null,
                                modifier = Modifier.fillMaxSize().background(CmPlaceholder),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                Modifier.fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(themed(0x59000000), Color.Transparent)))
                            )
                            Row(
                                Modifier.fillMaxWidth().statusBarsPadding()
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProfileRoundButton(PfChevronLeft, "Quay lại", { nav.popBackStack() })
                                Spacer(Modifier.weight(1f))
                                ProfileRoundButton(CmIcShare, "Chia sẻ", { cmShareGroup(context, g) })
                            }
                        }

                        // Khối thông tin (đè lên mép dưới ảnh bìa, bo góc trên)
                        Column(
                            Modifier.fillMaxWidth().padding(top = 190.dp)
                                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                                .background(CmSurface)
                                .padding(horizontal = CmPad)
                        ) {
                            Spacer(Modifier.height(46.dp))
                            Text(
                                g.name, color = Dark, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("${g.members} · ${g.categoryLabel}", color = CmMuted, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            Text(g.description, color = Dark, fontSize = 14.sp, lineHeight = 21.sp)
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GroupButton(
                                    label = if (g.joined) "Đã tham gia" else "Tham gia",
                                    filled = !g.joined,
                                    modifier = Modifier.weight(1f),
                                ) { vm.toggleJoin(g.id) }
                                if (g.joined) {
                                    GroupButton("Đăng bài", filled = true, modifier = Modifier.weight(1f)) {
                                        autoPick = false
                                        composeOpen = true
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                        }

                        // Ảnh đại diện nhóm (đè lên đường giao giữa bìa và khối thông tin)
                        val avatarShape = RoundedCornerShape(20.dp)
                        AsyncImage(
                            model = g.avatar.ifBlank { null }, contentDescription = null,
                            modifier = Modifier.padding(start = CmPad, top = 154.dp).size(76.dp)
                                .clip(avatarShape).background(CmPlaceholder).border(3.dp, CmSurface, avatarShape),
                            contentScale = ContentScale.Crop
                        )

                        // Số bài mới (trước khi đánh dấu đã xem)
                        if (g.joined && g.newPosts > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(top = 200.dp, end = CmPad)
                                    .clip(CircleShape).background(Teal.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(g.newLabel, color = Teal, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // ── Tab: Posts · About · Members ──
                item {
                    GroupTabs(tab, listOf("Bài viết", "Giới thiệu", "Thành viên")) { tab = it }
                }

                when (tab) {
                    0 -> {
                        if (g.joined) {
                            item {
                                Column {
                                    Spacer(Modifier.height(14.dp))
                                    CmComposer(
                                        avatar = me.avatar, name = me.name,
                                        onCompose = { autoPick = false; composeOpen = true },
                                        onPhoto = { autoPick = true; composeOpen = true },
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        } else {
                            item { Spacer(Modifier.height(10.dp)) }
                        }
                        vm.error?.let { e ->
                            item { Text(e, color = Color.Red, fontSize = 13.sp, modifier = Modifier.padding(CmPad)) }
                        }
                        if (d.posts.isEmpty()) {
                            item {
                                Text(
                                    "Nhóm chưa có bài viết nào.", color = CmMuted, fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(top = 28.dp, start = CmPad, end = CmPad)
                                )
                            }
                        }
                        items(d.posts, key = { it.id }) { p ->
                            CommunityPostCard(
                                post = p,
                                showGroup = false,
                                onGroup = {},
                                onLike = { vm.like(p.id) },
                                onComment = { vm.openComments(p.id) },
                                onHide = { vm.hidePost(p.id) },
                            )
                        }
                    }
                    1 -> item { GroupAbout(g, d.rules) }
                    else -> item { GroupMembers(d.members) }
                }
            }
        }
    }

    if (composeOpen && d != null) {
        CommunityComposeDialog(
            groups = if (d.group.joined) listOf(d.group) else emptyList(),
            initialGroupId = groupId,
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

@Composable
private fun GroupButton(label: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(CircleShape)
            .background(if (filled) InkFill else Surface)
            .border(1.dp, if (filled) Dark else ProfileFieldBorder, CircleShape)
            .clickable(onClick = onClick),
        Alignment.Center
    ) {
        Text(
            label, color = if (filled) Color.White else Dark,
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun GroupTabs(selected: Int, labels: List<String>, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = CmPad)) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                Column(
                    Modifier.weight(1f).clickable { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        label, color = if (on) Dark else CmMuted, fontSize = 14.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                    Box(Modifier.fillMaxWidth().height(2.dp).background(if (on) Dark else Color.Transparent))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(CmHairline))
    }
}

@Composable
private fun GroupAbout(g: CmGroupUi, rules: List<String>) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = CmPad, vertical = 14.dp)
            .cmCard(RoundedCornerShape(16.dp)).padding(16.dp)
    ) {
        Text("Giới thiệu", color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(g.description, color = Dark, fontSize = 14.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(18.dp))
        Text("Nội quy nhóm", color = Dark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        rules.forEach { r ->
            Row(Modifier.padding(vertical = 4.dp)) {
                Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(Teal))
                Spacer(Modifier.width(10.dp))
                Text(r, color = Dark, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
    }
}

@Composable
private fun GroupMembers(members: List<CmMemberUi>) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = CmPad, vertical = 14.dp)
            .cmCard(RoundedCornerShape(16.dp)).padding(vertical = 6.dp)
    ) {
        members.forEachIndexed { i, m ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                JournetAvatar(m.avatar.ifBlank { null }, m.name, 42.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    m.name, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                Text(
                    m.role, color = if (m.role == "Thành viên") CmMuted else Teal,
                    fontSize = 12.sp, fontWeight = FontWeight.Medium
                )
            }
            if (i < members.lastIndex) {
                Box(
                    Modifier.fillMaxWidth().padding(start = 70.dp, end = 16.dp).height(1.dp)
                        .background(CmHairline)
                )
            }
        }
    }
}

// ───────────── Danh sách mọi nhóm ("See all") ─────────────
@Composable
fun CommunityGroupsScreen(vm: CommunityViewModel, nav: NavController) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) { vm.searchGroups(context.applicationContext, query) }
    DisposableEffect(Unit) { onDispose { vm.closeAllGroups() } }

    val joined = vm.allGroups.filter { it.joined }
    val discover = vm.allGroups.filter { !it.joined }

    Column(Modifier.fillMaxSize().cmBackground().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileRoundButton(PfChevronLeft, "Quay lại", { nav.popBackStack() })
            Spacer(Modifier.width(14.dp))
            Text(
                "Nhóm", color = Dark, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
        }
        GroupSearchField(query) { query = it }
        Spacer(Modifier.height(6.dp))

        LazyColumn(
            Modifier.weight(1f).navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            vm.error?.let { e ->
                item { Text(e, color = Color.Red, fontSize = 13.sp, modifier = Modifier.padding(CmPad)) }
            }
            if (joined.isNotEmpty()) {
                item {
                    Column {
                        Spacer(Modifier.height(12.dp))
                        CmSectionTitle("Nhóm của bạn")
                        Spacer(Modifier.height(4.dp))
                    }
                }
                items(joined, key = { it.id }) { g ->
                    GroupListRow(g, onOpen = { nav.navigate(CommunityRoutes.group(g.id)) }) { vm.toggleJoin(g.id) }
                }
            }
            if (discover.isNotEmpty()) {
                item {
                    Column {
                        Spacer(Modifier.height(18.dp))
                        CmSectionTitle("Khám phá")
                        Spacer(Modifier.height(4.dp))
                    }
                }
                items(discover, key = { it.id }) { g ->
                    GroupListRow(g, onOpen = { nav.navigate(CommunityRoutes.group(g.id)) }) { vm.toggleJoin(g.id) }
                }
            }
            if (vm.allGroups.isEmpty() && vm.error == null) {
                item {
                    Text(
                        "Không tìm thấy nhóm nào.", color = CmMuted, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 40.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupSearchField(value: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = Dark, fontSize = 15.sp),
        cursorBrush = SolidColor(Teal),
        modifier = Modifier.fillMaxWidth().padding(horizontal = CmPad).height(46.dp)
            .clip(CircleShape).background(Surface)
            .border(1.dp, ProfileFieldBorder, CircleShape)
            .padding(horizontal = 16.dp),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(CmIcSearch, "Tìm kiếm", tint = CmMuted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text("Tìm nhóm", color = CmMuted.copy(alpha = 0.8f), fontSize = 15.sp)
                    }
                    inner()
                }
            }
        }
    )
}

@Composable
private fun GroupListRow(g: CmGroupUi, onOpen: () -> Unit, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = CmPad, vertical = 5.dp)
            .cmCard(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = g.avatar.ifBlank { null }, contentDescription = null,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(CmPlaceholder),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                g.name, color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "${g.members} · ${g.categoryLabel}", color = CmMuted, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.height(34.dp).clip(CircleShape)
                .background(if (g.joined) Surface else InkFill)
                .border(1.dp, if (g.joined) ProfileFieldBorder else Dark, CircleShape)
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp),
            Alignment.Center
        ) {
            Text(
                if (g.joined) "Đã tham gia" else "Tham gia",
                color = if (g.joined) Dark else Color.White,
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
    }
}
