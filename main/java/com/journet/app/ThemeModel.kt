package com.journet.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils
import java.util.concurrent.ConcurrentHashMap

// ═════════════════════════════════════════════════════════════
//  CHẾ ĐỘ SÁNG / TỐI CHO TOÀN APP
//  - JournetTheme.dark là state của Compose: đổi giá trị → mọi màn đang đọc màu sẽ vẽ lại.
//  - themed(0xAARRGGBB) trả về màu sáng gốc, hoặc màu tối tương ứng khi đang ở chế độ tối
//    (đảo độ sáng, giữ nguyên tông màu). Mọi hằng màu trong app đều đi qua hàm này.
//  - Giá trị được lưu bởi Python: app/src/main/python/menu_backend.py (set_theme / get_theme)
// ═════════════════════════════════════════════════════════════

object JournetTheme {
    var dark by mutableStateOf(false)
        private set

    fun set(value: Boolean) { dark = value }
}

private val darkCache = ConcurrentHashMap<Long, Color>()

/** Màu theo chế độ hiện tại. Đọc state `dark` ngay trong lúc vẽ nên UI tự cập nhật khi đổi. */
fun themed(argb: Long): Color {
    val light = Color(argb)
    if (!JournetTheme.dark) return light
    if (light.alpha < 0.35f) {
        // bóng đổ (tối) giữ nguyên; lớp phủ sáng rất mờ (đốm sáng, viền kính) thì giảm bớt để không lóa nền tối
        return if (light.luminance() > 0.5f) light.copy(alpha = light.alpha * 0.35f) else light
    }
    // lớp phủ tối trong suốt (scrim làm tối nền khi mở popup, nút đóng ảnh): giữ nguyên, không đảo thành sáng
    if (light.alpha < 0.95f && light.luminance() < 0.25f) return light
    return darkCache.getOrPut(argb) { toDark(light) }
}

/** Chỉ định rõ màu cho từng chế độ (dùng cho nút đậm có chữ trắng). */
fun themedPair(light: Long, dark: Long): Color = Color(if (JournetTheme.dark) dark else light)

private fun toDark(c: Color): Color {
    val argb = android.graphics.Color.argb(
        (c.alpha * 255).toInt(), (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()
    )
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = (hsl[1] * 0.85f).coerceIn(0f, 1f)
    hsl[2] = (0.07f + 0.86f * (1f - hsl[2])).coerceIn(0f, 1f)
    val rgb = ColorUtils.HSLToColor(hsl)
    return Color(ColorUtils.setAlphaComponent(rgb, (c.alpha * 255).toInt()))
}

/** Nền trắng của nút tròn / chấm viền: trắng ở chế độ sáng, xám-xanh đậm ở chế độ tối. */
val Surface: Color get() = themed(0xFFFFFFFF)

/** Nền nút đậm có chữ trắng (Save, Edit profile, Đăng…). */
val InkFill: Color get() = themedPair(0xFF183E36, 0xFF2BA89A)

/** Trắng của lớp kính (viền, thân kính): giữ nguyên ở chế độ sáng, chỉ còn một vệt rất nhạt ở chế độ tối. */
fun glassWhite(alpha: Float): Color =
    if (JournetTheme.dark) Color.White.copy(alpha = alpha * 0.14f) else Color.White.copy(alpha = alpha)
