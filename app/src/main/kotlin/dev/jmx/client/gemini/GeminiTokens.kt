package dev.jmx.client.gemini

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Gemini-Grade 设计令牌。
 *
 * 这套值不是从 Material 抄来的，是「用明度分层代替边框」的具体换算：
 * 画布 / 表面 / 色调面三级各差一档明度，hairline 只出现在元素重叠处，
 * 蓝紫粉流光只用于 ≤12% 的光晕、1px 聚焦环与角标。
 *
 * 深浅色判定沿用项目既有口径（`surface.luminance() < 0.5f`），
 * 与 `effect/BlurBars.kt` 的 `usesDarkEffectPreset()` 保持一致，
 * 避免出现「背景按深色取、底栏按浅色取」的分裂。
 */
@Immutable
internal data class GeminiColors(
    val canvas: Color,
    val surface: Color,
    val tonal: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentTonal: Color,
    val hairline: Color,
    val scrim: Color,
    /** 悬浮元素的投影色：浅色用极淡的冷灰，深色用纯黑，避免出现「脏边」。 */
    val shadowColor: Color,
)

private val GeminiLight = GeminiColors(
    canvas = Color(0xFFF8FAFD),
    surface = Color(0xFFFFFFFF),
    tonal = Color(0xFFF0F4F9),
    textPrimary = Color(0xFF1F1F1F),
    textSecondary = Color(0xFF444746),
    textMuted = Color(0xFF747775),
    accent = Color(0xFF0B57D0),
    accentTonal = Color(0xFFD3E3FD),
    hairline = Color(0x141F1F1F), // 8% —— 只用于重叠分隔
    scrim = Color(0x66000000),
    shadowColor = Color(0x1F0F172A),
)

private val GeminiDark = GeminiColors(
    canvas = Color(0xFF131314),
    surface = Color(0xFF1E1F20),
    tonal = Color(0xFF282A2C),
    textPrimary = Color(0xFFE3E3E3), // 暗色不用纯白，纯白会发光
    textSecondary = Color(0xFFC4C7C5),
    textMuted = Color(0xFF9AA0A6),
    accent = Color(0xFFA8C7FA),      // 暗色下强调色降饱和提亮度
    accentTonal = Color(0xFF0E2A47),
    hairline = Color(0x1AE3E3E3),    // 10%
    scrim = Color(0x99000000),
    shadowColor = Color(0x99000000),
)

internal object Gemini {

    /** 深浅色由 surface 亮度决定，与全站主题开关同源。 */
    val colors: GeminiColors
        @Composable
        @ReadOnlyComposable
        get() = if (MiuixTheme.colorScheme.surface.luminance() < 0.5f) GeminiDark else GeminiLight

    // 圆角：主容器 24 / 内层 16 / 胶囊与按钮走全圆
    val cardRadius: Dp = 24.dp
    val innerRadius: Dp = 16.dp
    val chipRadius: Dp = 999.dp

    // 间距：4 的倍数，卡片内 20dp 起（低于 16 就显挤）
    val gapXs: Dp = 4.dp
    val gapS: Dp = 8.dp
    val gapM: Dp = 16.dp
    val gapL: Dp = 24.dp
    val gapXl: Dp = 32.dp

    /** 统一的交互曲线：快出、缓入、无回弹。 */
    val ease: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    /** 按压缩到 .98，与 Web 侧 `:active` 同值。 */
    const val pressScale: Float = 0.98f

    fun <T> tweenTo(durationMillis: Int = 240): androidx.compose.animation.core.TweenSpec<T> =
        tween(durationMillis = durationMillis, easing = ease)

    /** 蓝紫粉流光：只准用在角标、聚焦环、≤12% 环境光晕上，绝不铺满卡片。 */
    val geminiGradient: Brush = Brush.linearGradient(
        listOf(Color(0xFF4285F4), Color(0xFF9B72CB), Color(0xFFD96570)),
    )

    // 字号：大标题收紧字距，正文放宽行高；中文不用 0.5sp 以下的负值，否则糊
    val display: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = TextStyle(
            color = colors.textPrimary,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.7).sp,
        )

    val title: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = TextStyle(
            color = colors.textPrimary,
            fontSize = 18.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.45).sp,
        )

    val body: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = TextStyle(
            color = colors.textPrimary,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Normal,
        )

    val caption: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = TextStyle(
            color = colors.textMuted,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
        )

    val label: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = TextStyle(
            color = colors.textSecondary,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
        )
}
