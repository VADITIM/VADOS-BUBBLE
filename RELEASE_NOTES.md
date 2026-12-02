# 0.9.8

- **Search:** the field sits a little lower, its landing no longer jumps on the last frame, and clearing the query shrinks the found row away instead of dropping it.
- **Pulls:** up and down need 25% more travel before the view changes.

## 0.9.7

- **The Now pill on home is the real one:** the same pill as the Dashboard and the lock screen, with its tabs, expand, swipes, play/pause and hold, slung out of Main when you come home. The dock behind it has no background any more.
- **Pulls change the view at the threshold:** you no longer have to let go. Pulling up, the home screen travels up with your finger and pops out once the drawer opens.
- **App drawer:** pull up to close it, pull down to go to search.
- **Search grows out of the Now pill:** pulling down moves the pill up and turns it into the search field, which snaps into place higher up the screen. Closing search shrinks it back into the pill.

## 0.9.6

- **VADOS Home, redrawn from the sketch:** pulling down or up now empties the home screen element by element as your finger moves, while the grid draws in, and the drawer's apps pop in the same way.
- **Now dock:** the dock is the Now pill with an app in each corner. Tap it to open the player (or the time and date); the corner apps pop away. Pulling up presses it down and it kicks back at the point where the drawer will open.
- **Search:** the wallpaper fades to black and the field sits above the keyboard, with accent rays pulsing around it, a mic and a row of what it found. Enter opens the leftmost result. Drag the handle above the field up for everything. Gemma is only asked when you ask, and can now switch Wi-Fi, Bluetooth, mobile data and other toggles, set brightness or volume, and open a settings page, each after a tap.
- **Folders:** drop an app on the middle of another app. Tap a folder to open it and rename it; hold an app inside to carry it out.
- **Launcher settings:** ⋮ in the drawer (or Launcher after holding the home screen): home and drawer grids 4×6, 5×6 or 4×5 (the new default), folder grids 4×5, 4×4, 3×5 (default), 3×4 or 4×3.

## 0.9.5

- **Main:** when the menu, an Alert or the Dashboard opens, Main scales down to nothing where it stands instead of moving up to ring the punch hole.
- **Debug:** a *Call slider* setting shows the Dashboard's call volume bar, with the call toggle heights, without a call.
- **New defaults:** Main 53 wide, 24 tall, Y 6; mod width 20; accent #FF0062; alerts stand for 3.8 s; Dashboard battery shifted 6, 21 and 8 narrower, weather Y -112, data -180, -99, Now pill Y 102. Only a fresh install or a reset setting picks these up.

## 0.9.4

- **AI services:** a new Settings → AI switch, off by default. Turning it on the first time offers to download Gemma 4 E4B (3.7 GB, over Wi-Fi). It runs on the phone's GPU and only inside the home screen's search, loaded when search opens and unloaded when it closes. It replaces Gemini Nano.
- **New defaults:** Clock and Status at Y 5, height 25; bubble blur 50, alpha 75, Dashboard blur 30; alerts stand for 4.2 s; lock screen notifications off; clock and status pills off at 105%; the lock clock into the pill on; status icons USB 110%, hotspot 110%, Bluetooth 95%, focus 105%, Wi-Fi 120%, Ethernet 110%, mobile 110%, battery 95%; Dashboard connections without NFC, USB and Quick Share. Only a fresh install or a reset setting picks these up.

## 0.9.3

- **Settings → System:** an All files row shows whether the app may read the lock wallpaper and your files, and a tap grants it. Without it the lock screen has no background.
- **Dashboard layout page:** a Save as defaults button writes the values you set into the app's own defaults, so a reinstall no longer resets them. The Now pill's position has to be set once more from the page and then saved.

## 0.9.2

- **Build:** the hotspot call compiles under Kotlin 2.4. Nothing changes on screen.

## 0.9.1

- **Build:** Kotlin 2.4, which the on-device Gemini Nano library needs. Nothing changes on screen.

## 0.9.0

- **VADOS Home:** a launcher in the bubble's look. Set it as the default home app (Settings → Apps → Default apps → Home app → VADOS Home).
- **Home screen:** pages of 4 × 6 swiped sideways, a glass dock of four. Hold an app or widget to lift it and carry it anywhere; hold it at the side to turn the page, drop it on Remove at the top, or let go without moving for App info, Uninstall and Remove.
- **Widgets:** hold an empty spot, then Widgets.
- **App drawer:** pull up from anywhere; every app, alphabetical, in pages you swipe sideways. Hold an app to drag it onto the home screen. Pull down to close.
- **Search:** pull down from anywhere on the home screen. It calculates as you type, sets timers and alarms ("timer 5 min", "alarm 7:30"), finds apps and files, and answers questions with Gemini Nano on the phone itself. When an answer can be acted on (a timer, an app, a call, a map, a web search) it offers a button; nothing runs until you tap it.

## 0.8.68

- **Media Now pill:** the play-pause pull also sinks the times; the skip buttons and the timeline wave stay put.

## 0.8.67

- **Media Now pill:** pulling it down to play or pause sinks the artwork, title, artist and skip buttons together; only the timeline stays put.

## 0.8.66

- **Lock screen:** letting go after the snap sends the clock, date and weather off twice as fast, and every figure now leaves fully past the top edge instead of stopping and lingering at it.

## 0.8.65

- **Skip swipe:** the arrow that appears while swiping the player points the other way, matching previous on a right swipe and next on a left one.

## 0.8.65

- **Lock screen:** the clock, date and weather leave with their snappy timing again. Pulling on past the snap moves them at a tenth of the strength, and letting go finishes the leave quickly with its staggers.

## 0.8.64

- **Lock screen:** the clock, date and weather no longer fade under the status bar; each character rises whole past the top of the screen. The leave starts slowly and gathers speed, so a short pull past the snap barely moves them.
- **Lock clock into pill (experimental):** the date in the Clock pill types over into the time in place, and the seconds pop in after; the clock is no longer drawn a second time.

## 0.8.63

- **Lock clock into pill (experimental, Settings → Clock):** reworked. On the lock screen the Clock pill holds the date and the lock screen's own date is gone; the unlock pull moves the clock and weather up and out as it does without the setting. Once the lock screen is left, the pill's date types itself over into the time in the symbol typewriter.

## 0.8.62

- **Player:** the title, artist and times in Main's opened player carry the same small dark backdrop behind each character as the lock clock, date and weather.
- **Small media pill:** its timeline wave sits on the pill's bottom edge instead of inside it.

## 0.8.61

- **Media Now pill:** on the lock screen its artwork no longer shows on the still unopened circle; it appears as the pill opens. Under the unlock pull the artwork stays visible, centred on the folding pill, instead of vanishing. The small pill carries a small song timeline wave along its bottom edge.
- **Skipping:** swiping the player right goes to the previous song and left to the next.

## 0.8.60

- **Lock clock into pill (experimental, Settings → Clock):** on the lock screen the Clock pill shows the date. The unlock pull carries the lock clock into the pill, shrinking it as the date gives way, and the snap pops it in as the pill's own time.

## 0.8.59

- **Lock notifications:** a long card shows its whole message instead of fading at its foot. The list ends just above the Now pill with no fade, and the top fade begins under the date and weather line.
- **Lock screen:** the clock, date and weather always leave the same way, with or without the unlock pull: each character rises to the top of the screen and fades out just under the status bar. The clock's figures leave from the hours to the seconds.

## 0.8.58

- **Media:** the Now pill on the lock screen and in the Dashboard always has its media face, keeping the last song after the player closes, or "Nothing playing" before anything has played. Main shows media only while it plays and for 2 minutes after it stops.

## 0.8.57

- **Lock notifications:** never lower than just above the Now pill, and no longer cut around it. Opening a card's actions grows the cards downward and closing them pulls the bottom back, without the view moving or the corners bending. A card held for the fingerprint over the Now pill takes taps again. On wake the cards rise from further down and pop in with a slight bounce.
- **Lock screen:** the clock sits higher, with the date on the weather's line. Under the unlock pull the cards wrap the moving clock instead of where it stood.

## 0.8.56

- **Unlock swipe:** a swipe that starts on the fingerprint sensor also pulls the unlock, and the sensor still reads the finger. If the phone turns out to swallow touches this way, it switches itself off.

## 0.8.55

- **Unlock swipe:** the clock, date and weather start leaving at the snap, not before. Each character rises out of its place and is sliced off at its top instead of fading.
- **Lock screen:** the clock, date and weather characters carry a small dark backdrop.

## 0.8.54

- **Lock screen wallpaper:** a stronger zoom out and a slower fade in on wake.

## 0.8.53

- **Lock screen wallpaper:** fades in quickly from black on every wake, starting slightly zoomed in and zooming out as it appears. Replaces 0.8.52's growing ellipse.

## 0.8.52

- **Lock screen wallpaper:** fades in from black on every wake, as a soft-edged ellipse growing from low in the middle of the screen until it covers it all.

## 0.8.51

- **Unlock swipe:** the date rises with the clock, and the weather rises only a little under the punch hole. The clock no longer fades; past the snap its figures roll out one by one from the last second to the first hour. The Now pill no longer drifts left while drawn: it narrows around its middle and goes the way you pull.

## 0.8.50

- **Unlock swipe:** the Now pill follows your finger sideways and narrows around its middle instead of sliding left. A swipe that starts on the notifications unlocks too when the list is already at its end. Past the snap the notifications' content fades out and only their pills carry on into Main.

## 0.8.49

- **Unlock swipe:** the hours and minutes close up further while the two seconds move apart. The date and weather now wait for the snap before leaving. The Now pill's readings fade and it narrows toward its icon as you pull, and holding the pull for more than 0.6 s eases its draw. The notifications rise and shrink with the pull instead of fading, and merge into Main on unlock.

## 0.8.48

- **Lock screen clock:** bigger, with the hours, minutes and seconds closer together. The date moved above the time; the weather stays centred at the top.
- **Unlock:** swipe up from anywhere off the cards again, not only from the bottom edge.
- **Unlock swipe:** the clock shrinks, rises and its rows close up until the snap, then fades as you keep pulling. The date and weather leave character by character from left to right. The Now pill is drawn back like a slingshot as you pull; let go early and it snaps back past its place and settles, let go past the snap and it shoots home along the way you threw.
- **Lock screen cards:** pass over the clock instead of under it.

## 0.8.47

- **Lock screen Now pill:** on wake it pops in where it stands as a circle, unrolls to its width, and its contents snap in near the end. It no longer flies out of Main.
- **Dashboard on the lock screen:** opening or closing it moves the Now pill to its new place instead of flying it out of Main again.
- **Wake-up:** the status bar animates in when the screen turns on. The clock types itself in character by character, Main pops and unrolls the same way the Now pill does, and each status icon pops in with its own random spin.

## 0.8.46

- **Lock screen notifications:** cards further down the list now cut a notch around the Now pill too, and the notch follows the pill as it expands.
- **Lock screen fade:** a card's blur stops where the fade begins, so cards visibly fade out at the top and bottom instead of standing there frosted.
- **Now pill:** takes taps on the lock screen again.
- **End bounce:** the cards bounce 25 ms apart instead of 300 ms.

## 0.8.45

- **Lock screen notifications:** the cut around the clock grows with how far a card has gone into it instead of switching on, and the Now pill notches cards the same way. The card's icon, name and text now move into their places around the cut instead of fading between two layouts; a name too long for its room fades out.
- **Lock screen scroll:** the cards use the whole screen, fading only just before the top and bottom edges, and can be pulled three times as far past either end. Let go at an end, the cards bounce one after another from that end.
- **Folded cards:** a card wrapped around the clock or the Now pill no longer opens its actions or unfolds its app on a pull; it only scrolls.
- **Unlock:** swipe up from the bottom edge, as on iOS; an upward drag anywhere else no longer unlocks.
- **Edge gestures:** Samsung's edge gestures and One Hand Operation+ handles work on the lock screen.

## 0.8.44

- **Lock screen notifications:** a card reaching the clock keeps its size and has the clock's corner cut out of it instead of narrowing; its text runs beside the clock and under it, and the icon sinks to the card's foot with the app name next to it.
- **Lock screen fade:** cards scrolled down stay whole until just above the Now pill, and their blur no longer stands on there once they have faded.

## 0.8.43

- **Lock screen notifications:** scrolled up, the cards narrow beside the clock and wrap around it to its right, their text reflowing to the narrower width; scrolled back down they widen again.
- **Lock screen fade:** the cards fade out only at the status bar, from wherever they reach into it rather than all at once, and blur half as much.

## 0.8.42

- **Swipe to unlock:** the snap when the swipe arms bounces as strongly as before again; only the shorter swipe stays.
- **System notices:** their icons no longer show before the pill under them has landed, and stay inside their circle.

## 0.8.41

- **Always-on alert:** the lock screen no longer draws over a notification that woke the phone dark; it enters once the alert is lifted.
- **Lock screen notifications:** on wake the cards rise and fade in from below, one after another, instead of bouncing out of Main. Unlocking still sends them home into Main.
- **Lock screen clock:** when a change carries, like 08:59 to 09:00, each figure rolls 50 ms after the one to its right.
- **Swipe to unlock:** a shorter swipe is enough, and the snap when it arms bounces less.
- **Now pill:** catching it in Main is snappier, and Main spreads slightly under the push. Each sling out of Main flies a different curve.
- **Fixed:** an invisible clear button could stay touchable in the bottom right corner after the screen went off with the Notifications menu open.

## 0.8.40

- **Lock screen clock and date:** each figure of the clock rolls up into place through a blur, one after another from the hours to the seconds; the date and weather rise in a quick wave, character by character.
- **Lock screen notifications:** a tapped card now moves down to the bottom of the screen. The pill at the fingerprint sensor is smaller, has no icon, and stands a little higher so Samsung's fingerprint mark stays clear.

## 0.8.39

- **Lock screen notifications:** tapping a card no longer tries to open it behind the lock. The card rises to just under the top, the clock and everything else step back, and a pill expands over the fingerprint sensor. Unlock and the app opens; tap the card again to cancel. When extended unlock keeps the sensor from reading, holding a finger on the pill for a moment unlocks instead.

## 0.8.38

- **Lock screen notifications:** pulling down on a card's left or right edge opens its actions again. Fading cards blur less, the fade at the bottom is longer, and cards near the bottom are no longer sliced off before they have faded. On wake only the cards you can see drop out of Main; the ones behind the fades are simply there.

## 0.8.37

- **Lock screen:** notification cards wear the same background as every other pill. Waking the phone drops them out of Main the way the Notifications menu opens, and the Now pill slings out of Main as it does into the Dashboard; unlocking sends both home into Main. Turning the screen off no longer plays anything: everything is put back at once, so each wake enters fresh.

## 0.8.36

- **Lock screen notifications:** a scroll is slower and settles with a card's bottom edge at the bottom of the list instead of stopping halfway across one. A drag anywhere on the cards scrolls, edges and gaps included; pressing for a moment before pulling down along a card's edge still opens its actions. Long cards fade out over a longer stretch at their bottom.

## 0.8.35

- **Lock screen notifications:** a long message no longer cuts its card off; the card stops at its usual height and the text fades out at its bottom. The list scrolls even when it is shorter than the screen, so the oldest cards can be brought down below the clock instead of springing back.

## 0.8.34

- **Lock screen notifications:** the list scrolls freely again and carries on after a flick, stopping at the oldest or newest card; letting go no longer throws it back to the bottom.

## 0.8.33

- **Lock screen notifications:** cards are fully faded by the time they reach the bottom of the clock, with only a faint blur. Long messages are no longer cut off at the bottom of their card. Letting go of a scroll snaps the list to its top or bottom, so the oldest and newest cards are one swipe away. Pulling down anywhere along a card's left or right edge opens its actions, not just on the icon.

## 0.8.32

- **Lock screen clock:** higher up; every digit takes the same width, so a 1 no longer shrinks the hours; a changing digit rolls up through a soft blur.
- **Lock screen notifications:** swiping a card sideways or pulling it no longer cuts it off at an invisible box. Cards fade out sooner toward the clock and blur the further they are from the middle.

## 0.8.31

- **Lock screen clock:** set in Turnaround.
- **Dashboard sliders:** a light tick when brightness or volume reaches its lowest or highest point.

## 0.8.30

- **Lock screen clock:** hours above minutes, with the seconds stacked on the right between them.
- **Lock screen notifications:** lighter frosted cards with a fine edge instead of black slabs, and long messages fold away sooner. Cards scrolled down past the sensor fade out the way they fade toward the top.

## 0.8.29

- **Lock screen clock:** top-left with a gap above it, the seconds stacked on its right like the Clock pill; each digit that changes slides up and fades while the new one slides in.
- **Lock screen date and weather:** one line at the very top, under the punch hole.
- **Lock screen notifications:** the newest card sits just above the fingerprint sensor and the stack can reach the top of the screen, fading the higher it goes and passing under the clock.
- **Lock screen Now pill:** stands where it does on the Dashboard.
- **Lock screen wallpaper:** read at full resolution instead of a compressed copy.
- **Notifications:** pulling down on the right edge no longer drops the list, on the lock screen or in the Notifications menu.

## 0.8.28

- **Lock screen notifications:** stand on their own instead of looking like the Notifications menu: no frost, no clear button, Main stays as it is, and each card rises into place. They stack up from the Now pill and move with it.
- **Lock screen Now pill:** the Dashboard's small pill, a tap opens the bigger one, with the same tabs. It sits just above the fingerprint sensor and is always there on the lock screen.
- **Swipe up to unlock:** swipe up anywhere except on a card; the clock, date, cards and Now pill follow your finger. Past the threshold they snap with a bounce and a vibration; let go there to unlock, or to get Samsung's PIN or pattern if the phone needs it.

## 0.8.27

- **Dashboard connections:** the connection grid reaches higher and holds NFC, USB and Quick Share beside the six it had; it scrolls up and down, fades at its top and bottom edges and loops. Settings → Connections lays them out in a small grid: tap one to hide or show it, drag one to move it. Quick Share switches its visibility off and back to what it was; holding it opens Quick Share, holding NFC opens the NFC settings.

## 0.8.26

- **Lock cover:** the fingerprint unlocks through it (the sensor's square is left to Samsung). The escape keeps the cover away until you unlock or the screen goes off. A clock rises in with the date and weather under it, and your notifications drop out of Main above the sensor with every gesture of the Notifications menu; on unlock they fly home into Main and the wallpaper fades.

## 0.8.25

- **Lock cover:** while the phone is locked, your lock wallpaper covers Samsung's lock screen and takes every touch; the fingerprint unlocks as before. Tap the invisible bottom-left corner to drop the cover and use Samsung's lock screen (PIN, pattern, shortcuts) until the screen goes off. A call, an alarm or the camera over the lock screen is not covered.

## 0.8.24

- **Dashboard:** the faint V/AS mark at the foot is gone.
- **Dashboard Now pill:** swiping past the last tab turns over to the first, and back.

## 0.8.23

- **Dashboard toggles:** follow any expanded Now pill, not only the player, and have their own heights while a call adds its slider (expanded -106, closed -87; without a call -122 and -96), all four set from the layout page.
- **Main:** when its leading mod leaves (closed, or flown into the Now pill), the next mod travels in from its satellite instead of appearing.
- **Dashboard Now pill:** going home to a satellite, the satellite pops in with a bounce and Main stays still; every leave flies home on a curve, bowed the way you swiped.

## 0.8.22

- **Dashboard:** opening it makes Main swell and settle the way it does for the Notifications menu, unless its only mod flew down into the Now pill.
- **Dashboard Now pill:** flies to and from Main more slowly.

## 0.8.21

- **Dashboard:** Main no longer rises to the top edge while the Dashboard is open.
- **Dashboard Now pill:** the tab dots sit under the pill instead of inside it.
- **Dashboard layout tool:** shows the phone with every group in its real place; drag a group to move it, the phone following live.

## 0.8.20

- **Settings:** a Mod width slider under Main sets how much wider Main grows while a mod is live (default 40).

## 0.8.19

- **Dashboard Now pill:** when media was a satellite beside another mod, the pill flies from and back to that satellite's place instead of Main's; on landing it disappears at once instead of fading.
- **Dashboard Now pill tabs:** a tab change pinches the pill towards its middle again. A tap expands any tab like the player: the alarm shows when it rings, the day and the date; uptime shows running apps, the share of time awake and time asleep; the moon shows its age and the next full and new moon.
- **Dashboard weather:** the condition is named beside the temperature (sunny, rainy, overcast, snowy and so on).

## 0.8.18

- **Call mod:** the elapsed time is gone; a soundwave stands in its place and moves only while you speak (your microphone, read through Shizuku).

## 0.8.17

- **Dashboard Now pill:** the icon flies from and to where Main's own leading glyph stands, not Main's centre; the pill's body stays visible around it on the way home; the arrival no longer hangs before the snap.

## 0.8.16

- **Dashboard Now pill:** entering and leaving the Dashboard, the pill folds into its leading icon and flies by it: out of Main fast on an arc, pulled onto its place by a magnetic spring with a small bounce, then unrolled to the right; leaving, it rolls up into the icon, winds back and is pulled into Main.

## 0.8.15

- **Dashboard Now pill:** always present, with tabs: media (while playing), next alarm, uptime with running apps, and moon phase. Swipe left or right changes tab with a pinch-and-fling animation; previous and next are buttons in the expanded player. The Stats pill is gone.

## 0.8.14

- **Dashboard Stats:** the carousel turns only on a tap, and its dots sit under the pill.
- **Dashboard layout:** the Stats and Battery pills' width and height can be set from `tools/dashboard-layout`.
- **Dashboard battery:** the fill's corners run parallel to the ring.

## 0.8.13

- **Dashboard battery caption:** scrambles in and out only as the Dashboard opens and closes; the readings change plainly in between.

## 0.8.12

- **Dashboard Stats:** a carousel of the next alarm, uptime with running apps, and the moon phase.
- **Dashboard battery:** temperature, and charge rate with time to full while charging, typed under the battery; the percentage is centred and its cut-out ink is a deeper shade of the fill.

## 0.8.11

- **Dashboard toggles:** the toggle row stands at -119 while the Now pill is expanded and at 99 while it is closed, each its own layout value.

## 0.8.10

- **Dashboard layout:** Stats, Battery, the weather line, the data used, connection buttons, sliders, the Now pill and the toggle row can each be shifted live from `tools/dashboard-layout` over adb; scrolling over a value steps it.

## 0.8.8

- **Alert card:** the Alert drops out of Main as its own card where the Notifications menu's top row stands, and Main grows back to its pill when it goes home; a live mod's pill bounces as it shoots the Alert or the menu out; a swiped-away Alert shoots faster and deeper into Main, which dips to take it; Clock and Status no longer turn out for it.
- **Dashboard:** the Clock and Status move to their corners as before, Status's readings turn out like under the old Alert and its settings and power icons pop in. Toggle colours swapped, knob rings white.
- **Notifications:** one row per system notification, the timer ticks, tap opens or unfolds, pull down on the icon shows actions and pull up on it hides them, the group pull follows the finger, "Open link" for URLs, and the header is the name with the time at the right.
- **Settings:** Main and the Clock/Status bubbles have their own Y, width (a minimum) and height; the X offset is gone.
- **Status:** charging stops at full, off-white ink, the Wi-Fi glyphs sit higher.
- **Now bubble:** its swipes are the player's own — the cover follows the finger; right is next.
