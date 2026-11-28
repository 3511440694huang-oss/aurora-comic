package dev.jmx.client.gemini

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jmx.client.effect.liquid.animation.DampedDragAnimation
import kotlin.math.roundToInt

/**
 * 底部导航的一个条目。
 *
 * 刻意不复用 Miuix 的 `NavigationItem`：那套带 badge 与固定图标槽，
 * 与「胶囊里图标 + 文字」的排布打架。这里只要图标与文案。
 */
internal data class GeminiDockItem(
    val label: String,
    val icon: ImageVector,
)

/**
 * Gemini 风格的悬浮胶囊底栏。
 *
 * 与 `effect/liquid` 那套 iOS 液态玻璃底栏的区别：
 * - **不采样背景**：不透明表面色 + 1dp hairline + 柔和外投影分层，深浅色都成立，
 *   也不依赖 `isRuntimeShaderSupported()`（那套在低版本会整段退化）；
 * - **按压是缩小到 .98**（扁平交互语言），不是 iOS 的放大到 1.355；
 * - **选中态是 accent 色调胶囊**，跟手位移沿用同一套 [DampedDragAnimation]
 *   （ζ=1 / k=1000 临界阻尼、1 格宽 = 1 个下标、松手取整吸附）。
 *
 * 离边悬浮是硬约束：左右各 16dp、底部 20dp + 导航栏 inset。
 * 不做通栏吸底条——通栏会让下方内容看起来被「截断」。
 */
@Composable
internal fun GeminiDock(
    items: List<GeminiDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val colors = Gemini.colors
    val density = LocalDensity.current
    val animationScope = rememberCoroutineScope()
    val onSelectUpdated by rememberUpdatedState(onSelect)

    var currentIndex by remember { mutableIntStateOf(selectedIndex) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }
    var tabWidthPx by remember { mutableFloatStateOf(0f) }

    val innerPaddingPx = with(density) { DockInnerPadding.toPx() }
    val navBarBottom = WindowInsets.navigationBars
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
        .calculateBottomPadding()

    // 手指 x → 单元格下标；与 iOS 版同一套口径（减去内边距后整除单格宽）
    fun indexAt(positionX: Float): Int {
        if (tabWidthPx <= 0f) return currentIndex
        return ((positionX - innerPaddingPx) / tabWidthPx)
            .toInt()
            .coerceIn(0, items.lastIndex)
    }

    val dampedDrag = remember(animationScope, items.size, density) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(items.size - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = Gemini.pressScale,
            canDrag = { position -> position.x in 0f..totalWidthPx },
            onDragStarted = { position -> updateValue(indexAt(position.x).toFloat()) },
            onDragStopped = {
                val target = targetValue.roundToInt().coerceIn(0, items.lastIndex)
                if (currentIndex != target) {
                    currentIndex = target
                    onSelectUpdated(target)
                }
                // 无论是否换页都把游标收回整数位，避免停在 1.37 这种位置
                updateValue(target.toFloat())
            },
            onDragCancelled = {
                // 取消不提交：回到已确认项，不触发 onSelect
                updateValue(currentIndex.toFloat())
            },
            onDrag = { _, dragAmount ->
                if (tabWidthPx > 0f && dragAmount.x != 0f) {
                    updateValue(
                        (targetValue + dragAmount.x / tabWidthPx)
                            .coerceIn(0f, items.lastIndex.toFloat()),
                    )
                }
            },
        )
    }

    LaunchedEffect(selectedIndex) {
        if (currentIndex != selectedIndex) {
            currentIndex = selectedIndex
            dampedDrag.animateToValue(selectedIndex.toFloat())
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = DockHorizontalMargin,
                end = DockHorizontalMargin,
                bottom = DockBottomMargin + navBarBottom,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DockHeight)
                .onSizeChanged { coords ->
                    // 只在尺寸真的变了才回调（宽 = 屏宽 − 32dp，高 = 64dp），拖动/换页期间尺寸不变，
                    // 所以这两个 state 不会被反复写入，也就不会在动画期间引起重建。
                    totalWidthPx = coords.width.toFloat()
                    tabWidthPx = ((totalWidthPx - innerPaddingPx * 2f) / items.size)
                        .coerceAtLeast(0f)
                }
                // 投影交给 RenderNode 的 elevation：拖动期间只有内层胶囊的 translationX 在变，
                // 这一层不会被标脏，阴影不会逐帧重算，因此不需要额外缓存。
                .shadow(
                    elevation = DockElevation,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = colors.shadowColor,
                    spotColor = colors.shadowColor,
                )
                .clip(CircleShape)
                .background(colors.surface)
                .border(1.dp, colors.hairline, CircleShape)
                .then(dampedDrag.modifier)
                .padding(horizontal = DockInnerPadding, vertical = DockInnerPadding),
        ) {
            if (tabWidthPx > 0f) {
                // 选中胶囊：只在绘制阶段读 dampedDrag.value，滑动期间不触发重组
                Box(
                    modifier = Modifier
                        .width(with(density) { tabWidthPx.toDp() })
                        .fillMaxHeight()
                        .graphicsLayer { translationX = dampedDrag.value * tabWidthPx }
                        .clip(CircleShape)
                        .background(colors.accentTonal),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                items.forEachIndexed { index, item ->
                    val active = index == currentIndex
                    val tint = if (active) colors.accent else colors.textMuted
                    // 每个 tab 独占一个 interactionSource，并显式 indication = null。
                    // 不带 indication 的 selectable 会吃 LocalIndication，而 MiuixTheme 在那里下发的
                    // MiuixIndication 画的是 drawRect（整块、不裁形），压在矩形单元格上就是硬边方块。
                    // Gemini 扁平语言没有涟漪：按压只留 dampedDrag 的 0.98 缩放，选中只留位移胶囊。
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            // clip 必须在 selectable 之前：修饰符链由外到内，只有这样才包得住指示器的绘制。
                            // 万一将来又有指示器 / focus ring 漏进来，最多是椭圆胶囊，不会再有矩形。
                            .clip(CircleShape)
                            .selectable(
                                selected = active,
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (currentIndex != index) {
                                        currentIndex = index
                                        onSelectUpdated(index)
                                    }
                                    dampedDrag.animateToValue(index.toFloat())
                                },
                            ),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            modifier = Modifier.graphicsLayer {
                                // 选中项再放大 4%；按压缩小由 DampedDragAnimation 的 scaleX/scaleY 负责。
                                // 两个值都只在这层里读：拖动期间只更新图层属性，不经过组合与测量。
                                val s = if (active) 1.04f else 1f
                                scaleX = s * dampedDrag.scaleX
                                scaleY = s * dampedDrag.scaleY
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Image(
                                painter = rememberVectorPainter(item.icon),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(tint),
                                modifier = Modifier.size(DockIconSize),
                            )
                            Box(Modifier.height(DockIconLabelGap))
                            BasicText(
                                text = item.label,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                                style = Gemini.caption.copy(
                                    color = tint,
                                    fontSize = DockLabelSize,
                                    lineHeight = DockLabelSize * 1.15f,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

// 离边悬浮的几何：全部按 2 的倍数，避免半像素亮边
private val DockHorizontalMargin = 16.dp
private val DockBottomMargin = 20.dp
private val DockHeight = 64.dp
private val DockInnerPadding = 6.dp
private val DockIconSize = 22.dp
private val DockIconLabelGap = 3.dp
private val DockLabelSize = 10.5.sp
private val DockElevation = 10.dp
