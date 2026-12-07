package com.v.island

import com.v.island.bubble.Island
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import kotlin.math.roundToInt

class LockCover(
    private val context: Context,
    private val windowManager: WindowManager,
    private val onTouch: (MotionEvent) -> Unit,
) {
    private val image = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        imageAlpha = ((1f - KEYGUARD_SCRIM) * 255).roundToInt()
    }

    private val home = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        visibility = View.INVISIBLE
    }

    private val corner = CORNER_DP * context.resources.displayMetrics.density
    private var sheetBottom = 0f

    private val sheet = FrameLayout(context).apply {
        addView(image, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, -corner.roundToInt(), view.width, sheetBottom.roundToInt(), corner)
            }
        }
    }

    private val view: View = FrameLayout(context).apply {
        setBackgroundColor(Color.BLACK)
        addView(home, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        addView(sheet, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        visibility = View.GONE
    }

    private val params = layout(HIDDEN_FLAGS)

    /* One full-screen touch window took the press on the fingerprint sensor away from SystemUI, which saw the finger acquired and never authenticated it; the touch is four windows around the sensor, and a fifth over its square takes it from the keyguard too, since the unlock hold on the square has to work whatever the keyguard's trust. */
    private val blockers = List(5) {
        object : View(context) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                onTouch(event)
                return true
            }
        } to layout(HIDDEN_FLAGS)
    }

    var isShown = false
        private set
    private var isScreenOn = true
    private var reveal: AnimatorSet? = null

    private val reader = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val releaseAwake = Runnable { setAwake(false) }

    fun attach(width: Int, height: Int) {
        params.width = width
        params.height = height
        windowManager.addView(view, params)
        val sensorX = width / 2
        val sensorY = height - (SENSOR_FROM_BOTTOM_MM * PIXELS_PER_MM).roundToInt()
        val half = (SENSOR_SIDE_MM * PIXELS_PER_MM / 2f).roundToInt()
        val hole = Rect(sensorX - half, sensorY - half, sensorX + half, sensorY + half)
        /* The cover's windows reached both side edges, so Samsung's edge gestures and One Hand Operation+'s handles never heard a touch on the lock screen; a strip down either edge is left to the windows under the cover. */
        val strip = (EDGE_STRIP_DP * context.resources.displayMetrics.density).roundToInt()
        val rects = listOf(
            Rect(strip, 0, width - strip, hole.top),
            Rect(strip, hole.bottom, width - strip, height),
            Rect(strip, hole.top, hole.left, hole.bottom),
            Rect(hole.right, hole.top, width - strip, hole.bottom),
            hole,
        )
        blockers.forEachIndexed { index, (blocker, layout) ->
            val rect = rects[index]
            layout.x = rect.left
            layout.y = rect.top
            layout.width = rect.width()
            layout.height = rect.height()
            windowManager.addView(blocker, layout)
        }
        readWallpaper()
    }

    fun detach() {
        reader.shutdownNow()
        runCatching { windowManager.removeView(view) }
        blockers.forEach { (blocker, _) -> runCatching { windowManager.removeView(blocker) } }
    }

    fun show(isOn: Boolean) {
        if (isShown == isOn) return
        isShown = isOn
        view.animate().cancel()
        view.removeCallbacks(releaseAwake)
        applyBlockers()
        if (isOn) {
            view.alpha = 1f
            view.translationY = 0f
            view.visibility = View.VISIBLE
            if (isScreenOn) revealWallpaper() else coverWallpaper()
            return
        }
        setAwake(false)
        /* The cover faded in place on an unlock, so home came up under a still lock screen; an unlock lifts it off upward as it fades, while anything else covering the keyguard still just fades it. */
        if (Island.isLocked) {
            view.animate().alpha(0f).setDuration(FADE_MILLIS).withEndAction { view.visibility = View.GONE }.start()
            return
        }
        val ease = Ease.entries[Tuning.lockEase.index]
        view.animate()
            .alpha(0f)
            .translationY(-view.height * Tuning.lockLift.value)
            .setDuration(Tuning.lockExit.whole.toLong())
            .setInterpolator(android.view.animation.PathInterpolator(ease.x1, ease.y1, ease.x2, ease.y2))
            .withEndAction {
                view.visibility = View.GONE
                view.translationY = 0f
            }
            .start()
    }

    fun onScreen(isOn: Boolean) {
        if (isScreenOn == isOn) return
        isScreenOn = isOn
        if (!isOn) coverWallpaper() else if (isShown) revealWallpaper()
    }

    private fun coverWallpaper() {
        reveal?.cancel()
        image.alpha = 0f
        image.scaleX = REVEAL_ZOOM
        image.scaleY = REVEAL_ZOOM
    }

    private fun revealWallpaper() {
        coverWallpaper()
        val fade = ObjectAnimator.ofFloat(image, View.ALPHA, 0f, 1f).apply {
            duration = FADE_IN_MILLIS
            interpolator = PathInterpolator(0.3f, 0f, 0.4f, 1f)
        }
        val zoom = ObjectAnimator.ofPropertyValuesHolder(
            image,
            PropertyValuesHolder.ofFloat(View.SCALE_X, REVEAL_ZOOM, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, REVEAL_ZOOM, 1f),
        ).apply {
            duration = ZOOM_OUT_MILLIS
            interpolator = PathInterpolator(0.16f, 1f, 0.3f, 1f)
        }
        reveal = AnimatorSet().apply {
            playTogether(fade, zoom)
            start()
        }
    }

    private fun applyBlockers() {
        blockers.forEach { (blocker, layout) ->
            layout.flags = if (isShown) BLOCK_FLAGS else HIDDEN_FLAGS
            runCatching { windowManager.updateViewLayout(blocker, layout) }
        }
    }

    /* The keyguard never sees a touch on the cover, so its own timeout ran out mid-gesture; the cover holds the screen on for a while after every touch instead. */
    fun keepAwake() {
        if (!isShown) return
        setAwake(true)
        view.removeCallbacks(releaseAwake)
        view.postDelayed(releaseAwake, AWAKE_MILLIS)
    }

    fun setPull(travel: Float) {
        val rise = travel.coerceAtLeast(0f) * CLIP_FOLLOW * context.resources.displayMetrics.density
        val isClipped = rise > 0f
        if (isClipped && home.visibility != View.VISIBLE) {
            val blur = Tuning.unlockBlur.value.coerceAtLeast(0.01f)
            home.setRenderEffect(RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP))
            home.scaleX = Tuning.unlockScale.value
            home.scaleY = Tuning.unlockScale.value
        }
        home.visibility = if (isClipped) View.VISIBLE else View.INVISIBLE
        sheet.clipToOutline = isClipped
        sheetBottom = sheet.height - rise
        if (isClipped) sheet.invalidateOutline()
    }

    private val focusVeil = android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK).apply { alpha = 0 }

    fun setFocus(progress: Float) {
        /* A full-screen blur of the wallpaper lagged the focus even switched on at once; a faint black veil fades with the focus instead. */
        if (image.foreground == null) image.foreground = focusVeil
        focusVeil.alpha = (progress.coerceIn(0f, 1f) * FOCUS_DIM_ALPHA).roundToInt()
    }

    fun readWallpaper() {
        reader.execute {
            val wallpaper = WallpaperManager.getInstance(context)
            /* getDrawable handed back a downsampled, recompressed copy, so the cover's wallpaper read blurred and blocky beside Samsung's; the stored file is decoded whole instead. */
            val bitmap = runCatching {
                val file = wallpaper.getWallpaperFile(WallpaperManager.FLAG_LOCK) ?: wallpaper.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)
                file?.use { descriptor ->
                    BitmapFactory.decodeFileDescriptor(descriptor.fileDescriptor, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888; inScaled = false })
                }
            }.onFailure { android.util.Log.w("IslandBubble", "cover could not read the wallpaper file: $it") }.getOrNull()
            val drawable: Drawable? = bitmap?.let { BitmapDrawable(context.resources, it) }
                ?: runCatching { wallpaper.getDrawable(WallpaperManager.FLAG_LOCK) ?: wallpaper.getDrawable(WallpaperManager.FLAG_SYSTEM) }
                    .onFailure { android.util.Log.w("IslandBubble", "cover could not read the wallpaper: $it") }
                    .getOrNull()
            val homeBitmap = runCatching {
                wallpaper.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use { descriptor ->
                    BitmapFactory.decodeFileDescriptor(descriptor.fileDescriptor, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888; inScaled = false })
                }
            }.getOrNull()
            view.post {
                image.setImageDrawable(drawable)
                home.setImageDrawable(homeBitmap?.let { BitmapDrawable(context.resources, it) } ?: drawable)
            }
        }
    }

    private fun setAwake(isOn: Boolean) {
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        val flags = if (isOn) params.flags or flag else params.flags and flag.inv()
        if (flags == params.flags) return
        params.flags = flags
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun layout(flags: Int) = WindowManager.LayoutParams(
        0, 0,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        flags,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        windowAnimations = 0
        setCanPlayMoveAnimation(false)
    }

    companion object {
        /* How much darker the keyguard draws the lock wallpaper than the bitmap is; measured against Samsung's own lock screen with the escape. */
        private const val KEYGUARD_SCRIM = 0f
        private const val EDGE_STRIP_DP = 18f
        private const val AWAKE_MILLIS = 10_000L
        private const val FADE_MILLIS = 260L
        private const val FADE_IN_MILLIS = 560L
        private const val ZOOM_OUT_MILLIS = 860L
        private const val REVEAL_ZOOM = 1.16f
        private const val FOCUS_DIM_ALPHA = 13f
        private const val CORNER_DP = 28f
        private const val CLIP_FOLLOW = 0.6f
        /* Measured on the phone: /sys/class/fingerprint/fingerprint/position reads 30.87 mm from the bottom edge, centred, a 14.8 mm active square; the panel is 416 ppi. Mirrored in MainBubble.LOCK_FLOOR. */
        private const val SENSOR_FROM_BOTTOM_MM = 30.87f
        private const val SENSOR_SIDE_MM = 15f
        private const val PIXELS_PER_MM = 416f / 25.4f

        private const val BLOCK_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        private const val HIDDEN_FLAGS = BLOCK_FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }
}
