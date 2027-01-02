package com.game.knowledge

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * Shared screen-size rules for ruby-annotated controls and compact windows.
 * Caps menu font scaling on narrow screens while keeping reading content at system scale.
 */
internal object PinyinLayoutPolicy {
    const val MIN_ANNOTATED_BUTTON_HEIGHT_DP = 76f

    fun adaptiveMenuScale(shortSideDp: Int, preferred: Float): Float = when {
        shortSideDp < 350 -> minOf(preferred, 1.15f)
        shortSideDp < 480 -> minOf(preferred, 1.25f)
        else -> preferred
    }

    fun buttonHeightDp(originalHeightDp: Float, annotated: Boolean): Float =
        if (annotated) maxOf(originalHeightDp, MIN_ANNOTATED_BUTTON_HEIGHT_DP)
        else originalHeightDp

    fun useStackedPageHeading(pinyinEnabled: Boolean, availableWidthDp: Float): Boolean =
        pinyinEnabled && availableWidthDp < 460f

    fun pageTitleSp(originalSp: Float, pinyinEnabled: Boolean): Float =
        if (pinyinEnabled) minOf(originalSp, 22f) else originalSp

    fun isCompactWindow(widthDp: Float, heightDp: Float): Boolean =
        widthDp < 420f || heightDp < 420f
}

@Composable
internal fun AdaptiveMenuBox(
    modifier: Modifier = Modifier,
    content: @Composable (Dp, Dp) -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        val width = maxWidth
        val height = maxHeight
        val base = LocalDensity.current
        val scale = PinyinLayoutPolicy.adaptiveMenuScale(minOf(width, height).value.toInt(), base.fontScale)
        val density = if (scale == base.fontScale) base else Density(base.density, scale)
        CompositionLocalProvider(LocalDensity provides density) {
            Box(Modifier.fillMaxSize()) { content(width, height) }
        }
    }
}
