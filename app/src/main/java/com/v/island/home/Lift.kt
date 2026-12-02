package com.v.island.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed

/* A widget's own views took the press before a Main-pass long press could see it, so no widget could ever be lifted; the hold is read on the Initial pass, ahead of whatever is inside, and once it lifts every later event is eaten so the inside gets a cancel. */
fun Modifier.liftable(key: Any, onLift: (Offset) -> Unit, onMove: (Offset) -> Unit, onDrop: () -> Unit): Modifier = composed {
    val lift = rememberUpdatedState(onLift)
    val move = rememberUpdatedState(onMove)
    val drop = rememberUpdatedState(onDrop)
    pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var position = down.position
            val isHeld = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed || change.isConsumed) break
                    position = change.position
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                }
                false
            } ?: true
            if (!isHeld) return@awaitEachGesture
            lift.value(position)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val delta = change.positionChangeIgnoreConsumed()
                    event.changes.forEach { it.consume() }
                    if (!change.pressed) break
                    if (delta != Offset.Zero) move.value(delta)
                }
            } finally {
                drop.value()
            }
        }
    }
}
