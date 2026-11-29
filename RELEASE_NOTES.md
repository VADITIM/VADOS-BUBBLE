# 0.8.11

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
