# Dynamic Bubble — instructions

Overlay pill for one Samsung Galaxy S25 (SM-S931B, Android 16 / SDK 36).
Sideload only. No Play Store, no other devices.

## What it is for

A system overhaul for One UI. Several One UI features that each live in their own corner of the
screen are replaced by one component at the camera cutout, which grows, splits and reshapes around
whatever the phone is doing.

### Why one component instead of several

Stock One UI answers every event with its own piece of interface. A song gets a media chip, a timer
gets a notification row, a call gets its own indicator, a message gets a heads-up card that drops
over whatever is open, the clock and status icons sit in a bar that knows nothing about any of them,
and the notification shade and quick settings are a separate world again. Each is designed on its
own, animates on its own terms and leaves without reference to the others. The phone ends up feeling
like a stack of unrelated overlays rather than one system.

Folding them into a single component fixes that at the root. There is one place to look, one shape
every piece of news arrives in, and one set of rules for how it moves. When a song starts, the bubble
widens to carry it; when a timer runs as well, the two share it; when a notification lands, it grows
out of the same bubble instead of dropping in from the top. Nothing appears from nowhere.

### What it replaces

- **The clock display.** The clock is drawn at the left end of the bar by the same page as the
  bubble, so it shares the type, colour and motion of everything beside it. Good Lock is optional
  here, used to tidy up One UI's own clock.
- **The activity bubble.** Media, timers, calls, charging and incoming notifications show up in the
  bubble at the cutout instead of as One UI's heads-up pop-ups, which are switched off. The bubble
  is the pop-up; a phone showing both would be telling the same news twice.
- **The status display.** The status reading merges directly with One UI's notification shade and
  quick settings panel rather than sitting on top of them as a separate layer, so pulling the shade
  down continues from the bubble instead of cutting away from it.

### Why Shizuku

Replacing a system feature means switching the original off, and Android does not let a normal app
do that. Suppressing the heads-up and Samsung's own brief pop-up, the microphone access toggle and
the hotspot all need the shell UID. Shizuku provides it without root, so the phone stays on stock
firmware.

### Why it is so animated

This is the daily driver, used everywhere: on the street, one-handed, pulled out of a pocket and
glanced at for half a second. At that length of attention, motion carries information faster than
text does. A bubble that grows says something arrived; the direction it grows says what it belongs
to; the speed it leaves says it is done. A static swap says only that the screen changed.

So every state change is animated rather than swapped, and the motion follows V/AS, a design
language of my own with written standards for how every surface looks, arrives, idles and leaves.
The standards are what keep it lively without turning into noise: nothing moves unless something
caused it, and everything that moves does so the same way. The aim is a phone that feels alive, not
one that feels decorated.

## Build and install

```
export JAVA_HOME="/c/Program Files/Java/jdk-21.0.11"
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Permissions

The control panel shows the live state of every grant and has a button for each.

**Accessibility is what brings the bubble up.** The bubble is not a `SYSTEM_ALERT_WINDOW` overlay:
SystemUI's status bar window ranks above every `TYPE_APPLICATION_OVERLAY`, so a bubble drawn at the
cutout could be seen but not touched — taps went to the status bar and were swallowed.
`TYPE_ACCESSIBILITY_OVERLAY` is the only window type above the status bar that an unprivileged app
can obtain, and it is granted by the accessibility toggle instead of a signature permission. The
service subscribes to window events only, reads no screen content, and Android owns its lifecycle —
there is nothing to start or stop from the panel.

If a toggle in Settings is greyed out as **Restricted setting**, that is Android blocking a
sideloaded app rather than a bug: open **App info**, three-dot menu, **Allow restricted settings**,
then grant it again. The panel has an *Open app info* button for exactly this.

To skip the whole dance over adb:

```
powershell -ExecutionPolicy Bypass -File grant.ps1
```

That grants `ACCESS_RESTRICTED_SETTINGS` and `POST_NOTIFICATIONS`, and enables both services —
the notification listener and the accessibility service the bubble window needs.

## Style

The interface follows V/AS — VADOS APPLICATION SYSTEMS, cloned into `.claude/skills/vas/`: near-black ground,
hairline-bordered translucent panels, monospaced uppercase micro-labels, one terminal-green accent
inherited from the root, and motion that arrives slowly and diagonally and leaves fast.

The panel is six screens — System (electric blue), General (the accent), Dashboard (terminal green),
Keyboard (violet), Motion (orange) and Debug (amber) — changed only by the navigation at the top or
the number row, never by a swipe: the dials own the stroke. The navigation is icons, and the current
screen's tab grows to carry its name with a marker gliding under it; below it a row names the groups
of the screen, jumps to one on a tap and follows the scroll. Settings was split in two: General holds
Colour, Main, Clock and Status and Behaviour; Dashboard holds everything the Dashboard draws (its blur
and dividers, connections, the battery, stats and connector faces). Since 0.51.0 System is the start page, reached
from a shield at the top right rather than the bottom bar, with Access, Service, Backup and AI on one page; the
accent colour is a popup from the swatch beside it. General holds Punch Pill (size, the Punch Pill font, an Idle Mod
and an Expanded Mod font per mod that shows text, which follows the Punch Pill font until changed, and the alerts),
Clock and Status (a Status icons card and a Battery card that draw a demo of the status pill) and Behaviour; Dashboard
holds Dashboard (backdrop, connections, toggles) and Modules (Battery, Now pill, Connections, Toggles, Weather,
Sliders, Data usage). Numbers are set on a horizontal slider under the card's name that thickens 2.5 times while
held, except on Motion, where the bar stays vertical beside the preview. Fonts, the date format and the
interpolators are dropdowns that draw each answer as it looks, and every clear or reset asks for a second tap
(`Confirmation` in `settings/Kit.kt`), which a touch anywhere else withdraws. Debug carries the bubble status and a short set of staged states (`DebugStage`):
Idle drops the staged mods, Clear empties everything the bubble can show (mods, trip, torch, Alert,
menu, unread count, lock), Reset clears and then republishes what the phone really has, and Add mod /
Remove mod step the bubble through one to four live mods. The per-app replay buttons, the touch trace,
the colour channels and the walk-through are gone.
Each screen owns its accent. The diagonal background slices are gone; a screen arrives view by view —
every row, dial and heading staggered by where it stands, its card fading in under it — never as one
container scaling in.

Every surface is a WebView so the identity is one implementation, not several:

- `assets/dna.css` — the token layer: faces, palette, panel primitive, micro-label, bar-sweep reveal.
- `assets/panel.html` — the control panel.
- `assets/pill.html` — every bubble: the one at the cutout, its satellites, the clock at the left end of the bar and the Now mods it carries, and the lock screen's own.

The four identity fonts live in `assets/fonts/` and are registered once, in `dna.css`.

This file is the long form of what the system *does*. The rules it has to obey while doing it are in
`.claude/docs/rules/`: [bubbles.md](rules/bubbles.md) for what every bubble is,
[states.md](rules/states.md) for the state vocabulary,
[motion.md](rules/motion.md) for how anything is allowed to move, and
[architecture.md](architecture.md) for the Kotlin/WebView split and the windows.

## The bubble

The pill is always on the glass. Closed it carries nothing but the unread count at the configured
size; tapping it grows it into a quick setting (Mikrofonzugriff); a notification takes it over for
five seconds and then it returns to closed. Swipe up dismisses an alert early.

Per-app colours live in `AppStyles.kt` and travel to the bubble as data — Telegram, WhatsApp,
Discord, Instagram, Gmail, DB Navigator, Comdirect and Spotify each own their accent, which becomes
the bubble's border; anything else falls back to terminal green. Each app gets its own layout later:
what matters in a train notification is not what matters in a chat one.

### States

Every gesture means something different depending on what the bubble currently is, so the state is
named in `pill.html` rather than inferred from whichever size happens to be showing:

- **Closed** — the bubble as configured, nothing added.
- **Closed mod** — closed, plus something that is simply true for as long as it is true: a song
  playing, a sensor live. Mods are a set and they stack, so the song and the microphone dot can own
  the closed bubble at once. Only one mod owns the *width*; the sensor dots ride on top of whichever
  that is.
- **Active** — a notification has taken the bubble over for its dwell.
- **Open** — it was tapped open. Any tap closes it again, including one anywhere else on the screen.
  A tap outside only closes an open bubble: an alert owns its dwell and is not dismissed by whatever
  else you were doing.
- **Haptic** — it is being held down, growing under the finger.

The transitions branch on the state, not on the size, which is what makes a hold on a closed mod
bubble able to mean something other than a hold on a bare one.

A tap outside cannot come from a DOM listener, because the host window is only as big as the bubble.
It arrives as the window manager's `ACTION_OUTSIDE`, which reports the touch without consuming it —
whatever was actually tapped still gets the tap.

Gestures:

- **Tap an alert** — opens the app and collapses. A photo message opens to the photo first; the
  second tap opens the app.
- **Tap the closed bubble** — whichever mod owns it opens its own panel: the player, the timer. A
  call has no panel worth drawing, so it leaves for Discord through the notification's own intent,
  which lands inside the call. A bare bubble has no mod, so it opens the notification centre.
- **Hold the closed bubble** — it grows under the finger, with a haptic at 350ms, and leaves for the
  app the mod stands for: the player opens Spotify, the timer opens the clock through its own
  notification, which lands on the running timer rather than on whichever tab was last open. A bare
  bubble and a call have no app left to open — the bare bubble has none and the call already went
  there on tap — so both hold to the bubble's own settings.
- **Swipe down on the closed bubble** — the notification centre, from any bubble at all. Tap and
  hold are both spoken for by whichever mod is in the bubble, and the list belongs to no mod in
  particular, so it takes the one gesture nothing else has claimed and answers the same way
  everywhere. Every notification the shade is holding, not a private log of what the bubble happened
  to announce. Tap a row to open that app, swipe a row sideways to dismiss it — which dismisses it
  everywhere, because it is the same act. Rows are as tall as what they have to say; a notification
  cut to one line is one you still have to open.
- **Hold an open mod** — leaves for the app it stands for: the player opens Spotify, the timer
  opens the clock through its own notification, which lands on the running timer rather than on
  whichever tab was last open. Nothing grows under the finger here — the window is already exactly
  the open bubble, so a scale would only be clipped by it.
- **Swipe up** — dismisses an alert back to idle.
- The unread count sits at the left of the resting bubble and clears when the list is opened or a
  notification is tapped.

Photos ride along as data URIs: `BigPictureStyle` carries them either as a bitmap or as an `Icon`,
scaled down to 1080px before they become JSON, because a full-resolution photo would be megabytes
of it per notification.

## Music

Music is a state, not an event: it does not arrive, dwell and leave, it is simply true until it
stops. So a player's notification is dropped by the listener (`EXTRA_MEDIA_SESSION` is the tell) and
the song owns the **resting** bubble instead — a little wider than bare, album art on the left, a
three-bar indicator on the right that only moves while sound is actually playing.

Tapping it opens the player: art with title and artist beneath on the left, previous / play-pause /
next with a seekable timeline in the middle. Scrubbing follows the finger; the seek is sent once, on
release, because asking a player to jump sixty times a second makes it stutter. An alert still takes
the bubble for its five seconds and then hands it back to the song rather than to the closed bubble.

`MediaSessionManager` hands sessions only to an enabled notification listener, which is a grant the
bubble already has.

## Timer

The clock app ("Uhr") is the same kind of truth as a song: it posts an ongoing notification for as
long as a timer runs and takes it away when it stops, so that notification is the state. It becomes
a closed mod — the sweeping glyph on one side, the reading on the other — and tapping it opens the
clock app's own buttons, Pause and Abbrechen, fired as the notification's actions.

One UI does not put the remaining time in a field; the shade renders it from a private RemoteViews
chronometer. What it does leave behind is `android.ongoingActivityNoti.secondaryInfo` — "40 min, 4 s
/ 18:45" — whose second half is the wall-clock time the timer ends at. That half is worth more than
the first: a target can be counted down against locally every second, while a snapshot goes stale
the moment it arrives, and the notification is only re-posted when the timer is touched.

A timer outranks a song for the closed bubble, but only by default. When more than one mod is
true, the bubble pulls its width in and splits the others off as circles beside it — the song's
moving bars, the timer's sweeping hand — one satellite a side. A swipe sideways across the closed
bubble rotates the order, so the song can be pulled to the front by hand.

The window has to grow for a satellite, and it grows on the side the satellite is on: it is shifted
by half that width and the page pushes the bubble back by the same amount, so the bubble stays
welded to the cutout instead of sliding off it to make room. The blur follows the bubble alone —
one blurred region spanning the bubble and its satellites would be a single smear across the gap.

The closed row is places, not cases:

```
… dot dot [satellite] (bubble) [satellite] dot dot …
```

Whatever leads the order is the bubble; the next two get a circle a side; everything after that is
counted with a dot in its own app's colour, alternating sides, 5px out from the circle it sits
beside. Each circle is its own pane of glass — one region spanning the row would blur the gaps
between them too — while a dot is a marker and gets none. A fifth kind of mod needs nothing added
here: it is the length of the list that decides.

The swap works differently once both sides are taken. With one satellite the sides trade: the
satellite ends up where the bubble retreated to, because that is visibly where it went. With two
the sides are fixed and the contents rotate through them — the circle being pulled in takes the
middle, the bubble takes the slot opposite it, and the third wraps round into the slot just
vacated. That last one is the only piece that would have to fly the whole width to get there, so it
does not: it is shoved further out by the bubble arriving over it, fading as it goes, and by the
halfway mark it is gone and changes sides, coming back in from the other edge. The shove peaks
exactly where the fade reaches nothing, which is also exactly the room the window has spare — so
nothing visible is ever clipped by the window's edge. Its glass cannot fade, so it shrinks on the
same curve instead.

Which way the row rotates is which circle the finger pulled. Dragging away from a satellite pulls
it in, and with both sides taken either one can be pulled, so the direction is read from the finger
and may change its mind as long as it comes back through the middle first. The dots hold still
through all of it: a dot is a count, and the count does not change while the row rotates.

## Call

Discord keeps a foreground service running while a voice call is connected, and the notification
that service must post therefore exists exactly as long as the call does — which makes it the same
kind of state as a song or a timer, and the third closed mod. It carries a circle and how long the
call has been running. It used to name whoever was on the other end as well, and the name was the
whole width of the face — a reading nobody looks at on a bubble welded to the cutout, where anything
beginning in the middle is read through the camera hole. The circle lost its ring with it.

The circle wants the caller's avatar and never gets one: `android.largeIcon` is null on every voice
notification Discord posts. Its small icon is no stand-in — that is a crossed-out microphone, which
says muted rather than who. So the circle holds Discord's own mark, and a real picture is used if
one ever arrives. The only offline route to the actual avatar is caching them out of Discord's
message notifications, which do carry one, and matching by name.

Nothing on it moves, either. The other two mods animate because what they show is changing — the
sound moves, the time runs out — and a call simply is or is not. There is no panel of its own
either: everything worth doing to a call, mute, hang up, see who is talking, is already in the app.
So a tap is a tap on the bubble and opens what the bare bubble opens, and a hold leaves for Discord
through the notification's own intent, which lands in the call rather than on whatever tab was last
left open.

Every ongoing Discord notification counts as a call. Discord posts no other kind for any length of
time, and the alternative is matching on channel names in whatever language the phone is set to.

## The Now mods, and the bubble that carries them

Some states do not belong at the punch hole. The flashlight is one: One UI draws its own blue chip
for it at the far left of the status bar, right beside the clock, and a bubble that says the light is
on has to stand exactly there or Samsung's chip shows through next to it. A recording is the same kind
of thing — something that is *happening*, as against the row's mods, which are something that is
*playing* or *running*.

A download and an upload were here too, and they are the Status bubble's now. The line between the
two ends of the bar turns out to be **who started it**: a torch and a recording are things the person
did, and a file in flight is the phone working for whatever it is attached to, which is the same kind
of fact as a cable being in. It stands over there as one slot beside USB — an arrow pointing the way
the file is moving, and a tick for a moment when it lands — and it gave up the reading and the
timeline it had here, because a slot is not a bubble and the shape it can take is not the same shape.

On the Compose build (2026-11-26) it moved again, to **Main**, as a mod that leads while it lasts: a
slot in the Status bubble was easy to miss, and a file arriving is something the person is usually
waiting for. It leads rather than queueing because it is short-lived and its ending (the check) is
the point of showing it; a mod already in Main yields and is shot out as a satellite, then merges back
when the transfer is done. Detection widened at the same time (indeterminate bars, `CATEGORY_PROGRESS`,
known transfer apps, English and German words), and the end of a transfer is now told across once as
done or failed, because an app rewriting its notification to "complete" left the old bubble stuck on
the last tick. Kotlin only detects and classifies; every visual is in the Compose faces.

There was a second bubble out there for them, standing on the chip a few pixels right of the clock.
There is not any more, and the reason is that the two wanted the same corner: the clock had to leave
whenever a mod came out, the row had to stand aside for both of them, and most of the motion at that
end of the bar was two shapes getting out of each other's way. The clock carries the mods instead —
the time when nothing is happening, the thing that is happening when something is. The name Now
belongs to the lock screen's bubble now, which is the only place a Now bubble still stands.

The hand-over is two beats and the order is the whole of it: the time gives way first, fading and
walking left, and the box grows to the mod afterwards. The reading is the cause and the width is the
consequence, which is the same rule a mod's glyph obeys when it arrives at the main bubble. Going
back is that backwards — the width first, the time after it.

It never retreats. One UI's clock and its chip are directly underneath, so a bubble that moved aside
to make room would uncover the exact thing it exists to cover — that was built once and Samsung's
chip appeared every time. The row is the side that yields instead, and it yields by moving rather
than by shrinking: while a mod is standing in the clock, everything is pushed right until the main
bubble's left edge is at the punch hole, the clock takes the bar that was given up, and the two rest
a few pixels apart so the skin necks between them. The row is allowed one satellite while this is
true; a second is run into the bubble, which takes the knock, and comes back as a dot. A state grown
wide enough simply passes in front.

The torch has no closed face at all: a light that is on is shown as its panel — five steps on a rail,
the dot running between them as one body of liquid — at the width the media player opens to, and it
goes away by the light going out rather than by being tapped shut. The torch is read from
`CameraManager.registerTorchCallback` rather than from this app's own taps, so the reading is right
whoever lit it: Samsung's tile, the quick settings panel, or the switch in the bubble's own panel.
The other three keep a resting face — a glyph, a short reading, and for a transfer a timeline along
the bottom edge — and a tap on each means what that mod's one obvious act is: pause a recording,
open the app carrying a file.

All of it merges with the rest of the row like any other bubble, and that is why it is drawn in
`pill.html` rather than in a page of its own. A shared blur filter reaches exactly as far as the
surface it is drawn on, so for as long as any of this lived in a second window it could only ever
*appear* to be part of the bar.

## Replacing the system pop-up

One UI pops up twice over, and switching off only the first leaves the second on screen — which is
exactly what "the pop-ups are not suppressed" looked like:

- the AOSP heads-up, off with `heads_up_notifications_enabled = 0`;
- Samsung's own **brief** pop-up, drawn by `com.samsung.systemui.notilus` off its own notification
  listener, off with `cmd notification disallow_listener`.

Both need the shell UID, so both go through Shizuku, and `grant.ps1` sets them directly. The
notification still lands in the shade and still reaches the listener.

It is **not a switch any more**. It was a row in the panel, and a row is a question — and there is
no answer to it but yes: the bubble exists to be the pop-up, so a phone showing both is a phone
half set up. It is applied on every resume the moment a shell UID exists, and there is nothing to
find and nothing to press.

`NotificationAssistantService` would be the per-notification way to do this, but it is a `@SystemApi`
and cannot be compiled against from a normal app.

## What is never announced

A notification killer — BuzzKill here — is another listener on the same broadcast, so it is
racing this one: it sees the notification at the same instant and cancels it a fraction of a second
later. Announcing immediately meant the bubble showed exactly the things that had been switched off
on purpose, and then sat there for its full dwell after they were already gone.

So an alert waits out the race. The payload is built at once, and 700ms later the shade is asked
whether the notification is still there; only then does the bubble say anything. A kill that lands
later still wins: `onNotificationRemoved` tells the page, and a bubble showing a notification the
shade no longer holds returns to rest. An open panel is the user's own doing and is left alone.

Two more answers the phone has already given are honoured, since the bubble stands in for the
heads-up pop-up and owes the same ones: a channel turned down to `IMPORTANCE_MIN` never pops up,
and neither does anything Do Not Disturb is currently filtering out.

## Battery

The one thing that is always true, and therefore never a mod — a bubble carrying the battery
permanently would be a status bar. What matters is the moment it changes, so it is an alert that
happens to be about the phone itself: it appears, it dwells four seconds, it goes.

Three events. Past 15 percent in yellow, past 5 percent in red, and plugged in, in green. The marks
are edge-triggered and remembered, so a slow drain announces once rather than once per percent, and
charging clears them for the next time down. The first, sticky broadcast only primes the state --
without that a low battery would pop up on every install.

**All three land in the same place.** Being plugged in, running low and nearly out are announced by the **Status
bubble**, which is the one already carrying the charge — the news and the reading it is news about
belong to one shape, and a bubble opening at the bottom of the screen to say something about a
number standing at the top of it is two places for one fact. It is a takeover rather than a second
shape: the readings in there shake where they stand and are pulled inwards one after another, left
to right, and only once the bubble is empty does it open out around the bolt, which is the
glyph-as-cause order read at bubble scale. No percentage — the number was on the bar a second ago
and the news is that it is going up. After a few seconds the readings grow back one by one the same
way any of them arrives.

The dashboard's cell reads to two decimals, and it is the fuel gauge rather than Android's
percent. Samsung's charge counter moves in steps of 4015 µAh — one per 0.1% of a 4015 mAh full — so
counter ÷ 40 150 is the true fill to a tenth. The hundredths are the averaged current integrated
second by second and leaned slowly onto the middle of the counter's step; what is shown is the mean
of the last four seconds of that, and it never walks backwards against the direction of charge, so
it trails the battery by a couple of seconds and counts steadily instead of jumping. It can stand up to about half a
percent off the status bar's number, which is Samsung's own rounding of the same gauge. Android only
broadcasts the battery every forty seconds or more, so while the dashboard is open the page asks for
the reading every second. The cell carries no bolt on a cable — the green border and the pin say it.

All three can be exercised without waiting for a real battery:

```
adb shell cmd battery unplug; adb shell cmd battery set level 14
adb shell cmd battery set level 4
adb shell cmd battery set ac 1
adb shell cmd battery reset
```

## Screen off

Nothing an unprivileged app draws reaches the always-on display — that surface belongs to SystemUI —
so a notification takes a `SCREEN_BRIGHT_WAKE_LOCK | ACQUIRE_CAUSES_WAKEUP` for six seconds and the
arrival animation plays on a woken screen.

A dark screen is not an empty one, though, and a phone left charging overnight holds whatever is
drawn in the same pixels for hours — which is how an OLED gets burnt. So the bubble goes away with
the screen: `ACTION_SCREEN_OFF` hides it exactly as a hidden landscape stage does, transparent and untouchable with
the blur taken off, and `ACTION_SCREEN_ON` brings it back. A wake we asked for counts immediately
rather than waiting for its own broadcast, or the arrival would play hidden and be over by the time
the screen agreed it was on. The battery never asks for one at all: plugging in at night is the case
this must not light up for, and the platform posts its own warning for a low battery in a pocket.

## Landscape

Landscape has no bubbles. A landscape phone is a game or a video, and a bar across the top of either is in the way — and a bar that was hidden by fading it while its windows stayed put took a first tap to wake and only did anything on the second. So nothing of the bar is drawn or touchable in landscape, and the one thing left is the Dashboard: it is opened from the Status launcher, and the bar's bubbles are only seen as its corners and its top, fading in with it and out with it. A double tap in the bottom-right corner used to open it as well, and it was removed: that corner is where a video keeps its controls, and the corner window stood over them in every fullscreen app. No Alert is drawn in landscape outside an open Dashboard; the notification still lands in the list. The Notifications launcher does nothing in landscape. The swipe-down reveal, the top-left corner and its setting are gone. The Dashboard is laid out for the wide screen, with the brightness and volume bars at the right-hand end and the toggles running along the bottom from the left edge. The storage and memory bubble is left out of the landscape Dashboard.

## Microphone access toggle

"Mikrofonzugriff" is sensor-privacy state, not a secure setting, so no sideloaded app can write it.
It goes through Shizuku: a user service (`ShellService`) runs with the shell UID and executes
`cmd sensor_privacy enable/disable 0 microphone`, and the state is read back out of
`dumpsys sensor_privacy` (sensor 1, toggle type 1: state 1 = blocked, state 2 = allowed).

Shizuku must be started after every reboot:

```
adb shell sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh
```

Then grant this app in the panel's System screen. Without it the toggle shows `kein Zugriff` and
does nothing rather than lying about the state.

## What stands, and what is next

Standing: the accessibility overlay and its bridge; the bubble with Idle, Alert, Active and Haptic
states; media, timer and call mods with satellites, dots and the sideways rotation between them; the
liquid skin across the main row; the notification list with swipe-to-dismiss; per-app colours and
keyword highlighting; the picture state; battery alerts; the Now bubble with the torch and its step
panel; Samsung's blur by reflection; both system pop-ups suppressed through Shizuku; the control
panel with permission diagnosis and per-app notification replay.

Next, in order — each of these is a phase, and each is why the one after it is possible:

1. ~~**The state replay harness.**~~ Done. One debug button per state and per transition.
2. ~~**The canvas window.**~~ Done. One full-width untouchable window draws everything; small
   touch-proxy windows carry the touches.
3. ~~**The Now bubble on the canvas.**~~ Done. Liquid across the whole bar; the second window and
   the window-reordering workaround are gone.
4. **Modules and the `Bubble` type.** `pill.html` splits into ES modules, and Main, Satellite
   and Now become one type with one set of shared behaviour.
5. **Additive motion.** Every animated property owned in one place, animated through the Web
   Animations API with `composite: 'add'`, so an interaction layers onto what is already running
   instead of replacing it.

After that: the lock-screen bubbles, the Discord video tab and
the recording Now state — each one ordinary feature work standing on the contract in
`.claude/docs/rules/`.

The live backlog is `roadmap.md`.

## Device facts measured on-device

- **Main's punch-hole circle is fixed, not derived from the settings.** Whenever Main retracts to the cutout (the Notifications menu, the Dashboard, a lent Idle while the flashlight has it; a Now pill flying home no longer lends it, 0.12.14) it is one circle, `PUNCH_SIDE` (the 20dp `HOLE_WIDTH` plus a 4dp `PUNCH_RING` a side) at `PUNCH_TOP` 6, in `MainBubble.punchFrame`. It used to be 0.8 of the pill height at the Y setting, so a pill under 25dp tall made a circle narrower than the hole and its border vanished under the camera, and the circle moved with the Y slider. It retracts only with nothing live: a live mod keeps its own pill under the menu as it does under the Dashboard (this reverses 0.8.0, where the menu always took Main down to the dot).

- Display 1080x2340, density 480dpi (3.0x).
- The lock screen's fingerprint guide is a device setting, not something an overlay can cover: it is
  turned off with `adb shell settings put secure fingerprint_screen_on_icon_lock 0`, and `2` puts it
  back. The Now bubble used to stand on the sensor; since 0.5.12 it sits 40px off the bottom edge on the lock screen to stay clear of it.
- Cutout bounding rect `Rect(511, 0 - 569, 103)` px = 58x103 px = ~19.3 x 34.3 dp, horizontally
  centred (centre x = 540 px). The default pill height of 34 dp matches it.

## Debug hooks

Fire the synthetic notification without touching the screen:

```
adb shell am start -n com.v.island/.MainActivity --ez test true
```

Change panel screen without touching the screen (`adb shell input tap` does not reach WebView
content on this device, but key events do):

```
adb shell input keyevent 9
```

Post a real notification through the listener:

```
adb shell cmd notification post -t "Title" tagname "body text"
```

## Layout notes

The window is exactly the size of the visible bubble. That matters more here than for an ordinary
overlay: the window sits above the status bar, so every pixel it covers is a pixel the notification
shade swipe cannot start on — a window wider than the bubble makes the top of the screen dead.

`pill.html` grows the window through `Android.setWindowSize(width, height)` and only starts the CSS
animation once the WebView has actually been re-laid out; animating before that ran the first frames
against the old viewport, which dragged the bubble off centre. It calls `setWindowSize(-1, -1)` after
the collapse ends, so the window shrinks only once the bubble has finished moving.

## 2026-10-11 — `.claude` restructure and release workflow

- This file is the former root `INSTRUCTIONS.md`, moved whole; it mixes decisions, device facts, debug hooks and layout notes and is to be split by job when next worked on.
- `STYLE-DNA.md` is gone; its content is in `CLAUDE.md` § Style. The V/AS repository used to be a `vados-dna` skill inside the global config repo; that copy is dead, and `dna/` is now `architecture/`.
- Releases are versioned (`v<version>`, `dynamic-bubble-v<version>.apk`) on a manual run, replacing the rolling `latest-debug` prerelease the phone used to fetch the APK from. Rejected: keeping both.

## 2026-11-29 — Phase W (0.8.2)

- **The Alert is a card of its own, dropped out of Main below the bar.** It used to be Main's own frame grown at `grab`, the bar's height, so Clock and Status had to turn out for it. It now stands where the menu's top row does, `grab + GROWN_PAD + MENU_LIST_TOP` (`alertTop()` in MainBubble.kt), and Main grows back from the circle on the menu's return when it goes home, drawn by `AlertCard` in Panels.kt with the menu rows' drop (the `DROP_*` constants of NotificationsFace.kt, shared), touched through `Region.Card`; Main stays the W1 circle or the live mod behind it, and `isMainOpen` leaves the side bubbles alone for it.
- **"Charging" means the cable is in and `EXTRA_STATUS` is not `BATTERY_STATUS_FULL`,** decided once in `BatteryWatch`, so every reader stops showing charging at full. The plug-in announcement still follows the cable alone, so the FULL→CHARGING trickle does not re-announce.
- **Under the Dashboard both side bubbles take their corners as before** (W3's keep-in-place was reverted at the user's word). Status's readings now turn out one by one, as they did under the old bar Alert, instead of cross-fading as one face, and its settings and power glyphs pop in over them.
- **Main and the side bubbles are placed by separate settings.** Main keeps `widthDp`, `heightDp`, `verticalOffsetDp`, so its calibration carries over; the sides use `sideWidthDp`, `sideHeightDp`, `sideVerticalOffsetDp`. A side width is a minimum the content can grow past (0 = content-sized). The X offset is gone: it moved the whole canvas window, and every pixel a window moves is one the touch maths must correct for. The W1 circle ignores all of these.
- **Status ink is `Palette.textBright`, not pure white; the Wi-Fi glyphs are lifted inside their 24 box** so their dot stands at y 19 (the Dashboard's Wi-Fi toggle moves with them).
- **System notices are deduplicated at the source.** `isSystemEntry` refuses a group summary with active children, as `belongsInList` always did; remaining duplicates merge on groupKey + title + text, not groupKey alone, because Android's auto-grouping gives unrelated `android` notifications one groupKey. A timer notice carries `TimerWatch.describe` and ticks.
- **One gesture decider per notification row.** A row consumes every move except a scroll, so Main sees only scrolls; a downward swipe for actions competes with scrolling down, so it is only read when it starts on the row's icon (0.8.8; a start anywhere above the row's centre opened the actions while scrolling), and a pull up from the icon of an open row closes them. The cluster pull follows the finger against the measured row heights and settles from its speed; the old MainBubble pull (`ScrollMode.Pull`) is removed.
- **The lock and panel Now bubble drive the expanded player's `PlayerSwipe`** (its own file now), so one swipe looks and fires the same everywhere the song is; its skip direction was the opposite of the player's and now matches (right = next).
- **Dashboard toggles:** on, the glyph wears the toggle's colour and the ring the accent (swapped); the knobs' on-ring is white.
- **Dashboard layout over adb (0.8.9).** Placing the Dashboard's groups by rebuilding was too slow to find a fit, so each group has a shift preference and an exported `SET_PREFERENCE` broadcast writes it; the service's preference listener re-reads `Appearance` and the panel recomposes. The control page is a local Node server (built-in modules only) rather than a published artifact, since a page on claude.ai cannot run adb.
- **Stats carousel and the battery caption (0.8.12).** Storage hardly moves and RAM says little on Android, so the Stats pill became a carousel of the next alarm, uptime with running apps, and the moon phase. Temperature, charge rate and time to full left the cell for a symbol-typed line under it so the percentage could stand centred; its ink is tinted from the fill colour because white over the dark well and black over the fill read harsh. Running apps are counted from `ps` over Shizuku (one `u0_a` process per app, sub-processes left out), because `getRunningAppProcesses` returns only this app.
- **The carousel moved into the Now pill (0.8.15).** The Now pill stands in the Dashboard even without media and carries the carousel as tabs after media, so a swipe across it changes tab; skipping a track, which that swipe used to do in the Dashboard, moved to buttons in the expanded player. Only Media leaves Main for the Now bubble, so it is the one mod among the tabs. The lock-screen pill is untouched.
- **The Now pill flies by its glyph (0.8.16).** The slung flight folded the pill round its centre on a stretched draw, so the icon slid away from the drop and the enter felt slow; the shape now folds into the face's leading glyph and the pose moves that point, so what flies is the icon. Arrival is a fast arc that slows near the target and a stiff, under-damped spring for the last stretch, which is what reads as magnetic; the lock-screen pill shares the same flight, and a thrown leave keeps the sling's throw path aimed at the glyph. In 0.8.17 the ends of the flight became Main's own leading glyph rather than its centre, the arrival a single launched spring (a glide followed by a separate snap stopped dead in between), and the flying ball draws its own body because the liquid it is made of lies under the Dashboard's pills. In 0.8.19 a media mod that was a satellite is flown from and to its satellite slot (`homeOf` lays the row out as if media were already home), and the caught drop is removed at once rather than faded, so its art no longer lingers over Main. The same release folds a tab change towards the pill's middle (only flights steer by the glyph), makes a tap expand every tab rather than turn it, since swiping already turns tabs, and names the weather's condition from the WMO code and Open-Meteo's `is_day` (sunny by day, clear by night).
- **Main stays put in the Dashboard, and the layout page draws the phone (0.8.21).** Main's rise to the top edge was dropped on request. The layout page reads each group's real box from the phone instead of copying the Dashboard's geometry into JavaScript, because that geometry depends on the screen, the shifts and the Now pill's state and a copy would drift; the app writes the boxes only when the page asks, so nothing is written while the Dashboard animates.
