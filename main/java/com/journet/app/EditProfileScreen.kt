package com.journet.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage

// ═════════════════════════════════════════════════════════════
//  MÀN HÌNH EDIT PROFILE (nối với nút "Edit profile")
//  Mở bằng nav.navigate(ProfileRoutes.EDIT). Bấm Save → ghi vào ProfileViewModel rồi quay lại.
// ═════════════════════════════════════════════════════════════

private val UsernameRegex = Regex("^[a-z0-9._]{3,30}$")
private const val BIO_MAX = 150

@Composable
fun EditProfileScreen(vm: ProfileViewModel, nav: NavController) {
    val current = vm.profile
    val focus = LocalFocusManager.current

    // Bản nháp: chỉ ghi vào ViewModel khi bấm Save
    var name by rememberSaveable { mutableStateOf(current.name) }
    var username by rememberSaveable { mutableStateOf(current.username) }
    var bio by rememberSaveable { mutableStateOf(current.bio) }
    var xHandle by rememberSaveable { mutableStateOf(current.xHandle) }
    var website by rememberSaveable { mutableStateOf(current.website) }
    var avatarUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var coverUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    // Bộ chọn ảnh gốc của Android (Photo Picker) — không cần xin quyền
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) avatarUri = uri
    }
    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) coverUri = uri
    }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    val userOk = UsernameRegex.matches(username)
    val canSave = name.isNotBlank() && userOk

    fun save() {
        if (!canSave) return
        focus.clearFocus()
        vm.save(
            name = name, username = username, bio = bio,
            xHandle = xHandle, website = website,
            avatar = avatarUri ?: current.avatar,
            cover = coverUri ?: current.cover,
        )
        nav.popBackStack()
    }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().imePadding()) {
        // ── Thanh trên: Quay lại · tiêu đề · Save ──
        Box(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 18.dp)) {
            ProfileRoundButton(
                PfChevronLeft, "Back", { nav.popBackStack() },
                Modifier.align(Alignment.CenterStart)
            )
            Text(
                "Edit profile", color = Dark, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
            Box(
                Modifier.align(Alignment.CenterEnd).height(38.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Dark.copy(alpha = if (canSave) 1f else 0.35f))
                    .clickable(enabled = canSave) { save() }
                    .padding(horizontal = 20.dp),
                Alignment.Center
            ) {
                Text("Save", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // ── Ảnh bìa ──
            Box(
                Modifier.fillMaxWidth().height(130.dp)
                    .clip(RoundedCornerShape(22.dp)).background(ProfilePlaceholder)
                    .clickable { pickCover.launch(imageOnly) }
            ) {
                AsyncImage(
                    model = coverUri ?: current.cover, contentDescription = null,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                )
                EditChip("Change cover", Modifier.align(Alignment.BottomEnd).padding(12.dp))
            }

            // ── Ảnh đại diện ──
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                JournetAvatar(
                    avatarUri ?: current.avatar, name, 76.dp,
                    Modifier.clickable { pickAvatar.launch(imageOnly) }
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Profile photo", color = Dark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Change photo", color = Teal, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { pickAvatar.launch(imageOnly) }
                            .padding(vertical = 4.dp)
                    )
                }
            }

            // ── Trường nhập ──
            Spacer(Modifier.height(22.dp))
            ProfileTextField(
                label = "Name", value = name,
                onValueChange = { name = it.take(50) },
                placeholder = "Your name",
                error = if (name.isBlank()) "Name can’t be empty" else null,
            )
            Spacer(Modifier.height(16.dp))
            ProfileTextField(
                label = "Username", value = username,
                onValueChange = { raw ->
                    username = raw.lowercase().filter { c ->
                        (c in 'a'..'z') || (c in '0'..'9') || c == '.' || c == '_'
                    }.take(30)
                },
                placeholder = "username", prefix = "@",
                keyboardType = KeyboardType.Ascii,
                error = if (!userOk) "3–30 characters: a–z, 0–9, . or _" else null,
            )
            Spacer(Modifier.height(16.dp))
            ProfileTextField(
                label = "Bio", value = bio,
                onValueChange = { if (it.length <= BIO_MAX) bio = it },
                placeholder = "Tell people about yourself",
                singleLine = false, minHeight = 96.dp,
                counter = "${bio.length}/$BIO_MAX",
                imeAction = ImeAction.Default,
            )
            Spacer(Modifier.height(16.dp))
            ProfileTextField(
                label = "X (Twitter)", value = xHandle,
                onValueChange = { raw ->
                    xHandle = raw.removePrefix("@").filter { !it.isWhitespace() }.take(15)
                },
                placeholder = "handle", prefix = "@",
                keyboardType = KeyboardType.Ascii,
            )
            Spacer(Modifier.height(16.dp))
            ProfileTextField(
                label = "Website", value = website,
                onValueChange = { website = it.filter { c -> !c.isWhitespace() }.take(100) },
                placeholder = "yoursite.com",
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Done,
            )

            Spacer(Modifier.height(28.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun EditChip(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(Color(0xB3183E36))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** Ô nhập kiểu viên bo tròn, cùng tông với ô "What’s on your mind?" ở Home */
@Composable
private fun ProfileTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    prefix: String? = null,
    singleLine: Boolean = true,
    minHeight: Dp = 50.dp,
    error: String? = null,
    counter: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
) {
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp)) {
            Text(
                label, color = ProfileMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (counter != null) {
                Text(counter, color = ProfileMuted, fontSize = 12.sp, modifier = Modifier.padding(end = 4.dp))
            }
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 5,
            textStyle = TextStyle(color = Dark, fontSize = 15.sp, lineHeight = 22.sp),
            cursorBrush = SolidColor(Teal),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = minHeight)
                .clip(shape).background(ProfileField)
                .border(1.dp, if (error != null) ProfileError else ProfileFieldBorder, shape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Row(
                    verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.Start
                ) {
                    if (prefix != null) {
                        Text(prefix, color = ProfileMuted, fontSize = 15.sp, lineHeight = 22.sp)
                        Spacer(Modifier.width(2.dp))
                    }
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(placeholder, color = ProfileMuted.copy(alpha = 0.7f), fontSize = 15.sp, lineHeight = 22.sp)
                        }
                        inner()
                    }
                }
            }
        )
        if (error != null) {
            Text(
                error, color = ProfileError, fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }
    }
}
