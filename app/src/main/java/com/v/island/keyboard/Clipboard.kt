package com.v.island.keyboard

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.delay
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import com.v.island.vas.Palette

const val TOOLBAR_HEIGHT = 36
const val CLIP_HEIGHT = 64
const val DIVIDER_WIDTH = 1
const val DIVIDER_HEIGHT = 14
const val FORGET_LABEL = "Forget"

private const val CHARACTER_STAGGER = 18L
private const val CHARACTER_RISE = 160
private const val CHARACTER_SCALE_FROM = 0.6f

private val clipFill = Color(0x17FFFFFF)
private val dividerColour = Color(0x2EFFFFFF)
private val clipHeld = Color(0x33FFFFFF)

@Composable
fun Toolbar(state: KeyboardState, onSuggestion: (String) -> Unit, onForget: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(TOOLBAR_HEIGHT.dp), verticalAlignment = Alignment.CenterVertically) {
        ToolButton(state) { state.isClipboardOpen = !state.isClipboardOpen }
        Row(Modifier.weight(1f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            val kept = state.keptWord
            val words = if (kept != null) state.suggestions + kept else state.suggestions
            if (!state.isClipboardOpen) words.forEachIndexed { index, word ->
                val isKept = kept != null && index == words.lastIndex
                val isForgetting = !isKept && word == state.forgetting
                if (index > 0) Box(Modifier.width(DIVIDER_WIDTH.dp).height(DIVIDER_HEIGHT.dp).background(dividerColour))
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .pointerInput(word, isKept, isForgetting) {
                            detectTapGestures(
                                onLongPress = {
                                    if (isKept) return@detectTapGestures
                                    state.playFeel(FeelFor.FunctionKeys)
                                    state.forgetting = word
                                },
                                onTap = {
                                    state.playFeel(FeelFor.Keys)
                                    if (isForgetting) onForget(word) else onSuggestion(word)
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ScalingWord(
                        when {
                            isForgetting -> FORGET_LABEL
                            isKept -> "“$word”"
                            else -> word
                        },
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp).fadeEnd(),
                        TextStyle(color = if (index == 0 || isForgetting) Palette.textBright else Palette.textBody, fontSize = 15.sp, fontWeight = if (index == 0) FontWeight.Medium else FontWeight.Normal),
                    )
                }
            }
        }
        if (state.isClipboardOpen && ClipboardHistory.clips.any { !it.isPinned }) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .pointerInput(Unit) {
                        detectTapGestures {
                            state.playFeel(FeelFor.FunctionKeys)
                            ClipboardHistory.clearUnpinned()
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                BasicText("Clear", style = TextStyle(color = Palette.textBody, fontSize = 13.sp, fontWeight = FontWeight.Medium))
            }
        }
    }
}

@Composable
private fun ScalingWord(word: String, modifier: Modifier, style: TextStyle) {
    val shown = remember { arrayOf("") }
    val kept = shown[0].commonPrefixWith(word).length
    SideEffect { shown[0] = word }
    Row(
        modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
            layout(constraints.maxWidth, placeable.height) { placeable.place(((constraints.maxWidth - placeable.width) / 2).coerceAtLeast(0), 0) }
        },
    ) {
        word.forEachIndexed { index, character ->
            key(word.substring(0, index + 1)) {
                val progress = remember { Animatable(if (index < kept) 1f else 0f) }
                LaunchedEffect(Unit) {
                    delay((index - kept).coerceAtLeast(0) * CHARACTER_STAGGER)
                    progress.animateTo(1f, tween(CHARACTER_RISE, easing = FastOutSlowInEasing))
                }
                BasicText(
                    character.toString(),
                    Modifier.graphicsLayer {
                        val value = progress.value
                        scaleX = CHARACTER_SCALE_FROM + (1f - CHARACTER_SCALE_FROM) * value
                        scaleY = scaleX
                        alpha = value
                    },
                    style = style,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ToolButton(state: KeyboardState, onTap: () -> Unit) {
    Box(
        Modifier
            .size(TOOLBAR_HEIGHT.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (state.isClipboardOpen) clipFill else Color.Transparent)
            .pointerInput(Unit) {
                detectTapGestures {
                    state.playFeel(FeelFor.FunctionKeys)
                    onTap()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (state.isClipboardOpen) KeysMark() else ClipboardMark()
    }
}

@Composable
fun ClipboardPanel(state: KeyboardState, height: Int, onPaste: (Clip) -> Unit) {
    var heldId by remember { mutableStateOf<Long?>(null) }
    Box(Modifier.fillMaxWidth().height(height.dp)) {
        if (ClipboardHistory.clips.isEmpty()) {
            BasicText("Copied text and images appear here", Modifier.align(Alignment.Center), style = TextStyle(color = Palette.textMuted, fontSize = 14.sp))
            return@Box
        }
        LazyVerticalGrid(
            GridCells.Fixed(2),
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(KEY_GAP.dp),
            verticalArrangement = Arrangement.spacedBy(KEY_GAP.dp),
        ) {
            items(ClipboardHistory.clips, key = { it.id }) { clip ->
                ClipCard(
                    clip,
                    isHeld = heldId == clip.id,
                    onTap = {
                        if (heldId != null) heldId = null
                        else {
                            state.playFeel(FeelFor.Keys)
                            onPaste(clip)
                        }
                    },
                    onHold = {
                        Haptics.play(Haptic.Expand)
                        heldId = clip.id
                    },
                    onPin = {
                        heldId = null
                        ClipboardHistory.pin(clip)
                    },
                    onDelete = {
                        heldId = null
                        ClipboardHistory.delete(clip)
                    },
                )
            }
        }
    }
}

@Composable
private fun ClipCard(clip: Clip, isHeld: Boolean, onTap: () -> Unit, onHold: () -> Unit, onPin: () -> Unit, onDelete: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(CLIP_HEIGHT.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isHeld) clipHeld else clipFill)
            .pointerInput(clip.id) { detectTapGestures(onTap = { onTap() }, onLongPress = { onHold() }) },
    ) {
        if (clip.image != null) {
            val bitmap = remember(clip.id) { ClipboardHistory.imageFile(clip)?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap() }
            if (bitmap != null) Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            BasicText(
                clip.text.orEmpty(),
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .fadeBottom(),
                style = TextStyle(color = Palette.textBright, fontSize = 13.sp, lineHeight = 16.sp),
            )
        }
        if (clip.isPinned) PinMark(Modifier.align(Alignment.TopEnd).padding(5.dp))
        if (isHeld) Row(
            Modifier.fillMaxSize().background(Color(0xB3121212)),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardAction(if (clip.isPinned) "Unpin" else "Pin", onPin)
            CardAction("Delete", onDelete)
        }
    }
}

@Composable
private fun CardAction(label: String, onTap: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(clipFill)
            .pointerInput(label) { detectTapGestures { onTap() } }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        BasicText(label, style = TextStyle(color = Palette.textBright, fontSize = 13.sp, fontWeight = FontWeight.Medium))
    }
}

private fun Modifier.fadeEnd() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.horizontalGradient(0.8f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }

private fun Modifier.fadeBottom() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(0.6f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }

@Composable
private fun ClipboardMark() {
    Canvas(Modifier.size(20.dp)) {
        val width = size.width
        val height = size.height
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
        drawRoundRect(Palette.textBright, Offset(width * 0.18f, height * 0.16f), Size(width * 0.64f, height * 0.76f), CornerRadius(3.dp.toPx()), style = stroke)
        drawRoundRect(Palette.textBright, Offset(width * 0.36f, height * 0.06f), Size(width * 0.28f, height * 0.18f), CornerRadius(2.dp.toPx()))
        drawLine(Palette.textBright, Offset(width * 0.34f, height * 0.48f), Offset(width * 0.66f, height * 0.48f), stroke.width, StrokeCap.Round)
        drawLine(Palette.textBright, Offset(width * 0.34f, height * 0.68f), Offset(width * 0.56f, height * 0.68f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun KeysMark() {
    Canvas(Modifier.size(20.dp)) {
        val width = size.width
        val height = size.height
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
        drawRoundRect(Palette.textBright, Offset(width * 0.06f, height * 0.2f), Size(width * 0.88f, height * 0.6f), CornerRadius(3.dp.toPx()), style = stroke)
        for (row in 0..1) for (column in 0..3) {
            drawCircle(Palette.textBright, 1.1.dp.toPx(), Offset(width * (0.26f + column * 0.16f), height * (0.38f + row * 0.14f)))
        }
        drawLine(Palette.textBright, Offset(width * 0.34f, height * 0.66f), Offset(width * 0.66f, height * 0.66f), stroke.width, StrokeCap.Round)
    }
}

@Composable
private fun PinMark(modifier: Modifier) {
    Canvas(modifier.size(10.dp)) {
        drawCircle(Palette.textBright, size.width * 0.32f, Offset(size.width * 0.5f, size.height * 0.38f))
        drawLine(Palette.textBright, Offset(size.width * 0.5f, size.height * 0.6f), Offset(size.width * 0.5f, size.height), 1.4.dp.toPx(), StrokeCap.Round)
    }
}
