package com.v.island.keyboard

import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import com.v.island.Preferences

// Mirrors KEY_FEELS in settings/Fields.kt, in the same order: the preference is an index into this list.
enum class KeyFeel(private val steps: List<Step>) {
    Off(emptyList()),
    Tick(listOf(Step(Composition.PRIMITIVE_TICK))),
    SoftTick(listOf(Step(Composition.PRIMITIVE_LOW_TICK))),
    Click(listOf(Step(Composition.PRIMITIVE_CLICK))),
    Double(listOf(Step(Composition.PRIMITIVE_CLICK), Step(Composition.PRIMITIVE_TICK, 0.6f, 40))),
    Triple(listOf(Step(Composition.PRIMITIVE_TICK), Step(Composition.PRIMITIVE_TICK, 0.7f, 30), Step(Composition.PRIMITIVE_TICK, 0.5f, 30))),
    Bubble(listOf(Step(Composition.PRIMITIVE_LOW_TICK, 0.6f), Step(Composition.PRIMITIVE_CLICK, 1f, 25))),
    Rise(listOf(Step(Composition.PRIMITIVE_QUICK_RISE))),
    Fall(listOf(Step(Composition.PRIMITIVE_QUICK_FALL))),
    Spin(listOf(Step(Composition.PRIMITIVE_SPIN))),
    Thud(listOf(Step(Composition.PRIMITIVE_THUD)));

    fun effect(strength: Float): VibrationEffect? {
        if (steps.isEmpty()) return null
        val composition = VibrationEffect.startComposition()
        steps.forEach { composition.addPrimitive(it.primitive, (it.scale * strength).coerceIn(0f, 1f), it.delay) }
        return composition.compose()
    }

    private class Step(val primitive: Int, val scale: Float = 1f, val delay: Int = 0)

    companion object {
        fun of(index: Int) = entries[index.coerceIn(0, entries.lastIndex)]
    }
}

enum class FeelFor(val feelKey: String, val strengthKey: String) {
    Keys(Preferences.KEYBOARD_VIBRATION, Preferences.KEYBOARD_VIBRATION_STRENGTH),
    Space(Preferences.KEYBOARD_VIBRATION_SPACE, Preferences.KEYBOARD_VIBRATION_SPACE_STRENGTH),
    FunctionKeys(Preferences.KEYBOARD_VIBRATION_FUNCTION, Preferences.KEYBOARD_VIBRATION_FUNCTION_STRENGTH),
    Swipe(Preferences.KEYBOARD_VIBRATION_SWIPE, Preferences.KEYBOARD_VIBRATION_SWIPE_STRENGTH),
    TwoFingers(Preferences.KEYBOARD_VIBRATION_TWO_FINGERS, Preferences.KEYBOARD_VIBRATION_TWO_FINGERS_STRENGTH),
}

val Key.feelFor
    get() = when (this) {
        is Key.Character -> FeelFor.Keys
        Key.Space -> FeelFor.Space
        else -> FeelFor.FunctionKeys
    }
