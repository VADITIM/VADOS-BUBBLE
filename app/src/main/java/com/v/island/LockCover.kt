package com.v.island

import android.animation.ValueAnimator
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import kotlin.math.hypot
import kotlin.math.roundToInt

class LockCover(
    private val context: Context,
    private val windowManager: WindowManager,
    private val onTouch: (MotionEvent) -> Unit,
) {
    private val image = RevealImage(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        imageAlpha = ((1f - KEYGUARD_SCRIM) * 255).roundToInt()
    }

    private val view: View = FrameLayout(context).apply {
        setBackgroundColor(Color.BLACK)
        addView(image, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        visibility = View.GONE
    }

    private val params = layout(HIDDEN_FLAGS)

    /* One full-screen touch window took the press on the fingerprint sensor away from SystemUI, which saw the finger acquired and never authenticated it; the touch is four windows around the sensor, and the sensor's square reaches the keyguard. */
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
    private var isSensorClosed = false
    private var isScreenOn = true
    private var reveal: ValueAnimator? = null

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
            view.visibility = View.VISIBLE
            if (isScreenOn) revealWallpaper() else coverWallpaper()
            return
        }
        setAwake(false)
        view.animate().alpha(0f).setDuration(FADE_MILLIS).withEndAction { view.visibility = View.GONE }.start()
    }

    fun onScreen(isOn: Boolean) {
        if (isScreenOn == isOn) return
        isScreenOn = isOn
        if (!isOn) coverWallpaper() else if (isShown) revealWallpaper()
    }

    private fun coverWallpaper() {
        reveal?.cancel()
        image.reveal = 0f
    }

    private fun revealWallpaper() {
        reveal?.cancel()
        reveal = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = REVEAL_MILLIS
            interpolator = PathInterpolator(0.42f, 0f, 0.58f, 1f)
            addUpdateListener { image.reveal = it.animatedValue as Float }
            start()
        }
    }

    fun closeSensor(isClosed: Boolean) {
        if (isSensorClosed == isClosed) return
        isSensorClosed = isClosed
        applyBlockers()
    }

    private fun applyBlockers() {
        blockers.forEachIndexed { index, (blocker, layout) ->
            layout.flags = if (isShown && (index < SENSOR_INDEX || isSensorClosed)) BLOCK_FLAGS else HIDDEN_FLAGS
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
            view.post { image.setImageDrawable(drawable) }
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
        private const val SENSOR_INDEX = 4
        private const val EDGE_STRIP_DP = 18f
        private const val AWAKE_MILLIS = 10_000L
        private const val FADE_MILLIS = 260L
        private const val REVEAL_MILLIS = 760L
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

private class RevealImage(context: Context) : ImageView(context) {
    var reveal = 1f
        set(value) {
            field = value
            invalidate()
        }

    private val feather = FEATHER_DP * resources.displayMetrics.density
    private val shape = Matrix()
    private val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }

    override fun onDraw(canvas: Canvas) {
        if (reveal >= 1f) return super.onDraw(canvas)
        if (reveal <= 0f) return
        val width = width.toFloat()
        val height = height.toFloat()
        val reach = hypot(0.5f, ORIGIN_FROM_TOP)
        val radiusX = reveal * (reach * width + feather)
        val radiusY = radiusX * height / width
        val solid = ((radiusX - feather) / radiusX).coerceIn(0f, 1f)
        shape.setScale(radiusX, radiusY)
        shape.postTranslate(width / 2f, height * ORIGIN_FROM_TOP)
        mask.shader = RadialGradient(0f, 0f, 1f, intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT), floatArrayOf(0f, solid, 1f), Shader.TileMode.CLAMP).apply { setLocalMatrix(shape) }
        val layer = canvas.saveLayer(0f, 0f, width, height, null)
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width, height, mask)
        canvas.restoreToCount(layer)
    }

    companion object {
        private const val ORIGIN_FROM_TOP = 0.8f
        private const val FEATHER_DP = 40f
    }
}
