package com.v.island.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.v.island.bubble.Island
import com.v.island.bubble.NowBubble
import com.v.island.vas.SquircleShape
import kotlin.math.max
import kotlin.math.hypot
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset

val DOCK_HEIGHT = 84.dp
/* Mirrors NowBubble.IDLE_LIFT: the idle Now pill and its corners stand half a small pill higher than the dock's old foot. */
val DOCK_LIFT = NowBubble.IDLE_LIFT.dp
/* Mirrors NowBubble.HOME_FOOT, which places the idle pill where the dock would before the dock has drawn. */
private val DOCK_FOOT = 12.dp
val NOW_TOP = DOCK_FOOT + DOCK_LIFT + DOCK_HEIGHT / 2 + (NowBubble.COMPACT_HEIGHT / 2f).dp
/* The corner apps stood as big as the dock and level with the Now pill, crowding it; they are smaller and sit down in the screen's corners. */
private val CORNER = 60.dp
private val CORNER_EDGE = 6.dp
private val CORNER_DROP = 28.dp
private const val CORNER_LAG = 0.04f

/* The dock drew a pill of its own that only looked like the Now pill; the overlay's own Now pill stands in the gap between the corners, so it is the Dashboard's and the lock screen's, tabs and all. */
@Composable
fun NowDock(state: HomeState, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val expanded by animateFloatAsState(if (Island.now.isHomeOpen) 1f else 0f, spring(com.v.island.Tuning.nowCornerDamping.value, com.v.island.Tuning.nowCornerStiffness.value), label = "nowExpanded")
    Row(
        modifier
            .padding(horizontal = CORNER_EDGE)
            .padding(top = 8.dp, bottom = DOCK_FOOT + DOCK_LIFT)
            .fillMaxWidth()
            .height(DOCK_HEIGHT)
            .onGloballyPositioned {
                val bounds = it.boundsInRoot()
                state.dockBounds = bounds
                state.nowBottom = bounds.center.y / density.density + NowBubble.COMPACT_HEIGHT / 2f
                Island.now.homeBottom = state.nowBottom
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val corner = Modifier.align(Alignment.Bottom).offset(y = CORNER_DROP)
        CornerSlot(state, 0, corner) { expanded }
        Spacer(Modifier.weight(1f))
        CornerSlot(state, 1, corner) { expanded }
    }
}

/* The corner apps only shrank away as the drawer, search or the open Now pill came, while every app on the grid swept, gathered and rose with them; the corners play the grid's motions as its bottom row, shrinking away only for the open Now pill. */
@Composable
private fun CornerSlot(state: HomeState, column: Int, modifier: Modifier, expanded: () -> Float) {
    val turn = remember(state.pullCount) { Turn.random() }
    val centre = remember { arrayOf(Offset.Zero) }
    BoxWithConstraints(
        modifier
            .size(CORNER)
            .onGloballyPositioned { centre[0] = it.boundsInRoot().center }
            .graphicsLayer {
                val grid = state.gridBounds
                val isDown = state.search.value > max(state.drawer.value, 0f)
                val progress = max(state.drawer.value, state.search.value).coerceIn(0f, 1f)
                val lag = if (column == 1) 0f else CORNER_LAG
                if (isDown) {
                    val rise = (progress / HomeState.OPEN_SHARE).coerceIn(0f, 1f)
                    val pop = popShare(((progress - HomeState.OPEN_SHARE) / (1f - HomeState.OPEN_SHARE)).coerceIn(0f, 1f), 0, 1)
                    gather(grid.center - centre[0], rise, pop, turn)
                } else if (state.drawerSide > 0f) {
                    leave(progress, lag)
                } else {
                    arrive(1f - state.drawer.value, lag)
                }
                if (state.isEntering && grid.width > 0f) {
                    val reach = hypot(grid.width / 2f, grid.height / 2f)
                    val settle = state.unlockIcon((hypot(centre[0].x - grid.center.x, centre[0].y - grid.center.y) / reach).coerceAtMost(1f))
                    translationY += (1f - settle) * state.iconRise.dp.toPx()
                    scaleX *= state.iconScale + (1f - state.iconScale) * settle
                    scaleY *= state.iconScale + (1f - state.iconScale) * settle
                }
                val share = (expanded() * 1.5f - column * 0.15f).coerceIn(0f, 1f)
                scaleX *= 1f - share
                scaleY *= 1f - share
                alpha *= 1f - share
                tugged(state, centre[0])
            },
    ) {
        val drag = state.drag
        val target = drag?.let { state.target(it) }?.takeIf { it.isDock && it.column == column }
        if (target != null) {
            Box(Modifier.fillMaxSize().padding(10.dp).border(1.dp, Color.White.copy(alpha = 0.35f), SquircleShape(18.dp)))
        }
        state.tiles.firstOrNull { it.cell.isDock && it.cell.column == column }?.let { tile ->
            key(tile.id) {
                (tile as? AppTile)?.let { state.catalog.find(it.key) }?.let { app ->
                    AppIcon(state, app, Payload.Placed(tile), Modifier.fillMaxSize(), hasLabel = false)
                }
            }
        }
    }
}
