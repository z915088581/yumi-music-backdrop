package yumi.music.app.design

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 触感动效（Motion）。
 *
 * 重要：所有视觉反馈都只在「确认是点击」之后播放，不再跟手指按下状态绑定。
 * 这样在列表里滑动时，手指压到的卡片不会先亮一下再被滚动取消——
 * 之前那种白色亮边/亮块就是按下态在滑动时被触发造成的。
 *
 * 按下 55ms 后展开虚线选框，松手收回；点击确认后再做 90ms 果冻下压 + 弹簧回弹。
 * 纯视觉，不依赖震动。
 */

val YumiBouncy = spring<Float>(dampingRatio = 0.62f, stiffness = 420f)
val YumiGentle = spring<Float>(dampingRatio = 0.86f, stiffness = 260f)
val YumiSnap = spring<Float>(dampingRatio = 0.9f, stiffness = 700f)

/** 系统是否关闭了动画。 */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun rememberPressSource(): MutableInteractionSource = remember { MutableInteractionSource() }

/**
 * 点击确认后的动效。`pulse` 每加一次代表一次真实 onClick；
 * 滚动、拖拽、长按都不会增加 pulse，所以不会闪。
 *
 * @param pressedScale 兼容旧调用点，用 1 - 这个值推导下压深度，限制在 4%–10%。
 * @param glow 主题色光晕浓度；0 表示只要形变不要颜色。
 */
@Composable
fun Modifier.pressScale(
    source: MutableInteractionSource,
    pressedScale: Float = 0.92f,
    glow: Float = 0.06f,
    radius: Dp = 22.dp,
    pulse: Int = 0,
    fillEnabled: Boolean = true,
): Modifier {
    val reduce = rememberReduceMotion()
    val c = yumiColors
    val pressed by source.collectIsPressedAsState()
    val depth = (1f - pressedScale).coerceIn(0.04f, 0.10f)
    val effectiveGlow = if (glow <= 0f) 0f else maxOf(glow, 0.10f)
    val bounce = remember { Animatable(0f) }
    // 选框：按下时从控件内部向外展开到边缘，松手再收回
    val frame = remember { Animatable(0f) }
    var pressPoint by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(source) {
        source.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press) {
                pressPoint = interaction.pressPosition
            }
        }
    }

    // 只有真实点击才会触发；滑动列表不会增加 pulse
    LaunchedEffect(pulse) {
        if (pulse == 0 || reduce) return@LaunchedEffect
        bounce.snapTo(0f)
        bounce.animateTo(1f, tween(90, easing = FastOutSlowInEasing))
        bounce.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.32f, stiffness = 460f),
        )
    }

    LaunchedEffect(pressed) {
        if (reduce) {
            frame.snapTo(0f)
            return@LaunchedEffect
        }
        if (pressed) {
            // 滑动会在几十毫秒内取消 pressed；选框还没展开就被收掉，不会闪白块
            delay(55)
            frame.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 560f))
        } else {
            frame.animateTo(0f, tween(130, easing = LinearOutSlowInEasing))
        }
    }

    return this
        .graphicsLayer {
            val b = bounce.value
            // 只在点击确认后形变，滑动时完全静止
            scaleX = 1f - depth * b * 0.78f
            scaleY = 1f - depth * b
            translationY = depth * b * 14.dp.toPx()
        }
        .drawWithContent {
            drawContent()
            val f = frame.value
            if (f > 0.001f) {
                // 虚线选框从内部滑到边缘；浅色主题用深墨色，避免再出现“白色亮边”
                val inset = (1f - f) * 7.dp.toPx()
                val frameWidth = (size.width - inset * 2f).coerceAtLeast(1f)
                val frameHeight = (size.height - inset * 2f).coerceAtLeast(1f)
                val frameColor = if (c.isDark) {
                    c.accent.copy(alpha = 0.62f * f)
                } else {
                    c.text.copy(alpha = 0.48f * f)
                }
                drawRoundRect(
                    color = frameColor,
                    topLeft = Offset(inset, inset),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = CornerRadius(
                        (radius.toPx() - inset).coerceAtLeast(0f),
                    ),
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 4.dp.toPx()),
                        0f,
                        ),
                    ),
                )
            }
        }
}

/** 点击确认后才播放反馈，滚动时零视觉变化。 */
@Composable
fun Modifier.liquidClickable(
    onClick: () -> Unit,
    source: MutableInteractionSource = rememberPressSource(),
    enabled: Boolean = true,
    pressedScale: Float = 0.92f,
    glow: Float = 0.06f,
    radius: Dp = 22.dp,
): Modifier {
    val pulse = remember { mutableStateOf(0) }
    return this
        .pressScale(
            source = source,
            pressedScale = if (enabled) pressedScale else 1f,
            glow = if (enabled) glow else 0f,
            radius = radius,
            pulse = pulse.value,
        )
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClick = {
                onClick()
                pulse.value++
            },
        )
}

/** 既能点又能长按的入口（如歌曲行）。滚动不闪；点击确认后只做很浅的回弹。 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Modifier.liquidLongClickable(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    source: MutableInteractionSource = rememberPressSource(),
    pressedScale: Float = 0.97f,
    glow: Float = 0.04f,
    radius: Dp = 18.dp,
): Modifier {
    val pulse = remember { mutableStateOf(0) }
    return this
        .pressScale(
            source = source,
            pressedScale = pressedScale,
            glow = glow,
            radius = radius,
            pulse = pulse.value,
            fillEnabled = false,
        )
        .combinedClickable(
            interactionSource = source,
            indication = null,
            onClick = {
                onClick()
                pulse.value++
            },
            onLongClick = onLongClick,
        )
}
