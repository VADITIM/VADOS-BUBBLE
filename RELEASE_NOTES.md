# 0.8.19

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
