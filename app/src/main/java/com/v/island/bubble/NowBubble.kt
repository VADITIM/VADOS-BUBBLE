package com.v.island.bubble

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.AndroidUiDispatcher
import com.v.island.vas.Curves
import com.v.island.vas.Haptic
import com.v.island.vas.Haptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class NowPhase { Idle, Arriving, Rest, Leaving }

data class NowStand(val isInPanel: Boolean, val isOnLock: Boolean, val isOpen: Boolean, val isOnHome: Boolean = false, val isInMenu: Boolean = false)

interface HomeLink {
    val nowBottom: Float
    val searchShare: Float
    val isVeiled: Boolean
    val field: Rect
    val isUnlocking: Boolean
    val unlockLeft: Float
    val isInFront: Boolean
    fun holdUnlock()
}

/* Mirrors js/lock.js: the media mod leaves Main for its own bubble on the keyguard and in the Dashboard, slung out of Main and thrown home again. */
@Stable
class NowBubble {
    var phase by mutableStateOf(NowPhase.Idle)
        private set
    var isInPanel by mutableStateOf(false)
        private set
    var isExpanded by mutableStateOf(false)
        private set
    var isInMenu by mutableStateOf(false)
        private set
    var isLentToSheet by mutableStateOf(false)
    var sheetFace by mutableFloatStateOf(1f)
    var notice by mutableStateOf<Notice?>(null)
        private set
    var isLockOpen by mutableStateOf(false)
        private set
    var frameRect by mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)
    var standingTop by mutableFloatStateOf(0f)
    var isHomeHeld by mutableStateOf(false)
        private set
    private var isCovered by mutableStateOf(false)
    var isOnHome by mutableStateOf(false)
        private set
    var isHomeOpen by mutableStateOf(false)
        private set
    var home by mutableStateOf<HomeLink?>(null)
    /* Home's unlock played under the lock cover's slide-out, where only the stand-in could be seen, and was half over once the cover had gone; the cover holds it at its start until the lock wallpaper has passed the top. */
    var isUnlockHeld by mutableStateOf(false)
    var homeBottom by mutableFloatStateOf(0f)

    /* The Now pill stood lower on home than on the lock screen and in the Dashboard; the lock pill stands at home's bottom and the Dashboard drops by the difference, weather excepted. */
    val dashboardDrop: Float get() {
        val compact = Island.dashboard.compactNowBottom
        if (compact <= 0f || Island.screenWidth > Island.screenHeight) return 0f
        return idleBottom - compact - Island.appearance.shift(DashboardGroup.Now).y
    }

    /* Before the launcher had drawn its dock the idle pill fell back to a fixed foot about 30dp under the dock's, so on the lock screen, in apps and with another launcher it stood too low; the fallback is worked out the way the dock places it. */
    val idleBottom: Float get() = if (homeBottom > 0f) homeBottom else Island.screenHeight - navigationBar - HOME_FOOT

    private val navigationBar: Float by lazy {
        val resources = android.content.res.Resources.getSystem()
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        if (id == 0) 0f else resources.getDimensionPixelSize(id) / resources.displayMetrics.density
    }

    /* Lifting the idle pill lifted the whole Dashboard with it and left a gap under the weather; the sections keep their old drop and only the pill stands higher. */
    val panelDrop: Float get() = if (dashboardDrop == 0f) 0f else dashboardDrop + IDLE_LIFT

    var poseX by mutableFloatStateOf(0f)
        private set
    var poseY by mutableFloatStateOf(0f)
        private set
    var poseScale by mutableFloatStateOf(1f)
        private set
    var ballShare by mutableFloatStateOf(0f)
        private set
    var isArtHeld by mutableStateOf(false)
        private set
    var artTravel by mutableFloatStateOf(0f)
        private set
    var metaShown by mutableFloatStateOf(1f)
        private set
    var timelineShown by mutableFloatStateOf(1f)
        private set
    var opacity by mutableFloatStateOf(1f)
        private set
    var labelsGeneration by mutableIntStateOf(0)
        private set
    var areLabelsShown by mutableStateOf(true)
        private set
    var appShare by mutableFloatStateOf(0f)
        private set
    var appShown by mutableFloatStateOf(1f)
        private set
    private var isAppOut = false
    var isPressing by mutableStateOf(false)
    var isScrubbing by mutableStateOf(false)
    var scrubPosition by mutableStateOf(0L)

    var tab by mutableStateOf(NowTab.Media)
        private set
    var tabShift by mutableFloatStateOf(0f)
        private set
    var tabShown by mutableFloatStateOf(1f)
        private set
    var tabGeneration by mutableIntStateOf(0)
        private set
    private var tabJob: Job? = null
    var isRemoveFace by mutableStateOf(false)
        private set
    var isOverRemove by mutableStateOf(false)
    var isFoldCentred by mutableStateOf(false)
        private set

    private var flight: Job? = null
    private var away: Job? = null
    private var isHomeBehindCover = false
    var isSnappingBack by mutableStateOf(false)
        private set
    private var isMelting = false
    private var meltJob: Job? = null

    /* The leave flips isInPanel before it flies, so every size read off the live flags described the lock-screen bubble while the panel's pill was still the one in the air. */
    private var flown by mutableStateOf<NowStand?>(null)

    private val stand: NowStand get() = flown ?: NowStand(
        isInPanel, !isInPanel && isCovered,
        when {
            isInPanel -> isExpanded
            isCovered -> isLockOpen
            else -> isHomeOpen
        },
        !isInPanel && !isCovered && isOnHome && !isInMenu,
        !isInPanel && !isCovered && isInMenu,
    )

    private val isHomeStand: Boolean get() = stand.isOnHome

    /* The lock screen had a player of its own, a wide card that opened into a tall one, while the Dashboard had the small and the bigger pill with its tabs; the lock screen wears the Dashboard's. */
    val hasTabs: Boolean get() = stand.isInPanel || stand.isOnLock || stand.isOnHome || stand.isInMenu

    val isNoticeFace: Boolean get() = stand.isInMenu && notice != null

    val isCompact: Boolean get() = hasTabs && !stand.isOpen

    fun isStolen(mod: Mod): Boolean = mod == Mod.Media && (isInPanel || isCovered || isHomeHeld || isOnHome || isInMenu)

    val isWanted: Boolean get() = isCovered || isInPanel || isOnHome || isInMenu

    val tabs: List<NowTab> get() = listOf(NowTab.Media)

    val isTabbed: Boolean get() = hasTabs && tabs.size > 1

    val shownTab: NowTab get() = tab

    val isTabFace: Boolean get() = hasTabs && shownTab != NowTab.Media

    val isShowing: Boolean get() = phase != NowPhase.Idle

    val restWidth: Float get() = when {
        isNoticeFace -> MainBubble.GROWN_WIDTH * NOTICE_WIDTH_SHARE
        isCompact -> COMPACT_WIDTH
        else -> Island.screenWidth - INSET * 2f
    }

    val restHeight: Float get() = when {
        isNoticeFace -> NOTICE_HEIGHT
        isCompact -> COMPACT_HEIGHT
        else -> HEIGHT
    }

    val restRadius: Float get() = when {
        isNoticeFace -> NOTICE_HEIGHT / 2f
        isCompact -> COMPACT_RADIUS
        hasTabs -> PANEL_RADIUS
        else -> RADIUS
    }

    val restBottom: Float get() = when {
        /* Lifting the idle pill lifted the open one with it, since it grows up from the idle pill's foot; open on home, the lock screen or in the Dashboard it stands at the screen's foot, as far in from it as from the sides. */
        stand.isOpen && (stand.isOnLock || stand.isOnHome || stand.isInPanel && dashboardDrop != 0f) -> Island.screenHeight - INSET
        /* The notice face grew up from the small pill's foot, so it stood higher than the pill and its centre slid as it grew and shrank; it grows about the small pill's centre. */
        stand.isInMenu -> Island.bubble.nowMenuBottom() + if (isNoticeFace) (NOTICE_HEIGHT - COMPACT_HEIGHT) / 2f else 0f
        stand.isInPanel -> Island.dashboard.nowBottom + Island.appearance.shift(DashboardGroup.Now).y + dashboardDrop
        stand.isOnLock -> idleBottom
        stand.isOnHome -> home?.nowBottom?.takeIf { it > 0f } ?: idleBottom
        else -> idleBottom
    } + if (isOpenInPanel) Island.appearance.shift(DashboardGroup.NowOpen).y else 0f

    val isOpenInPanel: Boolean get() = stand.isInPanel && stand.isOpen

    /* The launcher's search field is the home pill pulled up and widened, so the field and the pill are one element: both draw this box for the same pull. */
    fun homeMorph(share: Float): Rect {
        val field = home?.field ?: return rest()
        val from = rest()
        fun mix(start: Float, end: Float) = start + (end - start) * share
        return Rect(mix(from.left, field.left), mix(from.top, field.top), mix(from.right, field.right), mix(from.bottom, field.bottom))
    }

    fun homeMorphCorner(share: Float): Float = restRadius + (FIELD_RADIUS - restRadius) * share.coerceIn(0f, 1f)

    val homeShare: Float get() = if (isHomeStand) home?.searchShare ?: 0f else 0f

    fun appMorph(share: Float): Rect {
        val from = rest()
        fun mix(start: Float, end: Float) = start + (end - start) * share
        return Rect(mix(from.left, 0f), mix(from.top, 0f), mix(from.right, Island.screenWidth), mix(from.bottom, Island.screenHeight))
    }

    fun appMorphCorner(share: Float): Float = restRadius + (SCREEN_RADIUS - restRadius) * share.coerceIn(0f, 1f)

    val restShift: Float get() = when {
        isOpenInPanel -> Island.appearance.shift(DashboardGroup.NowOpen).x
        stand.isInPanel -> Island.appearance.shift(DashboardGroup.Now).x
        else -> 0f
    }

    /* Folding into the leading glyph made a tab change pinch the pill towards its left end; a tab change folds it towards its middle, the flights still by the glyph. */
    val anchor: Offset get() = when {
        isFoldCentred -> Offset(restWidth / 2f, restHeight / 2f)
        isNoticeFace -> Offset(NOTICE_ICON_CENTRE, NOTICE_HEIGHT / 2f)
        isCompact -> Offset(if (isTabFace) TAB_ICON_CENTRE else COMPACT_ART_CENTRE, COMPACT_HEIGHT / 2f)
        else -> Offset(ART_CENTRE, ART_CENTRE)
    }

    private fun restAnchor(): Offset = rest().topLeft + anchor

    fun rest(): Rect {
        val left = (Island.screenWidth - restWidth) / 2f + restShift
        return Rect(left, restBottom - restHeight, left + restWidth, restBottom)
    }

    private fun mainRect(): Rect {
        val frame = Island.bubble.target()
        val left = Island.screenWidth / 2f + frame.shift - frame.width / 2f
        return Rect(left, frame.top, left + frame.width, frame.top + frame.height)
    }

    /* The flight was aimed at Main's centre, so the icon landed in the punch hole instead of where Main's own leading glyph stands; it is aimed at that glyph and sized to it. */
    private fun mainAnchor(): Offset {
        val appearance = Island.appearance
        val lead = if (Island.isMediaOnMain) MEDIA_TILE_LEAD + MEDIA_TILE_INSET + mediaTileWidth(appearance) / 2f else glyphInset(appearance) + glyphSize(appearance) / 2f
        val main = mainRect()
        return Offset(main.left + lead, main.center.y)
    }

    private fun mainGlyph(): Float = if (Island.isMediaOnMain) mediaTileHeight(Island.appearance) else glyphSize(Island.appearance)

    private fun home(): ModHome = (if (Island.isMediaOnMain) Island.bubble.homeOf(Mod.Media) else null) ?: ModHome(mainAnchor(), mainGlyph(), mainRect())

    /* The drop's body is the liquid, which the Dashboard's own pills draw over, so on the way home only the icon showed; the face draws the body too while it flies, fading as it sinks into Main. */
    fun bodyShown(shape: Rect): Float =
        if (phase == NowPhase.Arriving || phase == NowPhase.Leaving) (1f - enteredShare(shape) / CATCH_ENTERED).coerceIn(0f, 1f) else 0f

    fun onCover(covered: Boolean) {
        if (isCovered == covered) return
        val leaving = stand
        val lockBottom = restBottom
        isCovered = covered
        val isLaunching = Island.isLaunchPending || Island.lockFocus.isFocused
        Island.isLaunchPending = false
        /* An app opened from the lock screen still took the unlock as a return to home, so the pill set in on home and slung into Main only once HOME_WAIT had passed; an unlock that opens an app slings it from the lock stand at once. */
        if (!covered && isLaunching) isHomeBehindCover = false
        if (covered) {
            away?.cancel()
            isAppOut = false
            if (isOnHome) {
                isHomeBehindCover = true
                isOnHome = false
                isHomeOpen = false
            }
        }
        if (covered && !isInPanel) {
            tab = NowTab.Media
            isLockOpen = false
        }
        /* Unlocking onto home slung the pill into Main and straight out again, since home only resumed after the cover had gone; the home that was showing when the screen locked is expected back, and the pill only moves to it. */
        if (!covered && isHomeBehindCover) {
            isHomeBehindCover = false
            isOnHome = true
            if (!isInPanel) isLockOpen = false
            // A timer already running was overwritten here without being cancelled, so it still fired leaveHome later and slung the pill off a home the user was back on.
            away?.cancel()
            away = Island.scope.launch(AndroidUiDispatcher.Main) {
                delay(HOME_WAIT)
                leaveHome()
            }
            Island.bubble.onModsChanged()
            settle()
            /* The unlock pull drew the pill back to sling it into Main, so unlocking onto home held it drawn until something else reset it, then jumped; on home it snaps back where it stands with a bounce. */
            if (phase == NowPhase.Rest) Island.lockSwipe.takeNow()?.let { snapBack(it, lockBottom) }
            return
        }
        if (!covered && !isInPanel && !isOnHome && phase != NowPhase.Idle) {
            isHomeHeld = true
            flown = leaving
            leave(null, Island.lockSwipe.takeNow())
            return
        }
        if (!covered && !isInPanel) isLockOpen = false
        Island.bubble.onModsChanged()
        /* A pill already standing when the cover came (on home under a dark alert, or slung out before the cover was reported) was simply there on the lock screen; it pops in again where it stands. */
        if (covered && !isInPanel && (phase == NowPhase.Rest || phase == NowPhase.Arriving) && !Island.isStageHidden) {
            popIn()
            return
        }
        settle()
    }

    /* Every pause of home slung the pill into Main, so the system's swipe up on home, the lock screen and the Dashboard all slung it out and back; home has to stay away for a moment before the pill leaves, a pill already on its way back turns round to home, and only an app the launcher opens throws it at once. */
    fun showHome(isShown: Boolean) {
        away?.cancel()
        if (isShown) {
            isHomeBehindCover = false
            if (isOnHome) return
            isOnHome = true
            if (isAppOut && !isInPanel) return retract()
            if (phase == NowPhase.Leaving && !isMelting) return turnHome()
            Island.bubble.onModsChanged()
            settle()
            return
        }
        if (!isOnHome) return
        isHomeOpen = false
        away = Island.scope.launch(AndroidUiDispatcher.Main) {
            delay(HOME_GRACE)
            leaveHome()
        }
    }

    fun leaveHome() {
        away?.cancel()
        if (!isOnHome) return
        val leaving = stand
        isOnHome = false
        isHomeOpen = false
        if (isInPanel || isInMenu || isCovered || phase == NowPhase.Idle) {
            Island.bubble.onModsChanged()
            settle()
            return
        }
        isHomeHeld = true
        flown = leaving
        leave(null)
    }

    fun enterMenu() {
        if (isInMenu || isCovered) return
        isInMenu = true
        isHomeOpen = false
        notice = null
        tab = NowTab.Media
        Island.bubble.onModsChanged()
        if (isOnHome && phase != NowPhase.Idle) return
        arrive()
    }

    fun leaveMenu() {
        if (!isInMenu) return
        val leaving = stand
        isInMenu = false
        notice = null
        if (isInPanel || isCovered || isOnHome) {
            Island.bubble.onModsChanged()
            settle()
            return
        }
        if (phase == NowPhase.Idle) {
            Island.bubble.onModsChanged()
            land()
            return
        }
        isHomeHeld = true
        flown = leaving
        leave(null)
    }

    fun showNotice(entry: Notice?) {
        if (!isInMenu || notice?.key == entry?.key) return
        swapFace(if (entry != null) 1 else -1, tabShift) { notice = entry }
    }

    /* A pull past the snap left the pill far from home while its rest box eased from the lock to home under the spring, so two motions fought and the face stayed pulled away until the lock reset; the spring alone carries it from where the pull left it to home's rest, face and all. */
    /* The start was measured once against home's rest as it stood at the unlock, and the launcher reports where its pill rests a frame or two later, so a pill whose rest barely moved jumped by the correction mid-spring; the start is measured against the live rest every frame. */
    private fun snapBack(wound: NowWound, lockBottom: Float) {
        fun from() = wound.draw + Offset(0f, lockBottom - restBottom)
        isFoldCentred = true
        isSnappingBack = true
        place(from())
        poseScale = wound.scale
        ballShare = wound.fold
        artTravel = 1f
        launchFlight {
            try {
                animate(1f, 0f, animationSpec = spring(SNAP_BACK_DAMPING, SNAP_BACK_STIFFNESS)) { value, _ ->
                    place(from() * value)
                    poseScale = 1f + (wound.scale - 1f) * value
                    ballShare = (wound.fold * value).coerceAtLeast(0f)
                    artTravel = value.coerceIn(0f, 1f)
                    Island.lockSwipe.showTakenFace((1f - (1f - wound.face) * value).coerceIn(0f, 1f))
                }
            } finally {
                isSnappingBack = false
                isFoldCentred = false
                artTravel = 0f
                Island.lockSwipe.showTakenFace(1f)
            }
        }
        Haptics.play(Haptic.Snap)
    }

    private fun turnHome() {
        flown = null
        isHomeHeld = false
        isArtHeld = false
        isFoldCentred = false
        phase = NowPhase.Rest
        val fromX = poseX
        val fromY = poseY
        val fromScale = poseScale
        val fromBall = ballShare
        val fromMeta = metaShown
        val fromTimeline = timelineShown
        Island.bubble.onModsChanged()
        launchFlight {
            run(TURN_HOME, Curves.grow) {
                place(Offset(fromX * (1f - it), fromY * (1f - it)))
                poseScale = fromScale + (1f - fromScale) * it
                ballShare = fromBall * (1f - it)
                metaShown = fromMeta + (1f - fromMeta) * it
                timelineShown = fromTimeline + (1f - fromTimeline) * it
            }
            labelsGeneration += 1
            areLabelsShown = true
        }
    }

    /* A hold on home slung the pill into Main while the app opened on its own elsewhere; the app grows out of the pill's box, the pill grows with it and fades, and the media goes back to Main without a flight. */
    private fun handOff() {
        away?.cancel()
        isAppOut = true
        isOnHome = false
        isHomeOpen = false
        isHomeHeld = true
        phase = NowPhase.Leaving
        isPressing = false
        isScrubbing = false
        launchFlight {
            run(APP_GROW, APP_EASE) {
                appShare = it
                appShown = (1f - it / APP_FADE).coerceIn(0f, 1f)
            }
            appShare = 0f
            appShown = 1f
            land()
            Island.bubble.onModsChanged()
        }
    }

    /* Coming home from an app the pill opened slung the pill out of Main again; the pill takes the screen's box and retracts into its own shape, as if the app were drawn back into it. */
    private fun retract() {
        isAppOut = false
        flown = null
        isHomeHeld = false
        isMelting = false
        isArtHeld = false
        isFoldCentred = false
        place(Offset.Zero)
        poseScale = 1f
        ballShare = 0f
        opacity = 1f
        metaShown = 1f
        timelineShown = 1f
        appShare = 1f
        appShown = 0f
        phase = NowPhase.Rest
        Island.bubble.onModsChanged()
        launchFlight {
            try {
                coroutineScope {
                    launch { run(RETRACT_FADE) { appShown = it } }
                    run(RETRACT, RETRACT_EASE) { appShare = 1f - it }
                }
            } finally {
                appShare = 0f
                appShown = 1f
            }
            labelsGeneration += 1
            areLabelsShown = true
        }
    }

    fun closeHome() {
        isHomeOpen = false
    }

    /* A pull on home while the pill still flew out of Main waited out the whole flight, then the search field jumped from the flight's pose to the rest box; the flight is cut short and eased home from where it is. */
    fun interruptArrival() {
        if (phase == NowPhase.Arriving && isOnHome) turnHome()
    }

    fun enterPanel() {
        isInPanel = true
        tab = NowTab.Media
        isLockOpen = false
        Island.bubble.onModsChanged()
        /* Opening the Dashboard on the lock screen slung the pill already standing there out of Main again; it only moves to the Dashboard's place. */
        if ((isCovered || isOnHome) && phase != NowPhase.Idle) return
        arrive()
    }

    fun leavePanel(thrown: Offset?) {
        if (!isInPanel) return
        val leaving = stand
        isInPanel = false
        if (isCovered || isOnHome) {
            Island.bubble.onModsChanged()
            if (phase == NowPhase.Idle) arrive()
            return
        }
        if (phase == NowPhase.Idle) {
            Island.bubble.onModsChanged()
            land()
            return
        }
        isHomeHeld = true
        flown = leaving
        leave(thrown)
    }

    /* Turning the screen off left the pill standing on the cover, so the next wake showed it already there; it is home at once and flies out again when the stage shows. */
    fun vanish() {
        stopTab()
        meltJob?.cancel()
        land()
        if (!isInPanel) isLockOpen = false
        Island.bubble.onModsChanged()
    }

    fun settle() {
        when {
            isWanted && phase == NowPhase.Idle && !Island.isStageHidden -> arrive()
            !isWanted && !Island.isMediaOnMain && phase != NowPhase.Idle && phase != NowPhase.Leaving -> land()
        }
    }

    fun toggle() {
        notice?.takeIf { isNoticeFace }?.let { return Island.bubble.openSystem(it) }
        when {
            stand.isInMenu -> {}
            isInPanel -> isExpanded = !isExpanded
            isCovered -> isLockOpen = !isLockOpen
            else -> isHomeOpen = !isHomeOpen
        }
    }

    fun dragTab(across: Float) {
        if (tabJob?.isActive == true) return
        isFoldCentred = true
        tabShift = across * TAB_FOLLOW
        ballShare = min(abs(across) / TAB_PINCH_REACH, 1f) * TAB_DRAG_PINCH
    }

    fun releaseTab(across: Float) {
        if (tabJob?.isActive == true) return
        val side = if (across < 0f) 1 else -1
        /* A swipe past the first or last tab sprang back; the tabs loop, so it turns over to the other end. */
        if (abs(across) < TAB_SWIPE || tabs.size < 2) {
            val fromShift = tabShift
            val fromBall = ballShare
            tabJob = Island.scope.launch(AndroidUiDispatcher.Main) {
                run(TAB_BACK, Curves.sling) {
                    tabShift = fromShift * (1f - it)
                    ballShare = fromBall * (1f - it)
                }
                isFoldCentred = false
            }
            return
        }
        turnTab(side, tabShift)
    }

    private fun turnTab(side: Int, fromShift: Float) {
        val list = tabs
        val target = list.getOrNull((list.indexOf(shownTab) + side + list.size) % list.size) ?: return
        swapFace(side, fromShift) { tab = target }
    }

    /* The home's remove target was a pill of its own sliding in at the top; lifting a placed icon turns the Now pill over to it as a tab is turned. */
    fun showRemove(isShown: Boolean) {
        if (!isShown) isOverRemove = false
        if (isRemoveFace == isShown && tabJob?.isActive != true) return
        swapFace(if (isShown) 1 else -1, tabShift) { isRemoveFace = isShown }
    }

    private fun swapFace(side: Int, fromShift: Float, change: () -> Unit) {
        Haptics.play(Haptic.Tap)
        val fromBall = ballShare
        tabJob?.cancel()
        isFoldCentred = true
        tabJob = Island.scope.launch(AndroidUiDispatcher.Main) {
            coroutineScope {
                launch { run(TAB_OUT, Sling.SHOT_EASE) { ballShare = fromBall + (TAB_PINCH - fromBall) * it } }
                launch { run(TAB_OUT, Sling.SHOT_EASE) { poseScale = 1f - (1f - TAB_SQUEEZE) * it } }
                run(TAB_OUT, Sling.SHOT_EASE) {
                    tabShift = fromShift + (-side * TAB_THROW - fromShift) * it
                    tabShown = 1f - it
                }
            }
            change()
            tabGeneration += 1
            tabShift = side * TAB_THROW
            coroutineScope {
                launch { run(TAB_IN, Sling.POP_EASE) { ballShare = TAB_PINCH * (1f - it) } }
                launch { run(TAB_IN, Sling.POP_EASE) { poseScale = TAB_SQUEEZE + (1f - TAB_SQUEEZE) * it } }
                launch { run(TAB_IN, Curves.sling) { poseX = -side * TAB_KICK * (1f - it) } }
                run(TAB_IN, Curves.grow) {
                    tabShift = side * TAB_THROW * (1f - it)
                    tabShown = it
                }
            }
            isFoldCentred = false
        }
    }

    private fun stopTab() {
        tabJob?.cancel()
        isFoldCentred = false
        tabShift = 0f
        tabShown = 1f
    }

    private fun launchFlight(work: suspend () -> Unit) {
        stopTab()
        flight?.cancel()
        meltJob?.cancel()
        flight = Island.scope.launch(AndroidUiDispatcher.Main) { work() }
    }

    private suspend fun run(milliseconds: Int, easing: Easing = LinearEasing, delayMilliseconds: Int = 0, step: (Float) -> Unit) {
        animate(0f, 1f, animationSpec = tween(milliseconds, delayMilliseconds, easing)) { value, _ -> step(value) }
    }

    /* The flight crept out of Main on a stretched sling and opened round its centre while the face sat elsewhere, which read as lag; it leaves Main fast on an arc and one under-damped spring carries it onto its glyph and past it, so it never hangs in the air before the snap, then it unrolls to the right. */
    private fun arrive() {
        if (isCovered) return popIn()
        val to = restAnchor()
        val home = home()
        val from = home.centre
        val drop = home.glyph / BALL
        val offset = from - to
        /* Only the side of the bow was drawn at random, so every sling out flew one of two identical arcs; its depth and where along the flight it peaks are drawn too. */
        val bend = bendOf(offset, share = Sling.between(ARC_BEND_RANGE))
        val control = offset * Sling.between(ARC_PEAK_RANGE) + bend
        phase = NowPhase.Arriving
        opacity = 1f
        isArtHeld = false
        ballShare = 1f
        metaShown = 0f
        timelineShown = 0f
        areLabelsShown = false
        place(offset)
        poseScale = drop
        launchFlight {
            coroutineScope {
                var hasLanded = false
                val landing = {
                    hasLanded = true
                    launch { settleIn() }
                }
                animate(0f, 1f, ARRIVE_LAUNCH, spring(ARRIVE_DAMPING, ARRIVE_STIFFNESS)) { travel, _ ->
                    place(curveAt(offset, control, Offset.Zero, travel) + drift(to, from) * (1f - travel).coerceAtLeast(0f))
                    if (!hasLanded) poseScale = drop + (1f - drop) * travel.coerceIn(0f, 1f)
                    if (!hasLanded && travel >= 1f) landing()
                }
                if (!hasLanded) landing()
            }
        }
    }

    /* The lock screen's pill was slung out of Main on every wake as if it had just left it; on the cover it pops up where it stands as a circle, unrolls to its width, and its face snaps in near the end. */
    private fun popIn() {
        launchFlight {
            try {
                artTravel = 1f
                unrollIn(
                    { poseScale = it.coerceAtLeast(POP_FLOOR) },
                    {
                        ballShare = 1f - it
                        artTravel = 1f - it
                    },
                    {
                        tabShown = it
                        metaShown = it
                        timelineShown = it
                    },
                )
            } finally {
                artTravel = 0f
            }
            isFoldCentred = false
            labelsGeneration += 1
            areLabelsShown = true
        }
        phase = NowPhase.Rest
        opacity = 1f
        place(Offset.Zero)
        isFoldCentred = true
        isArtHeld = false
        artTravel = 1f
        ballShare = 1f
        poseScale = POP_FLOOR
        tabShown = 0f
        metaShown = 0f
        timelineShown = 0f
        areLabelsShown = false
    }

    private suspend fun settleIn() = coroutineScope {
        Haptics.play(Haptic.Tap)
        phase = NowPhase.Rest
        launch { run(SWELL_MILLISECONDS) { poseScale = 1f + (SNAP_SWELL - 1f) * sin(PI.toFloat() * it) * (1f - it) } }
        launch {
            delay(UNROLL_DELAY)
            animate(1f, 0f, animationSpec = spring(UNROLL_DAMPING, UNROLL_STIFFNESS)) { value, _ -> ballShare = value }
        }
        launch { run(SPRIG_MILLISECONDS, Sling.POP_EASE, UNROLL_DELAY.toInt() + SPRIG_LAG) { metaShown = it } }
        launch { run(SPRIG_MILLISECONDS, Sling.POP_EASE, UNROLL_DELAY.toInt() + SPRIG_LAG + SPRIG_STAGGER) { timelineShown = it } }
        delay(UNROLL_DELAY + SPRIG_LAG + TYPE_IN)
        labelsGeneration += 1
        areLabelsShown = true
    }

    private fun leave(thrown: Offset?, wound: NowWound? = null) {
        if (wound != null) isFoldCentred = true
        val from = restAnchor()
        val home = home()
        val to = home.centre
        val offset = to - from
        val reach = offset.getDistance().coerceAtLeast(1f)
        val drop = home.glyph / BALL
        phase = NowPhase.Leaving
        isPressing = false
        isScrubbing = false
        isMelting = false
        if (wound != null) {
            place(wound.draw)
            poseScale = wound.scale
            ballShare = wound.fold
            isArtHeld = true
        }
        val fold = wound?.fold ?: 0f
        val entering = { at: Offset, scale: Float ->
            val centre = from + at
            val half = BALL * scale / 2f
            if (!isMelting && enteredShare(Rect(centre.x - half, centre.y - half, centre.x + half, centre.y + half)) >= CATCH_ENTERED) {
                isMelting = true
                meltJob = Island.scope.launch(AndroidUiDispatcher.Main) { melt() }
            }
        }
        val away = wound?.draw ?: (offset * (-WIND_BACK / reach))
        val squeeze = wound?.scale ?: WIND_SQUEEZE
        val aim = wound?.thrown ?: thrown
        val power = wound?.thrown?.let { ((it.getDistance() - Sling.THROW_SPEED.first) / (Sling.THROW_SPEED.second - Sling.THROW_SPEED.first)).coerceIn(0f, 1f) } ?: 0f
        val pull = if (wound == null) PULL_IN else (Sling.THROW_MILLISECONDS.first + (Sling.THROW_MILLISECONDS.second - Sling.THROW_MILLISECONDS.first) * power).toInt()
        launchFlight {
            /* A swiped close flew the sling's throw path, which runs nearly straight at Main; every leave now rolls up, winds back and is pulled home along a curve, bowed the way the swipe went. */
            run {
                val bend = bendOf(offset, aim, LEAVE_BEND)
                coroutineScope {
                    launch { dropReadings(ROLL_UP) }
                    launch { run(ROLL_UP, Sling.SHOT_EASE) { ballShare = fold + (1f - fold) * it } }
                    if (wound == null) run(WIND_UP, Sling.DRAW_EASE) {
                        place(away * it)
                        poseScale = 1f - (1f - WIND_SQUEEZE) * it
                    }
                    run(pull, PULL_EASE) {
                        val point = curveAt(away, away + (offset - away) * 0.5f + bend, offset, it) + drift(from, to) * it
                        place(point)
                        poseScale = squeeze + (drop - squeeze) * it
                        entering(point, poseScale)
                    }
                }
            }
            if (!isMelting) {
                isMelting = true
                melt()
            }
        }
        if (wound != null) isFoldCentred = true
    }

    /* Mirrors enteredShare in js/liquid.js: how much of the drop already stands inside Main, which is when the two read as one body and the mod changes hands. */
    private fun enteredShare(shape: Rect): Float {
        val main = home().body
        val across = min(shape.right, main.right) - maxOf(shape.left, main.left)
        val down = min(shape.bottom, main.bottom) - maxOf(shape.top, main.top)
        if (across <= 0f || down <= 0f || shape.width <= 0f || shape.height <= 0f) return 0f
        return across * down / (shape.width * shape.height)
    }

    private suspend fun dropReadings(milliseconds: Int) = coroutineScope {
        launch { run((milliseconds * SPRIG_LEAVE).toInt(), Sling.SHOT_EASE) { metaShown = 1f - it } }
        launch { run((milliseconds * SPRIG_LEAVE).toInt(), Sling.SHOT_EASE, (milliseconds * LEAVE_STAGGER).toInt()) { timelineShown = 1f - it } }
    }

    private suspend fun melt() {
        val isSatellite = Island.isMediaOnMain && Island.bubble.homeOf(Mod.Media) != null
        /* Main bumped under a drop that was going home to a satellite beside it, not into it; only the satellite pops then. */
        if (!isSatellite) Island.bubble.bump()
        isHomeHeld = false
        if (!isInPanel && !isCovered) isLockOpen = false
        /* The caught media face slid its artwork in from the hole as if newly arrived; it stands in place and only the wave pops. */
        Island.bubble.mediaEntrance = MediaEntrance.Placed
        if (isSatellite) Island.bubble.placedSatellite = Mod.Media
        Island.bubble.onModsChanged()
        /* The caught drop faded out over Main for 200 ms, so its art lingered as a ghost after it had landed; it is gone the moment it is caught. */
        land()
    }

    private fun land() {
        flight?.cancel()
        flown = null
        isMelting = false
        phase = NowPhase.Idle
        isHomeHeld = false
        poseX = 0f
        poseY = 0f
        poseScale = 1f
        ballShare = 0f
        isArtHeld = false
        artTravel = 0f
        opacity = 1f
        metaShown = 1f
        timelineShown = 1f
    }

    /* A flight was aimed at the rest and Main boxes as they stood at launch, so the Dashboard settling or Main moving mid-flight left the drop landing beside them; the pose follows both while it flies. */
    private fun drift(launchRest: Offset, launchMain: Offset): Offset = (launchRest - restAnchor()) + (home().centre - launchMain)

    private fun place(point: Offset) {
        poseX = point.x
        poseY = point.y
    }

    private fun bendOf(offset: Offset, thrown: Offset? = null, share: Float = ARC_BEND): Offset {
        val across = thrown?.let { offset.x * it.y - offset.y * it.x } ?: 0f
        val side = if (across != 0f) Math.signum(across) else if (Random.nextBoolean()) 1f else -1f
        return Offset(-offset.y, offset.x) * (share * side)
    }

    private fun curveAt(start: Offset, control: Offset, end: Offset, travel: Float): Offset {
        val rest = 1f - travel
        return start * (rest * rest) + control * (2f * rest * travel) + end * (travel * travel)
    }

    fun hold() {
        if (hasTabs && shownTab != NowTab.Media) {
            if (isInPanel && shownTab == NowTab.Alarm) Island.dashboard.openSettings("alarm")
            if (isInPanel && shownTab == NowTab.Uptime) Island.dashboard.openSettings("vitals")
            return
        }
        Haptics.play(Haptic.Expand)
        val isFromHome = stand.isOnHome && phase == NowPhase.Rest
        val packageName = Island.media?.packageName?.takeIf { it.isNotEmpty() }
        packageName?.let { Island.actions.openApp(it, if (isFromHome) frameRect else null) }
        if (isInPanel) Island.dashboard.close()
        if (isInMenu) Island.bubble.toClosed()
        if (isFromHome && packageName != null) handOff() else if (isOnHome) leaveHome()
    }

    companion object {
        /* Mirrors LOCK_HEIGHT, LOCK_COMPACT_HEIGHT and LOCK_OPEN_HEIGHT in js/lock.js and --lock-* in pill.css. */
        const val HEIGHT = 124f
        const val COMPACT_HEIGHT = 44f
        const val COMPACT_WIDTH = 190f
        const val NOTICE_HEIGHT = 58f
        const val NOTICE_WIDTH_SHARE = 0.9f
        /* Mirrors the notice icon's centre in NoticeNow in NowView.kt. */
        const val NOTICE_ICON_CENTRE = 30f
        const val RADIUS = 34f
        const val PANEL_RADIUS = 26f
        /* Mirrors FIELD_RADIUS in home/Search.kt. */
        const val FIELD_RADIUS = 26f
        const val HOME_GRACE = 500L
        /* The S25's display corner, which the app's window wears as it grows out of and back into the pill. */
        const val SCREEN_RADIUS = 44f
        val APP_GROW get() = com.v.island.Tuning.appGrow.whole
        val APP_FADE get() = com.v.island.Tuning.appFade.value
        val RETRACT get() = com.v.island.Tuning.retract.whole
        val RETRACT_FADE get() = com.v.island.Tuning.retractFade.whole
        val APP_EASE get() = com.v.island.Tuning.appEase.easing
        val RETRACT_EASE get() = com.v.island.Tuning.retractEase.easing
        const val HOME_WAIT = 1_500L
        const val TURN_HOME = 420
        const val COMPACT_RADIUS = COMPACT_HEIGHT / 2f
        /* Mirrors the leading glyph of each face in NowView.kt and NowTabs.kt: the tab icon, the compact art, the player art; the flight folds into it and steers by it. */
        const val BALL = 44f
        const val TAB_ICON_CENTRE = 25f
        const val COMPACT_ART_CENTRE = 27.4f
        const val ART_CENTRE = 35.6f
        const val ARC_BEND = 0.16f
        val ARC_BEND_RANGE = 0.06f to 0.3f
        val ARC_PEAK_RANGE = 0.3f to 0.7f
        val ARRIVE_LAUNCH get() = com.v.island.Tuning.arriveLaunch.value
        val ARRIVE_DAMPING get() = com.v.island.Tuning.arriveDamping.value
        val ARRIVE_STIFFNESS get() = com.v.island.Tuning.arriveStiffness.value
        val SNAP_SWELL get() = com.v.island.Tuning.arriveSwell.value
        const val SNAP_BACK_DAMPING = 0.55f
        const val SNAP_BACK_STIFFNESS = 380f
        const val POP_FLOOR = 0.01f
        const val SWELL_MILLISECONDS = 280
        const val UNROLL_DELAY = 60L
        const val UNROLL_DAMPING = 0.62f
        const val UNROLL_STIFFNESS = 380f
        const val SPRIG_LAG = 90
        const val ROLL_UP = 300
        val WIND_UP get() = com.v.island.Tuning.windUp.whole
        val WIND_BACK get() = com.v.island.Tuning.windBack.value
        const val WIND_SQUEEZE = 0.9f
        val PULL_IN get() = com.v.island.Tuning.pull.whole
        val LEAVE_BEND get() = com.v.island.Tuning.leaveBend.value
        const val INSET = 16f
        /* A whole small pill of lift stood the idle Now pill too high; it stands half a small pill above its old foot. */
        const val IDLE_LIFT = COMPACT_HEIGHT / 2f
        /* Mirrors DOCK_FOOT and DOCK_HEIGHT in home/NowDock.kt: the idle pill's foot above the navigation bar, centred in the dock. */
        const val HOME_FOOT = 12f + IDLE_LIFT + 84f / 2f - COMPACT_HEIGHT / 2f
        const val PANEL_GAP = 16f
        val GROW get() = com.v.island.Tuning.nowResize.whole
        const val TAB_SWIPE = 40f
        const val TAB_FOLLOW = 0.45f
        const val TAB_PINCH_REACH = 260f
        const val TAB_DRAG_PINCH = 0.18f
        const val TAB_PINCH = 0.55f
        const val TAB_SQUEEZE = 0.9f
        const val TAB_THROW = 70f
        const val TAB_KICK = 14f
        const val TAB_OUT = 170
        const val TAB_IN = 420
        const val TAB_BACK = 320
        const val HOLD_BLOCK = 18f
        const val SPRIG_MILLISECONDS = 460
        const val SPRIG_STAGGER = 80
        const val TYPE_IN = 140
        const val LEAVE_STAGGER = 0.08f
        const val SPRIG_LEAVE = 0.5f
        const val LEAVE_DROP = 20f
        /* Mirrors CATCH_ENTERED in js/liquid.js. */
        const val CATCH_ENTERED = 0.8f
    }
}

private val PULL_EASE get() = com.v.island.Tuning.pullEase.easing

enum class MediaEntrance { Full, Placed, Still }
