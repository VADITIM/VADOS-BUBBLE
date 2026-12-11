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
                outline.setRoundRect(0, -corner.roundToInt(), view.width, sheetBottom.roundToInt().coerceAtLeast(0), corner)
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
            exit?.cancel()
            exit = null
            isUnlocking = false
            view.alpha = 1f
            view.setBackgroundColor(Color.BLACK)
            settleSlice()
            view.visibility = View.VISIBLE
            if (isScreenOn) revealWallpaper() else coverWallpaper()
            return
        }
        setAwake(false)
        if (Island.isLocked && !isUnlocking) {
            view.animate().alpha(0f).setDuration(FADE_MILLIS).withEndAction { view.visibility = View.GONE }.start()
            return
        }
        /* The released pull and the fingerprint faded the lock wallpaper in place; an unlock carries the slice's rounded edge on up past the top, crossing its blur over to home's. */
        /* The home layer faded out over the window's black background, so the slide-out ended on a black frame before the cover went; the black goes as the slide starts, and the real home shows through instead. */
        view.background = null
        hasUnlocked = true
        /* An unlock into an app after a long lock still read as locked as the slide began, so it slid home's wallpaper in with home's entry held under it and swapped to the app's shot halfway; the destination is settled once here, and home's entry is only armed when home is where it lands. */
        chooseStandIn()
        if (!isShowingApp) {
            Island.now.isUnlockHeld = true
            Island.now.home?.holdUnlock()
        }
        val ease = Ease.entries[Tuning.lockEase.index]
        /* A fingerprint slid the edge the whole height in the time a released pull slides the rest of it, so the home copy was barely seen; an unpulled exit takes longer. */
        val stretch = if (rise > 0f) 1f else UNPULLED_EXIT_STRETCH
        exit = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = (Tuning.lockExit.whole * stretch).toLong()
            interpolator = PathInterpolator(ease.x1, ease.y1, ease.x2, ease.y2)
            addUpdateListener {
                leave = it.animatedValue as Float
                if (isKeyguardGone) releaseHome()
                applySlice()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (exit !== animation) return
                    exit = null
                    leaveWhenHomePlays(android.os.SystemClock.uptimeMillis() + HOME_WAIT_MILLIS)
                }
            })
            start()
        }
    }

    /* The stand-in went the frame the edge passed the top, while after a fingerprint the keyguard was still fading its own lock wallpaper out underneath, which showed through and faded a second time; the stand-in stays until the user is present and the keyguard's window has gone. */
    private val isKeyguardGone get() = isUserPresent && !isKeyguardDrawn

    private fun leaveWhenHomePlays(deadline: Long) {
        if (isShown) return
        applySlice()
        if (!isKeyguardGone && android.os.SystemClock.uptimeMillis() < deadline) return view.postOnAnimation { leaveWhenHomePlays(deadline) }
        releaseHome()
        view.postOnAnimation {
            if (isShown || exit != null) return@postOnAnimation
            view.visibility = View.GONE
            settleSlice()
        }
    }

    fun onScreen(isOn: Boolean) {
        if (isScreenOn == isOn) return
        isScreenOn = isOn
        if (!isOn) hasUnlocked = false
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

    /* The pull's slice stood a fixed share of the travel behind the finger and froze on release; it is a spring chasing the travel plus a lead by the pull's speed, with no end to how far it goes. */
    var isUnlocking = false
    var isUserPresent = false
    var hasUnlocked = false
        private set
    private var exit: android.animation.ValueAnimator? = null
    private var leave = 0f
    private var travel = 0f
    private var travelAt = 0L
    private var speed = 0f
    private var rise = 0f
    private var riseVelocity = 0f
    private var frameAt = 0L
    private var isStepping = false
    private var homeBlur = -1f
    private var lockBlur = -1f
    private var wasSliced = false
    private var wallpaperStandIn: Drawable? = null
    private var isShowingApp = false
    var isKeyguardDrawn = true
    var appShot: Bitmap? = null
        private set

    fun setPull(pulled: Float) {
        val now = android.os.SystemClock.uptimeMillis()
        val elapsed = (now - travelAt).coerceAtLeast(1L) / 1000f
        if (travelAt != 0L && elapsed < SPEED_GAP) speed += ((pulled - travel) / elapsed - speed) * SPEED_SMOOTHING
        else speed = 0f
        travel = pulled.coerceAtLeast(0f)
        travelAt = now
        if (travel <= 0f) speed = 0f
        if (isStepping) return
        isStepping = true
        frameAt = 0L
        view.postOnAnimation(::step)
    }

    private fun step() {
        val now = System.nanoTime()
        val dt = if (frameAt == 0L) 1f / 120f else ((now - frameAt) / 1_000_000_000f).coerceAtMost(LONGEST_STEP)
        frameAt = now
        val density = context.resources.displayMetrics.density
        if (android.os.SystemClock.uptimeMillis() - travelAt > SPEED_GAP * 1000f) speed = 0f
        val pulled = (travel + speed.coerceAtLeast(0f) * SPEED_LEAD) * density
        /* The pull is cleared while the slide-out still runs, and the slice sank back down under the leaving wallpaper; it never falls back once unlocked. */
        val target = if (exit != null) maxOf(pulled, rise) else pulled
        riseVelocity += (SLICE_STIFFNESS * (target - rise) - 2f * SLICE_DAMPING * kotlin.math.sqrt(SLICE_STIFFNESS) * riseVelocity) * dt
        rise += riseVelocity * dt
        if (target <= 0f && rise < 0.5f && kotlin.math.abs(riseVelocity) < 1f) {
            rise = 0f
            riseVelocity = 0f
        }
        applySlice()
        isStepping = rise != 0f || target != 0f
        if (isStepping) view.postOnAnimation(::step)
    }

    private fun applySlice() {
        val height = sheet.height.toFloat()
        val shown = rise.coerceAtLeast(0f)
        /* Once the slide had ended a fingerprint's slice was taken for unsliced, so the lock wallpaper came back whole over the screen until the cover went; a slice that has left stays sliced. */
        val isSliced = shown > 0f || exit != null || leave > 0f
        if (isSliced && !wasSliced) chooseStandIn()
        /* An app gone while locked unlocked into home under the app's shot, which overlapped home's entry; home resuming in front takes the shot down and plays home's entry. */
        if (isShowingApp && Island.now.home?.isInFront == true) {
            chooseStandIn()
            if ((exit != null || leave > 0f) && Island.now.home?.isUnlocking != true) Island.now.home?.holdUnlock()
        }
        wasSliced = isSliced
        val pulled = 1f - kotlin.math.exp(-shown / (height * BLUR_REACH).coerceAtLeast(1f))
        val crossed = pulled + (1f - pulled) * leave
        /* A released pull and a fingerprint slid the lock wallpaper up and away, where the pull had drawn home's wallpaper rising over it; the slice's edge carries on rising to the top over a still lock wallpaper instead. */
        sheetBottom = (height - shown).coerceAtLeast(0f) * (1f - leave)
        /* Home was held behind the wallpaper stand-in for the whole slide-out and then until the keyguard went, so it appeared well after the unlock; once the keyguard has gone the stand-in steps aside and home plays under the rising edge. */
        /* Hiding it on the keyguard going alone showed an app opened from the lock screen, or home before it had drawn its wallpaper, glitching in under the edge; it only steps aside once home itself has resumed in front. */
        val isHomeThrough = hasUnlocked && !isShowingApp && !Island.now.isUnlockHeld && Island.now.home?.isInFront == true && (exit != null || leave > 0f)
        home.visibility = if (isSliced && !isHomeThrough) View.VISIBLE else View.INVISIBLE
        /* The stand-in stood at home's content scale and faded out, while home's real wallpaper starts at the system zoom and blur of its own unlock, so the two drew at different scales where one handed over to the other; the stand-in follows home's wallpaper exactly and is simply taken away. */
        val left = Island.now.home?.takeIf { it.isUnlocking }?.unlockLeft ?: 1f
        val scale = if (isShowingApp) 1f else 1f + (WALLPAPER_MAX_SCALE - 1f) * Tuning.unlockZoom.value * left
        home.scaleX = scale
        home.scaleY = scale
        /* The stand-in went from blurred to home's sharp wallpaper in one frame as it left; its blur clears as the edge rises and is gone as it passes the top. */
        homeBlur = blurOn(home, Tuning.unlockBlur.value * (1f - leave) / scale, homeBlur)
        lockBlur = blurOn(image, maxOf(Tuning.lockBlur.value * crossed, WAKE_BLUR * wakeBlur), lockBlur)
        sheet.clipToOutline = isSliced
        if (isSliced) sheet.invalidateOutline()
    }

    /* A full-screen blur rebuilt every frame of the pull is costly; it is only rebuilt when its radius moves by a step. */
    private fun blurOn(target: View, radius: Float, last: Float): Float {
        val stepped = (radius / BLUR_STEP).roundToInt() * BLUR_STEP
        if (stepped == last) return last
        target.setRenderEffect(if (stepped <= 0f) null else RenderEffect.createBlurEffect(stepped, stepped, Shader.TileMode.CLAMP))
        return stepped
    }

    /* Unlocking into an app slid home's wallpaper in under the lock wallpaper and then cut to the app; the app's last screenshot stands in for it, though only once the keyguard no longer asks for a credential, so a pull on a locked phone never shows what was open. */
    private fun chooseStandIn() {
        val isOpen = !Island.isLocked || !context.getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked
        val shot = appShot?.takeIf { !it.isRecycled && isOpen && Island.now.home?.isInFront != true }
        isShowingApp = shot != null
        home.setImageDrawable(shot?.let { BitmapDrawable(context.resources, it) } ?: wallpaperStandIn)
    }

    fun keepAppShot(shot: Bitmap?) {
        val old = appShot
        appShot = shot
        if (old != null && old !== shot && !isShowingApp) old.recycle()
    }

    private fun releaseHome() {
        if (!Island.now.isUnlockHeld) return
        Island.now.isUnlockHeld = false
    }

    private fun settleSlice() {
        releaseHome()
        leave = 0f
        rise = 0f
        riseVelocity = 0f
        speed = 0f
        applySlice()
        isShowingApp = false
        home.setImageDrawable(wallpaperStandIn)
    }

    private val focusVeil = android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK).apply { alpha = 0 }

    private var wakeBlur = 0f

    /* The wake veil only darkened the lock wallpaper, so the new card stood over a sharp picture; the wallpaper blurs lightly under the veil and clears with it. */
    fun setWakeBlur(share: Float) {
        wakeBlur = share
        applySlice()
    }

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
                wallpaperStandIn = homeBitmap?.let { BitmapDrawable(context.resources, it) } ?: drawable
                if (!isShowingApp) home.setImageDrawable(wallpaperStandIn)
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
        private const val FADE_IN_MILLIS = 900L
        private const val ZOOM_OUT_MILLIS = 1300L
        private const val REVEAL_ZOOM = 1.24f
        private const val FOCUS_DIM_ALPHA = 13f
        private const val CORNER_DP = 28f
        private const val SPEED_LEAD = 0.08f
        private const val SPEED_GAP = 0.08f
        private const val SPEED_SMOOTHING = 0.35f
        private const val SLICE_STIFFNESS = 520f
        private const val SLICE_DAMPING = 0.82f
        private const val LONGEST_STEP = 0.032f
        private const val BLUR_REACH = 0.45f
        private const val BLUR_STEP = 0.5f
        private const val WAKE_BLUR = 10f
        private const val HOME_WAIT_MILLIS = 600L
        private const val UNPULLED_EXIT_STRETCH = 1.6f
        /* Mirrors WindowManager's WallpaperController: a zoom-out of 1 draws the wallpaper at this scale. */
        private val WALLPAPER_MAX_SCALE = android.content.res.Resources.getSystem().let { system ->
            runCatching { system.getFloat(system.getIdentifier("config_wallpaperMaxScale", "dimen", "android")) }.getOrDefault(1.1f)
        }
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
