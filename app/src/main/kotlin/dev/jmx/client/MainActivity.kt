package dev.jmx.client

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toDrawable
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (ReaderVolumeKeyDispatcher.shouldConsume(keyCode)) {
            if (event.repeatCount == 0) ReaderVolumeKeyDispatcher.dispatch(keyCode)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (ReaderVolumeKeyDispatcher.shouldConsume(keyCode)) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            val context = LocalContext.current
            val themeStore = remember(context) { AppThemeModeStore(context) }
            var themeMode by remember(themeStore) { mutableStateOf(themeStore.load()) }
            JmxAppTheme(themeMode) {
                val surface = MiuixTheme.colorScheme.surface
                val useDarkIcons = surface.luminance() > 0.5f
                DisposableEffect(surface, useDarkIcons) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { !useDarkIcons },
                        navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { !useDarkIcons },
                    )
                    window.setBackgroundDrawable(surface.toArgb().toDrawable())
                    window.isNavigationBarContrastEnforced = false
                    onDispose {}
                }
                // 日夜切换的过渡。Miuix 换 ThemeController 是瞬时生效的，插值不进去，
                // 所以这里用一层「新表面色 → 透明」的遮罩做一次 fade-through：
                // 观感是整屏洗一遍过去，比硬切柔和；不动整棵组件树，也不丢任何状态。
                // 首帧不播（否则冷启动会先白一下）。
                val themeScrim = remember { Animatable(0f) }
                var themeInitialized by remember { mutableStateOf(false) }
                LaunchedEffect(themeMode) {
                    if (!themeInitialized) {
                        themeInitialized = true
                        return@LaunchedEffect
                    }
                    themeScrim.snapTo(0.62f)
                    themeScrim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 280,
                            easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f),
                        ),
                    )
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    JmxApp(
                        themeMode = themeMode,
                        onThemeModeChanged = { updated ->
                            themeMode = updated
                            themeStore.save(updated)
                        },
                    )
                    // 纯背景层，不挂任何 pointerInput：触摸会穿透到下面的界面。
                    // 透明度在 drawBehind 里读：进度每帧变化只让这一层重绘，不会重组外面这层 Box——
                    // 之前在组合期读 themeScrim.value，等于 280ms 里把整棵树（包括 JmxApp）逐帧重组一遍。
                    //
                    // 也不再需要"遮罩在不在"的开关：进度静止时恒为 0，绘制里判一下就跳过，
                    // 而开关反而带来一个竞态——280ms 内连切两次主题时，旧协程被取消后的 finally
                    // 会把新一次刚立起来的遮罩关掉，第二次过渡变成硬切。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val alpha = themeScrim.value
                                if (alpha > 0.001f) drawRect(color = surface, alpha = alpha)
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun JmxAppTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit,
) {
    val controller = remember(themeMode) { ThemeController(themeMode.toMiuixMode()) }
    MiuixTheme(controller = controller, content = content)
}
