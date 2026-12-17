package com.v.island.vas

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Haptic { Tap, Expand, Dismiss, Release, Toggle, Snap, Thud }

object Haptics {
    private var context: Context? = null
    private var hum: Job? = null

    fun attach(context: Context) {
        this.context = context.applicationContext
    }

    fun play(effect: VibrationEffect) {
        context?.getSystemService(VibratorManager::class.java)?.defaultVibrator?.vibrate(effect)
    }

    fun startHum(scope: CoroutineScope, level: () -> Float) {
        hum?.cancel()
        hum = scope.launch {
            while (true) {
                val scale = level().coerceIn(0f, 1f)
                if (scale > 0f) play(VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale).compose())
                delay(HUM_GAP)
            }
        }
    }

    fun stopHum() {
        hum?.cancel()
        hum = null
    }

    fun play(haptic: Haptic) {
        val vibrator = context?.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        val effect = when (haptic) {
            Haptic.Toggle -> VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.45f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 40)
                .compose()
            Haptic.Snap -> VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.6f, 70)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.3f, 60)
                .compose()
            Haptic.Thud -> VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.75f)
                .compose()
            Haptic.Tap -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            Haptic.Expand -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
            Haptic.Dismiss -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
            Haptic.Release -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        }
        vibrator.vibrate(effect)
    }

    private const val HUM_GAP = 30L
}
