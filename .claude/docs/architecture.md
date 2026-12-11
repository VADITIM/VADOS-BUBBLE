---
paths:
  - "app/src/main/java/**"
  - "app/src/main/assets/**"
---

# Architecture

## The split

Kotlin owns everything only the system can answer: windows, permissions, notifications, media sessions, the camera's torch, the vibrator, the blur. The WebViews own everything visual — layout, state names, gestures, timing. Nothing draws on both sides of that line. A new indicator is a watcher in Kotlin plus a face in the page, never a Kotlin view.

`BubbleService` is an `AccessibilityService` and the single host: it holds the bubble's window, forwards every watcher's payload into `pill.html`, and exposes the bridge the page calls back on. Its companion is the one door the watchers knock on (`deliverNotification`, `deliverMedia`, `deliverTorch`, …) — watchers never reach a window themselves.

## Watchers

One file per source of truth, each pushing a JSON payload or `null`:

| File | Source |
|---|---|
| `IslandNotificationListener` | posted notifications, and the shade's full list |
| `MediaControl` | `MediaSessionManager` — the playing song |
| `TimerWatch` | the clock app's ongoing notification |
| `CallWatch` | an ongoing call notification |
| `DbWatch` | DB Navigator's ongoing travel-companion notification — its extras, or its RemoteViews' text when the extras are empty |
| `TorchWatch` | `CameraManager.registerTorchCallback`, and setting strength |
| `NowWatch` | a recording running, a transfer in flight — both read off ongoing notifications |
| `AlarmWatch` | an alarm ringing, told apart by its full-screen intent — recognised only so that nothing is drawn for it |
| `BatteryWatch`, `MicrophoneAccess` | charge, sensor privacy |
| `ConnectivityWatch` | the default network and its name, USB, tethering, and what is paired over bluetooth |

**A notification is listed and announced if the shade would draw words for it.** Its title and text are read through every field a style may carry them in — big title, conversation title, big text, inbox lines, the last message, sub-text, ticker — not only `EXTRA_TITLE`/`EXTRA_TEXT`, and a group summary is skipped only while a child of its group is standing; a summary alone is the notification (Reddit posts some that way). The `KILL_GRACE` re-check asks the same question again, so a summary whose child landed during the grace is not announced twice.

A watcher decides *what is true*, never how it looks. Colours and names live in `AppStyles`; the payload carries them as data so the page never learns app names.

**A watcher decides what is true *now*, and the platform is full of things that are merely still there.** A media session outlives the playing it was created for — an app leaves it in the active list, metadata intact, until its process dies — and so does an ongoing notification an app forgot to cancel. A watcher that reads existence as truth turns every one of those leftovers into a bubble opening out of nowhere, which is the worst failure this app has, because it happens while nobody is doing anything. So the test is never "is there one": it is a state the source itself declares, and where a source is genuinely ambiguous during its first seconds (a player is STATE_NONE while it connects) the watcher listens through them rather than believing them. Where the source's own state cannot tell them apart either — Spotify's session stays PAUSED for hours after the app is closed, which is exactly what a genuinely paused player looks like — the second reading is whether the *system* is still offering the thing anywhere else: a player nobody can reach any more has no notification and no card in the media panel.

## Windows

**One window draws, and it draws everything.** Bubbles have to merge, merging is one SVG goo layer, and a goo layer reaches exactly as far as the surface it is drawn on — so a bubble in a second window is a bubble that can never be liquid. That single fact decides the window model: a full-screen **canvas** window holds the one WebView, and every bubble, satellite, dot and panel is drawn in it. A new bubble never gets a window of its own.

The canvas is `FLAG_NOT_TOUCHABLE`. It has to be: it spans the whole status bar, and every pixel a touchable window covers is a pixel the notification-shade swipe cannot start on — a full-width touchable overlay makes the top of the screen dead. Untouchable, it draws over the bar and the swipe passes straight through it.

Touch therefore arrives from somewhere else: small transparent **touch-proxy** windows, placed over whatever is interactive at that moment — the resting bubble, the clock and whatever is standing in it, an open panel's box — and nothing else. A proxy carries no content. It reads the raw `MotionEvent` and forwards the coordinates into the page over the bridge, and the page does its own hit-testing in its own coordinates. The page owns which proxies exist and where they are, because the page is the only side that knows what it is currently drawing.

The obvious alternative does not exist for us: `TOUCHABLE_INSETS_REGION`, which would make one window touchable only where the shapes are, lives on `ViewTreeObserver.OnComputeInternalInsetsListener` — a hidden API, blocked for an app that is not SystemUI. It is not worth another attempt.

Every overlay window here follows the same shape:

- `TYPE_ACCESSIBILITY_OVERLAY`, `FLAG_NOT_FOCUSABLE`, `FLAG_LAYOUT_NO_LIMITS`, `FLAG_LAYOUT_IN_SCREEN`, `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`, and insets consumed — without those it is pushed below the cutout and can never stand in the status bar.
- `FLAG_WATCH_OUTSIDE_TOUCH` on the proxies, because a tap elsewhere has to close an open panel and a proxy is far too small to hear it from the DOM. `ACTION_OUTSIDE` reports the touch without consuming it, so whatever was really tapped still gets the tap. Two things about it decide code rather than being trivia. **It arrives before the touched proxy's own down**: the dispatcher walks the windows front to back, and every proxy standing above the one being touched reports outside on the way past — so the page hears "a press happened somewhere else" before it hears the press, and anything keyed to `shared.isTouchDown` is reading a flag that has not been written yet (see [motion.md](motion.md), "One finger may change the bubble's state once"). And **the point is only real when the press is ours**: a touch in another app reports at `0, 0`, coordinates the system zeroes on the way out. That an extended bubble closes on it anyway is luck — `0, 0` is outside the bubble — not a reading of where the finger was.
- `windowAnimations = 0` and `setCanPlayMoveAnimation(false)`: the page owns the motion, and a window-manager animation on top of it is a second, wrong one.
- Nothing visible, nothing touchable — an invisible window still swallows the shade swipe, so alpha 0 goes together with `FLAG_NOT_TOUCHABLE`.
- A fixed-size WebView stage clipped by the window. Never resize the WebView: resizing reallocates its surface, which reads as the interface blinking out for a frame.

The canvas is the **whole screen**, not the status bar. It has to be: the lock screen carries a bubble of its own at the bottom, and a bubble is only liquid with what shares its surface — so the one page reaches from the cutout to the thumb. It is untouchable and transparent where nothing is drawn, so the extra room costs the surface and nothing else.

There are nine windows plus the lock screen's notification proxies — the landscape one is described below, and the `NOTES_PROXIES` pool (one window per notification group and one for its delete-all, all given no size while unlocked, all added below every other proxy) in [states.md](states.md#the-notification-list): the canvas, the Alert's pull zone (see [The sixth window](#the-sixth-window)), and one proxy per bubble that can be touched — over the main bubble, over the lock screen's Now bubble, over the Status bubble, and over the Clock. There was a seventh over a Now bubble on the bar; the mods it carried are shown in the Clock now, so the Clock's proxy is the one that grows to a mod's width and to the panel a mod opens into, and the window went with the bubble. The Clock's is the one that moves most: it answered no touch at all until it was given the hold that opens the clock app, and it is now the window that has to be the size of the digits, of a mod, or of an open panel in turn — measured off the box every time, because the page is the only side that knows which of the three it is drawing. One proxy each rather than one wide one, because the gaps between them are most of the status bar and that has to stay somewhere the shade swipe can start. A proxy is no longer always at the top of the screen either: `forwardTouch` adds the proxy window's own `y` to the point it reports, or a touch on the lock screen bubble arrives in the page as a touch on the status bar.

**The messaging bubble's proxy is the lowest of the bubbles' windows** (`setMessagingProxy`, source `messaging`), added straight after the lock screen's notification proxies: the Dashboard, the Notifications menu and the Alert band all grow over the screen and have to hear a touch on a messaging bubble standing under them. It is the bubble's box plus `MESSAGING_GRACE`, placed from the resting centre and the `--messaging-size` token at the settle, never during a drag — the touch stays with the window it started in — and it is nothing while the bubble is docked, docking, locked or in landscape. A pull out of the Clock starts on the Clock's own proxy and needs no window of its own.

**The lock cover is the one window under the stage, and the one that swallows** (`LockCover.kt`, `lock-cover.md`): added before the stage, full screen and touchable only while the keyguard is up, it draws the lock wallpaper and forwards every touch into the `ComposeView`. Everything below about not swallowing holds for an unlocked phone.

**No window exists to swallow a gesture.** The shade lock (`barLocked`) was one: a full-width, touchable strip over the bar that ate the shade swipe, since nothing unprivileged can ask SystemUI to stop it (`IStatusBarService.disable(DISABLE_EXPAND)` needs a signature permission). It was a setting, off by default, and it is gone with its window — it broke the rule above and bought nothing the bubble needs.

**Two windows stand at the screen's side edges, and only while the phone is locked.** Every panel the interface opens is reached by a gesture on a bubble, and on the lock screen that was not enough: an unlocked phone can also reach them through `StatusPanelActivity` and `NotificationsPanelActivity`, and a launch over a secure keyguard is refused by SystemUI no matter what the manifest says — `showWhenLocked` covers being shown, not being started. So the dashboard and the notifications were unreachable on exactly the screen the service was already drawing on. `edgeLeftProxy` and `edgeRightProxy` are `EDGE_WIDTH` wide and span the middle of the screen's height, `EDGE_TOP` to `EDGE_BOTTOM`, which keeps them off the shade at the top and off the camera and dialler shortcuts at the bottom. A swipe down and inward from the right opens the dashboard and from the left the notifications; they forward touch like every other proxy and `edge.js` decides what the travel meant. They are the deliberate second exception to "never widen a touchable window": a strip down both edges of an unlocked screen would swallow the back gesture, so `refreshEdgeProxy()` gives them up the moment the phone unlocks or either panel opens, and the page is the side that decides because the page is the side that knows what is open. The broadcasts beside them — `com.v.island.TOGGLE_STATUS_PANEL` and `TOGGLE_NOTIFICATIONS` — are the same escape by another door: keyguard gates activity launches and does not gate broadcasts, so an external gesture host that can send one reaches the panels where "open an app" cannot.

**The open Dashboard's proxy is the whole screen, because the Dashboard is.** Its frost covers the display edge to edge, so a window the size of the panel's grid left the margins and — worse, since the window hangs from the top and the panel starts below the grown corner bubbles — a strip across the bottom of the screen where every tap and swipe went through the frost to the app behind. What is interactive is what is drawn over, and a touch on bare frost is still an answer: it closes the panel.

**A proxy comes down at the start of a collapse, not at the end of one.** Growing, the window has to be bigger before the bubble animates into it. Shrinking used to be the mirror of that — the bubble finishes first, then the window follows — and that reasoning is about the *drawing*, which has not lived in this window for a long time: the canvas spans the bar, is never resized, and `setWindowBounds` moves the touch proxy alone. So a proxy left at the open size for the length of a collapse is an invisible window most of the bar wide, and every pixel of it is a pixel the shade swipe and the app underneath cannot have — which is exactly "I closed the bubble and the scroll I started was eaten by it". `setSize` applies the smaller window immediately and the bubble animates home inside a window already the size it will land at, clipped by nothing because it is not drawn there. The one exception is a live finger: pulling the surface out from under a touch makes the system cancel the gesture, so `shared.isTouchDown` — written by the bridge for the whole of any proxy touch, whichever bubble it turned out to belong to — keeps the old deferral and the restore timer is what puts the window back. The Status bubble obeyed this rule and broke it anyway, which is the trap worth writing down: it called `fitStatusProxy()` at the top of the collapse exactly as the rule says, and that function places the window from `getBoundingClientRect()` — which on the frame a transition *starts* still reads the size being left. So the small window it thought it was asking for was the open panel, held for the whole of the open panel's 300ms collapse, and the swipe was eaten and a pull inside it read as `openStatusPanel()` on a bubble that was already closed. **Coming down at the start of a collapse means handing the room back, not re-measuring** — there is no box to measure, because the box the bubble is going to is not the box it is in. So `panel-closing` makes both `fitStatusProxy` and `statusHolds` answer nothing for the length of the close, and the window is taken again at the settle. `statusHolds` matters as much as the window: the row's own proxy covers the bar too, and `bridge.js` asks the bubble whether a touch the row heard belongs to it — off the same rect.

**A control inside a bubble whose own tap does something gets the near miss, not the bubble.** `pillTarget` answers a point within `PILL_GRACE` of a control with that control rather than with the bubble, and `statusTarget` does the same for the Status bubble's two actions — the worst case of it, since a 30px chip stands in a 40px bubble whose own tap closes the panel, so a press two pixels off the settings glyph read as a tap to dismiss. The reading is taken again at the release, because that is where the click is aimed.

**A proxy's grace margin is sideways and upward, never downward.** A touch proxy is deliberately larger than the bubble under it — `GRAB + BLEED` either side, `topGrab()` above — because a 76×26 pill is smaller than a fingertip. Every point in that margin routes to the bubble (`pillTarget` falls back to the pill for anything not over a control), so room below the bubble is a live "tap the bubble" strip standing over whatever the app underneath drew there: it opened the bubble on a tap aimed at the first input field of an app, and it reopened a bubble that was in the middle of closing. Below the bubble the window now ends at `GRAB` and nothing more — a grown state at its own bottom edge (`heightDp + topGrab()`), the compact bubble `GRAB` past its. The pull-down gesture does not need the room: the pointer is captured at the down, so the drag continues outside the window, and the pull starts on the pill itself.

**A proxy is placed from a measurement, never from a constant that agrees with the CSS by hand.** Every `set*Proxy` call now carries a `getBoundingClientRect()` of the bubble it stands over, because the page is the only side that knows where anything is and the layout is increasingly not a sum the script can do: the lock screen's Now bubble is placed by its own flex column, so the three constants that used to derive its window (an inset, a bottom, a height) were three chances to disagree with the stylesheet — and a proxy that disagrees is a bubble that is drawn and cannot be touched. Where a box is animated by hand rather than by a transition, the window is placed again when that animation *finishes*, since a box measured mid-growth still measures as the size it is leaving.

**Landscape adds one window and a stage the page owns.** In landscape nothing is drawn but the Dashboard, and the page says when that is through `setLandscapeStage` — `0` nothing (the stage `INVISIBLE`), `1` the Dashboard, `2` leaving (drawn, touched by nothing) — mirrored as `STAGE_*` in `BubbleService` and `js/reveal.js`. A fullscreen app does not hide the stage in landscape, since that is where landscape is used. `isBarTouchable()` is the guarantee against a tap on a bubble nobody can see: every proxy is untouchable in landscape unless the Dashboard is open. The **corner proxy** is a `CORNER_TARGET` square in the bottom-right corner of the screen, touchable only while the stage is hidden; the page reads a double tap from it with no timer (a hidden page's timers are throttled to about a second), hands the first tap back to the app through `dispatchTap` exactly as the Alert band does (`passCornerTap`), and opens the Dashboard on the second. The page opens the Dashboard once the host has shown the stage (`landscapeWoke`), and `closeStatusPanel` tells it how long the close plays (`dashboardLeaving`) before the stage is let go. **The canvas is resized on rotation** (`fitCanvas`), which is the one exception to never resizing the WebView: it happens once per rotation, while the landscape stage is hidden, so there is no frame to see it blink. The horizontal offset is a portrait calibration against the cutout and is `0` in landscape. A rotation also reads the fullscreen state again after `ROTATION_SETTLE`: a landscape game hides the status bar, and back in portrait the stale reading kept the stage hidden until the next accessibility event, which only a touch brought. **The panel launchers reach a hidden stage too.** `StatusPanelActivity`, `NotificationsPanelActivity` and their broadcasts only toggled the panel, so with the bar hidden it opened on an invisible stage. In landscape the Dashboard launcher asks for the Dashboard stage (`summonDashboard`) and the Notifications launcher does nothing; in a portrait fullscreen app the host holds the stage visible (`summon`, `SUMMON_STATUS`/`SUMMON_NOTIFICATIONS`) until that panel reports shut — the Dashboard by its status proxy going from the whole screen back to the bubble's box, the Notifications by the grown window closing.

**Whether a proxy may be touched at all is the host's answer, not the page's.** The page says what is standing where; only the host knows the interface is hidden — landscape, a fullscreen app, a dark screen — and the page is never told. Both halves meet in `proxyFlags()`, which every proxy setter routes through, and that is the whole fix for a bubble answering taps on a screen it is not drawn on: hiding took the touch flag off all three windows, and then the next repaint from a page that had no idea handed it straight back.

**A page that skips unchanged proxies owes the host a resend after every hide.** The hide makes every proxy untouchable on the host's side without the page knowing, so a page that de-duplicates its sends against the last box it sent has nothing new to say on the wake — the lock screen's Now bubble stood there deaf after every screen-off. `refitProxies` forgets what was last sent before it fits.

## The bridge

The page is served from `https://appassets.androidplatform.net/` rather than `file:///android_asset/`, over a `shouldInterceptRequest` in `AssetOrigin` that reads straight out of `assets/`. It is not about security: Chromium gives every `file://` document its own opaque origin and refuses the module fetches an import graph is made of, so a page loaded from `file://` can carry inline script and nothing else — which is the whole reason `pill.html` was one file for as long as it was. The domain resolves nowhere, so a path the interceptor does not answer fails instead of reaching a network. `panel.html` stays on `file://`: it is one page with no imports, and it has nothing to gain from moving.

A **switch** is set and the whole panel is read back, because a command the shell refused must not be left standing as a switch that says it worked. **What was asked for outranks that read until the phone agrees with it.** `svc wifi enable` and every command like it hand the ask to a system service and return before it has landed, so the read taken straight after still describes the switch as it was a moment ago — which is the switch coming on, being knocked back off by its own confirmation, and coming on again at the next read. `toggleIntents` holds the asked-for value over the read, drops it the moment the read agrees, and asks again every `TOGGLE_RECHECK_MILLIS` for as long as one is outstanding, because nothing else would. Past `TOGGLE_SETTLE_MILLIS` the phone's answer wins instead, which is what keeps a refused command from standing as a switch that lies. A name the read does not carry at all — the recorder is asked for by tapping its system tile, the hotspot through `ISemWifiManager` — is dropped at once rather than held, since nothing could ever confirm it and writing it into the payload would tell the page the panel reports it. Extra dim and the battery saver skip the shell and the queue: the app holds `WRITE_SECURE_SETTINGS`, so `SystemToggles.setDirect` writes them from the tap itself and only the read-back is queued — through the shell, a dim waited behind whatever read was already running. A **level** is not: `setLevel` writes and answers nothing, since it is called per frame under a moving thumb and a round-trip on each of those is a queue the hand outruns. The page owns a value while it is being dragged, and sends the value under the finger once more on release, because the step gate that keeps the frames sparse otherwise swallows the last few percent.

**The hotspot is the one switch that is not a command at all.** `Hotspot` is SystemUI's own tile rather than a `TileService`, so `cmd statusbar click-tile` has nothing to deliver to, and `cmd wifi start-softap` is gated on root rather than on a permission — shell is refused. The Shizuku user service first calls Samsung's own `ISemWifiManager.setWifiApEnabled` on the `sem_wifi` binder by reflection, every overload of it — the path One UI's tile takes, which keeps the Wi-Fi station connected. When that is refused it falls back to the AOSP `tethering` binder (`ITetheringConnector.startTethering`/`stopTethering`, shell holding TETHER_PRIVILEGED), which on this radio drops the Wi-Fi station because the radio does not declare station-and-AP concurrency to AOSP. On One UI 9 the Samsung call returns without error for shell and leaves the hotspot where it was, so a call that does not throw is not taken as success: the service polls `IWifiManager.getWifiApEnabledState` for `AP_STATE_WAIT_MILLISECONDS` and falls back to tethering if the AP never moved. Every `startTethering`/`stopTethering` overload is tried in turn, with arguments filled by parameter type, because the binder's signatures change between releases. Whatever both refused is returned through `IShellService.setHotspot` and shown on the Debug screen under the touch trace, and logged under `IslandBubble`.

**Do not disturb is the Samsung Modes tile, not `set_dnd`.** A Samsung mode is started and ended by the Routines app, which adds a zen rule when the mode starts and deletes it when it ends; everything that reaches the app directly is signature-only. `cmd notification set_dnd on` is total silence on the manual rule and touches no mode. The knob taps `com.samsung.android.app.routines/.LifestyleModeTile` with `cmd statusbar click-tile`, whose own click handler stops the running mode or restarts the most recent one. The tile has to stay in the quick-settings list for `click-tile` to reach it.

**A level does not go through the shell.** `settings put` and `cmd media_session` are not commands, they are Java programs: the shell forks, forks an `app_process` and starts a runtime to write one integer, which is around a fifth of a second per frame — so a drag arrived as a run of late jumps however tightly the calls were queued, and no amount of ordering was ever going to be the fix. Brightness is `Settings.System.putInt` and volume is `AudioManager.setStreamVolume`, both in-process and both immediate. Brightness needs WRITE_SETTINGS, which is an app op rather than a permission a dialog can grant, so `SystemToggles.attach` has Shizuku set it once when the shell connects — `ShizukuShell.onReady`, because binding is a callback and not the return of `bind()`. The shell stays as the fallback for a phone where that op never took. **And a brightness written is not a brightness shown.** One UI glides the panel towards any user-set brightness at `rampSpeed` 0.7 of the range a second (`dumpsys display`, every `BrightnessEvent`), so with every write landing in a couple of milliseconds a drag across the bar still trailed the finger by a second — measured, it was never our queue. What skips that ramp is a *temporary* brightness, which is what SystemUI's own slider sends while it is dragged, and it needs `CONTROL_DISPLAY_BRIGHTNESS`, which shell holds: so a drag's frames go through the Shizuku user service to `IDisplayManager.setTemporaryBrightness` (`ShellService.setBrightness`), and the lift sends `settleLevel`, which writes the setting once — that is what persists it and lets the temporary go. The first frame of a drag under auto brightness still goes through settings, because a temporary brightness is not applied in auto and that write is what flips the mode. Without Shizuku a drag falls back to the settings write and the ramp comes back with it. The drag's frames are sent as the share itself rather than through the setting's 0–255 integer, the display manager's proxy and its two methods are looked up once per service rather than per frame, and the page sends every whole percent (`LEVEL_STEP` 1). Volume cannot follow it there: `STREAM_MUSIC` has 15 indices on this phone, so its bar moves in percent and the phone in fifteenths. **A switch is still a shell command**, because most of them are `svc` and `cmd` calls with no API an unprivileged app can reach.

**Every switch runs on one worker thread, in the order it was asked, and every level on a second one.** A thread each meant a run of fast taps, or one drag, put a dozen concurrent binder calls into the Shizuku shell and the one that landed last won — so a switch settled on whichever answer the scheduler picked. The read-back is only pushed by the last piece of queued work: an intermediate one costs a dozen shell commands to describe a state still half-applied, and painting it is what made a fast-tapped switch flicker between the two answers. A level does not queue at all; it leaves its value in a slot and the first queued run takes the newest one, so the shell is never asked for a frame the hand has already left behind. It has its own worker because it shared the switches' for a while, and opening the dashboard queues the panel's whole read-back there: a drag started in the first second waited behind a dozen shell commands and every recheck after them, and read as the bar lagging the finger and then jumping.

Page-to-host calls are `@JavascriptInterface` methods on an inner `Bridge`; host-to-page calls are `window.on…` / `window.set…` functions pushed as script. Scripts sent before the page says `ready()` queue and replay in order.

**A read the page waits on answers from what is already built.** A `@JavascriptInterface` method that returns a value holds the page's thread until it returns, so whatever it costs is frames the page does not draw. `readNotifications` PNG-encoded every notification's icon inside the read, which is what opening the Notifications menu paid for each notification standing. Icons are encoded once per post now (`iconOf`, keyed by the key and the post time): on the main thread only for a notification that alerts, since the alert encodes it anyway, and on the listener's own worker for everything else and for the whole shade at connect. The read only assembles them. The main thread is the same budget from the other side, because it paces the WebView: the player notification's stand-in, a full-size PNG of the cover, was built on every play, pause and song change and thrown away whenever a session was answering, so `MediaControl.offer` takes it as a function and builds it only when nothing else will.

The page decides *when*, because it is the only side that knows where its own animation has got to. Do not re-derive an animation's timing on the Kotlin side. Sequencing between two bubbles is not a message at all any more: the clock telling the row to stand aside for a mod used to be a relay through the host, and on one canvas it is one page calling its own function.

Two things about touch follow from there being more than one proxy. A forwarded event carries **which proxy heard it**, because a grown panel is drawn across most of the bar and stands above the other bubbles in the DOM — without it, every tap and hold aimed at a bubble under an open panel is answered by the panel. And `ACTION_OUTSIDE` is a touch outside *one window*, not outside the interface: every proxy but the one under the finger reports a tap on an open panel as an outside tap, so the point travels with it and the page decides whether it landed on something of ours. Closing on it blindly shut the panel on the way down and the tap's own click then re-opened whatever had taken its place.

Touch is the one thing that travels the other way. A touch-proxy window has no content and makes no decisions: it forwards the raw event stream and the page decides what was touched and what the gesture means. Never put hit-testing in Kotlin — the page is the only side that knows where anything is.

## The menu's system notices

The system notices under the menu's cards hold at most `SYSTEM_SHOWN` (3) rows and scroll past them (`systemHeight()`); each took a row of its own, and since the block's height comes off the menu's, many of them left the menu room for one card.

## Settings outlive an uninstall

`SettingsBackup` mirrors every store the app writes (`island`, `tuning`, `home`, `keyboard`, `home_usage`, `lastSong`, `clipboard`), the keyboard's `learned.json` and the clipboard's images (`files/clips/`) into `Documents/Dynamic Bubble/` (`settings.json`, typed per value, plus copies), 1.5 s after the last change, through all-files access. The wireless-adb key pair stays out on purpose: in shared storage any app with storage access could read it and pair a shell. Widget tiles come back in the home layout, but their widget ids belong to the old install's widget host, so widgets have to be added again.

It is attached from `BubbleApplication`, `MainActivity.onResume` and `KeyboardService.onCreate`. The first attach that has all-files access (no `isChecked` in the `backup` store) restores the folder; when that happens in a process already running (all-files access granted after the app started) the process is killed so every service starts again on the restored values. Without all-files access nothing is written, so a start before the grant cannot overwrite the backup. Once per install (`isSeeded`, set by a restore too) the values set until 0.26 are applied over any of those settings still at their default, and the three text shortcuts are merged in under the user's own. Since 0.29.4 a backup that exists but cannot be read is left alone (no `isChecked`, no watching, nothing written) and tried again on the next start, a rename refused onto the old build's file deletes it first, a failed write is logged instead of crashing, a Shizuku grant attaches at once, and every restore, empty folder and failure is logged under `IslandBubble` (`backup: …`). A manual copy is saved and imported from Settings › System › Backup (0.29.5): `SettingsBackup.exportTo` writes one JSON (`stores`, `learned`, the clipboard images as base64 under `clips`) to a file the user picks through the system's document picker, so it needs no all-files access and outlives any uninstall; `importFrom` replaces every store, the learned words and the clips, marks the install checked and seeded, and `MainActivity` relaunches itself and kills the process so everything reads the imported values. The lasting fix is a kept signing key (`DEBUG_KEYSTORE_BASE64`, `quirks.md`), after which updates install over the old build and nothing needs restoring.

## The control panel

`panel.html` is six screens and stays one file — it has no imports and nothing to gain from the
module split `pill.html` needed. Three rules decide its shape and are the ones to keep:

- **A module is one kind of thing, never one page of things.** Both the settings and the debug
  states are built from a table in the script — `FIELDS` and `STATES` — where each entry names its
  group, and a module is generated per group in the order the table lists them. Adding a setting is
  a line in a table; a group appearing is that line naming a group nothing else does. A screen with
  one module called after the screen is the thing this replaced. A group may name a `screen` other
  than its own and be built there instead — the colour channels are the one that does, because they
  are a debug control wearing a settings control's shape.
- **Grouped, not stacked.** Each `FIELDS` entry names its `screen`, its `group` (a titled block,
  and a chip in the group row under the navigation) and optionally a `section` (a card inside the
  group, labelled in its corner). Rows in a card are divided by hairlines; numbers in a card share a
  two-column grid of dials.
- **A setting with named answers is buttons, never a slider.** A slider makes the reader translate
  a position back into a word, and where there are two answers a position means nothing at all — so
  a field carrying `labels` is built as one button per answer with a marker sliding between them, an
  on/off answer (`toggle`) is a switch on its row, and only a genuine number gets a dial: a half
  circle (`buildArc`) with its minimum at the left foot and its maximum at the right, both written
  under it, an entry between them that takes a typed value, and − and + under that (held, they
  repeat faster). Only the thumb's grip drags, relative to where it was taken; the band beside it
  moves the value on a clean tap alone, so a swipe that crosses a dial scrolls the page instead of
  setting it. `scale` and
  `unit` say how a stored number reads (tenths shown as seconds or keys).
- **On the System screen the state and the control are one button.** A row saying "blocked" beside
  a button saying "Grant" is two words for one fact; the button wears the state, the press changes
  it, and the change is announced by the same accent bar that writes every heading — a grant with a
  shell UID behind it lands a second after a different app was on screen, so nothing about it is
  where the finger was. A row marked `*` is a system setting rather than a permission of ours and
  reads as broken without the mark on a phone with no Shizuku.

**The app icon is whichever launcher alias is enabled, and it is no longer picked from the panel.** `MainActivity` carries no `LAUNCHER` filter itself: six `activity-alias` entries do (`IconIdle` … `IconSatellite`), each with its own adaptive icon in `mipmap-anydpi/` over `drawable-nodpi/icon_*.png`. The Settings → Icon picker (`Panel.setAppIcon`, `assets/icons/`) is gone; the aliases stay so an icon chosen before keeps its launcher entry, and switching one now means `pm enable`/`disable` on the components. The PNGs are rendered from `design/icon.html?layer=<name>`.

**Shizuku is started again by the app itself whenever it dies.** Every USB mode change — the cable
going in, the Dashboard's USB pill, OneUI's own USB page — passes `sys.usb.config` through `none`, and
Samsung's `/vendor/etc/init/hw/init.qcom.usb.rc` answers that with `stop adbd`. Wireless debugging
and the Shizuku server were both started from adbd and both go with it; nothing unprivileged can
stop that script. `WirelessAdb` is the way back: the app pairs itself once with Wireless debugging
(System → Shizuku revive; the code goes into a notification's reply field, because leaving Settings
closes the pairing dialog), holds its own RSA key and certificate in `filesDir`, and on
`Shizuku.addBinderDeadListener` switches `adb_wifi_enabled` back on (`WRITE_SECURE_SETTINGS`, granted
to itself over that connection at pairing), connects over TLS and runs Shizuku's own
`start.sh`. The USB switch also falls back to this connection when Shizuku is already gone. It is
libadb-android (JitPack) with Conscrypt and BouncyCastle — the one dependency this project carries
beyond Shizuku, taken because pairing needs SPAKE2 and TLS key export. It needs wifi: with no
network there is no wireless debugging to connect to.

**The System screen can stop the bubbles without stopping the app.** Testing leaves the overlay in
states no repaint gets out of, and the only fix was revoking accessibility in the system settings
and granting it again. `Panel.toggleBubbles()` is that in one press: `BubbleService.disableSelf()`,
which is what draws every window, and which takes this component out of
`enabled_accessibility_services` on its way out — so the same button, red while the service runs,
reads "Start the bubbles" afterwards and re-adds the component the way the Accessibility button does,
and cannot end up adding a second copy of it. It kills the service, never the process:
the panel is the thing being worked and has to survive the press.


**There is a second activity, and it is not a screen.** `StatusPanelActivity` is a launcher entry
whose whole body is `BubbleService.toggleStatusPanel()` and `finish()`. It exists because One UI's
diagonal swipe from the right opens SystemUI's own quick settings and nothing unprivileged can point
that gesture anywhere else — but every gesture host on this phone can *open an app*, so the panel is
given an app to be. It carries `LAUNCHER` because that category is exactly what those pickers
enumerate; the second home-screen icon is the price of being pickable. Translucent so the app behind
is never stopped, `noHistory` and `excludeFromRecents` so it leaves nothing to swipe away, its own
`taskAffinity` so opening it never drags the control panel's task forward, and both window
animations killed, because the panel's own arrival is the animation. With the bubbles not running it
does nothing: the service draws every window, and an activity of ours cannot start it.

The host says *toggle* rather than *open*, and that is the contract rather than a convenience — a
gesture is one thing the hand does, so the same gesture has to put the panel away. `window.onToggleStatusPanel`
is the whole page-side of it.

**A watcher decides what is true; `AppStyles` decides what it looks like — including for apps
nobody named.** An app with no `Style` of its own used to be white, which is honest and is also
every unnamed app on the phone wearing one identity. Its icon already carries the answer, so
`IconColour` reads it: the launcher icon drawn into a 24×24 bitmap, greys and near-blacks and the
transparent margin thrown away before the count, what is left bucketed by *hue* rather than by
colour — an icon is a gradient far more often than it is a flat fill, and thirty shades of one blue
have to count as one blue or they lose to a flat accent covering a tenth of the area — and each
pixel weighted by how colourful it is, so a pale wash over the whole icon cannot outvote the mark in
the middle of it. One read per package for the life of the process. It needs a `PackageManager`,
which none of the eight `AppStyles.of()` callers has to spare, so the object is handed one once
(`learnFrom`, from both services' connect) rather than the signature growing a parameter everywhere.

**A permission grants itself where the shell can grant it.** With Shizuku bound, accessibility is
`settings put secure enabled_accessibility_services` (read and *appended to* — that key holds every
accessibility service on the phone), the listener is `cmd notification allow_listener`, and
`POST_NOTIFICATIONS` is `pm grant`; the settings deep link is the fallback for the one run before
Shizuku exists. `HeadsUp` is no longer asked about at all — see `.claude/docs/decisions.md`.

## The launcher

`home/` is a second interface in the same APK: an ordinary `HOME` activity in Compose, not a window of the
service. It shares `vas/` (palette, faces, curves, haptics, `pressable`, `SquircleShape`) and the typewriter
in `bubble/Type.kt`, and reads `Appearance` once for the accent; it shares no state with `Island` and the
service does not know it exists. The bubble's stage stands above it like above any app. Its own window blur
(`setBackgroundBlurRadius`) is separate from the stage's Samsung blur panes. See [launcher.md](launcher.md).

## The page

**`window.innerWidth` is not the screen, and on this phone it is out by 44.** The canvas window is
exactly the display — 1080×2340 at a device ratio of 3, so 360×780 to the page — and inside it the
WebView reports `innerWidth` 404 and `innerHeight` 877: the layout viewport it hands out is larger
than the surface it is drawn on. Anything sized or centred off it is wrong by half that, which is
invisible while it is only deciding where a drop starts its flight and very visible the moment
something is sized to fill the screen — the full-screen Status panel came out 384 wide on a 360-wide
screen and overhung both edges. `document.documentElement.clientWidth` / `clientHeight` is the
surface. `status.js` asks through `screenWidth()` / `screenHeight()` for this reason.

It is still live elsewhere and deliberately left alone for now, because several of these place the
row and the user's `horizontalOffset` may already be calibrated against them: `row.js` (the punch
hole's centre and so the main bubble's resting place), `clock.js` and `now.js` (a flight home, a
panel's centre), and `liquid.js` (how far a bubble is from the right wall for `edgeMerge`). Fixing
them moves every bubble on the bar and wants its own pass on the phone.

Every lit thing on the bar reads its colour through the one `--section-color` token in `dna.css`, and that token is a **setting**: `accentColor` holds it as a single `0xRRGGBB` int (the store holds ints), the Settings screen picks it with V/AS's colour panel as VADOS-NOTES and VADOS-SHELL draw it — a hue and saturation wheel, a brightness slider, a swatch beside an editable hex (`buildColorWheel` in `panel.html`) — in the first module, *Colour*, because it is the one setting every other one is read against. It is not the `red`/`green`/`blue` sliders, which are the pill's *background* and live on the Debug screen — a different thing, and not one to be reached for by accident.

`pill.html` is markup and the SVG filter definitions. Styles are in `pill.css` beside `dna.css`; logic is ES modules under `assets/js/`, loaded with one `<script type="module" src="js/main.js">` and split by concern rather than by state:

| Module | What it owns |
|---|---|
| `state.js` | the page's handles (`pill`, `faces`, `root`), the `bridge` stub, every shared constant, and `shared` |
| `motion.js` | the rubber band, `toy`/`untoy`, and every gesture on the main bubble |
| `liquid.js` | the mirror, the goo, the blur frames, `stirLiquid`, `catchInto` |
| `row.js` | layout, satellites, dots, the swap, window sizing, the mod hand-over |
| `now.js`, `lock.js`, `status.js`, `clock.js` | the Now mods and the bubble they open into, the lock screen's bubble, the one at the right end of the bar, and the time at the left — `clock.js` owns the box and the hand, `now.js` owns what is standing in it |
| `mods/*.js` | one file per mod: `media`, `timer`, `call`, `trip`, `notification` |
| `double.js` | the `#double` element's handle, read by the mirror |
| `messaging.js` | the messaging bubbles' threads, as `window.onMessaging` delivers them |
| `tabs.js` | the Tabs that are nobody's mod. Notifications, now that the quick settings have gone to the Status bubble's own panel |
| `labels.js` | which readings have run out of room, for every bubble at once — the one answer the masks and the scroll both hang off |
| `bridge.js` | the `window.on…` / `set…` entry points and forwarded touch |
| `main.js` | imports every module for its side effects, then `bridge.ready()` |

Two things hold this together, and both are load-bearing:

**`shared` is the state several modules write.** An imported binding can be read anywhere and assigned only where it was declared, so eighteen module-scope `let`s would have become eighteen setters. They are one exported object instead, and a write stays where the decision is made. A value only one module writes is that module's own and does not belong in it.

**`state.js` imports nothing.** The modules are a cycle — the row calls into the mods, the mods paint the row — which ES modules allow as long as nothing reads another module's binding *while modules are still evaluating*. A module with no imports of its own is always evaluated first, so every module's top-level lines may reach `state.js` and their own file and nothing else. `bridge.ready()` sits in `main.js` for the same reason: the host replays everything it has queued the moment it is called, and the page has to be whole before that. A function reference read at the top of a file (`room: timerWindow`) is exactly the read that breaks this, and it is written `room: () => timerWindow()`.

One `Bubble` type carries what [bubbles.md](bubbles.md) says every bubble has; Main, Satellite and Now are instances of it that differ in where they stand, which states they may enter, and what they carry — **not built yet**. There is no factory, no event bus and no configuration layer around it — one type is the whole abstraction.

## What the blur cannot do

A pane blurs what is behind it *in the window*, and everything this project draws is drawn by the WebView above the panes. So a bubble's glass can never contain our own pixels: two of our shapes overlapping means the one on top is glass over the screen, not glass over the shape underneath it.

Moving a pane above the WebView would smear our content rather than show it through glass, and splitting the page across two WebViews to put one of them under the panes would trade every merge in the project for one blur — a goo layer reaches exactly as far as its own surface.

The case that is actually missing is *our content over our content*, and that one never needed the host: `backdrop-filter` inside the page blurs the page behind the element. The host pane goes on blurring the screen; the CSS blurs us. Two blurs of two different things, at two different levels of the stack, composing for free. Nothing overlaps today — the row's bubbles neck rather than stack — so it is written down rather than built, and the first shape that genuinely lands on another one should carry it.

## Vendor reflection

`SamsungBlur` reaches `android.view.SemBlurInfo` by reflection because AOSP's `FLAG_BLUR_BEHIND` is dead on this device. Anything else of that kind belongs in its own small file with the same shape: reflect, fail quietly, and leave the interface correct without it.

## Stacking

Windows of one type from one app stack in the order they were added, and an accessibility overlay has no z to set. That used to decide which bubble stood in front of which, and reordering meant removing a window and adding it back — the torch panel did exactly that on the way open and gave it back on the way closed. None of it survives one canvas: everything is drawn in one page, so one bubble in front of another is a `z-index`, and the windows are only ever added in the order canvas, proxy, proxy.

The bubble at the left end of the bar never moves off its spot, and that is the point: One UI's own clock and its flashlight chip are directly underneath it, so a pill that retreats to make room uncovers the thing it exists to cover. It was briefly built the other way — flying home whenever the bubble grew — and Samsung's chip appeared every time. The row is the side that yields instead — it stands aside rather than the bubble shaving itself: while a Now mod is standing in the clock, the row is pushed right until its left edge is at the punch hole, the clock takes the bar it gave up, and the two rest a few pixels apart so the skin necks between them. A state grown wide enough simply passes in front.

## Nothing runs behind a hidden stage

`isHidden()` — a hidden landscape stage, a fullscreen app in portrait, a dark screen — used to be a Kotlin-side fact the page was never told, and the page is where all the repeating work is. So an overnight screen-off ran the clock's per-second tick, the media ticker twice a second, the liquid mirror's per-frame `getBoundingClientRect()` sweep and every always-on CSS animation against a surface nobody could see, at the high frame rate `wakeFrames()` asks for and never gives back. That is what a day's battery page reporting four hours of CPU across eleven hours of background actually was.

`applyVisibility()` now says so, three ways at once, and all three are needed because each stops a different loop: the stage is `View.INVISIBLE` rather than `alpha = 0f`, since alpha leaves the WebView visible to Chromium and its animations running; the frame rate drops to `REQUESTED_FRAME_RATE_CATEGORY_LOW` and `wakeFrames()` refuses to raise it while hidden; and `window.setStageHidden` puts `shared.isStageHidden` in front of every repeating thing the page does — `stirLiquid` returns without starting the mirror, the clock tick reschedules without painting, and the media, timer and call tickers keep counting and stop drawing. The reveal repaints what went stale (`wakeClock`, `fitLabels`, one stir, and the player's warm-up — see [motion.md](motion.md#something-only-one-face-draws-is-drawn-once-before-it-is-asked-for)) rather than the page trying to stay current in the dark.

**The screen an Alert wakes is the one dark state the page is told about.** `deliver` wakes the screen as it always did; when it was off under the keyguard the host pushes `setScreenDark(1)` and dims the stage window through `screenBrightness`, and the page answers with `liftScreenDark` on a tap or `sleepScreen` when the Alert ends unread. `setScreenDark(2)` is the Debug screen's simulated one (`deliverDark`), which lifts rather than sleeps. The fake AOD and its reasons are in [states.md](states.md#the-alert-band).

**A watcher publishes a change, never an event.** `ACTION_BATTERY_CHANGED` is broadcast on temperature and voltage as well as on charge, and `onCapabilitiesChanged` fires on every signal-strength wobble — both land every few seconds on a phone doing nothing, and each one was an `evaluateJavascript` into the page, a `wakeFrames()` and a repaint of a reading that had not moved. `BatteryWatch` compares the percent and the cable, `ConnectivityWatch` compares the whole payload's spelling, and neither pushes twice. Any new watcher on a chatty broadcast owes the same guard: the cost is not the broadcast, it is waking the renderer behind it.

## The sixth window

There are six now, and the sixth is off almost all of the time: `alertOverlay`, the strip at the right edge an Alert is pulled on. It is built to the same shape as every other window here and it forwards touch like a proxy, but it stands over no bubble — it exists so the gesture answering an arrival can be made where the hand already is. `setAlertBand()` is the one place its box and its touch flag are written: `ALERT_ZONE_WIDTH` wide, `ALERT_ZONE_HEIGHT_PART` of the display tall, centred on the screen's height and pinned to its right edge, and both constants are mirrored by `#alert-zone` in `pill.css` because the indicator drawn in it has to stand exactly where the window does. `0` takes it away and anything else puts it up; the number has not been a height for a long time. It took the whole display for a while and took the **main proxy's flag down in the same breath** — every pixel of the screen dead to the app underneath, and a dispatched replay for most taps made while a notification stood. Named and small, it overlaps no other proxy, so the main one stays live and the bubble answers its own touches.

`replayAlertTap()` is the other half of that bargain and, with the landscape corner's `replayCornerTap()`, the only place in this project that dispatches input rather than reading it. A window that hears a press is the only window that hears it — Android passes nothing down to the window behind — so the strip would eat every tap that lands inside it while a notification stands. The page decides a tap was not the bubble's (`alert.js`, off `pillHolds`, which is the same hit-test every other touch here goes through) and calls `passAlertTap`; the host drops the window's touch flag, dispatches a click at the raw coordinates the overlay last heard, and takes the flag back on the gesture's own callback. It is the one reason the service declares `canPerformGestures`, and it keeps hit-testing on the page's side where every other rule here puts it — the host replays a point it was given rather than deciding anything about it.

`BLUR_PANES` is 10 + 5: the scrim takes one, the nine blobs take nine — the eighth is the Notifications menu's delete-all bubble, the ninth the messaging bubble — and the lock screen's notification list takes five (`NOTE_PANES`: three groups, its delete-all and its count), sent after the blobs because they are panes without a blob. It was 14 while the centred Alert had a halo of six rings; the focus frost that replaced them rides the scrim's pane. A new bubble wanting a pane is a number that has to go up on both sides. Since 0.18.3 it is 24 and `Island.glass` gives each owner a list of panes, because a lock-screen card crossing a fade asks for one per strip; the glass is sorted by opacity, so when panes run out it is the thinnest blurs that go without.

## The high frame rate is a vote, and a vote expires

`REQUESTED_FRAME_RATE_CATEGORY_HIGH` is asked for, not held: the platform keeps the window at the display's top rate only for as long as something keeps asking, and drops it back to the default when nothing does. It was asked for on the touch down and in `push`, which covers every gesture that answers the host — and covers none of the ones that do not. A drag inside the Dashboard is entirely page-side: the row moves, nothing is sent back, `push` is never called, and the window fell to 60Hz part-way through a drag the finger was still making at 120. **Every forwarded touch renews the vote**, throttled to one call per 150ms by `wakeFrames` itself, which is far inside the life of a vote and costs nothing next to the touch it rides on.

## The mirror's frame is a budget, and the host spends most of it

The per-frame pass is the one loop in this project that runs at the display's rate, so everything in it is paid for a hundred and twenty times a second — and on a growth, where every bubble is changing size at once, it was paying for four things that were not drawing.

**Reflection is not free, and a builder is not a frame's work.** `SamsungBlur.apply` is five reflective invocations and a builder allocation, and `applyBlur` re-ran it for every pane that changed size — fourteen panes deep, every frame of every transition. A `SemBlurInfo` depends on nothing but its radius and its corner, so it is built once per pair and kept; the frame costs one `invoke`. The guard above it compared a corner carrying fractions of a pixel and so never matched twice running: a corner is compared, and built, at whole-pixel grain.

**Assigning `layoutParams` is a layout pass.** It calls `requestLayout`, which schedules a traversal of the whole stage — the WebView beside the panes included — to arrive at a size nothing had changed. `right` and `bottom` set the same box without one, and the params are still mutated in place so a real layout, whenever one finally comes, lands where the pane already is.

**A string split is an allocation, and a frame has a hundred and twenty of them a second.** The blur spec was split on its commas into a list of boxed floats per pane; the numbers are scanned out of the string into one reused array now. The same rule took a `getComputedStyle` per frame off the scrim — a live declaration allocated to read one value, where every blob already caches its own.

**A style write is only free if the value changed.** The mirror wrote five properties onto every blob and every wall on every frame whether or not that shape had moved, so a transition touching one bubble dirtied the style of all of them — and `corner-shape`, the newest and most expensive of the five, was rewritten with the same value sixty times a second. Every write in the mirror goes through a cache of what was last written to that element; on a typical frame most shapes are not touched at all.

**And the mirror says where it hurt.** A frame over `FRAME_BUDGET` to paint, or arriving more than `FRAME_GAP` after the last one, logs `[jank]` with `shared.size` and `shared.state` — so a stutter is reported as a state rather than as a feeling. It is on permanently and rate-limited to one line per `JANK_QUIET`: the jank worth finding is the one that only happens in ordinary use, which is the one a tracing session is never running for.

**A window is laid out again only when its params changed.** `updateViewLayout` marks a window changed whatever it is handed, so every call is a traversal and a synchronous `relayoutWindow` into the window manager — on the main thread, which is also the thread that paces the WebView's frames. The page re-sends its proxies on every minute turn, every size change and every repaint, and most of those sends are identical. Every window goes through `relayout()` in `BubbleService`, which compares the params against the last ones that window was given (`LayoutParams.copyFrom` answers exactly that) and does nothing when they match; a window removed and added again is forgotten, so the next call always lands.

**An outside press is reported once.** Every proxy watching outside touches hears the same press, and every press on the phone is one, so each tap in any app used to be several `onOutsideTap` scripts into the page, each an `elementFromPoint` and a forced layout. `reportOutside` drops a report whose `eventTime` it has already sent, and while the stage is hidden it sends the first and nothing after — measured in a landscape game, the page was being woken 28 times in 15 seconds for a hidden stage with nothing left to close.

**Nothing diagnostic runs ahead of the touch it describes.** The Debug screen's note of where a press landed was a forced layout, an `elementFromPoint` hit test and a synchronous `bridge.note` on every down and every lift, paid before the gesture was answered. It is written from `requestIdleCallback` now.

**The page can be profiled on the phone without touching it.** A debug build has WebView remote debugging on, so `adb forward tcp:9223 localabstract:webview_devtools_remote_<pid>` exposes the page to the DevTools protocol: `Tracing.start` records the renderer and the in-process viz and RenderThread, and `Runtime.evaluate` can run an invisible A/B — the goo region's cost was measured by growing `#liquid` inline and nudging `stdDeviation` a hundredth every frame, with `dumpsys gfxinfo com.v.island framestats` read after each run.

## The keyboard

A two-finger swipe up pastes whichever is newer: the newest file in `DCIM/Screenshots` or `Pictures/Screenshots`, or the latest copy (the clipboard's own timestamp or the newest `ClipboardHistory` entry). A screenshot is staged in `cache/pasted/` and committed with `commitContent` like a copied image; when the field takes no images, or the latest copy is text, it falls back to the app's own paste.


Its clipboard history listens with `addPrimaryClipChangedListener`, which only reaches the default keyboard or the focused app, so it collects only while ours is the default; images are served back to fields through a FileProvider (`.clips`). Settings → Keyboard switches it on and off (`KeyboardSwitch`: the component's enabled state plus `enabled_input_methods` and `default_input_method` written through WRITE_SECURE_SETTINGS) and picks five vibrations (`KeyFeel`, `FeelFor`) and how the keys look (`KeyLook`). `keyboard/KeyboardService` is a system keyboard (`InputMethodService`, Phase K in the roadmap), separate from the bubble: its own window, owned by the input method framework, not by `BubbleService`. Its view is a full-width root with a floating panel inset `PANEL_MARGIN` from the sides and from the navigation bar inset; the panel holds a `View` that measures to zero unless handed an exact size (at MATCH_PARENT a plain one stretched the panel to the whole window) carrying Samsung's `SemBlurInfo` (`SamsungBlur.apply`, corner `CORNER`) under a `ComposeView` drawing the tint, border and keys. The blur belongs to that one view, so it covers the panel only — `Window.setBackgroundBlurRadius` would blur the whole keyboard window.

**The insets are the panel, not the window.** `onComputeInsets` reports the panel's top as the content and visible top, and the panel's rectangle as the only touchable region, so the app resizes to the panel and a touch on the margins reaches the app.

**Compose needs its owners on the decor view.** The window recomposer looks up the lifecycle from the window's root, so `OverlayOwner` is set on `window.window.decorView` in `onCreate`, not on the returned view.

**Prediction reads the field, it does not compose.** `Prediction` keeps both bundled word lists (`assets/dictionary/`) in one array sorted by lowercase key and the learned words and pairs in `files/learned.json`; the service reads the word under the cursor and the one before it from `getTextBeforeCursor` on every selection update instead of holding composing text, so a cursor moved by a tap or the app cannot leave a stale composition behind. Password and no-suggestion fields get no suggestions and teach nothing.

**Touches are hit-tested once, on the panel.** Every key touch goes through one `pointerInput` on the panel (`detectKeyTouches` → `KeyTouches`), which recomputes the key rectangles from the layout's weights, `KEY_GAP`, `PANEL_PADDING`, `TOOLBAR_HEIGHT` and the key height preference — the same arithmetic the `Row`s lay the keys out by, so a change to one is a change to both. A touch inside a function key is that key; anywhere else the nearest key within `KEY_REACH` wins, letters drawn nearer by their predicted weight (`KEY_GROW`), so gaps and padding type and the likely next letter is easier to hit. The keys only draw (`KeyPress`: pressed, pull). The two-finger pull and the close pull read the same events earlier, in `PointerEventPass.Initial`; while either holds (`isTwoFingers`, `isClosing`) the key touches are cancelled. This is Compose, so the bubble's rule that only the page hit-tests does not apply: here Kotlin is the page.

**Shift is a modifier as well as a toggle.** Held, it types capitals, turns backspace into word delete and the space cursor into a selection (`isShiftHeld`), and does not toggle when it lifts if it was used (`isShiftUsed`). A shift tapped once by hand (`isShiftByHand`, never the automatic sentence capital) does the same for the next backspace or cursor drag. Word mode and selection are decided when the press or the drag starts, because the auto-shift recomputed on the first selection update would switch them off midway.

**A cursor arrow at a field's edge leaves the field.** `onMoveCursor` sends `KEYCODE_DPAD_LEFT`/`RIGHT`; a text view does not consume a plain arrow at its start or end (`Selection.moveLeft` returns false there), so the framework's focus search moves focus to the next view. A plain move checks `getTextBeforeCursor(1)` / `getTextAfterCursor(1)` first and stops at the edge. A selecting move sends the arrow inside a held `SHIFT_LEFT` with `META_SHIFT_ON`, which a text view always consumes (`Selection.extendLeft` returns true even at the edge), so it needs no check.

**Look and feel are read when input starts.** `KeyLook` (key height, both characters' offsets, the key, character, second character and outline colours) and `KeyboardState.feels` (one effect per `FeelFor`) come from `Preferences` on every `onStartInputView`, so a change in Settings shows the next time the keyboard opens. Settings draws three keys at twice their size mirroring `KeyCap` (`KEY_PREVIEW_*` in `panel.html`, the comment above `KEY_CORNER` in `Keyboard.kt`).

**Second characters are the layout's unless Settings changed them.** `Keys.kt` holds Samsung's defaults and sends them to the panel as `keyboardKeys`; only the changed ones are stored, as a JSON string under `KEYBOARD_ALTERNATES`, and `KeyboardState.alternateOf` is what the keys draw, swipe and type from. A character typed into the field under the grid can be chosen too, so the choice is not limited to the grid.

**The symbols layer has two pages, cycled by the bottom-left key.** `?123` opens `Layer.Symbols`, its `1/2` opens `Layer.MoreSymbols`, and that page's `ABC` goes back to letters. Once a symbol has been typed on the first page its switch reads `ABC` and goes back to letters too (`KeyboardState.hasTypedSymbol`, the third layout `symbolPagesOf` builds, sharing the first page's keys), reset by any switch or a new field (0.22.6). Neither page is fixed in `Keys.kt`: `symbolPagesOf` builds both from three rows of characters each, stored as a JSON array of pages under `KEYBOARD_SYMBOL_PAGES` (defaults mirrored with `SYMBOL_PAGES_DEFAULT` in panel.html). Settings → Keyboard → Keys → Symbol keys edits them with the same key-board picker as Second characters, and `KeyboardState.rows` draws whichever page is up.

**Home's entry is one animation with two sets of knobs.** `HomeState.play(Entry)` runs the home-layer scale, fade, wallpaper zoom and per-icon offset, scale and stagger off one clock; the unlock plays `Tuning.unlockEntry`, and `onResume` after an app was left (home still receded) plays `Tuning.exitEntry` instead of springing the recede back. Both sets sit in Settings → Tuning → Launcher (Unlock, App exit), each with its own home speed and icon speed.

**Nothing slow runs on the keyboard's main thread.** It is the app's main thread too, and every read from the app being typed in (`getTextBeforeCursor`, `getCursorCapsMode`) blocks until that app answers; those reads, the word search and learning run on one `keyboard-prediction` executor, a generation number drops any result overtaken by a newer key, and the auto shift is applied only if shift has not been changed since the read was asked for. Vibrations go out from their own thread.

**Suggestions come from three sources.** The word lists (`dictionary/<language>.txt`), the word-sequence tables built from example sentences by `tools/word-sequences/build.py` (`dictionary/<language>.next.txt`, which word follows a word or a pair), and `learned.json`. All three are loaded on the prediction thread; the tables stay as sorted lines and are binary-searched, never parsed whole.

**Prediction is a noisy channel, scored in nats.** A candidate's score is ln P(word | context) minus the cost of reaching it from the taps. The cost is a 2D Gaussian per tap around each letter's centre plus the user's learned aim for that letter (the tap arrives as `Tap`, its offset from the touched key's centre in key pitches, from `KeyTouches.tapOf`; the service keeps one per typed character and drops them when they no longer line up with the word before the cursor), plus missed, extra, doubled and swapped letters, a missed apostrophe and an accent folded to its base letter. The language model mixes four parts: the bundled tables per language (pair over word over list frequency, absolute discounting), the user's own word, pair and triple counts (Witten-Bell, words decaying with a half-life of 20 000 typed words), a cache of the words already in the field, and `near`: content words the user has written together. All of it is in `learned.json` with the per-letter aims and spreads, the words the user kept and the words they asked to forget. No neural model: every number is a count the user or the corpus gave. `Prediction` has no Android imports (assets arrive as an opener, the learned file as a `File`), so `tools/typing-bench/` compiles it on the PC against a stub `org.json`.

**A correction has to be sure, visible and one tap from undone.** On space, an unknown word is replaced when the best candidate, after charging 2 nats per letter it still needs, leads the next by 1.5 nats and the typed word as it stands (−16 nats) by as much; a known word only for a spelling variant of itself (im → I'm, weiss → weiß). Words never corrected: all caps, after a digit, @, slash or dot in the same token, a capital mid-sentence in English unless the correction has a capital spelling, a word the user kept by tapping it quoted in the strip (`kept` in `learned.json`; Backspace after a correction restores the typed word without keeping it, so the next space corrects again), anything in URI, email or filter fields. German compounds of nouns with s, es, n or en between, separable verbs (nach + schauen, mit + zu + nehmen) and regular verb forms of a listed word (nimmst beside nimmt) count as known. While a correction waits, the strip shows it first and the typed word quoted last; after it, the corrected word is a composing region for 1.5 s, so the app underlines it, and every commit path finishes the region first, because `commitText` replaces a composing region. Committed corrections are kept per field by absolute start (from `getSurroundingText`), so a tap into one offers the original first. The next word re-scores the previous correction once through its pair table (`Prediction.reconsider`), swapped on the main thread only if the text still ends with both words.

**Grammar is a bonus, not a filter.** `Grammar` reads the sentence and the last 40 words: after a German auxiliary (habe, ist, wird) participle shapes gain, after a modal, werden or zu infinitives, after have within three words English participles, right after will, to or did words ending -ed or -ing lose, and when past markers outnumber present ones by two, past forms gain; after ich, du, er, sie, es, man, wir or ihr the endings that agree gain, and `formsOf` builds stem + ending for a regular verb missing from the list (regular when the list has stem + te or ge + stem + t, which strong verbs lack). `compoundsOf` completes a German noun plus the start of another into one word only when no listed word starts with what was typed, both parts at list frequency 90 or more, the tail weighed among the nouns sharing its start. The bench showed no change in word errors from any of it, so the bonuses stay small (0.4 to 0.8 nats).

**The cursor slide clicks once per word.** The slide copies 5000 characters each side when it starts and walks that copy with the arrow keys it sends, because reading the app after each key trailed the cursor; it reports a word edge (a word's start going left, its end going right) and `KeyboardState.playWordClick` plays a soft tick at 0.35 when the Space and cursor feel is on. Vertical travel of `CURSOR_LINE` (28 dp) sends an up or down arrow per line and clicks too; since the line it lands on cannot be known from the copy, the next sideways step takes a fresh one.

**Text shortcuts expand on space before autocorrection.** `keyboardShortcuts` is a JSON object of shortcut to text, like `keyboardAlternates`; the run of non-space characters before the cursor is matched exactly, then ignoring case, and replaced with an `Undo` so Backspace brings the shortcut back, as it does a correction.

**Pull to close moves the panel inside its window.** The close pull sets `panel.translationY` through the service and hides with `requestHideSelf`. Insets are only recomputed on layout, so the app does not resize while the panel follows the finger; the translation is reset when the window hides and when input starts.

**Selecting it.** `adb shell ime enable com.v.island/.keyboard.KeyboardService` and `ime set` with the same name; `ime set com.samsung.android.honeyboard/.service.HoneyBoardService` gives the Samsung keyboard back. A reinstall keeps it selected.
