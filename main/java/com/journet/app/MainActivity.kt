package com.journet.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Nếu project có theme riêng (vd JournetTheme { ... }) thì bọc JournetApp() bằng nó.
            JournetApp()
        }
    }
}

@Composable
fun JournetApp() {
    val nav = rememberNavController()
    val feedVm: FeedViewModel = viewModel()
    val profileVm: ProfileViewModel = viewModel()
    val chatVm: ChatViewModel = viewModel()
    val communityVm: CommunityViewModel = viewModel()
    val notifVm: NotificationsViewModel = viewModel()
    val searchVm: SearchViewModel = viewModel()
    val menuVm: MenuViewModel = viewModel()
    val postVm: PostDetailViewModel = viewModel()

    // Tải thông báo ngay khi mở app để hạt mầm ở Home có chấm báo (màn Thông báo sẽ tự tải lại khi mở)
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        notifVm.start(context.applicationContext)
        // Menu: nạp chế độ sáng/tối đã lưu (Python) → áp cho toàn app
        menuVm.start(context.applicationContext)
    }

    // Thời gian sử dụng: đếm lúc app hiện trên màn hình (Menu → Quản lý thời gian sử dụng)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) menuVm.sessionStart()
            if (e == Lifecycle.Event.ON_STOP) menuVm.sessionEnd()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Thanh trạng thái / thanh điều hướng hệ thống đổi icon sáng-tối theo giao diện
    val dark = JournetTheme.dark
    val activity = context as? ComponentActivity
    DisposableEffect(dark) {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        onDispose { }
    }

    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    // Thanh bar hiện ở 4 tab chính + màn Thông báo (hạt mầm)
    // Ẩn thanh bar khi đang xem trước tin nhắn (để lớp mờ phủ kín màn hình)
    val showBar = route in listOf(Route.HOME, Route.COMMUNITY, Route.CHAT, Route.PROFILE, Route.NOTIFICATIONS) &&
        chatVm.preview == null

    Box(Modifier.fillMaxSize()) {
    // Cửa sổ bình luận mở → làm mờ thật toàn bộ trang phía sau (Android 12+; máy cũ chỉ phủ tối nhẹ)
    Box(Modifier.fillMaxSize().then(if (postVm.commentsOpen) Modifier.blur(18.dp) else Modifier)) {
        NavHost(navController = nav, startDestination = Route.HOME) {
            composable(Route.HOME) { JournetHomeScreen(feedVm, nav, unreadNotifs = notifVm.unreadCount, postVm = postVm) }

            // Màn hình giữ chỗ (PlaceholderScreen): tránh crash khi bấm sang route chưa có màn thật.
            // Tab Cộng đồng (CommunityScreen.kt) + trang nhóm / danh sách nhóm (GroupScreen.kt)
            composable(Route.COMMUNITY) { CommunityScreen(communityVm, profileVm, nav) }
            communityDestinations(nav, communityVm, profileVm)
            composable(Route.CHAT) { ChatScreen(chatVm, nav) }
            // Màn hội thoại 1-1 (ConversationScreen.kt) — mở khi bấm 1 dòng ở tab Tin nhắn
            conversationDestination(nav) { chatVm.refresh() }
            composable(Route.PROFILE) { ProfileScreen(profileVm, nav) }
            composable(ProfileRoutes.EDIT) { EditProfileScreen(profileVm, nav) }
            // Popup "Bạn đang nghĩ gì?" (PostComposerScreen.kt) — mở khi bấm ô "What's on your mind?" ở Home
            postComposerDestination(nav, feedVm, profileVm, postVm)
            // Màn Bài viết + cửa sổ bình luận liquid glass (PostDetailScreen.kt); logic ở post_detail_backend.py
            postDetailDestination(nav, postVm, feedVm, profileVm)
            // Màn Thông báo (NotificationsScreen.kt) — mở khi bấm hạt mầm ở Home
            composable(Route.NOTIFICATIONS) { NotificationsScreen(notifVm, nav) }
            // Màn Tìm kiếm (SearchScreen.kt) — mở khi bấm kính lúp ở Home; logic ở search_backend.py
            composable(Route.SEARCH) { SearchScreen(searchVm, nav) }
            // Menu (nút 3 gạch ở Home): cửa sổ kính 2/3 màn hình — MenuScreen.kt
            menuDestination(nav, menuVm, profileVm)
            // Các module mở từ menu: Đã lưu · Hoạt động · Thời gian sử dụng · Cài đặt · Trợ giúp · Giới thiệu · Góp ý
            menuModuleDestinations(nav, menuVm, feedVm)
        }

        if (showBar) {
            JournetBottomBar(
                currentRoute = route,
                onNavigate = { dest ->
                    nav.navigate(dest) {
                        popUpTo(Route.HOME)
                        launchSingleTop = true
                    }
                },
                // Menu nút (+): hiện cả 4 lựa chọn đều mở CREATE_POST.
                // Khi có màn riêng cho Journy / Ảnh / Video thì đổi route tương ứng.
                onCreate = { type ->
                    when (type) {
                        CreateType.POST -> nav.navigate(Route.CREATE_POST)
                        CreateType.JOURNY -> nav.navigate(Route.CREATE_POST) // TODO: màn Journy
                        CreateType.PHOTO -> nav.navigate(Route.CREATE_POST)  // TODO: màn Ảnh
                        CreateType.VIDEO -> nav.navigate(Route.CREATE_POST)  // TODO: màn Video
                    }
                },
                // Giữ nút Home: SUGGESTED / FOLLOWING
                onHomeFeedChange = { feed -> feedVm.selectFeed(feed) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, bottom = 12.dp)
            )
        }
    }

    // Cửa sổ bình luận nổi liquid glass (PostDetailScreen.kt) — nổi trên MỌI màn, bấm bình luận ở Home vẫn ở lại Home
    PostCommentsHost(postVm, profileVm, feedVm)
    }
}

/** Màn hình tạm cho các route chưa làm. Màn không phải tab chính sẽ có nút Quay lại. */
@Composable
private fun PlaceholderScreen(title: String, nav: NavController, showBack: Boolean = true) {
    Box(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        if (showBack) {
            Text(
                text = "←  Quay lại",
                color = Dark,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { nav.popBackStack() }
                    .padding(16.dp)
            )
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, color = Dark, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Màn hình này chưa được làm",
                color = Dark.copy(alpha = 0.6f),
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}