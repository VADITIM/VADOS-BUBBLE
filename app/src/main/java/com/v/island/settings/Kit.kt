package com.v.island.settings

import android.content.Context
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v.island.vas.Faces
import com.v.island.vas.SquircleShape

// Mirrors com.vaditim.gallery.vas.Motion in VADOS-GALLERY: the settings app is a copy of the gallery's navigation, so it runs on the gallery's tempo, not the bubble's.
object Tempo {
    val backOut = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
    val backIn = CubicBezierEasing(0.36f, 0f, 0.66f, -0.56f)
    val powerTwoOut = CubicBezierEasing(0.5f, 1f, 0.89f, 1f)
    val powerTwoIn = CubicBezierEasing(0.11f, 0f, 0.5f, 0f)
    val powerThreeInOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

    const val SECTION_ENTER_MS = 260
    const val SECTION_ENTER_DELAY_MS = 60
    const val SECTION_LEAVE_MS = 120
    const val PRESS_MS = 80
    const val RELEASE_MS = 220
    const val STATE_MS = 220
    const val NAV_SLIDE_MS = 240
    const val NAV_TRAIL_MS = 60
    const val ENTRANCE_MS = 240
    const val ENTRANCE_STAGGER_MS = 30
    const val ENTRANCE_WINDOW_MS = 350
    const val SWEEP_GROW_MS = 420
    const val SWEEP_RETRACT_MS = 500
    const val SWEEP_LEAVE_MS = 300
}

// The settings app left the gallery's mono and Audiowide look for Chrome's menu: a violet-tinted dark ground, lighter grouped cards, sans type in sentence case.
object Ink {
    val ground = Color(0xFF1B1A1F)
    val surface = Color(0xFF232127)
    val pressedWash = Color(0x1FFFFFFF)
    val glass = Color(0xFF141317)
    val card = Color(0xFF27252C)
    val raised = Color(0xFF322F38)
    val onAccent = Color(0xFF141317)
    val border = Color(0xFF2F2D35)
    val borderStrong = Color(0xFF3C3943)
    val borderControl = Color(0xFF5A5662)
    val textBright = Color(0xFFEDE8F0)
    val textBody = Color(0xFFD9D4DD)
    val textMuted = Color(0xFFB8B3BD)
    val textLabel = Color(0xFFA9A4AE)
    val textFaint = Color(0xFF77737C)
    val danger = Color(0xFFFF6B6B)
    val granted = Color(0xFF2FDE75)
}

object Type {
    private val sans = FontFamily.Default
    val microLabel = TextStyle(fontFamily = sans, fontSize = 11.sp, color = Ink.textLabel)
    val title = TextStyle(fontFamily = sans, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Ink.textBright)
    val groupTitle = TextStyle(fontFamily = sans, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ink.textBright)
    val navigation = TextStyle(fontFamily = sans, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val cardHeader = TextStyle(fontFamily = sans, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink.textBright)
    val cardTitle = TextStyle(fontFamily = sans, fontSize = 14.sp, color = Ink.textBright)
    val label = TextStyle(fontFamily = sans, fontSize = 13.sp, color = Ink.textBody)
    val value = TextStyle(fontFamily = sans, fontSize = 13.sp, color = Ink.textMuted)
    val bigValue = TextStyle(fontFamily = sans, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Ink.textBright)
}

object Shapes {
    val panel = SquircleShape(18.dp)
    val field = SquircleShape(14.dp)
    val box = SquircleShape(10.dp)
    val capsule = RoundedCornerShape(percent = 50)
}

val LocalAccent = staticCompositionLocalOf { Color.White }

object Feel {
    fun tick(context: Context) = vibrate(context, VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.6f).compose())
    fun click(context: Context) = vibrate(context, VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE))
    private fun vibrate(context: Context, effect: VibrationEffect) = context.getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(effect)
}

// Mirrors pressable in VADOS-GALLERY's vas/Panel.kt: in fast, out on the overshoot, a tick from the vibrator itself.
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressable(pressedScale: Float = 0.95f, onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier = composed {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (isPressed) pressedScale else 1f,
        if (isPressed) tween(Tempo.PRESS_MS, easing = Tempo.powerTwoOut) else tween(Tempo.RELEASE_MS, easing = Tempo.backOut),
        label = "press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onLongClick = onLongClick?.let { longClick -> { Feel.tick(context); longClick() } },
            onClick = { Feel.tick(context); onClick() },
        )
}

// The gallery's glass is haze; this is the same pane without the library: the content is recorded once into a layer, and each glass draws the part of it under itself blurred and darkened.
@Stable
class Backdrop {
    var layer: GraphicsLayer? = null
    var origin = Offset.Zero
    var frame by mutableIntStateOf(0)
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

fun Modifier.backdropSource(backdrop: Backdrop): Modifier = composed {
    val layer = rememberGraphicsLayer()
    backdrop.layer = layer
    onGloballyPositioned { backdrop.origin = it.positionInRoot() }.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
        backdrop.frame++
    }
}

private val GLASS_BLUR = 5.dp
private const val GLASS_VEIL = 0.90f

fun Modifier.glass(shape: Shape): Modifier = composed {
    val backdrop = LocalBackdrop.current
    val blurred = rememberGraphicsLayer()
    val position = remember { arrayOf(Offset.Zero) }
    val radius = with(LocalDensity.current) { GLASS_BLUR.toPx() }
    onGloballyPositioned { position[0] = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            drawRect(Ink.ground)
            val source = backdrop?.layer
            if (source != null) {
                backdrop.frame
                blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                blurred.record {
                    translate(backdrop.origin.x - position[0].x, backdrop.origin.y - position[0].y) { drawLayer(source) }
                }
                drawLayer(blurred)
            }
            drawRect(Ink.glass.copy(alpha = GLASS_VEIL))
        }
}

// Mirrors FadingOverflow in VADOS-GALLERY: text wider than its room fades out at the end, never an ellipsis.
@Composable
fun FadingText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    var isOverflowing by remember { mutableStateOf(false) }
    Box(
        modifier
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (isOverflowing) {
                    val fade = 20.dp.toPx()
                    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width), blendMode = BlendMode.DstIn)
                }
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                isOverflowing = placeable.width > constraints.maxWidth
                layout(placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth), placeable.height) { placeable.place(0, 0) }
            },
    ) { BasicText(text, style = style, maxLines = 1, softWrap = false) }
}

// Mirrors LabelReveal in VADOS-GALLERY (VAS components/08-text-reveal.md): an accent bar grows across, the text opens under it, the bar retracts off the far edge; a new text sweeps again.
@Composable
fun LabelReveal(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    val bar = remember { Animatable(0f) }
    val opened = remember { Animatable(0f) }
    var isRetracting by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(text) }
    LaunchedEffect(text) {
        isRetracting = false
        bar.snapTo(0f)
        if (opened.value > 0f) opened.animateTo(0f, tween(Tempo.SWEEP_LEAVE_MS / 2, easing = Tempo.powerTwoIn))
        shown = text
        bar.animateTo(1f, tween(Tempo.SWEEP_GROW_MS, easing = Tempo.powerThreeInOut))
        opened.snapTo(1f)
        isRetracting = true
        bar.animateTo(0f, tween(Tempo.SWEEP_RETRACT_MS, easing = Tempo.powerThreeInOut))
    }
    Box(
        modifier.drawWithContent {
            val end = size.width * opened.value
            if (end > 0f) clipRect(right = end) { this@drawWithContent.drawContent() }
            val width = size.width * bar.value
            val overhang = size.height * 0.06f
            if (width > 0f) drawRect(accent, Offset(if (isRetracting) size.width - width else 0f, -overhang), Size(width, size.height + overhang * 2f))
        },
    ) { BasicText(shown, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip) }
}

// Mirrors Entrance in VADOS-GALLERY: a screen's first screenful lands as a short cascade in composition order; anything composed later by scrolling is simply there.
class Entrance {
    private val openedAt = SystemClock.uptimeMillis()
    private var composed = 0
    fun nextRank(): Int? = if (SystemClock.uptimeMillis() - openedAt > Tempo.ENTRANCE_WINDOW_MS) null else composed++.coerceAtMost(16)
}

private val LocalEntrance = staticCompositionLocalOf<Entrance?> { null }

@Composable
fun ProvideEntrance(content: @Composable () -> Unit) {
    val entrance = remember { Entrance() }
    CompositionLocalProvider(LocalEntrance provides entrance, content = content)
}

fun Modifier.entrance(): Modifier = composed {
    val entrance = LocalEntrance.current ?: return@composed this
    val rank = remember { entrance.nextRank() }
    val progress = remember { Animatable(if (rank == null) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (rank == null) return@LaunchedEffect
        kotlinx.coroutines.delay(rank * Tempo.ENTRANCE_STAGGER_MS.toLong())
        progress.animateTo(1f, tween(Tempo.ENTRANCE_MS, easing = Tempo.powerTwoOut))
    }
    val rise = with(LocalDensity.current) { 14.dp.toPx() }
    graphicsLayer {
        val shown = progress.value
        alpha = shown
        translationY = (1f - shown) * rise
        scaleX = 0.94f + 0.06f * shown
        scaleY = scaleX
    }
}
