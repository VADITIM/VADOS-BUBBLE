package com.v.island.bubble

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

enum class Region { Cover, Shield, Dashboard, Now, Main, Menu, Torch, TorchOff, Clock, Status, Clear, System, Alert, Card }

@androidx.compose.runtime.Immutable
class DarkAlert(val appName: String, val title: String, val text: String, val accent: androidx.compose.ui.graphics.Color, val generation: Int, val isAppending: Boolean, val revealKey: Int)

interface HostActions {
    fun openNotification(key: String)
    fun openApp(packageName: String, source: androidx.compose.ui.geometry.Rect? = null)
    fun openClock()
    fun openControlPanel()
    fun openPowerMenu()
    fun openConnectionSettings(kind: String)
    fun requestToggles()
    fun setToggle(name: String, isOn: Boolean)
    fun setLevel(name: String, percent: Float, isFinal: Boolean)
    fun requestVitals()
    fun requestWeather()
    fun readBatteryExact(): Double
    fun transferAction(index: Int)
    fun readNotifications(): List<Notice>
    fun dismissNotification(key: String)
    fun noticeAction(key: String, index: Int)
    fun mediaControl(action: String)
    fun mediaSeek(milliseconds: Long)
    fun mediaSpeed(rate: Float)
    fun timerAction(index: Int)
    fun tripAction(index: Int)
    fun recordingAction(index: Int)
    fun setTorch(step: Int)
    fun passTap(x: Float, y: Float)
    fun sleepScreen()
    fun unlock()
}

object Island {
    private val main = Handler(Looper.getMainLooper())

    var appearance by mutableStateOf(Appearance())

    val isPlayerOpen: Boolean get() = bubble.size == Size.Player
    // Only the player sent the Clock and Status away, so an Alert or the menu grew over them and their glyphs stood above its glass; any opened Main clears them.
    // The notifications menu sits below the bar, so sending the Clock and Status away for it emptied the bar for nothing; the transfer panel keeps them too.
    val isMainOpen: Boolean get() = !bubble.size.isClosed && bubble.size != Size.Notifications && bubble.size != Size.TransferPanel && !bubble.isAlertCard && !dashboard.isOpen
    var screenWidth by mutableStateOf(360f)
    var screenHeight by mutableStateOf(780f)
    var density = 3f
    var isLandscape by mutableStateOf(false)
    var isStageHidden by mutableStateOf(false)
    var stageRound by mutableStateOf(0)
    var isWaking by mutableStateOf(false)
    var isLocked by mutableStateOf(false)
    var isCovered by mutableStateOf(false)
    var isLaunchPending = false
    var onEscape: () -> Unit = {}

    var unread by mutableStateOf(0)
    /* The Now pill lost its media face the moment the session ended, and Main kept a paused song for as long as the app held its session; the Now pill keeps the last song for good and Main shows it only until MEDIA_QUIET after it stopped playing. */
    var media by mutableStateOf(Media.NONE)
        private set
    var isMediaOnMain by mutableStateOf(false)
        private set
    var hasMediaSession by mutableStateOf(false)
        private set
    private var quietJob: Job? = null

    /* The kept song was lost with the process, so after a restart the Now pill had nothing to resume; the stored one stands in until a session speaks, and never moves Main into the Media mod. */
    fun recallSong(song: Media) {
        if (media == Media.NONE) media = song
    }

    fun hearMedia(next: Media?) {
        val previous = media
        hasMediaSession = next != null
        media = next ?: previous.copy(isPlaying = false, position = previous.position + if (previous.isPlaying) android.os.SystemClock.elapsedRealtime() - previous.receivedAt else 0L, receivedAt = android.os.SystemClock.elapsedRealtime())
        quietJob?.cancel()
        if (next?.isPlaying == true) {
            isMediaOnMain = true
            return
        }
        if (!isMediaOnMain) return
        quietJob = scope.launch {
            delay(MEDIA_QUIET)
            isMediaOnMain = false
            bubble.onModsChanged()
        }
    }

    private const val MEDIA_QUIET = 120_000L
    var timer by mutableStateOf<Timer?>(null)
    var call by mutableStateOf<Call?>(null)
    var trip by mutableStateOf<Trip?>(null)
    var torch by mutableStateOf<Torch?>(null)
    var recording by mutableStateOf<Recording?>(null)
    var transfer by mutableStateOf<Transfer?>(null)
    var connectivity by mutableStateOf<Connectivity?>(null)
    var charge by mutableStateOf<Charge?>(null)
    var isPowerSaving by mutableStateOf(false)

    var isTouchDown = false
    var wasCancelled = false

    val regions = mutableStateMapOf<Region, Rect>()
    val liquid = Liquid()
    var onBlobsDrawn: () -> Unit = {}
    val glass = HashMap<String, () -> List<BlobShape>>()
    var onDashboardLeft: () -> Unit = {}

    lateinit var actions: HostActions
    var scope: CoroutineScope = uiScope()
        private set

    val bubble = MainBubble()
    val clock = ClockBubble()
    val status = StatusBubble()
    val dashboard = Dashboard()
    val now = NowBubble()
    val lockSwipe = LockSwipe()
    val lockFocus = LockFocus()
    var frost = 0f

    /* Mirrors setScreenDark and paintDarkAlert in js/alert.js: an arrival on a dark screen is read as always-on text on black at a low brightness, not as the Alert the lit screen gets. */
    var isScreenDark by mutableStateOf(false)
        private set
    var isDarkSimulated = false
        private set
    var darkAlert by mutableStateOf<DarkAlert?>(null)
        private set
    var darkAlertBox: Rect? = null
    private var darkGeneration = 0
    private var sleepJob: kotlinx.coroutines.Job? = null

    fun setScreenDark(isOn: Boolean, isSimulated: Boolean = false) {
        isScreenDark = isOn
        isDarkSimulated = isOn && isSimulated
        sleepJob?.cancel()
        if (!isOn) darkAlert = null
    }

    fun showDarkAlert(appName: String, title: String, text: String, accent: androidx.compose.ui.graphics.Color, isAppending: Boolean) {
        darkGeneration += 1
        val previous = darkAlert
        val isAdded = isAppending && previous != null
        darkAlert = DarkAlert(appName, title, text, accent, darkGeneration, isAdded, if (isAdded) previous!!.revealKey else darkGeneration)
    }

    fun liftScreenDark() {
        if (!isScreenDark) return
        setScreenDark(false)
    }

    fun sleepDark() {
        if (!isScreenDark) return
        darkAlert = null
        sleepJob?.cancel()
        sleepJob = scope.launch {
            kotlinx.coroutines.delay(DARK_SLEEP)
            if (isDarkSimulated) liftScreenDark() else actions.sleepScreen()
        }
    }

    var wakeNotice by mutableStateOf<String?>(null)
        private set
    var wakeDim by androidx.compose.runtime.mutableFloatStateOf(0f)
        private set
    private var wakeDimJob: kotlinx.coroutines.Job? = null

    fun dimForWake(key: String) {
        wakeDimJob?.cancel()
        wakeNotice = key
        wakeDim = 1f
    }

    fun liftWakeDim() {
        if (wakeDim <= 0f || wakeDimJob?.isActive == true) return
        wakeDimJob = scope.launch {
            androidx.compose.animation.core.animate(wakeDim, 0f, animationSpec = androidx.compose.animation.core.tween(WAKE_DIM_LIFT, easing = com.v.island.vas.Curves.leave)) { value, _ -> wakeDim = value }
            wakeNotice = null
        }
    }

    fun clearWakeDim() {
        wakeDimJob?.cancel()
        wakeDim = 0f
        wakeNotice = null
    }

    const val WAKE_DIM_ALPHA = 0.7f
    private const val WAKE_DIM_LIFT = 180

    var isLockMenuOpen by mutableStateOf(false)
        private set
    var lockMenu by androidx.compose.runtime.mutableFloatStateOf(0f)
        private set
    private var lockMenuJob: kotlinx.coroutines.Job? = null

    fun openLockMenu(isOpen: Boolean) {
        if (isLockMenuOpen == isOpen) return
        isLockMenuOpen = isOpen
        lockMenuJob?.cancel()
        lockMenuJob = scope.launch {
            androidx.compose.animation.core.animate(lockMenu, if (isOpen) 1f else 0f, animationSpec = androidx.compose.animation.core.tween(LOCK_MENU_MILLIS, easing = com.v.island.vas.Curves.grow)) { value, _ ->
                lockMenu = value
                if (bubble.size == Size.Notifications) bubble.fitNotifications()
                onBlobsDrawn()
            }
        }
    }

    fun clearLockMenu() {
        lockMenuJob?.cancel()
        isLockMenuOpen = false
        lockMenu = 0f
    }

    private const val LOCK_MENU_MILLIS = 420

    /* Mirrors HOME_TRAVEL in js/alert.js: the text fades before the screen is put back to sleep. */
    private const val DARK_SLEEP = 460L

    fun start(actions: HostActions) {
        this.actions = actions
        scope.cancel()
        scope = uiScope()
    }

    // A bare MainScope has no MonotonicFrameClock, so any animate() launched from it outside a composition threw on the first frame and took the service down mid-transition — StatusBubble.goHome on a dashboard pull was the one that surfaced.
    private fun uiScope() = CoroutineScope(kotlinx.coroutines.SupervisorJob() + androidx.compose.ui.platform.AndroidUiDispatcher.Main)

    fun stop() {
        scope.cancel()
        regions.clear()
    }

    fun post(work: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) work() else main.post(work)
    }

    fun onTouch(isDown: Boolean, isCancel: Boolean) {
        if (isDown) {
            liftWakeDim()
            isTouchDown = true
            wasCancelled = false
            bubble.onPressStarted()
        } else {
            isTouchDown = false
            wasCancelled = isCancel
        }
    }

    fun onOutsideTap(x: Float, y: Float) {
        val isOurs = regions.values.any { it.contains(androidx.compose.ui.geometry.Offset(x, y)) }
        android.util.Log.d("IslandBubble", "probe outside x=$x y=$y isOurs=$isOurs")
        if (isOurs) return
        bubble.onOutsideTap()
        clock.onOutsideTap()
        dashboard.close()
    }
}
