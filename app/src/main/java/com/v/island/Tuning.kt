package com.v.island

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

/* The Motion screen's previews (settings/MotionScreen.kt) draw the same four control points the animations run on. */
enum class Ease(val label: String, val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
    Emphasized("Emphasized", 0.2f, 0f, 0f, 1f),
    Standard("Standard", 0.4f, 0f, 0.2f, 1f),
    InOut("In-out", 0.55f, 0f, 0.45f, 1f),
    Sweep("Sweep", 0.65f, 0f, 0.35f, 1f),
    Overshoot("Overshoot", 0.22f, 1.12f, 0.36f, 1f),
    Linear("Linear", 0f, 0f, 1f, 1f);

    val easing: Easing = CubicBezierEasing(x1, y1, x2, y2)
}

class Knob(val key: String, val label: String, val note: String, val low: Float, val high: Float, val default: Float, val decimals: Int) {
    var value by mutableFloatStateOf(default)
    val whole get() = value.roundToInt()
}

class EaseKnob(val key: String, val label: String, val note: String, val default: Ease) {
    var index by mutableIntStateOf(default.ordinal)
    val easing get() = Ease.entries[index].easing
}

class Entry(val scale: Knob, val damping: Knob, val stiffness: Knob, val fade: Knob, val iconRise: Knob, val iconScale: Knob, val iconStiffness: Knob, val iconStagger: Knob, val iconDamping: Knob, val zoom: Knob)

class TuningSection(val group: String, val title: String, val preview: String, val knobs: List<Knob>, val eases: List<EaseKnob> = emptyList())

object Tuning {
    private const val STORE = "tuning"
    private var store: SharedPreferences? = null

    val arriveDamping = Knob("arriveDamping", "Damping", "The higher the value, the less it overshoots the Now pill.", 0.2f, 1f, 0.55f, 2)
    val arriveStiffness = Knob("arriveStiffness", "Stiffness", "The higher the value, the faster it flies out of Main.", 30f, 600f, 110f, 0)
    val arriveLaunch = Knob("arriveLaunch", "Launch", "The speed it leaves Main with.", 0f, 10f, 3f, 1)
    val arriveSwell = Knob("arriveSwell", "Landing swell", "How far it swells as it lands.", 1f, 1.4f, 1.14f, 2)

    val windUp = Knob("windUp", "Wind-up", "How long it draws back before the shot, in ms.", 0f, 600f, 200f, 0)
    val windBack = Knob("windBack", "Draw-back", "How far it draws back, in dp.", 0f, 40f, 10f, 0)
    val pull = Knob("pull", "Duration", "How long the flight into Main takes, in ms.", 120f, 1200f, 440f, 0)
    val leaveBend = Knob("leaveBend", "Arc", "How far the flight bows off a straight line.", 0f, 0.8f, 0.3f, 2)
    val pullEase = EaseKnob("pullEase", "Interpolator", "The curve the flight into Main follows.", Ease.InOut)

    val appGrow = Knob("appGrow", "Duration", "How long the app takes to grow out of the Now pill, in ms.", 100f, 1200f, 360f, 0)
    val appFade = Knob("appFade", "Pill fade", "The share of the growth over which the pill fades out.", 0.05f, 1f, 0.5f, 2)
    val appEase = EaseKnob("appEase", "Interpolator", "The curve the app grows on.", Ease.Emphasized)

    val retract = Knob("retract", "Duration", "How long the app takes to retract into the Now pill, in ms.", 100f, 1400f, 520f, 0)
    val retractFade = Knob("retractFade", "Pill fade-in", "How long the pill takes to appear over the app, in ms.", 0f, 500f, 90f, 0)
    val retractEase = EaseKnob("retractEase", "Interpolator", "The curve the app retracts on.", Ease.Emphasized)

    val fieldOpenDamping = Knob("fieldOpenDamping", "Opening damping", "The higher the value, the less the field bounces as it opens.", 0.2f, 1f, 0.55f, 2)
    val fieldCloseDamping = Knob("fieldCloseDamping", "Closing damping", "The higher the value, the less the pill bounces as it comes back.", 0.2f, 1f, 0.6f, 2)
    val fieldStiffness = Knob("fieldStiffness", "Stiffness", "The higher the value, the faster the pill becomes the field.", 50f, 1500f, 420f, 0)

    val nowResize = Knob("nowResize", "Duration", "How long the pill takes to open and close on home, in ms.", 100f, 900f, 340f, 0)
    val nowCornerDamping = Knob("nowCornerDamping", "Corner damping", "Damping of the dock corners making room for the open pill.", 0.2f, 1f, 0.78f, 2)
    val nowCornerStiffness = Knob("nowCornerStiffness", "Corner stiffness", "Stiffness of the dock corners making room for the open pill.", 50f, 1500f, 420f, 0)

    val homeDamping = Knob("homeDamping", "Damping", "Icons sliding to a new cell, the drawer closing, sheets and search panels. The higher, the less they vibrate.", 0.2f, 1f, 0.78f, 2)
    val homeLandDamping = Knob("homeLandDamping", "Landing damping", "The drawer and home landing after a pull, and the page dots popping. The higher, the less they bounce.", 0.2f, 1f, 0.55f, 2)
    val homeStiffness = Knob("homeStiffness", "Stiffness", "The higher the value, the faster the launcher moves.", 50f, 1500f, 420f, 0)

    val recedeShrink = Knob("recedeShrink", "Shrink", "How far home shrinks as an app opens over it.", 0f, 0.3f, 0.08f, 2)
    val recedeDuration = Knob("recedeDuration", "Duration", "How long home takes to recede, in ms.", 0f, 900f, 260f, 0)
    val recedeEase = EaseKnob("recedeEase", "Interpolator", "The curve home recedes on.", Ease.Standard)
    val wallpaperZoom = Knob("wallpaperZoom", "Wallpaper zoom", "How far the wallpaper zooms as home recedes or search opens.", 0f, 1f, 0.5f, 2)

    val lockExit = Knob("lockExit", "Lock exit", "How long the lock wallpaper takes to slide out past the top once unlocked, by fingerprint or by a released pull, in ms.", 60f, 1200f, 420f, 0)
    val lockEase = EaseKnob("lockEase", "Lock interpolator", "The curve the lock wallpaper slides out on.", Ease.Emphasized)
    val lockBlur = Knob("lockBlur", "Lock blur", "How blurred the lock wallpaper gets as it is pulled and slid away, in px.", 0f, 60f, 10f, 0)
    val unlockScale = Knob("unlockScale", "Home scale", "The size home starts at before it settles to 1.", 0.3f, 2.5f, 1.1f, 2)
    val unlockDamping = Knob("unlockDamping", "Home damping", "The higher the value, the less home overshoots as it settles.", 0.2f, 1f, 0.82f, 2)
    val unlockStiffness = Knob("unlockStiffness", "Home speed", "The stiffness of home and the wallpaper settling; the higher, the faster.", 20f, 1500f, 240f, 0)
    val unlockFade = Knob("unlockFade", "Home fade-in", "How long home takes to come into full opacity, in ms.", 0f, 1000f, 160f, 0)
    val iconRise = Knob("iconRise", "Icon offset", "How far below its cell each icon starts, in dp; negative starts above.", -400f, 400f, 24f, 0)
    val iconScale = Knob("iconScale", "Icon scale", "The size each icon starts at before it settles to 1.", 0f, 3f, 0.9f, 2)
    val iconStiffness = Knob("iconStiffness", "Icon speed", "The stiffness of the icons settling; the higher, the faster.", 20f, 1500f, 240f, 0)
    val iconStagger = Knob("iconStagger", "Icon stagger", "How much later the outermost icons land than the middle ones, in ms.", 0f, 800f, 120f, 0)
    val iconDamping = Knob("iconDamping", "Icon damping", "The higher the value, the crisper the icons lock into the grid.", 0.2f, 1f, 0.72f, 2)
    val unlockBlur = Knob("unlockBlur", "Wallpaper blur", "How blurred home's wallpaper shows under the unlock pull; it clears as the lock wallpaper slides off, in px.", 0f, 60f, 10f, 0)
    val unlockZoom = Knob("unlockZoom", "Wallpaper zoom", "How far zoomed the wallpaper starts.", 0f, 1f, 0.6f, 2)

    val exitScale = Knob("exitScale", "Home scale", "The size home starts at when an app is left, before it settles to 1.", 0.3f, 2.5f, 0.92f, 2)
    val exitDamping = Knob("exitDamping", "Home damping", "The higher the value, the less home overshoots as it settles.", 0.2f, 1f, 0.78f, 2)
    val exitStiffness = Knob("exitStiffness", "Home speed", "The stiffness of home and the wallpaper settling; the higher, the faster.", 20f, 1500f, 420f, 0)
    val exitFade = Knob("exitFade", "Home fade-in", "How long home takes to come into full opacity, in ms.", 0f, 1000f, 0f, 0)
    val exitIconRise = Knob("exitIconRise", "Icon offset", "How far below its cell each icon starts, in dp; negative starts above.", -400f, 400f, 0f, 0)
    val exitIconScale = Knob("exitIconScale", "Icon scale", "The size each icon starts at before it settles to 1.", 0f, 3f, 1f, 2)
    val exitIconStiffness = Knob("exitIconStiffness", "Icon speed", "The stiffness of the icons settling; the higher, the faster.", 20f, 1500f, 420f, 0)
    val exitIconStagger = Knob("exitIconStagger", "Icon stagger", "How much later the outermost icons land than the middle ones, in ms.", 0f, 800f, 0f, 0)
    val exitIconDamping = Knob("exitIconDamping", "Icon damping", "The higher the value, the crisper the icons lock into the grid.", 0.2f, 1f, 0.78f, 2)
    val exitZoom = Knob("exitZoom", "Wallpaper zoom", "How far zoomed the wallpaper starts.", 0f, 1f, 0.5f, 2)

    val mergeLift = Knob("mergeLift", "Lift", "How far Main is knocked up as the Now pill melts into it, in dp.", 0f, 40f, 12f, 0)
    val mergeDuration = Knob("mergeDuration", "Duration", "How long the knock and the recoil take together, in ms.", 100f, 1200f, 300f, 0)
    val mergeHit = Knob("mergeHit", "Hit share", "The share of the duration spent being pushed before Main springs back.", 0.05f, 0.9f, 0.35f, 2)
    val mergeStretch = Knob("mergeStretch", "Stretch", "How far Main widens under the push.", 0f, 0.3f, 0.06f, 2)
    val mergeSquash = Knob("mergeSquash", "Squash", "How much of the stretch Main loses in height.", 0f, 2f, 0.6f, 2)
    val mergeRecoil = Knob("mergeRecoil", "Recoil overshoot", "How far Main wobbles past rest as it springs back; 1 is none.", 1f, 2.5f, 1.5f, 2)

    val openDuration = Knob("openDuration", "Duration", "How long Main takes to grow into a mod, in ms.", 100f, 1200f, 340f, 0)
    val openLongDuration = Knob("openLongDuration", "Large box duration", "How long Main takes to grow into the menu, the player and the other large boxes, in ms.", 100f, 1200f, 460f, 0)
    val openOvershoot = Knob("openOvershoot", "Overshoot", "How far Main grows past the open box before it settles; 1 is none.", 1f, 2.5f, 1.5f, 2)
    val openSwell = Knob("openSwell", "Shoot-out swell", "How far a live mod's pill swells as the menu or a card drops out of it.", 0f, 0.4f, 0.1f, 2)
    val openSwellDuration = Knob("openSwellDuration", "Swell duration", "How long the swell takes to settle, in ms.", 100f, 1200f, 460f, 0)

    val closeDuration = Knob("closeDuration", "Duration", "How long a mod takes to shrink back into Main, in ms.", 100f, 1200f, 340f, 0)
    val closeLongDuration = Knob("closeLongDuration", "Large box duration", "How long the menu, the player and the other large boxes take to shrink back, in ms.", 100f, 1200f, 460f, 0)
    val closeOvershoot = Knob("closeOvershoot", "Overshoot", "How far Main shrinks past its pill before it settles; 1 is none.", 1f, 2.5f, 1.18f, 2)

    val secondaryDuration = Knob("secondaryDuration", "Duration", "How long Main takes to resize when a second mod joins or leaves it, in ms.", 100f, 1200f, 340f, 0)
    val secondaryOvershoot = Knob("secondaryOvershoot", "Overshoot", "How far Main resizes past its new width before it settles; 1 is none.", 1f, 2.5f, 1.7f, 2)

    val unlockEntry =Entry(unlockScale, unlockDamping, unlockStiffness, unlockFade, iconRise, iconScale, iconStiffness, iconStagger, iconDamping, unlockZoom)
    val exitEntry = Entry(exitScale, exitDamping, exitStiffness, exitFade, exitIconRise, exitIconScale, exitIconStiffness, exitIconStagger, exitIconDamping, exitZoom)

    val sections = listOf(
        TuningSection("Now pill", "Main → Now", "arrive", listOf(arriveDamping, arriveStiffness, arriveLaunch, arriveSwell)),
        TuningSection("Now pill", "Now → Main", "leave", listOf(windUp, windBack, pull, leaveBend), listOf(pullEase)),
        TuningSection("Now pill", "Now → App", "grow", listOf(appGrow, appFade), listOf(appEase)),
        TuningSection("Now pill", "App → Now", "retract", listOf(retract, retractFade), listOf(retractEase)),
        TuningSection("Now pill", "Now → Search field", "field", listOf(fieldOpenDamping, fieldCloseDamping, fieldStiffness)),
        TuningSection("Now pill", "Open and close on home", "resize", listOf(nowResize, nowCornerDamping, nowCornerStiffness)),
        TuningSection("Main pill", "Now merges into Main", "merge", listOf(mergeLift, mergeDuration, mergeHit, mergeStretch, mergeSquash, mergeRecoil)),
        TuningSection("Main pill", "Mod opens", "modOpen", listOf(openDuration, openLongDuration, openOvershoot, openSwell, openSwellDuration)),
        TuningSection("Main pill", "Mod closes", "modClose", listOf(closeDuration, closeLongDuration, closeOvershoot)),
        TuningSection("Main pill", "Second mod", "secondary", listOf(secondaryDuration, secondaryOvershoot)),
        TuningSection("Launcher", "Icons and drawer", "launcher", listOf(homeDamping, homeLandDamping, homeStiffness)),
        TuningSection("Launcher", "Home recede", "recede", listOf(recedeShrink, recedeDuration, wallpaperZoom), listOf(recedeEase)),
        TuningSection("Launcher", "Unlock", "unlock", listOf(lockExit, lockBlur, unlockScale, unlockDamping, unlockStiffness, unlockFade, iconRise, iconScale, iconStiffness, iconStagger, iconDamping, unlockBlur, unlockZoom), listOf(lockEase)),
        TuningSection("Launcher", "App exit", "exit", listOf(exitScale, exitDamping, exitStiffness, exitFade, exitIconRise, exitIconScale, exitIconStiffness, exitIconStagger, exitIconDamping, exitZoom)),
    )

    private val knobs get() = sections.flatMap { it.knobs }
    private val eases get() = sections.flatMap { it.eases }

    fun attach(context: Context) {
        if (store != null) return
        val opened = context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        store = opened
        knobs.forEach { it.value = opened.getFloat(it.key, it.default).coerceIn(it.low, it.high) }
        eases.forEach { it.index = opened.getInt(it.key, it.default.ordinal).coerceIn(0, Ease.entries.size - 1) }
    }

    fun set(key: String, value: Float) {
        val knob = knobs.firstOrNull { it.key == key } ?: return
        knob.value = value.coerceIn(knob.low, knob.high)
        store?.edit()?.putFloat(key, knob.value)?.apply()
    }

    fun choose(key: String, index: Int) {
        val knob = eases.firstOrNull { it.key == key } ?: return
        knob.index = index.coerceIn(0, Ease.entries.size - 1)
        store?.edit()?.putInt(key, knob.index)?.apply()
    }

    fun reset(section: Int) {
        val chosen = sections.getOrNull(section) ?: return
        val editor = store?.edit()
        chosen.knobs.forEach {
            it.value = it.default
            editor?.remove(it.key)
        }
        chosen.eases.forEach {
            it.index = it.default.ordinal
            editor?.remove(it.key)
        }
        editor?.apply()
    }

    /* Settled share of a spring from 0 to 1 after `milliseconds`, for motions that stagger one spring across many elements off a single clock. */
    fun springAt(milliseconds: Float, damping: Float, stiffness: Float): Float =
        if (milliseconds <= 0f) 0f else FloatSpringSpec(damping, stiffness, SETTLED).getValueFromNanos((milliseconds * 1_000_000f).toLong(), 0f, 1f, 0f)

    fun overshoot(reach: Float): Easing = CubicBezierEasing(0.2f, reach, 0.35f, 1f)

    private const val SETTLED = 0.0005f
}
