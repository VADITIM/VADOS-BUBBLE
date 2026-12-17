# The lock cover

Design for replacing One UI's lock screen with our own, without replacing the keyguard. Everything below
is built as of 0.8.31 (`LockCover.kt`, `bubble/LockFace.kt`) and unverified on the phone; Phase L in
`roadmap.md` tracks it. When an item lands, the built part moves into
`rules/states.md` (Lock screen) and this file keeps only what is still planned.

## The idea

The cover replaces the lock screen entirely: it is seen *and* it takes every touch. The keyguard stays
Samsung's only underneath — it still holds the lock and the fingerprint still opens it — but nothing
of it is reached by hand while the cover stands. A **cover** is the lock wallpaper, drawn exactly as
the keyguard draws it, with our own elements on it: clock, date, weather, notifications, the Now
bubble.

**Fingerprint is the unlock.** Every other way in — PIN, pattern, Samsung's own swipe — goes through
the **escape**: an invisible button in the bottom-left corner that takes the cover away and leaves
the OS lock screen as it is, for the times the sensor fails.

## Where it is drawn

- **The wallpaper is a window of its own, under the stage; the elements are in the stage.** The
  stage goes `INVISIBLE` while the screen is off, and the wallpaper has to be standing before the
  first lit frame, so it cannot live there — it is a plain `ImageView` in `LockCover`'s window, added
  before the stage so it sits under it, and it stays visible with the screen off. Everything drawn *on*
  it stays in `IslandStage`, since the exit throws the notifications into Main through the liquid.
- **Touch is four windows around the fingerprint sensor.** 0.8.25 made the wallpaper window itself
  touchable over the whole screen, and on the phone the sensor then logged `onAuthenticationAcquired`
  and never authenticated: SystemUI has to receive the press itself. The wallpaper window is
  untouchable now, and four touchable windows (above, below, left and right of the sensor's square,
  read off `/sys/class/fingerprint/fingerprint/position`: 30.87 mm up, centred, 15 mm square at
  416 ppi) take the rest. A fifth window over the square takes it from the keyguard too (0.10.6), so the
  fingerprint is not read while the cover stands: a hold of `HOLD_MILLIS` (300 since 0.50.0) on the square, focused card or
  not, creeps the wallpaper slice up `LockSwipe.HOLD_CREEP` (22dp, `LockSwipe.creep`, added to the pull fed to `LockCover.setPull`) while held, dropping back on a lift or a move past `SLOP`, and stands the cover aside and asks the keyguard to dismiss through `UnlockActivity`, as the pull does (`followUnlock` reads it ahead of everything, and a
  move past `SLOP` before it fills hands the touch back to the unlock swipe), and a secure keyguard's bouncer
  reads the finger again. The square used to reach the keyguard, with the service observing the touchscreen
  so a swipe started on it still pulled the unlock (`watchSensor`); this phone refuses
  `setObservedMotionEventSources`, so the observing never ran and is gone. Each of them which forwards every `MotionEvent` into the
  `ComposeView` like any proxy, so Compose hit-tests the notifications, the Now bubble and the escape
  and everything else is swallowed. This is the one deliberate exception to "never widen a touchable
  window" and "no window exists to swallow a gesture": on the lock screen there is no shade swipe,
  unlock swipe or long press to keep, because the cover replaces all of them. The accessibility
  overlay ranks above the status bar, so the shade cannot be pulled while locked either. It replaces
  `NOTES_PROXIES` on the keyguard. It is removed in the frame the keyguard goes or the escape is used.
- **The screen is held on by our touches.** The keyguard sees none of them, so its timeout runs;
  every touch goes through `keepAwake()`.
- **Standing before the screen lights.** The cover is laid as soon as the keyguard locks, while the
  screen is still off, so the first lit frame is already ours and One UI's clock never flashes. Its
  elements are hidden at that point and enter on `ACTION_SCREEN_ON`.

## The background

- `WallpaperManager.getDrawable(FLAG_LOCK)`, falling back to `FLAG_SYSTEM` when there is no separate
  lock wallpaper. On SDK 36 a third-party app is only given the bitmap with `MANAGE_EXTERNAL_STORAGE`;
  `grant.ps1` (or Shizuku, which the app already uses) allows it with
  `appops set com.v.island MANAGE_EXTERNAL_STORAGE allow`.
- Centre-cropped to the 1080x2340 screen the way SystemUI crops it, then dimmed by the keyguard's own
  scrim. That scrim's strength is a measurement, not a guess: screenshot Samsung's lock screen with no
  clock, screenshot the cover, match them, name the result `KEYGUARD_SCRIM`.
- **The unlock pull slices it from the bottom** (`LockCover.setPull`, fed `LockSwipe.travel`): the wallpaper sits in a `sheet` clipped to an outline with `CORNER_DP` (28) bottom corners, over a second `ImageView` of the home wallpaper (`FLAG_SYSTEM`) zoomed by `Tuning.unlockScale`. The slice's bottom is a spring (`SLICE_STIFFNESS` 520, `SLICE_DAMPING` 0.82, stepped every frame) chasing the whole travel plus a lead of the pull's speed (`SPEED_LEAD` 0.08 s), with no end to how far it goes. The blur crosses over as it rises: home starts at `Tuning.unlockBlur` and clears, the lock wallpaper blurs up to `Tuning.lockBlur`, by 1 − e^(−rise / (`BLUR_REACH` 0.45 of the screen)), rebuilt only per `BLUR_STEP` (0.5 px). The home layer is only shown while sliced, so the wake reveal still comes from black.
- **An unlock slides it out past the top** (0.12.15): a released pull and the sensor hold (both `unlock`) and the fingerprint (the keyguard going) carry the slice's rounded edge on up past the top over `Tuning.lockExit` on `Tuning.lockEase` while the lock wallpaper stays still (`sheetBottom` × (1 − `leave`), 0.13.2; it used to translate the sheet up instead), its blur finishing the cross-over, the same on all three, and the window's black background is cleared for the slide (0.12.16). The home layer is a stand-in for home's real wallpaper: it is drawn at home's own unlock zoom and blur (`HomeLink.unlockLeft` × `Tuning.unlockZoom` mapped through the system's `config_wallpaperMaxScale`), held at their start while the pull runs, and never fades; its blur (`Tuning.unlockBlur`) clears with the exit. A slice that has left stays sliced (`leave` > 0 counts), so the lock wallpaper no longer comes back whole between the end of the slide and the cover going (0.16.4). An exit with nothing pulled (fingerprint, sensor hold) takes `UNPULLED_EXIT_STRETCH` (1.6) × `Tuning.lockExit`, since it slides the whole height (0.16.4). When an app was in front at the lock, the stand-in is the app's last screenshot instead (chosen again as the exit starts, where a fingerprint counts as open once `Island.isLocked` is false even while `isDeviceLocked` lags, 0.29.6: after a long lock the fingerprint still read as locked, home's wallpaper slid in with home's entry held under it, and 0.29.5's re-choose swapped to the app halfway; home's entry is only held and played when the stand-in is not the app, and should home resume in front while the shot stands, the app having gone while locked, the shot is taken down and home's entry played) (`LockCover.appShot`, scale 1, same blur): the service takes one `SNAPSHOT_SETTLE_MILLIS` (500) after a window event and then every `SNAPSHOT_EVERY_MILLIS` (2000) while an unlocked app is the topmost application window (`AccessibilityService.takeScreenshot`, `canTakeScreenshot` in `bubble_service.xml`), drops it when home is in front, and the cover only uses it while `KeyguardManager.isDeviceLocked` is false, so a pull on a phone that still asks for a credential shows home's wallpaper and never the app (0.16.4). Home's real wallpaper no longer blurs on unlock, and home's unlock is started by the exit itself (`HomeLink.holdUnlock`) and held at its start (`NowBubble.isUnlockHeld`, Compose state the unlock's clock waits on) until the stand-in goes, so it plays only once the stand-in is gone (0.13.2); since 0.29.1 the hold is let go on the first exit frame the keyguard has gone (`isKeyguardGone`), and from then, once home has also resumed in front (`HomeLink.isInFront`, 0.29.2: on the keyguard going alone it showed an app opened from the lock screen, or home before its wallpaper, glitching in), the stand-in is hidden (`isHomeThrough`) so home's entry plays under the rising edge instead of waiting out the slide and `HOME_WAIT_MILLIS`; the user-present broadcast used to start it and often came after the hold had been let go, so the unlock it asks for is ignored while the held one plays or within `HELD_UNLOCK_WINDOW` (2.5 s) of the hold (0.15.9). Once the cover has left for an unlock it does not come back until the screen goes off (`LockCover.hasUnlocked`, read by `applyCover`): the keyguard still read as locked for a moment after a fingerprint, and the cover returned and slid out a second time, showing the stand-in again (0.15.11). Once the slide ends the stand-in and the cover stay (up to `HOME_WAIT_MILLIS`) until the user is present (`LockCover.isUserPresent`) and the keyguard's window has gone (`LockCover.isKeyguardDrawn`: a `TYPE_SYSTEM` window taller than half the screen, which is SystemUI's NotificationShade while the keyguard shows or fades), and only then go, so neither a scale jump nor the keyguard's own fading lock wallpaper shows at the hand-over (0.12.18; until 0.16.4 the stand-in went as the edge passed the top and a fingerprint showed Samsung's fade underneath). The slice never sinks back while it does. The escape and an occluding call still fade the cover over `FADE_MILLIS`. 
- Re-read on `ACTION_WALLPAPER_CHANGED` and on every screen-on, since Samsung's dynamic lock screen
  changes the wallpaper per wake.
- A video or motion lock wallpaper cannot be matched; the cover shows its still frame.
- **It is revealed from black, never simply there.** The window's own background is black; the
  `ImageView` fades in over `FADE_IN_MILLIS` (900; 560 until 0.22.0, which read as too quick to notice) while it zooms out from `REVEAL_ZOOM` (1.24) to its
  size over `ZOOM_OUT_MILLIS` (1300, a sharp ease-out), so the zoom is still settling after the fade is done.
  A screen-off puts it back at nothing and zoomed (`LockCover.onScreen`), so the first lit frame is black
  and every wake reveals; a cover laid while the screen is already on (the always-on alert lifting, an
  occluding call ending) reveals at once. 0.8.52's feathered ellipse growing from the thumb was replaced.

## What stays Samsung's, and what that costs

- **Fingerprint** needs the press delivered to SystemUI's window, not ours (above). Its guide icon is
  SystemUI's own full-screen, untouchable window above ours (`FP Iconview`), so it stays visible.
- **Occlusion.** An incoming call, a ringing alarm or the camera stands over the keyguard while
  `isKeyguardLocked` still answers yes. The service reads the interactive windows
  (`canRetrieveWindowContent`, `flagRetrieveInteractiveWindows`) and drops the cover while any
  `TYPE_APPLICATION` window is on screen; the log line `cover occluded=` lists the windows when it
  flips.
- **Locking.** Nothing is broadcast when the keyguard locks after a screen-off, so the lock is read
  again on every accessibility event and at `LOCK_RECHECKS` after the screen goes off.
- **The escape** stands in the bottom-left corner, `ESCAPE_SIDE` (72 dp) square, drawn as nothing, a
  plain tap (a Compose box in `IslandStage`, hit-tested there like everything else). A tap
  takes the cover and its touch window away at once and leaves Samsung's lock screen fully usable:
  swipe, bouncer, shortcuts, everything. The cover stays away until the screen goes off or the
  keyguard goes, so a failed PIN attempt does not bring it back over the bouncer. In 0.8.25 it was
  reset whenever `isKeyguardLocked` read false for a moment, and the bouncer's own transitions did
  that, so the cover came back under the finger; it is reset only by `ACTION_USER_PRESENT` and a
  screen-off now. It is the topmost child of the stage, so the menu's shield cannot take its tap. Since nothing of
  Samsung's can be touched before the escape, the bouncer never opens under the cover and the
  shortcuts are never hit blind.
- **Side edges.** The cover's windows leave `EDGE_STRIP_DP` (18) down both side edges to the windows under them, so Samsung's edge gestures and One Hand Operation+ handles work over the cover; a touch there reaches the keyguard too.
- **Unlock** is a swipe up that starts anywhere off the cards; a swipe that starts on a card never unlocks, even with the list at its end (0.8.45's bottom-edge-only start was reverted in 0.8.48). A card only treats a release as a tap if the finger moved no more than `TAP_SLOP` (4dp), and a fold pull ticks only when it changes the fold, so a short swipe gives no haptic. The clock, date and weather are never clipped to their boxes while the pull moves them (their `rise` blur is unbounded).
- **Lock clock into pill** (always on since 0.51.0, when the setting `lockClockToPill` was removed): on the cover the Clock pill holds the date (`ClockBubble.isShowingDate`) and the lock face's own date is drawn invisible, keeping its place so the clock does not move. The unlock pull is untouched: the clock and weather leave up past the edge as without the setting. With the setting on, `ClockFace` draws its lead text with `ScrambleText` instead of `AwayText`: the date, then, once the cover goes, the time typed over it in the symbol typewriter (scrambled only on that change, `wasDate`), with the seconds popping in after `TIME_TYPING` (520 ms). 0.8.63 typed the time on a face of its own and then handed over to `ClockFace`, which drew the clock a second time; 0.8.60's flight of the lock clock into the pill was dropped.
- **The gesture-navigation swipe from the bottom edge** may still reach the keyguard: Launcher's
  input monitor sees touches whatever window is on top. If it shows the bouncer under the cover, the
  escape is the way out until the cover hides for the bouncer too.
- **Samsung's status bar** is under the cover as well; the Clock and Status bubbles stand in for it.
- **The keyguard's own unlock animation** plays under the cover and is never seen. The swipe cannot
  be rubber-banded (states.md: nothing publishes its progress).

## The elements

Layout on the 360x780 dp screen, top to bottom:

| Element | Where | Reads from |
|---|---|---|
| Weather | One centred line at the very top, `LINE_GAP` under Main at the punch hole: the condition glyph and `4° Bewölkt` | `WeatherWatch` |
| Date | Above the clock's hours, left-aligned with them (`DATE_INSET` 4, `DATE_GAP` 2), on the weather's line (0.8.57): `Mo. 30. Nov`; it is measured into `lockClock` with the clock, | system time |
| Clock | Top-left (`CLOCK_LEFT` 24; its top, the date's, is the weather line's `grab + compactHeight + LINE_GAP`): hours over minutes at `CLOCK_SIZE` 5.6 on a tight `CLOCK_LINE` 0.8 with the minutes tucked up under the hours by `MINUTES_TUCK` (0.14 of a row; 0.11.7) (seconds `SECONDS_LINE` 0.76), in Turnaround (`Faces.turnaround`, not the Clock pill's font setting), with the seconds stacked top to bottom on their right between the two rows, as the Clock pill wears them; every figure stands in the widest figure's cell (`digitCell`), and one that changes rolls up through a blur on a spring while the new one settles in from below (`Digit`) | system time |
| Notifications | Held in the room between the clock and the fingerprint sensor (0.16.3): stacked up from `LOCK_FLOOR - LOCK_GAP` (556, just over the sensor) and fitted up to the clock's foot (`lockClearTop()` = `lockClockDrawn().bottom`). The cards no longer wrap around the clock (the `cutOf` corner cut and its drawn second layout are gone) and no longer stop above the Now pill: their overflow stays drawn past both edges, behind the clock (`LockFace` is composed after `MainBubbleView` in `Stage`) and behind the Now pill (`zIndex` 1 on the cover). A card at least `BAND_SHOWN` (60 %) inside the clear band (`bandShare`: its share between `lockClearTop()` = `lockClockDrawn().bottom + LOCK_TOP_LEAD` (28) and `LOCK_FLOOR`) stands whole, even where it reaches past either edge, and one with less is not drawn, crossing over `BAND_FADE` (160 ms) as a scroll moves it past the line; its blur pane is the whole card while it stands and none once it has gone (0.22.4). Until 0.22.3 a gradient masked over the whole list faded each card by its position past either edge, so a card mostly in view stood half-faded and the cards behind it showed as ghosts. A held card stands whole whatever its share. An Alert standing when the phone locks is dropped at once with no flight home (`MainBubble.dropAlert` on `ACTION_SCREEN_OFF`), so it is not there on the next wake (0.22.6). A hidden card takes no taps and does not count as a card for the unlock swipe (`MainBubble.hiddenRows`, read in `followUnlock`), so a swipe up from where it hides unlocks (0.22.5). On the cover the list rubber-bands `LOCK_RUBBER_SHARE` (3) times as far past its ends, and the band share ignores that rubber-band (0.29.3), so pulling past an end never slides a card out — a card only leaves the band when a scroll brings another in, so a pull carries the cards behind the clock and the Now pill. On the cover the Now pill stands over the list (`zIndex` in `Stage`), since the full-screen list otherwise took its taps; while a card is held for the fingerprint the pill has no pointer input at all, since a box standing over the held card took its taps even while ignoring them. Opening a card's actions keeps the list's top where it stood (`coverTop`) and grows the cards down to the sensor, and up only past it; closing them pulls the bottom back. While a card's actions open or close and `ROW_RESIZE + COVER_HOLD_MARGIN` after (`isCoverHeld`), the menu's top snaps with the row instead of easing after it, and the list is not scrolled to centre the card. A throw that hits an end, or a pull let go past one, bounces each visible card on its own from the end that was hit, `END_BOUNCE_STAGGER` (25 ms) apart (`MainBubble.bounceCards`, `endBounceRound`). The fade is masked once over the whole list, never per card, so a swiped or pulled card is not cut at its row. On the cover each card takes the same `pillFill` and hairline as every other pill (0.8.30's white frost made them read as another kind of pill), dropping out of Main on wake as the menu's rows do, except that only a card standing in the band (`BAND_SHOWN`) drops, staggered by its height on the screen; the rest are simply there, folding long bodies at the menu's own ceiling. The list's viewport is fitted from `lockClearTop()` (the top fade, whole) down to the floor, so cards above it are reachable by scrolling; above it they still draw, fading. On the cover a resting card is held to a third of the clear band (`LOCK_MIN_SHOWN` 3: (band + `CLUSTER_GAP`) / 3 − `CLUSTER_GAP` − padding, never under the icon's height), so at least three stand in view; a longer body is cut there and fades out over `CUT_FADE` (22 dp), and a held or opened card stands whole (0.22.6; from 0.8.59 every card stood at its whole height). A released scroll's throw is projected through the decay and lands on the nearest card's bottom edge (or either end) on a spring carrying the release speed (0.8.33's snap to an end only threw every partial scroll back to the bottom). A vertical drag anywhere on the cards' column, gaps included, scrolls; the actions pull down at once from a strip along either side of a card (0.8.36 gated it behind a rest and the pull stopped working), and a folded app's head unfolds only after the finger rested `PULL_REST` (180 ms) first | the shade the Notifications menu reads |
| Now bubble | At home's bottom (`NowBubble.homeBottom`, from the launcher's dock), open or compact; before home has laid out, where the Dashboard stands it (`Dashboard.compactNowBottom` / `openNowBottom`, plus the Now layout shift), under the cards; an open pill that reaches above the floor lifts the cards with it | already built |

**The Now bubble wears the Dashboard's faces.** While covered it is the small pill (`COMPACT_WIDTH`
x `COMPACT_HEIGHT`) or, on a tap, the bigger one (full width x `HEIGHT`), with the Dashboard's tabs
(media, alarm, uptime, moon), its tab dots and its gestures; the old wide lock card and its tall
open player are gone. It stands whenever the cover does, not only with a song, and flies home into
Main when the cover goes (unlock, escape, a call over the keyguard).

**Wake to the lock screen** (0.22.0, `wakeToLock`, Settings › Behaviour › Alerts, off by default): a notification arriving on a dark, locked screen no longer shows the always-on alert; `BubbleService.deliver` only lights the screen, and the cover reveals and its cards enter as on any wake, the new one among them. An arrival with the phone unlocked still gets the ordinary Alert.

**The wake veil** (0.22.1): when that wake was a notification's, everything on the screen but the new card stands under a black veil at `Island.WAKE_DIM_ALPHA` (0.6): a full-screen box in `Stage` (`WakeDim`) between the lock face and the cards, the other cards' and the Now pill's own alpha, the new card (`Island.wakeNotice`, its key) untouched. The first touch anywhere (`Island.onTouch`) fades it out over `WAKE_DIM_LIFT` (180 ms); a screen-off or the cover going clears it.

**A second notification from the newest card's app** (0.22.1): while the cover stands and the arrival's app is the app of the newest card (its cluster not unfolded), `addToNotifications` sets `shot` instead of `arrival`. A `SHOT_WIDTH` × `SHOT_HEIGHT` (44 × 18) liquid pill shoots out of the Now pill's top into the card's bottom edge over `SHOT_FLIGHT` (340 ms, `Curves.open`), fading from `SHOT_FADE_FROM` (0.7) of its flight; on landing the card pops (spring 0.4, 420, kick 1.6) and its new content fades in over `SHOT_CONTENT_IN` (200), where it stands instead of rising in as a card of its own.

The cover's cards always rise from below: until 0.22.0 `NotificationsMenu` set `isDropping` from an effect, a frame after opening, so on the cover the first frame eased the list's top over `NowBubble.GROW` from wherever the menu last stood and the cards came in from the top or at a different height on each wake; the opening frame now snaps.

**Pill mode** (0.19.0, `lockPills`, Settings › Behaviour › Alerts, off by default) replaces the cards with `LockPills`: the Notifications menu is never opened on the cover, and each conversation (owner + title, as the menu groups them) is one pill of `NowBubble.COMPACT_WIDTH` × `COMPACT_HEIGHT` × 1.2 (228 × 52.8), stacked up from `LOCK_FLOOR - LOCK_GAP` with `PILL_GAP` (8), newest at the bottom, only as many as fit up to `lockClearTop()`, fading over `TOP_FADE` (48) above it. A pill is the badge (`icon ?: appIcon`, else the accent with the app's initial) left, the title over the newest line right, both one line fading out at the end, and the app's accent as a 2.5 dp line along its bottom edge between the rounded ends (the small Now pill's edge wave in the app's colour). It draws `pillFill` with the rows' hairline and lends its box to a blur pane (`Island.glass`, `lockPill:` + id), dropped while the unlock pull moves it. A tap grows it to the open Now pill's width (`screenWidth - 2 × INSET`) and its content's height on `NowBubble.GROW` / `Curves.grow`, crossfading to the app's name, the title, the age and every line; the stack is bottom-anchored, so the others are pushed up out of its way and dim by `ASIDE_DIM`. A swipe down on the open pill shows Open (`LockFocus.toggle`, so the unlock pill and the open-on-unlock work as for a card), the app's actions and Dismiss; a swipe up hides them, a tap closes the pill. The unlock swipe never starts on a pill (`lockPillBounds`, read in `followUnlock`). The pills lift with the pull (`lockLifted(1f)`) instead of homing into Main as liquid.

**No Alert on the lock screen** (0.22.4): an arrival while the cover stands never shows the Alert. With cards open it rises in at the bottom and pushes the rest up (`addToNotifications`); with none open `onNotice` opens them, so it rises in the same way; in pill mode the pills take it.

**The notifications are standalone cards.** They are the Notifications menu's rows and gestures
(`openNotifications(isAtThumb = true)`), but nothing of the menu shows around them while
`Island.isCovered`:
- no frost, Main is not punched to the camera ring, no clear button or count, no system notices;
- each card rises into its place on the drop spring instead of dropping out of Main;
- the list's floor is `LOCK_FLOOR - LOCK_GAP`, so the newest card sits just over the sensor, behind
  the Now pill; the viewport's top is the clock's foot, and each card fades by its height past either
  edge (`heightFade`, the blur behind it by its centre);
- the right-edge pull that dropped the Notifications menu to thumb height is gone, on the cover and
  off it;
- it cannot be closed while cards remain: `toClosed` refuses it while the cover stands; dismissing the
  last card closes it;
- the shield registers no proxy: the cover's own windows already forward every touch into the
  stage, and a full-screen shield proxy would have covered the sensor.
A tap on a card focuses it (`LockFocus`, 0.8.39): the keyguard never let a notification opened under it
through. The card rises to stand `FOCUS_CARD_GAP` (16) under the clock's focused line (`lockFocusTop()`) on a spring
(0.82, 240), while the clock's figures spread out of their stack into one line along the hours (minutes beside
the hours with a colon fading in between, `LINE_FORM_GAP` (14) either side of it, the seconds side by side after
them, centred on the hours' line, 0.11.9) and grow until the line
spans the screen less `CLOCK_LEFT` on both sides, at most `LINE_GROW_LIMIT` (1.3) times and shrinking if the line is wider (0.11.10); the date and weather stay.
The card's icon grows from `ICON_SIZE` (40) to `FOCUS_ICON_SIZE` (42), the app's name centres on it, and the title
and body move down to start `FOCUS_BODY_GAP` (8) under it across the card's whole width, so the card grows; the
name goes to `FOCUS_NAME_SIZE` (0.98), the title to `FOCUS_TITLE_SIZE` (0.92) with `FOCUS_TITLE_GAP` (4) more
under it, the body to `FOCUS_BODY_SIZE` (0.84) (0.22.1 made the focused content smaller than 0.11.10's 46 / 1.15 / 1.04 / 0.94), and the age is held at the card's top right (`headerShift`); the title and body sizes change once with the focus, not along its spring, since re-laying wrapped text every frame lagged the tap (0.11.10), while the one-line app name follows the focus spring (`nameLift`, 0.22.1). The held card keeps the ordinary card fill: 0.22.1 removed the flood to `FOCUS_FILL` (85 %) from the tap point, which read as a darker card. The other
cards fade to nothing, shrink by `FOCUS_SHRINK` (15 %) about their centre (`steppedBack`), sink `FOCUS_SINK` (120) toward the bottom (0.22.1), and stop taking touches; their blur panes are read off their drawn boxes and are gone by `OTHERS_GLASS_GONE` (0.6) of the focus, and every frame of the focus spring asks for a pane sync (`Island.onBlobsDrawn` in `LockFocus.toggle`), since a faded card stops drawing and its pane stood on at a stale blur after the card had gone (0.22.1); the Now pill stays (0.11.7) and stops taking touches. The cover's
wallpaper fades under a black veil at 5% (`FOCUS_DIM_ALPHA` 13 of 255) with the focus; the blur it replaced lagged the tap (`LockCover.setFocus`, 0.11.11). 180 ms in, `UnlockPill` pops in
from nothing as a 60 dp circle (spring 0.45, 260), centred `PILL_RISE` (24) above the sensor so Samsung's
fingerprint mark stays clear, with a pulsing ring at its middle and no icon. The notification is
opened on `ACTION_USER_PRESENT`, so the exit homes only the focused card. While focused, any tap off the pill,
or a pull down anywhere, card included, revokes the focus (`followUnlock` reads it first and consumes it, 0.11.9);
no card takes a gesture, so the actions pull is off. Dismissing the card revokes it too. While focused, holding the pill (whose ring sits over the sensor's square,
which the cover always takes) `HOLD_MILLIS` (300) fills the ring, stands the cover aside and dispatches a
asks the keyguard to dismiss through `UnlockActivity` (`unlock`), the pull's own path, so the keyguard is hidden at once behind the occluding activity; until 0.17.1 it dispatched a swipe up the keyguard (`swipeUnlock`), which ran the keyguard's own exit, and its lock wallpaper faded out after the cover had already gone. Without a
focus the same hold on the square unlocks the same way, with no pill. A
screen-off clears the focus with everything else.

## Motion

**Enter** (screen on, keyguard up): the cover is already there; the elements come in on one stagger.
The clock's six figures roll up into place the way a tick rolls one (`tick`: a figure's height, through a
blur, squashed), each on `Curves.settle` over 560 ms, 70 ms apart from the first hour to the last second
(`clockWave`); the date and weather line starts 90 ms later and rises 10 dp and fades in character by
character, 16 ms apart, 380 ms each (`lineWave`, the weather glyph counted as one character); leaving plays
both waves backwards in 240 ms, and 140 ms in the menu opens. A notice arriving while the cover is up rises in at its place at the bottom on the same spring instead of sliding in from the side. Samsung's Always On Display package (`alwaysOnPackages` in `IslandNotificationListener`) is refused at the source, so neither the cover nor the Notification Center lists it; `traceVerdict` logs each post's `visibility`, lock-screen override and Samsung extras to find any other AOD-only notice. Its cards do not drop out of Main on the cover:
each visible card rises 44 dp, fades in and pops from 0.92 scale on a slightly overshooting spring (0.62, 320),
staggered by its height on the screen from the bottom up, the card nearest the sensor first (0.22.0; it ran top-down before) (`LOCK_RISE`, `LOCK_POP_SCALE`, `LOCK_POP_DAMPING`, `LOCK_POP_STIFFNESS`); the ones behind the fades are simply there. A carry in the clock
(08:59 to 09:00) rolls right to left, each figure 50 ms after the one to its right (`CARRY_STAGGER`).

**Always-on alert:** while `Island.isScreenDark` stands the cover is not shown (`applyCover`), so the dark
alert is read alone; lifting the dark brings the cover up and the lock screen enters fresh.

**Swipe up to unlock** (`LockSwipe`): an upward drag that does not start on a card (cards scroll the
list) is read by the stage ahead of every element. `travel` is the finger's rise past the slop;
`progress` runs to `THRESHOLD` (100 dp), `beyond` over the next `PAST_SPAN` (120), and `drive` is
`progress + beyond x PAST_DRIVE` (0.6).
- **Clock:** shrinks toward its top-left corner by `drive x CLOCK_SHRINK` (0.22), rises with the date at 0.6 of
  `faceRise` (travel x 0.55 the whole pull: it no longer slows to 0.12 past `FACE_REACH`, so the clock, date and weather keep rising with the finger); the minutes close on the hours by
  `drive x ROW_CLOSE` (8 dp) while the lower second moves away from the upper by `drive x SECONDS_OPEN`
  (10 dp). From the snap its figures rise to the very top of the screen (`leaveUp`: each travels its own
  resting top plus its height), left to right from the first hour to the last second (`clockLeave`, `CLOCK_LEAVE_STAGGER` 50 ms apart),
  whole and unfaded until it is past the top edge (0.8.64; it faded under the status bar before). A held pull past the snap
  drives the leave at `PULL_EFFECT` (10 %) of its strength, so it starts at the snap but only creeps; the release (a commit
  or a flick) finishes it at `LEAVE_RELEASED` (420 ms for the whole leave) with its own staggers (`LockSwipe.isLeaving`). Each character's rise is its on-screen bottom over its layer's scale (read with `boundsInRoot` at rest) times `LEAVE_ROOM_PAST` (1.3), since the rise was measured unscaled under the clock's shrinking layer and stopped short of the edge. 0.8.64's slow-start curve was reverted.
- **Date and weather:** stand until the snap, then leave left to right the same way, each character rising
  past the top edge the same way (`leaveWave`, `leaveUp`); pulled back under, they come back. Every clock, date and
  weather character carries a small black backdrop (a text shadow, `BACKDROP_ALPHA` 0.35, `BACKDROP_BLUR` 6 dp). The date rises
  with the clock; the weather, under the punch hole, only at `WEATHER_LIFT` (0.15) of `lift`.
- **Now pill:** drawn back like a sling (`nowDraw`): down by 0.4 of travel (0.06 past the threshold),
  across with the finger's sideways drift by 0.3, squeezed to `Sling.DRAW_SQUEEZE` (`NowView.frame` folds it about its centre whenever the pull's fold exceeds the flight's `ballShare`; 0.8.50 compared the fold against a share that already held it, so it still folded toward the left glyph). Its readings
  (`metaShown`, `timelineShown`) fade out over the first 60 % of the threshold (`nowFace`) and it folds
  around its centre to `NOW_FOLD` (0.85) of the drop (the flight home then keeps the centred fold, `isFoldCentred`) by the threshold (`nowFold`). Once the finger has been moving for
  `HOLD_EASE_AFTER` (600 ms) the draw relaxes to `TENSION_HELD` (0.55) over the next 400 ms of movement; only time between moves counts (each gap capped at `MOVE_GAP_COUNTED`, 50 ms), so a finger held still leaves the pill where it is. Its artwork is one element: it travels from the face's tile (26 dp, corner 8) to the fold's centre and rounds into the 44 dp ball with the fold (`artTravel` in `NowView`), the face's own tile standing aside while it does; the pop-in, the flight home and the snap-back onto home (`NowBubble.artTravel`) carry the same artwork. It never fades.
  Let go under the threshold, `travel` springs back to rest under-damped (0.38, 520), so the pill shoots
  past its rest and settles as if slung. Let go past it and the finger's throw (`Sling.throwOf` over
  the trail) is kept; when the cover goes `NowBubble.leave` takes the drawn-back pill as it stands
  (`takeNow`, fold and faded readings included), skips its own wind-up, bows its path the way the finger threw and flies home in 440 to
  300 ms by the throw's speed.
- **Cards:** each card is its own spring (`CardPull`, stepped every frame) chasing a point the pull
  draws toward Main's centre: `LockSwipe.reach` = `CARD_REACH` (0.85) × (1 − e^(−travel / `CARD_REACH_SPAN` 180dp))
  of its rest distance, so it keeps closing in for as long as the finger moves and never arrives while held.
  Stiffness `CARD_STIFFNESS` (420) falls with distance over `CARD_LAG_REACH` (260dp), so the far cards trail
  the near ones like a chain; damping 0.72. Each shrinks toward its top centre by how much of its own way it
  has really come, to `CARD_FLOOR` (0.2) at Main, and stretches along its speed by up to `CARD_STRETCH` (10 %).
  The cards that home on the unlock (`MainBubble.homingRows`, the clear band, at most `HOMING_LIMIT`) are drawn while held as the same liquid pill the release homes (0.12.17): from its first pulled frame a card's fill is a fully opaque liquid blob in the card's own outline (a blob below full opacity is eroded by the shader, so fading one in grew a second pill inside the card, 0.13.5), and over the first `CARD_SWAP` (12 %) of its way the card's content and edge fade off it while the card's layer is drawn along the blob's outline (`pulledShape`); the blob starts at its rest box (`rowRests`), which narrows toward Main's width on `powerTwoOut` and squashes to its height on `powerTwoIn` by that share, rises by the spring's `rise` and stretches with it; the release homes each card from the shape the pull drew (`pulledShapes`) with no hold, so held and released are one motion. A pulled card drops its blur panes and its depth blur for as long as its `rise` is above 0, since re-blurring behind every moving card each frame made the pull lag (0.12.18).
  The snap's kick lands on every card's target, so they bounce as springs rather than as one box. Past the snap their content fades with `beyond` while the silhouettes stay, and on the unlock they home into
  Main from there as the Now pill does.
- **Reader pill:** rises at 1.0 of `lift`, shrinks by `drive x 6 %`, fades with `beyond`.

Crossing the threshold kicks a bounce through all of them (a spring with 0.3 damping lifting them
8 dp and swelling them 3.5 %, the clock's rows closing another 6 dp) with the `Snap` haptic; falling
back under it ticks. Let go past it and `travel` runs on to the end of `PAST_SPAN` over 260 ms while
the cover stands aside and `UnlockActivity` asks the keyguard to dismiss: a trusted keyguard unlocks,
a secure one brings up Samsung's own PIN or pattern in view, and the fingerprint still works there.

**Exit** (the keyguard goes, the escape, or the swipe): the cards close the way the menu always does
— they narrow, rise and squash home into Main as liquid (`homing`), from wherever the swipe lifted
them. The Now pill flies home into Main, from where the swipe drew it back when it did. The wallpaper slides
out past the top (above) so the launcher shows through, and the clock, date and weather play the pull's own leave
(0.8.59): without a pull `LockFace` drives it itself over `LockSwipe.LEAVE_FASTEST` (900 ms). The lift is cleared 600 ms later.

**Exit** homes the cards that stood between `lockClearTop()` and `LOCK_FLOOR` (`isMenuCovered`), since by the time the cover goes the menu's box no longer stands where they were.

**Screen off while locked:** nothing animates. Hiding the stage closes the menu with no homing (`MainBubble.vanish()`), lands the Now pill at home (`NowBubble.vanish()`) and bumps `Island.stageRound`, which rebuilds the whole stage at rest, because any animation running when the display went off froze and played out on the next wake. Showing the stage again calls `NowBubble.settle()`, so every wake is a fresh enter, and the cards rise in from below.

**The screen going off resets everything** (0.29.2): hiding the stage for the screen going off closes every open size of Main (`MainBubble.vanish(isAsleep)`: menu, panels, Alert, lock list), drops all homing and any touch in progress, and folds the expanded group, so the next wake and unlock play their entries from rest; a stage hidden for full screen or landscape still only closes an extended Main. Home does the same on `ACTION_SCREEN_OFF` (`HomeState.sleep`): drawer, search, folder, menus and settings snap shut and a running entry is cancelled.

**Wake entrance** (`Wake.kt`): hiding the stage for the screen going off sets `Island.isWaking` before the rebuild; showing it again clears the flag after `WAKE_SPAN` (and at once for a dark arrival), so only what was composed for the wake enters this way. Every step waits for `isStageHidden` to drop, since the rebuild runs while the screen is still off.
- **Now pill** (`NowBubble.popIn`): on the cover `arrive()` no longer slings it out of Main. It pops up where it stands as a circle (`poseScale` 0 → 1 on `Curves.enter`, 300 ms, folded at its middle) with its artwork as the ball, scaling with it, and the artwork travels to its tile as it unrolls to its width (`ballShare` 1 → 0 on `Curves.grow`, 380 ms), and at 80 % of the width its face springs in with an overshoot (`tabShown`, `metaShown`, `timelineShown`; damping 0.45, stiffness 520). The sequence is `unrollIn`. It comes first: the clock and the cards wait `NOW_LEAD` (150 ms, `LockFace`) for it when there is media. The pill is told of the cover by `applyCover` itself (`NowBubble.onCover`), not a frame later through the composition, which does not run while the screen is off, so a wake never settles it before it knows it is covered; a pill already standing when the cover comes pops in again.
- **Dashboard on the cover:** opening or closing it only moves the standing pill between the two homes; it is slung or popped only if it was not showing.
- **Main:** the same `unrollIn`. Its body and clip pop from the centre as a circle `height` wide, the drawn width runs from `height` to the frame's width, and the face springs in from 60 % scale.
- **Clock:** each character of the time and the two stacked seconds appears in turn, typewriter-style, 55 ms apart from 120 ms (`typedOnWake`).
- **Status:** each slot pops in from nothing around its own centre, with its own random turn of 25–80° either way, 60 ms apart from 140 ms, on a spring with 0.5 damping (`poppedOnWake`).

## Open questions

1. The exit of the clock, date and weather — fade, or a movement of their own?
2. Notification privacy: the listener sees full content whatever the lock screen's own privacy
   setting is. Full content on the cover, or follow Samsung's "hide content" setting?
3. Does the Clock bubble at the top-left of the bar stay while the large clock is on the cover?

## Opening a card, and the lock menu (0.23.0)

Every card, in the Notifications menu and on the lock screen alike, shows a down arrow (`Glyphs.arrowDown`, `ARROW_SIZE` 18dp) centred on its right edge, in a strip (`ARROW_SIZE + ARROW_GAP`) the header and body leave free; a tap within `ARROW_HIT` (48dp) of the card's right edge opens or closes its full text and actions (`toggleGroup`), and the arrow turns over `ROW_RESIZE`. A closed card is held to `MENU_CAP` (124dp of content) in the menu and to a third of the clock's band on the lock screen, its body fading over `CUT_FADE` where it is cut; an open or held card stands whole. A pull down on a card opens it (up closes it, and a folded card unfolds or folds as before) only while the list has nothing to scroll (`notificationsScroll.maxValue <= 0`); once it can scroll every vertical drag scrolls. The edge strips that used to open the actions from either side (`ICON_GRAB`, `PULL_REST`) are gone.

On the lock screen a pull down on the cards past `LOCK_MENU_PULL` (40dp) opens the lock menu (`Island.openLockMenu`): `Island.lockMenu` runs 0 → 1 over 420ms on `Curves.grow`, the clock and the weather line fade and rise `MENU_CLOCK_RISE` (36dp) away, and `lockClearTop()` moves from under the clock to `grab + compactHeight + LOCK_MENU_GAP`, refitting the menu every frame, so the cards that stood behind the clock come into the band and rise `BAND_RISE` (24dp) into place as they fade in. The drag scrolls on from there. While the lock menu is open a card pulls open like in the menu. A tap off the cards (in `followUnlock`), a tap on a card to hold it, the cover leaving or the screen going off closes it (`clearLockMenu`). The card cap keeps reading the clock's band (`lockClockTop()`), so cards do not grow as the lock menu opens.

### 0.24.0

A pull down on a lock card first opens that card once it has travelled `LOCK_EXPAND_PULL` (26dp), and only a pull past `LOCK_MENU_PULL` (120dp, 40 in 0.23.0) opens the lock menu. With the lock menu open nothing fades at the band: `lockBandTop()`/`lockBandBottom()` reach a screen past either edge as `Island.lockMenu` reaches 1, so cards scroll out of the screen whole, and `listFoot()` runs the list on to the screen's foot. The lock menu's list ends `NOW_GAP` above the Now pill (`floor()` eases there with `lockMenu`), and the card cap eases from the lock cap to `MENU_CAP` with it. During the wake veil the dimmed cards' blur panes fade with them (`wakeShown`), since the panes stood whole behind faded cards and the veil read white; `WAKE_DIM_ALPHA` is 0.7 (0.6).

### 0.25.0

With the lock menu open, an upward swipe past `LOCK_MENU_CLOSE` (70dp) closes it, at the list's end for a swipe on the cards (`MainBubble.isLockUnlocking`) and from the first move for one off them (`followUnlock`'s `menuHeld`), and the same swipe then goes on as the unlock pull from where the menu closed. The wake veil also blurs the lock wallpaper by `WAKE_BLUR` (10px, `LockCover.setWakeBlur`), clearing with the veil. Three lock cards always stand in the band: each card's cap gives up its own stacked edges and group divider, and while one card is open the others shrink to their icon's height and the open one is held to what is left (`yielded`, `LOCK_OTHER_ROOM`), its text cut before its actions.

### 0.26.0

A list opened on the cover keeps the cover's layout until it has left (`MainBubble.isLockList`: `Island.isCovered` or the menu was opened covered), so a fingerprint unlock, which drops the cover before the menu closes, no longer re-lays the cards out at the menu's cap and ceiling mid-exit; the lock cards' text only fades on the way out (no shrink, rise or blur), like the swipe. An opened card stands whole with its actions at its foot on the lock screen too, and the list centres it (`centreGroup`) as the menu does. A cut body's `CUT_FADE` starts below its first line and the cut never falls above it (`firstLineEnd`). A pull down on a lock card opens it at `LOCK_EXPAND_PULL` (26dp); from there the list follows the finger at `LOCK_MENU_SHIFT` (0.3) until `LOCK_MENU_PULL` (90dp past the opening) snaps the lock menu open, the shift carried on as scroll. Cards leaving or entering the band no longer fade: they slide out past the screen's side and back in over `BAND_SLIDE` (320ms), to the left above the band's middle and to the right below it (`bandSide`); the group divider does the same.

### 0.28.0

The lock pull is split by speed. A downward drag on the lock list is decided once it has travelled `LOCK_DECIDE` (24dp): reached within `LOCK_FLICK` (110ms) of the touch it is a flick and scrolls the list (with the usual fling); later, a slow pull, which opens the card under the finger (`toggleGroup`), and a slow pull on the already opened card opens the lock menu. One gesture does one of these; the old continuous card → shift → menu pull (`LOCK_EXPAND_PULL`, `LOCK_MENU_SHIFT`, `LOCK_MENU_PULL`) is gone. Opening the lock menu no longer re-lays the list: `lockClearTop()` stays under the clock, the lock `floor()` stays at the sensor and the card cap stays the lock cap, so the cards in view keep their places and only the band widens with `Island.lockMenu`, sliding the cards above in from the left (nearest first, upward) and those below in from the right (nearest first, downward). Scrolling up in the open lock menu stops where the newest card stood on the wake (the scroll's end), and a pull on past it still closes the menu into the unlock. A card's band share snaps until its wake entry has finished (`bandShown`, a divider's for its first two frames), since every card read as outside the band before it was laid out and the whole list slid in from the sides on each wake.

Home resuming drops the app's shot at once (`BubbleService.forgetAppShot` from `HomeActivity.onResume`). The shot used to be dropped only by a snapshot taken with home in front, so a lock during the go-home animation kept it, and with home paused behind the keyguard (`isInFront` false) the unlock slid the app in over home.
