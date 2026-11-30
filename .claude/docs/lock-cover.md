# The lock cover

Design for replacing One UI's lock screen with our own, without replacing the keyguard. Planned, not
built; the work is Phase L in `roadmap.md`. When an item lands, the built part moves into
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

- **In the stage, not a window of its own.** The cover is the bottom layer of `IslandStage`, under
  every bubble. It has to be: the exit throws the notifications into Main through the liquid, and the
  liquid only reaches what shares its surface (CLAUDE.md, "One window draws").
- **One full-screen touch window while it stands.** The stage window stays untouchable; the cover
  adds one touchable proxy over the whole screen, which forwards every `MotionEvent` into the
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
- Re-read on `ACTION_WALLPAPER_CHANGED` and on every screen-on, since Samsung's dynamic lock screen
  changes the wallpaper per wake.
- A video or motion lock wallpaper cannot be matched; the cover shows its still frame.

## What stays Samsung's, and what that costs

- **Fingerprint** has to keep working under a touchable window. The ultrasonic sensor listens while
  the keyguard is up, and its guide icon is SystemUI's own window above ours (`decisions.md`, device
  facts), so it is expected to — but whether SystemUI's sensor overlay still gets the press with our
  full-screen window under it is the first thing L1 verifies on the phone, before anything is built on
  it. If it does not, the cover leaves a hole over the sensor (its rect measured, the one proxy split
  around it).
- **The escape** stands in the bottom-left corner, `ESCAPE_SIDE` square, drawn as nothing. A tap
  takes the cover and its touch window away at once and leaves Samsung's lock screen fully usable:
  swipe, bouncer, shortcuts, everything. The cover stays away until the screen goes off or the
  keyguard goes, so a failed PIN attempt does not bring it back over the bouncer. Since nothing of
  Samsung's can be touched before the escape, the bouncer never opens under the cover and the
  shortcuts are never hit blind.
- **The keyguard's own unlock animation** plays under the cover and is never seen. The swipe cannot
  be rubber-banded (states.md: nothing publishes its progress).

## The elements

Layout on the 360x780 dp screen, top to bottom:

| Element | Where | Reads from |
|---|---|---|
| Clock | Centred, large, under the status bar | system time; the Clock bubble's face, bigger |
| Date and weather | One line under the clock: `Mo. 30. Nov · 4° Bewölkt` with the condition glyph | `WeatherWatch` |
| Notifications | A column from under the date down to the Now bubble | the shade the Notifications menu reads |
| Now bubble | Bottom, `--lock-bottom` clear of the fingerprint sensor | already built |

**The notifications are the Notifications menu's list, laid on the cover** — the same rows, groups
and gestures (W5's single gesture decider: tap opens, sideways dismisses, down shows the actions, a
group follows the finger), not a second list that copies them. What differs is the frame it stands
in and that it has no menu around it.

## Motion

**Enter** (screen on, keyguard up): the cover is already there; the elements come in on one stagger.
The clock rises a few dp out of a blur and sharpens, the date and weather line follows, and the
notifications are born out of Main as drops and slung down into their slots one after another — the
exit run forwards, so the two read as one movement.

**Exit** (the frame the keyguard goes): the notification groups fly up into Main on the Now bubble's
shot, staggered, each narrowing to a squircle at Main's height, and merge into it through the liquid
(`states.md`, "On an unlock the list is gone in the frame the keyguard goes" — the spec carried over
from the WebView). The cover fades with the unlock so the launcher shows through it. The Now bubble's
mod flies home as it already does. Clock, date and weather: open.

**Screen off while locked:** the elements reset to hidden without animating, ready for the next enter.

## Open questions

1. The exit of the clock, date and weather — fade, or a movement of their own?
2. The escape: a plain tap, or a hold, so a pocket touch cannot drop the cover?
3. Notification privacy: the listener sees full content whatever the lock screen's own privacy
   setting is. Full content on the cover, or follow Samsung's "hide content" setting?
4. Does the Clock bubble at the top-left of the bar stay while the large clock is on the cover?
