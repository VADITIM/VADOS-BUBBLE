# The lock cover

Design for replacing One UI's lock screen with our own, without replacing the keyguard. Planned, not
built; the work is Phase L in `roadmap.md`. When an item lands, the built part moves into
`rules/states.md` (Lock screen) and this file keeps only what is still planned.

## The idea

The keyguard stays Samsung's and keeps doing everything it does: fingerprint, face, swipe to unlock,
the bouncer, the shade pull. We only stop the user from *seeing* it. A **cover** — the lock wallpaper,
drawn exactly as the keyguard draws it — stands over the keyguard while it is up, and our own elements
stand on the cover: clock, date, weather, notifications, the Now bubble.

## Where it is drawn

- **In the stage, not a window of its own.** The cover is the bottom layer of `IslandStage`, under
  every bubble. It has to be: the exit throws the notifications into Main through the liquid, and the
  liquid only reaches what shares its surface (CLAUDE.md, "One window draws").
- **Untouchable.** The stage window already is. Every swipe on the cover's empty wallpaper falls
  through to the keyguard underneath, so the unlock swipe, the shade pull and the long press are
  Samsung's without us forwarding anything. Only the elements get proxies, exactly as big as they are
  (the shade-swipe rule): the notification groups as `NOTES_PROXIES` did, the Now bubble as today.
  Clock, date and weather get none.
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

- **Fingerprint** works untouched: the sensor listens whenever the keyguard is up, whatever is drawn
  above it. Its guide icon is SystemUI's own window above ours (`decisions.md`, device facts), so it
  stays visible and marks where to press.
- **The bouncer** (PIN, pattern) appears under the cover after an unlock swipe. The cover has to step
  aside for it: the accessibility service sees SystemUI's window change, the bouncer's view ids are
  measured on the phone, and the cover and its elements fade out while it stands and come back if it
  is cancelled.
- **The lock screen shortcuts** (phone, camera at the bottom corners) are invisible under the cover
  but still answer a touch there. Turned off in Settings → Lock screen → Shortcuts, or kept as blind
  targets on purpose — see the questions.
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
2. The shortcuts: turned off in Samsung's settings, or drawn by us over their spots?
3. Notification privacy: the listener sees full content whatever the lock screen's own privacy
   setting is. Full content on the cover, or follow Samsung's "hide content" setting?
4. Does the Clock bubble at the top-left of the bar stay while the large clock is on the cover?
