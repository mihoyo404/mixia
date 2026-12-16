package com.mixia.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// 黑灰底 + 用户自定义主题色（默认亮蓝，参照代理 App 仪表盘风格）
val AppBlue = Color(0xFF2F7CF6)
val StatusGreen = Color(0xFF3DD68C)
val StatusGreenBg = Color(0xFF1E3A2A)
val WarnOrange = Color(0xFFFFB74D)
/** 收藏星标准金黄：与各配色主题都协调，不随主题色变 */
val FavoriteGold = Color(0xFFFFC107)

// 浅色背景下固定深色/低对比色改走下面按背景派生的版本（92）：
/** 状态绿：浅底用深绿保证小字对比度，深底用亮绿 */
fun statusGreenFor(background: Color): Color =
    if (background.isDarkBackground()) StatusGreen else Color(0xFF147A44)
fun statusGreenBgFor(background: Color): Color =
    if (background.isDarkBackground()) StatusGreenBg
    else Color(0xFFD9F2E3)
/** 警示橙：浅底压暗，深底提亮 */
fun warnOrangeFor(background: Color): Color =
    if (background.isDarkBackground()) WarnOrange else Color(0xFFB25E00)
/** 收藏金：浅底用深金（亮金在白底几乎看不见），深底用标准金 */
fun favoriteGoldFor(background: Color): Color =
    if (background.isDarkBackground()) FavoriteGold else Color(0xFF9A6B00)
/** 分类色作小字时按背景修正对比度（色相不变，只调明暗） */
fun categoryTextColor(color: Color, background: Color): Color =
    color.ensureContrast(background, 4.0f)

/** 主题色预设色板 */
val AccentPresets: List<Pair<String, Color>> = listOf(
    "蓝" to Color(0xFF2F7CF6),
    "紫" to Color(0xFF8B7CF6),
    "青" to Color(0xFF14B8C4),
    "绿" to Color(0xFF22B573),
    "橙" to Color(0xFFF58A2A),
    "粉" to Color(0xFFFF6B9D),
    "红" to Color(0xFFF0506E),
    "金" to Color(0xFFD9A62E)
)

/** 颜色加深/变浅：factor<1 变暗，>1 变亮 */
fun Color.shade(factor: Float): Color = Color(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
    alpha = alpha
)

/** 与另一颜色混合，t 为 other 占比 */
fun Color.mix(other: Color, t: Float): Color = Color(
    red = red + (other.red - red) * t,
    green = green + (other.green - green) * t,
    blue = blue + (other.blue - blue) * t,
    alpha = 1f
)

/** WCAG 相对亮度（sRGB 线性化） */
fun Color.luminance(): Float {
    fun lin(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f
        else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    return 0.2126f * lin(red) + 0.7152f * lin(green) + 0.0722f * lin(blue)
}

/** WCAG 对比度比值 1..21 */
fun Color.contrastRatio(other: Color): Float {
    val l1 = luminance(); val l2 = other.luminance()
    val hi = max(l1, l2); val lo = min(l1, l2)
    return (hi + 0.05f) / (lo + 0.05f)
}

/** 主题色上的文字：按实际对比度选黑/白，不再一刀切亮度阈值 */
fun Color.onAccent(): Color {
    val dark = Color(0xFF141417)
    return if (contrastRatio(dark) >= contrastRatio(Color.White)) dark
        else Color.White
}

/**
 * 把颜色朝黑/白方向逐步调整（色相基本不变）直到与背景对比度达标。
 * 方向选能更快达标的一侧；中明度背景上文字不再突然跳变。
 */
fun Color.ensureContrast(background: Color, minRatio: Float): Color {
    if (contrastRatio(background) >= minRatio) return this
    val towardWhite = background.luminance() < 0.18f
    var result = this
    var step = 0.08f
    while (step <= 1.0f) {
        result = if (towardWhite) mix(Color.White, step)
            else mix(Color.Black, step)
        if (result.contrastRatio(background) >= minRatio) return result
        step += 0.08f
    }
    return if (towardWhite) Color.White else Color(0xFF141417)
}

fun Color.toArgbLong(): Long =
    (0xFFL shl 24) or
        ((red * 255).toLong() shl 16) or
        ((green * 255).toLong() shl 8) or
        (blue * 255).toLong()

fun Color.toHex(): String =
    "#%02X%02X%02X".format((red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

/** 解析 HEX：支持 #RGB / #RRGGBB / #AARRGGBB（alpha 忽略，主题色不透明） */
fun parseHexColor(s: String): Color? {
    val hex = s.trim().removePrefix("#")
    val expanded = when (hex.length) {
        3 -> hex.map { "$it$it" }.joinToString("")
        6 -> hex
        8 -> hex.substring(2)
        else -> return null
    }
    val v = expanded.toLongOrNull(16) ?: return null
    return Color(0xFF000000 or v)
}

/** RGB -> HSV，返回 [色相 0..360, 饱和度 0..1, 明度 0..1] */
fun Color.toHsv(): FloatArray {
    val mx = max(red, max(green, blue))
    val mn = min(red, min(green, blue))
    val d = mx - mn
    var h = when {
        d == 0f -> 0f
        mx == red -> 60f * (((green - blue) / d) % 6f)
        mx == green -> 60f * ((blue - red) / d + 2f)
        else -> 60f * ((red - green) / d + 4f)
    }
    if (h < 0) h += 360f
    val s = if (mx == 0f) 0f else d / mx
    return floatArrayOf(h, s, mx)
}

fun hsvColor(h: Float, s: Float, v: Float): Color {
    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r, g, b) = when {
        h < 60 -> Triple(c, x, 0f)
        h < 120 -> Triple(x, c, 0f)
        h < 180 -> Triple(0f, c, x)
        h < 240 -> Triple(0f, x, c)
        h < 300 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r + m, g + m, b + m)
}

/** 成套配色方案（背景 + 主题色），一键切换 */
data class SchemePreset(val name: String, val background: Color, val accent: Color)

val SchemePresets: List<SchemePreset> = listOf(
    // 浅色优先，深色在后
    SchemePreset("奶油暖白", Color(0xFFF5F1E8), Color(0xFF0D9488)),
    SchemePreset("骨白", Color(0xFFF2EDE4), Color(0xFF2E2E2E)),
    SchemePreset("薰衣草雾", Color(0xFFF8F6FF), Color(0xFF7C5CBF)),
    SchemePreset("冰川浅蓝", Color(0xFFE8F1F5), Color(0xFF3A6E8C)),
    SchemePreset("樱粉奶油", Color(0xFFFFF5F7), Color(0xFFE93D82)),
    SchemePreset("深邃黑", Color(0xFF0B0B0D), Color(0xFF2F7CF6)),
    SchemePreset("午夜海军", Color(0xFF0F172A), Color(0xFF60A5FA)),
    SchemePreset("电光靛蓝", Color(0xFF10002B), Color(0xFF9D4EDD)),
    SchemePreset("森林墨绿", Color(0xFF16261F), Color(0xFF8FC1A9)),
    SchemePreset("暖炭黑", Color(0xFF1C1917), Color(0xFFE07A5F)),
    SchemePreset("石墨灰", Color(0xFF1F2329), Color(0xFFBFADEB))
)

/** 背景色预设 */
val BackgroundPresets: List<Pair<String, Color>> = listOf(
    // 浅色优先，深色在后
    "纯白" to Color(0xFFFFFFFF),
    "奶油白" to Color(0xFFF5F1E8),
    "浅灰" to Color(0xFFECECF0),
    "深邃黑" to Color(0xFF0B0B0D),
    "深蓝灰" to Color(0xFF141A24),
    "石墨灰" to Color(0xFF1F2329),
    "暖棕黑" to Color(0xFF1E1710),
    "墨绿黑" to Color(0xFF101A14)
)

/** 背景是否偏深（决定明暗与派生方向） */
fun Color.isDarkBackground(): Boolean = luminance() < 0.18f

/** 由背景派生卡片色 */
fun surfaceFor(background: Color): Color =
    if (background.isDarkBackground()) background.mix(Color.White, 0.07f)
    else Color.White.mix(background, 0.32f)

/** 由背景派生次级表面色（输入框/轨道等） */
fun surfaceVariantFor(background: Color): Color =
    if (background.isDarkBackground()) background.mix(Color.White, 0.13f)
    else background.mix(Color.Black, 0.055f)

/** 由背景派生主文字色 */
fun onSurfaceFor(background: Color): Color =
    if (background.isDarkBackground()) Color(0xFFF5F5F7)
    else Color(0xFF17171A)

/** 由背景派生次级文字色 */
fun onSurfaceVariantFor(background: Color): Color =
    if (background.isDarkBackground()) background.mix(Color.White, 0.58f)
    else background.mix(Color.Black, 0.48f)

/**
 * 由背景色 + 主题色派生整套配色：
 * 深底 -> 浅字 + 稍亮卡片；浅底 -> 深字 + 白/浅卡，保证对比度。
 * 主题色与背景对比不足时自动提亮/压暗。
 */
fun schemeFrom(background: Color, accent: Color): androidx.compose.material3.ColorScheme {
    val dark = background.isDarkBackground()
    // 主题色与背景对比不足时沿色相方向修正到可用（小字/图标 >= 3.5）
    val primary = accent.ensureContrast(background, 3.5f)
    val surface = surfaceFor(background)
    val variant = surfaceVariantFor(background)
    val onSurface = onSurfaceFor(background)
    val onVariant = onSurfaceVariantFor(background)
        .ensureContrast(background, 4.5f)
    val outline = if (dark) background.mix(Color.White, 0.24f)
        else background.mix(Color.Black, 0.20f)
    val outlineVariant = if (dark) background.mix(Color.White, 0.15f)
        else background.mix(Color.Black, 0.10f)
    return if (dark) darkColorScheme(
        primary = primary, onPrimary = primary.onAccent(),
        primaryContainer = primary.mix(background, 0.72f),
        onPrimaryContainer = primary.mix(Color.White, 0.75f),
        secondary = primary.mix(Color.White, 0.35f), onSecondary = background,
        tertiary = StatusGreen, onTertiary = Color(0xFF06281A),
        background = background, onBackground = onSurface,
        surface = surface, onSurface = onSurface,
        surfaceVariant = variant, onSurfaceVariant = onVariant,
        surfaceContainer = surface,
        surfaceContainerHigh = background.mix(Color.White, 0.10f),
        surfaceContainerHighest = background.mix(Color.White, 0.16f),
        outline = outline, outlineVariant = outlineVariant,
        error = Color(0xFFFF6B6B), onError = Color(0xFF2B0A0A)
    ) else lightColorScheme(
        primary = primary, onPrimary = primary.onAccent(),
        primaryContainer = primary.mix(Color.White, 0.82f),
        onPrimaryContainer = primary.mix(Color.Black, 0.55f),
        secondary = primary.mix(Color.White, 0.25f), onSecondary = Color.White,
        tertiary = Color(0xFF178A52), onTertiary = Color.White,
        background = background, onBackground = onSurface,
        surface = surface, onSurface = onSurface,
        surfaceVariant = variant, onSurfaceVariant = onVariant,
        surfaceContainer = surface,
        surfaceContainerHigh = background.mix(Color.Black, 0.035f),
        surfaceContainerHighest = background.mix(Color.Black, 0.07f),
        outline = outline, outlineVariant = outlineVariant,
        error = Color(0xFFD92D20), onError = Color.White
    )
}

@Composable
fun MixiaTheme(background: Color = Color(0xFF0B0B0D), accent: Color = AppBlue,
               content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = schemeFrom(background, accent),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(12.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
            extraLarge = RoundedCornerShape(32.dp)
        ),
        content = content
    )
}
