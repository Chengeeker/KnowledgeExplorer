package com.game.knowledge

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Prevents accidental double-taps across screen/panel transitions (e.g. tapping
 * Next and hitting an answer button on the newly shown question at the same
 * coordinates) and suppresses stray secondary fingers while one finger is down.
 * Repeated taps on the SAME unchanged layer stay instantaneous.
 */
internal class TapGuard {
    private var layer: Any? = null
    private var x = 0f
    private var y = 0f
    private var last = 0L

    fun block(target: Any, time: Long, xDp: Float, yDp: Float): Boolean {
        val dx = xDp - x
        val dy = yDp - y
        val repeated = layer != null && layer != target && time - last in 0L..450L &&
            dx * dx + dy * dy <= 28f * 28f
        if (!repeated) {
            x = xDp
            y = yDp
            layer = target
        }
        // A third rapid press must not slip through a blocked second press.
        last = time
        return repeated
    }

    fun released(time: Long) {
        last = maxOf(last, time)
    }
}

private class TapGuardOrigin(var coordinates: LayoutCoordinates? = null)

@Composable
internal fun Modifier.tapGuardBoundary(guard: TapGuard, layer: () -> Any): Modifier {
    val currentLayer by rememberUpdatedState(layer)
    val origin = remember { TapGuardOrigin() }
    return onGloballyPositioned { origin.coordinates = it }.pointerInput(guard) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val position = origin.coordinates?.takeIf { it.isAttached }?.localToScreen(down.position)
            val block = position != null && position.isSpecified && position.x.isFinite() && position.y.isFinite() &&
                guard.block(currentLayer(), down.uptimeMillis, position.x / density, position.y / density)
            if (block) down.consume()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { if (block || it.id != down.id) it.consume() }
                val held = event.changes.any { it.pressed }
                if (!held) guard.released(event.changes.first().uptimeMillis)
            } while (held)
        }
    }
}
