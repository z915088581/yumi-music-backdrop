package yumi.music.app.design

import androidx.compose.runtime.staticCompositionLocalOf
import com.kyant.backdrop.Backdrop

/** Ambient 录制的整屏背景，玻璃面板通过它做真实折射与模糊。 */
val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** 播放页打开时的“当前页面”录制层：整块毛玻璃采样的就是它。 */
val LocalPlayerBackdrop = staticCompositionLocalOf<Backdrop?> { null }
