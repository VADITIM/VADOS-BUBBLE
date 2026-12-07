package com.v.island

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlin.math.pow
import kotlin.math.roundToInt

enum class Ease(val label: String, val easing: Easing) {
    Emphasized("Emphasized", CubicBezierEasing(0.2f, 0f, 0f, 1f)),
    Standard("Standard", CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
    InOut("In-out", CubicBezierEasing(0.55f, 0f, 0.45f, 1f)),
    Sweep("Sweep", CubicBezierEasing(0.65f, 0f, 0.35f, 1f)),
    Overshoot("Overshoot", CubicBezierEasing(0.22f, 1.12f, 0.36f, 1f)),
    Linear("Linear", LinearEasing),
}

class Knob(val key: String, val label: String, val note: String, val low: Float, val high: Float, val default: Float, val decimals: Int) {
    var value by mutableFloatStateOf(default)
    val whole get() = value.roundToInt()

    fun snap(raw: Float): Float {
        val factor = 10f.pow(decimals)
        return ((raw.coerceIn(low, high) * factor).roundToInt() / factor)
    }

    fun text() = if (decimals == 0) whole.toString() else "%.${decimals}f".format(value)
}

class EaseKnob(val key: String, val label: String, val note: String, val default: Ease) {
    var index by mutableIntStateOf(default.ordinal)
    val easing get() = Ease.entries[index].easing
}

enum class Preview { Arrive, Leave, Grow, Retract, Spring, Recede }

class TuningSection(val title: String, val preview: Preview, val knobs: List<Knob>, val eases: List<EaseKnob> = emptyList())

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

    val homeDamping = Knob("homeDamping", "Damping", "The higher the value, the less the launcher vibrates.", 0.2f, 1f, 0.78f, 2)
    val homeLandDamping = Knob("homeLandDamping", "Landing damping", "Damping of the drawer and dots as they land.", 0.2f, 1f, 0.55f, 2)
    val homeSnapDamping = Knob("homeSnapDamping", "Closing damping", "Damping of a pull as it closes.", 0.2f, 1f, 0.6f, 2)
    val homeStiffness = Knob("homeStiffness", "Stiffness", "The higher the value, the faster the launcher moves.", 50f, 1500f, 420f, 0)

    val recedeShrink = Knob("recedeShrink", "Shrink", "How far home shrinks as an app opens over it.", 0f, 0.3f, 0.08f, 2)
    val recedeDuration = Knob("recedeDuration", "Duration", "How long home takes to recede, in ms.", 0f, 900f, 260f, 0)
    val recedeEase = EaseKnob("recedeEase", "Interpolator", "The curve home recedes on.", Ease.Standard)
    val wallpaperZoom = Knob("wallpaperZoom", "Wallpaper zoom", "How far the wallpaper zooms as home recedes.", 0f, 1f, 0.5f, 2)

    val sections = listOf(
        TuningSection("Main → Now", Preview.Arrive, listOf(arriveDamping, arriveStiffness, arriveLaunch, arriveSwell)),
        TuningSection("Now → Main", Preview.Leave, listOf(windUp, windBack, pull, leaveBend), listOf(pullEase)),
        TuningSection("Now → App", Preview.Grow, listOf(appGrow, appFade), listOf(appEase)),
        TuningSection("App → Now", Preview.Retract, listOf(retract, retractFade), listOf(retractEase)),
        TuningSection("Launcher motion", Preview.Spring, listOf(homeDamping, homeLandDamping, homeSnapDamping, homeStiffness)),
        TuningSection("Home recede", Preview.Recede, listOf(recedeShrink, recedeDuration, wallpaperZoom), listOf(recedeEase)),
    )

    fun attach(context: Context) {
        if (store != null) return
        val opened = context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        store = opened
        sections.forEach { section ->
            section.knobs.forEach { it.value = opened.getFloat(it.key, it.default) }
            section.eases.forEach { it.index = opened.getInt(it.key, it.default.ordinal).coerceIn(0, Ease.entries.size - 1) }
        }
    }

    fun save(knob: Knob) {
        store?.edit()?.putFloat(knob.key, knob.value)?.apply()
    }

    fun choose(knob: EaseKnob, ease: Ease) {
        knob.index = ease.ordinal
        store?.edit()?.putInt(knob.key, ease.ordinal)?.apply()
    }

    fun reset() {
        sections.forEach { section ->
            section.knobs.forEach { it.value = it.default }
            section.eases.forEach { it.index = it.default.ordinal }
        }
        store?.edit()?.clear()?.apply()
    }
}
