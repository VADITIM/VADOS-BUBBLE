package com.v.island.keyboard

import android.os.VibrationEffect
import android.os.VibrationEffect.Composition

// Mirrors the Typing vibration labels in panel.html, in the same order: the preference is an index into this list.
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
