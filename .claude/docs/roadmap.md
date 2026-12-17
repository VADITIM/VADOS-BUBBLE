# Dynamic Bubble — development plan

Progress and the backlog both live here: what is being done, in order, with what is finished
marked. Tick an item only once it has been walked on the phone.

## Context

Dynamic Bubble is a **system overhaul for One UI 8.5 and onwards**: it replaces the status bar,
the notification system and the Now Bar with one connected surface whose parts interact. The
standard follows from the fact that it runs permanently on a carried phone — a stutter that
happens once an hour happens sixteen times a day.

**Verification changed.** CI now builds the debug APK and publishes it as a rolling release, so
a change can be compiled here even though it still cannot be *walked* here. A green build is
never a working animation; the phone remains the check.

---

## The bubble inventory

| Bubble | Where | Built | Owns mods |
|---|---|---|---|
| **Main** | At the punch hole | built | yes — Idle, Mod, Alert, Active, Haptic, Pull, Push |
| **Satellite** | Beside Main, one a side, two max | built | yes (borrowed) |
| **Hidden** | Past the second satellite | built | no — a dot; a count, not a face |
| **Now** | Left end of the bar, at the clock | built | yes, its own set |
| **Lock Now** | Bottom of the lock screen | built, partly | yes (stolen via `LOCK_STEALS`) |
| **Status** | Right end of the bar | built | **no** — connectivity; battery always rightmost |
| **Clock** | Top-left, over the system clock | built | **no** — merges with Now, never overlaps |
| **Double** | Beside the punch hole, alongside Main | built | no — charging, low battery, recording ended |
| **Lock** | Where the lock icon is | built | no — opens, then merges into Main on unlock |
| **Notification** | Over the lock screen's list | built | no — scrollable, no drag radius yet |

| Mod | Eligible bubbles | Built |
|---|---|---|
| Media | Main, Satellite, Lock Now | built |
| Clock/timer | Main, Satellite | built |
| Call | Main, Satellite | built |
| Battery | **Double only** — it is not a mod | built |
| Torch | **Now only** | built |
| Recording, Download, Upload | **Now only** — what is *happening* | built |
| Bluetooth, USB, Hotspot | **Status only** — what is *connected* | built |
| Discord video | Main, Satellite | planned |
| DB Navigator | Main, Satellite, **Lock Now** | planned |

Every bubble is bouncy, gooey, animated, smooth and state-driven; born at the punch hole; liquid
with whatever it comes near; drawn on the canvas; never its own window. Clock and Status own no
mods and sit a few pixels shorter.

---

## Done

- [x] **Backlog persisted** — this file. `cf44f17`
- [x] **Skill library** — 44 skills vendored and pinned, `vados-dna` finally present. `50f4d52`
- [x] **`bubbles.md` written** — the rule file every other doc linked to and which did not exist. `c4c59e9`
- [x] **CI builds the APK** and publishes a rolling release. `6fd929a`, `62c9baf`
- [x] **Refactor** — virtual https origin so ES modules load, `pill.css` split out, script split into
      modules under `assets/js/`. `598437a`, `3cc620f`, `f2642a9`
- [x] **A1 — the transform-transition leak.** The springback is a WAAPI animation with
      `composite: 'add'`, so `transform` never carries a transition and `homing` is gone. This was
      the cause behind the swipe bounce *and* the fragile haptic. `3ae3569`
- [x] **A3 — nothing is clipped.** `8581ce3`
- [x] **A4 — alpha and blur held the whole way closed.** `a0ad6bb`
- [x] **A5 — a mod that ends gets a departure, not a repaint.** `9e62ba7`
- [x] **Satellite still fades and grows under a finger.** `2034894`

## Reported from the phone

Walked on the device and reported back, in the order they were reported.

- [x] **The lock bubble's overflow, gestures and the marker.** `0d72b8b` — `#lock-now` back to
      `overflow: hidden` (A3 was wrong: an element's own `overflow` never clips its own transform,
      so hiding cost the bounce nothing and the thing it actually contained was `.open`'s cover);
      `stirLiquid(420)` on the press, because the mirror was not running during the 320ms scale;
      `rubberBandPast()` exported so the lock bubble's own hold hears the drag threshold; the
      transport buttons and the timeline own their whole touch stream rather than the click alone;
      a scrub on `#lock-timeline`, which had none; the marker centred on the line box.
- [x] **The bubble expanded into the media mod with nothing playing.** `MediaControl.attach` chose
      a session on `metadata != null` alone — any session carrying a song, whatever state it was
      in. That fallback was written for a player's *first* seconds, which are STATE_NONE or
      BUFFERING while it connects; the sessions apps leave behind when they are *finished* look
      identical and sit in the active list for as long as the process lives. A browser tab that
      played a video, a game that made a sound, a closed podcast app: each of them opened the
      bubble out into a media mod out of nowhere. A session is now listened to from the moment it
      appears and only *chosen* once it plays or pauses, and it keeps the bubble until it says
      STOPPED, ERROR or dies. Two smaller bugs came out with it: the callback was on the chosen
      controller alone, so a second player starting to sound behind a leftover session was never
      heard, and it called `publish()` rather than re-selecting, so a song that ended kept the
      bubble.
- [x] **Closing YouTube handed the bubble Spotify, which was not running.** The half above did
      not cover it: the leftover a session list falls back to is regularly a *paused* one, and
      Spotify keeps its session alive long after the app has been closed and swiped away — a
      paused session passes the second test, so closing a video put that morning's song in the
      bubble. A session is now also asked whether the phone is still offering that player a
      notification at all (`IslandNotificationListener.isOfferingPlayer`). A media session is not
      proof a player exists; the notification is, because it is what the shade and Samsung's own
      media panel are drawn from. Null — the shade could not be read — passes, since it is a
      different answer from no. A *playing* session skips the question (0.12.8): its notification
      posts seconds after it plays, which held every new song back 1–6 s, and a closed player's
      leftover is never playing.
- [x] **A new message from the same person replayed the whole alert.** C7, above. The read that
      matters: the payload already carried `lines`, the whole conversation, and the alert was
      drawing only `text` — the last of it. So this was never about accumulating state in the
      page; it was about drawing what had already arrived. What is new on each payload is
      whatever follows what is on screen — a prefix match, not a membership test, or someone
      sending "ok" twice has said one thing. An arriving line grows its own height out of
      nothing, which is what pushes the stack up: one animation rather than a fade next to a
      jump. `alert-stacking` in `DebugStage` sent the identical notification twice and could
      never have shown this; it sends a conversation of three now.
- [x] **A single message came to rest at the bottom of the alert, faded at the top.** Two
      causes, and the second is the one that mattered. The measurement was taken on the frame
      the alert arrived, when the bubble is still the *closed* one — 34px, which one line
      overflows — so the outgrown layout was applied to a stack with room to spare. But timing
      the measurement better was the wrong fix: the condition should never have been a
      measurement. It is `:has(.message + .message)` now, so **one message renders exactly as it
      did before any of this**, and only a second message changes anything. Prefer a condition
      the first frame already knows over one that has to wait for a transition to be true.
      A fresh alert also draws one message rather than the whole run `lines` is holding — the
      run is there to say what has been *added* while the alert stands, and drawn in full it put
      a backlog on screen and stacked an alert nobody watched arrive.

## Phase A — done

- [x] **A6 — the punch-hole corridor.** `--hole-gap` was reserved in exactly one place, the alert
      head row, and in none of the resting states — which are the ones parked over the camera for
      hours rather than for a dwell. It is now a `column-gap` floor on all four resting faces.
      The call face was three flat children, which is *why* Discord's name sat midway between the
      avatar and the clock: name and clock are one reading now, right-anchored, growing leftwards,
      fading on the left because that is the end that runs out.
- [x] **A7 — contained fixes.** Satellite-Spotify icon radius; Satellite-Clock continuing its tick
      across the swap instead of re-rendering; everything under our control in English;
      notification age in minutes; blurs missing on the locked Now bar at wake; the media timeline
      drag not stealing the bubble's haptic.
- [x] **A8 — new defaults.** `Preferences.defaults` → width 85, height 30, horizontal 0, vertical 3,
      R/G/B 0, alpha 80, blur 60, identity Both. Currently 130/34/0/12/0/0/0/100/0/2.
- [x] **A2 — haptic audit.** Passes by inspection, no change needed: A1 removed the cause; confirm the remaining wholesale `transition:`
      writes (`.dragging`, `.pulling`) still honour the named-list contract and that the swell
      composes onto a live drag.

## Phase B — system contracts

- [x] **B1. Bounciness everywhere.** Lock Now is the reference: `scale 320ms var(--ease-split)`,
      `.pressed { scale: 1.03 }`, `corner-shape: squircle`. Main, Satellite, Now and Status adopt
      the same curve family and press response. Written into `bubbles.md` as binding.
- [x] **B2. Fluid merging everywhere.** The mechanism is good; the coverage is not. Make Now↔Main,
      Clock↔Now and Lock↔Main merge the way Main↔Satellite already does. Mind the filter-region
      trap: a bubble outside it silently loses its skin and reads as a colour bug.
- [~] **B3. Debug stage — every state.** Extended again with everything Phase C added: the three
      new Now mods, the Status bubble with and without a Modus, the alarm, and a staged lock
      screen (`stageLock`, which tells the page the keyguard is up without touching `isLocked`,
      so the padlock, the notification bubbles, the bottom Now bubble and the merge home can all
      be walked without locking the phone). The recorder's and the alarm's buttons carry their
      real titles, because what a tap does is decided by matching those titles.
      **Still not everything, and still not ticked**: the swap, the pull and the hold are
      gestures, and a stage cannot press a finger to the glass. Those three need either a
      synthesised touch stream or a hand on the phone, and a stage that pretended to cover them
      would be worse than one that says it does not.
- [x] **B4. Drag radius.** Double `DRAG_RADIUS` (20 → 40) with a constrainer at the current 80%:
      crossing it resets the haptic to idle and stops it firing.
- [x] **B5. Settings.** Goo-strength slider; per-bubble widths for mod/idle/now/status.

## Phase P — performance

Everything here was read out of the code, not guessed. Ordered by cost.

- [x] **P1.** `applyBlur` runs per pane per changed frame; each call did a `SharedPreferences.getInt`
      plus four reflective invocations — **~2,400 reflective calls and ~600 preference reads per
      second at 120Hz**, allocating a `SemBlurInfo` each time. `SamsungBlur`'s own comment says
      reflection per frame at 120Hz is worth avoiding; the lookups were cached, the invocations were
      not. Now: `blurRadius` mirrors the preference and is re-read only in `onSharedPreferenceChanged`,
      and `paneBlurRadius`/`paneBlurCorner` hold what each pane was last actually given, so a pane
      that has not changed costs nothing. Cleared is `-1` rather than a radius of zero, which is a
      different answer and has to survive a re-apply — so every clear goes through `clearBlur(index)`
      and no `SamsungBlur.clear` is called behind the cache's back.
- [x] **P2.** `pane.layoutParams = bounds` was assigned unconditionally — a layout pass per pane per
      frame even when the size is unchanged. Assigned only when width or height actually differs.
- [x] **P3.** The blur spec was re-parsed with `split`/`mapNotNull` per pane per frame. `paneSpec` holds
      the region string each pane was last placed from, so a pane that reads identical is skipped
      whole — no parse, no layout, no blur. The page's own dedupe cannot do this: it compares the
      entire spec, so one bubble moving re-sends all five. `clearBlur` forgets the region, which is
      what keeps it honest at screen-off, where the host clears the panes behind the page's back.
- [x] **P4.** `getComputedStyle` allocated a fresh declaration per blob per frame. The declaration is
      *live*, so it is resolved once per blob and re-read.
- [ ] **P5.** `blobs.map(...)` builds a new array and object per blob every frame. **Left alone
      deliberately**: it is six short-lived objects a frame against a refactor that touches every
      reader of `measured` (`settleSkin`, `sendBlurFrame`, the blob writes, `meltBy`, `renderMerges`)
      and replaces a `null` that means "not skinned" with a flag every one of them has to honour.
      Worth doing only if a profile on the phone says these allocations actually cost something.
- [x] **P6.** `stirLiquid`'s default is 700ms rather than 1,100 — past the longest transition an
      argument-less caller can start (a 460ms growth, a split of 380 after 150 of delay), where 1,100
      was past the longest *choreography*, and a choreography states its own length when it asks.
      `TRACE_MERGES` is off; it was building strings inside the frame loop it exists to measure.
      **Unverified on the phone:** a stir that ends before its transition freezes the glass part-way,
      so the close, the swap, the split and a mod being taken back in all need walking.

## Phase C — new bubbles and mods

One step each, one push each, naming the feature.

- [x] **C1. Status bubble** — connectivity is its whole subject: bluetooth (device icon, charge %),
      USB, hotspot, wifi/mobile, signal, battery always rightmost. A Modus colours the whole bubble
      and puts its icon on the left. Active opens that connection's settings.
      `ConnectivityWatch` reads the default network, the USB state, tethering and what is paired;
      `js/status.js` draws it; a sixth blur pane and a fourth proxy carry it. Two honest limits,
      written into `states.md`: mobile draws no strength bars, because a cellular level needs
      `READ_PHONE_STATE` and that is a runtime prompt for a glyph, and a paired device's charge
      comes from the broadcast SystemUI's own meter reads rather than from the hidden method that
      is blocked. Active is the system's settings screen for what the bubble is reporting rather
      than a panel of ours — a panel that toggled radios would be a second settings app.
      **Not walked on the phone.**
- [x] **C2. Clock bubble** — top-left over the system clock; no mods; visible merge with Now.
      `js/clock.js`, a seventh blur pane, and **no window at all** — nothing about it is
      interactive, so it needs no proxy. Never overlapping Now is held as geometry: its
      `max-width` is capped against `--now-left` less `--clock-reach`, because the Now bubble
      may not move off the chip it covers and a cap cannot be forgotten the way a chosen width
      can. The tick is scheduled to the next minute boundary rather than on a 60s interval,
      which drifts. **Not walked on the phone.**
- [x] **C3. Double** — charging leaves the Main row, magnetic against Main's edges when they overlap.
      `js/double.js` and an eighth blur pane; `mods/battery.js`, the battery face, the
      `battery` size and the row's `battery` class are all gone. Magnetism is measured rather
      than placed: it rides the main bubble's right edge every frame it is out, so an alert
      opening pushes it along instead of being drawn over it, and the same measurement is what
      lets the two neck. It costs no window — nothing about it is interactive. Home is a merge
      through `catchInto`, not a fade. **Not walked on the phone.**
- [x] **C4. Now mods** — Recording (red pill, white content, tap pause/resume, haptic panel, elapsed),
      Download and Upload (animated glyph, timeline, x/x MB and speed, done-tick then merge). Per-mod
      widths; Torch narrowed. Settings toggle for whether Now pushes the left satellite aside.
      `NowWatch` reads both off ongoing notifications; `setNowMod` in `now.js` is the one place a
      Now mod's life is written, and torch is now one of the set rather than the special case the
      file was built around. Two things are honest rather than pretended: **"Torch narrowed" is
      bounded by `NOW_COVER`** — below it the bubble uncovers the bar it exists to stand on, so
      the torch is the narrowest of the four and no narrower — and the **x/x MB and speed line is
      the app's own text**, not a parse, because every app writes it differently and a wrong parse
      is worse than the app's words. Indeterminate progress bars are left in the shade: there is
      no honest timeline for an app that says it does not know. The toggle is `nowPushesRow`,
      default on, and it governs both the row's shift and its satellite limit. **Not walked on
      the phone** — in particular the recorder package names and the pause/resume button titles
      are the two things only the device can confirm.
- [~] **C5. Now geometry** — same width and position Spotify covers; swipe up dismisses to the punch
      hole on the Lock-Now-derived bounce.
      **The swipe is built**: up past `NOW_SWIPE` sends the bubble home on the lock bubble's
      two-speed flight, ending on the centres rather than on a timer, and the dismissed mod stays
      dismissed until it really ends. **The geometry is half done and says so**: both numbers that
      describe what the bubble covers — `setNowLeft` and `setNowCover` — now come from the host,
      so there is one place to put the right values, but *what* those values are is a measurement
      off One UI's own Now Bar chip and can only be taken on the phone. Tick this when the two
      numbers have been measured there.
- [x] **C6. Alarm state** — full screen with the top margin, orange, circular squircle buttons.
      `AlarmWatch` tells a ringing alarm from everything else the clock app posts by its
      full-screen intent, which is the platform's own way of saying "this cannot wait"; calls
      are excluded by name because they have a bubble already. It is a **state of the main
      bubble**, not a bubble of its own — same shape, same corners, arriving out of the row —
      and it is the one state that costs the shade swipe, because while it rings there is
      nothing else to be doing. The buttons wear the clock app's own words and fire its own
      actions, and pressing stop does not close the bubble: the alarm is over when the clock
      app takes its notification away. **Not walked on the phone.**
- [x] **C7. Alert stacking** — a second message from the same conversation appends beneath the
      first instead of announcing itself as a new alert. Built off `lines`, which the payload
      already carried: a messenger posts one notification per conversation and rewrites it as
      each message lands, so the conversation was in the page all along and only the last of it
      was being drawn. The bubble does not grow — the stack is anchored to its bottom edge once
      it outgrows the alert, so the oldest is pushed up and off the top under a fade, which is
      what was asked for over a growing box.
- [x] **C8. Spotify polish** — dithered hue bottom to ~35%, dot at the timeline head, squircle buttons.
      The hue is the album's own colour poured up from the bottom of the media tab and gone by a
      third of the way, drawn *behind* everything — a ground, not a tint over the artwork — and
      dithered with a sub-pixel noise mask, because a gradient this long over this few stops
      bands on an OLED exactly where it is faintest. The dot rides the head of the filled part
      rather than being placed from the ratio a second time, which also meant taking
      `overflow: hidden` off the track — it was clipping its own marker. The transport wears
      squircles: the rule keeping squircle off the bubbles is about bubbles, and a button is a
      square with a radius. **Not walked on the phone**, and the dither in particular is a thing
      only the panel can judge.
- [~] **C9. Discord video**; **DB Navigator** (Zugnummer/remaining while travelling, Gleis/departure at
      an Umstieg; tap expands the journey, tap again opens the app, haptic goes to the Abo tab).
      Eligible for Lock Now too, so it joins `LOCK_STEALS` and needs a face there. Starts with
      checking whether a saved journey is readable at all. Plus **TimeTree** as a named type
      (green/white) and media speed-up for Telegram/WhatsApp voice notes.
      **The two small halves are built.** TimeTree is in `AppStyles`. The speed control is a
      transport button that only exists for Telegram and WhatsApp — a voice note is the one kind
      of playback where the rate is worth a control, and a speed button on an album is an option
      nobody asked for on every song. It cycles 1 / 1.5 / 2 and resets when the session changes
      underneath it. The session either honours `setPlaybackSpeed` or ignores it and there is no
      way to ask beforehand, so the button offers it and the player answers — **which of the two
      messengers actually honours it is a device question.**
      **The two large halves are not started, and both begin on the phone.** DB Navigator's item
      says so itself: it starts with finding out whether a saved journey is readable at all, and
      the only way to know is to look at what the app posts while travelling. Discord video is
      the same shape — whether a stream or camera being live is visible in the notification at
      all decides whether there is a mod to build. Neither is worth guessing a payload for.
- [~] **C10. Lock screen** — the Lock icon bubble; rubber-band response to unlock swipe progress;
      real Notification bubbles in a scrollable overflow-visible container.
      **Two of the three are built.** The padlock (`js/padlock.js`, a ninth blur pane, no window)
      opens and *then* flies into the Main bubble as a measured merge — open first, then leave.
      The notifications (`js/notes.js`, a fifth proxy) are one bubble per conversation in an
      overflow-visible container whose inner scroller is what clips, with the overflow counted
      rather than listed.
      **The rubber-band is blocked and should be read as blocked, not deferred**: nothing exposes
      the keyguard's own swipe progress to an unprivileged app — no callback, no inset animation,
      and our windows do not receive those touches. It stays a wish until something on the device
      turns out to publish it.
      Two numbers are measurements only the phone can settle: `PADLOCK_BOTTOM` (where One UI
      draws its lock icon) and `--notes-top` (where its notification list starts).
      **Not walked on the phone.**
- [ ] **C11. Notification quick settings** — **blocked**, the two screenshots were never attached.
- [ ] **C12. Status bar replacement** — one-button set/reset of the Samsung settings. **Blocked**,
      the four screenshots were never attached. Disabling the bar itself is its own step now —
      see C15, last in this phase, because it depends on Status and Clock existing first.
- [~] **C13. Rendering order** — the bubble always at the lowest index system-wide so system
      notifications never overlap it, without suppressing them.
      **Answered, and the answer is that the z-order half cannot be had.** Window order between
      *different* apps is the window manager's, keyed off the window type, and an unprivileged app
      picks its type from a very short list. `TYPE_ACCESSIBILITY_OVERLAY` is already the highest
      one available — that is why the bubble is an accessibility service at all — and SystemUI's
      heads-up banner is drawn in a layer above every one of them. There is no ordering call: an
      accessibility overlay has no z to set, and windows of one type from one app stack in the
      order they were added, which is why nothing in this project reorders windows any more.
      One avenue is real but is not this item: `attachAccessibilityOverlayToDisplay` (API 34)
      takes a `SurfaceControl`, and a surface has a settable layer. That places our surface
      *within the accessibility overlay layer* — it does not lift it above SystemUI's — so it
      would change nothing about a heads-up banner while costing the whole window model. Worth
      knowing about, not worth trying for this.
      So the only lever that exists is the one already built: the heads-up itself is switched
      off through Shizuku (`HeadsUp`), which is suppression — the thing this item asked to avoid.
      It is also honest suppression rather than a hack: the notification still lands in the shade
      and still reaches the listener, only the banner is gone. **What can still be built** is the
      other half of the sentence — the bubble getting out of the way rather than being covered:
      when a banner is on screen the row could stand aside for it the way it stands aside for the
      Now bubble. That needs the phone to say when a banner is up, and with pop-ups suppressed
      there are none to react to, so it waits behind C12.
- [x] **C14. Blur over content** — an overlapped bubble's content is not inside the blur. The panes
      are host `View`s *behind* the WebView, so a pane cannot blur WebView pixels. **Research step
      with an honest answer**, not a promised fix.
      **The answer.** The diagnosis in the item is right and it is structural: a pane blurs what is
      *behind it in the window*, our content is drawn by the WebView *above* the panes, so no
      arrangement of the existing pieces puts our own pixels inside our own glass. Three ways out
      were considered and two are dead:
      1. **Move a pane above the WebView.** It would blur our content, which is the opposite of
         what is wanted: the bubble underneath would be smeared rather than seen through glass.
      2. **Two WebViews, one under the panes and one over.** That splits the surface, and a goo
         layer reaches exactly as far as its own surface — it would trade every merge in the
         project for one blur. Not a trade, a demolition.
      3. **Blur our own content inside the page.** `backdrop-filter` on an element blurs its
         backdrop, and *within a page* that backdrop is the rest of the page: a bubble drawn over
         another bubble can blur it, in the page, with no host involvement at all. The host pane
         stays exactly as it is and goes on blurring the screen behind the window. The two are
         different blurs of different things and they compose, because they are at different
         levels of the stack.
      So the honest answer is: the host can never do it, and it does not have to — the only case
      that is missing is *our content over our content*, and that one is CSS. It is written down
      rather than built because nothing today actually overlaps: the row's bubbles neck rather than
      stack, and the states that cover the bar are drawn instead of the row rather than over it.
      The first thing that genuinely overlaps — the Double landing on an open alert is the likely
      one — is what should carry it, and it should carry it as `backdrop-filter` on the shape on
      top, not as a new pane.
- [~] **C15. Disable the status bar.** The last step, and it still depends on C1 and C2 being on
      the phone first — the real bar is the only thing showing the clock and connectivity until
      Status and Clock have been walked there, so hiding it earlier deletes information rather
      than replacing it. Both of those are built now but neither has been walked.

      **The button is built.** `StatusBarPolicy` writes `Settings.Global.policy_control` through
      Shizuku — `immersive.status=*` to hide, `null*` to give it back — and the System screen
      carries one row for it, reading the setting back rather than assuming the write took. It is
      a swipe-revealable immersive mode, not a removal: the bar still exists and a swipe from the
      top edge brings it back momentarily, which is the one property that matters here, because
      the shade swipe must never be blocked.

      **What is unverified is the whole question.** Samsung's SystemUI fork does not always take
      the AOSP path, and `policy_control` is reported as honoured on some One UI builds and
      silently ignored on others. If the row reads "hidden" while the bar is plainly still there,
      the mechanism is what failed and there is no second one — Good Lock's NavStar was checked
      and rejected, it reports as icons-only rather than a real hide. One `adb shell pm grant
      com.v.island android.permission.WRITE_SECURE_SETTINGS` is *not* needed for this route,
      since Shizuku already runs the write as shell.

- [ ] **C16. Fullscreen-game bubble visibility is backwards.** In Clash Royale the bubble is
      visible by default over the fullscreen game — it should be hidden by default, the way
      `isFullScreen` in `BubbleService.onAccessibilityEvent` is meant to make it. Swiping down or
      the back gesture then reveals the status bar and makes the bubble disappear, which is also
      backwards: the reveal should bring the bubble back with the bar, not take it away. A
      diagnostic log line was added and pushed (`c9d59dd`) on `statusBar event=…` in
      `onAccessibilityEvent` to tell apart two candidate causes: the event never firing for this
      game at all (in which case the disappearance is the real system status bar visually drawn
      over our accessibility overlay during the peek, not our code hiding anything), versus the
      event firing with `isBarHidden` read backwards. Needs the phone: `adb logcat -s IslandBubble`
      through opening the game and doing the swipe/back gesture. Pull the log line back out once
      diagnosed — it is temporary. This is also the gate for C15: swipe-to-reveal has to actually
      show the bubbles, not hide them, before disabling the real bar is worth doing at all.

- [x] **C17. Strip the descriptions out of `panel.html`.** Every `<p class="note">` and
      `<span class="module-caption">` across all three screens (Settings, Debug, System) —
      clutter, not documentation the user reads. Keep the labels, rows, sliders and buttons;
      remove only the prose explaining them. The System screen (now the first tab, moved ahead of
      Settings and Debug) is the one with the most of them — five between the Access module and
      its caption. Done: every `<p class="note">` and both `<span class="module-caption">` are gone, along
      with the now-unused `.note b` rule. `.note` itself stays — the Touch module's `<pre id="trace">`
      is readout, not prose, and it is the one thing on the Debug screen that answers a question
      instead of explaining one.

- [ ] **C18. A message from the same conversation still replays the full alert arrival.**
      Reported on the phone: a second message from the same person while the alert is already up
      still pops the bubble out and in as if it had just arrived, instead of appending beneath the
      first line silently. The logic for this already exists and is meant to be built —
      `isSameConversation()` and `paintStack(notification, appending)` in `js/mods/notification.js`
      (C7 in this file, ticked done) — so this is a regression or a gap in that logic, not new work
      to design. `isSameConversation()` reads `notification.key`, falling back to `title` +
      `package`; the arrival animation only fires when `appending` is false. Two places to look,
      in order: whether `appending` is actually landing `false` for a real same-sender pair (the
      messaging app's `key`/`title` may not be as stable as WhatsApp/Telegram's usually are — a
      title that includes an unread count changes every message and breaks the fallback match), or
      whether something downstream still plays an arrival animation even when `appending` is
      `true` despite the check passing. `adb logcat -s IslandBubble` with a temporary log of
      `notification.key`, `title`, `package` and the resulting `appending` value on every `show()`
      call is the fastest way to see which one it is — needs the phone and a real second message
      from a real conversation, not the debug panel's stage buttons.

- [ ] **C20. The bubble goes opaque for a frame as a close lands.** Reported on the phone: exactly at
      the end of a closing animation, as the pill settles back onto its resting position, it briefly
      loses its transparency — it reads as the bubble re-rendering itself. Ruled out on the device:
      it is not the host's blur panes. The suspect is the `html.liquid` handover, which is the one
      thing that trades at that moment: `paintSize` takes the skin off the frame a *growth* starts,
      because a bubble bigger than the goo layer's filter region loses its skin anyway, and
      `settleSkin` is the only thing that puts it back — measured, at the frame the shape has come
      home. So for the whole close the bubble paints its own background with the skin also drawing,
      and at the landing frame the two swap over. Whether the flash is one frame of *both* or one
      frame of *neither* is what the two temporary `console.log` lines already in the tree answer —
      `settleSkin` in `js/liquid.js` and the `liquid off` line in `paintSize` in `js/row.js`. Walk one
      open and close with `adb logcat -s IslandBubble`, then pull both lines back out; they are
      diagnostics, not documentation.

- [x] **C19. A bubble that can be carried.** Built. Past `CARRY_GRAB` a drag stops being a rubber
      band and becomes a carry: the bubble comes off its spot, follows the finger one to one, and
      stays where it is let go of. Under the threshold nothing changed, so the gesture is additive
      rather than a mode the bubble is put into.

      Each collision the item named, and what answered it:

      - **The window model.** The goo layer's region travels with the bubble, as a band around
        where it stands rather than the whole screen — the whole screen is exactly the cost the
        bar-sized region exists to avoid.
      - **The touch proxy.** It follows, and it is placed on release rather than per frame:
        moving a window under a live finger is the cancel trap the hold already knows about.
      - **The resting rule.** Free placement, decided *before* the drag was written because it
        decides the proxy's size — an edge-snap dock needs a proxy the size of the dock, and a
        bubble parked half off-screen needs one hanging over the edge. Free placement keeps the
        proxy exactly as big as the bubble has always been, so carrying costs no extra pixels of
        shade swipe, only different ones. Let go within `CARRY_HOME` of the hole and it is home.
      - **The cutout states.** Anything past a mod is fetched home for and given its place back
        afterwards, applied once in `setSize` — the alternative is re-deriving every geometry in
        the row against a moving origin.
      - **Persistence.** `carriedX` / `carriedY` in `Preferences`, pushed back to the page on
        start.

      **Not walked on the phone, and this is the item that most needs it**: the threshold, the
      one-to-one follow and how a carried bubble sits over a real app are all feel.

## Phase M — messaging bubbles

A V/AS replica of Android's conversation bubbles, Telegram first, built only from what the notification listener can see. One phase per session, each walked on the phone before the next.

- [x] **M1. Data** — `MessagingWatch` collects Telegram conversations into a thread per shortcut id, in memory, and pushes the allowed ones to the page (`window.onMessaging`). The allow-list is set by hand in Settings → Messaging bubbles; Debug → *Simulate messaging bubble* adds a message to a fake conversation. Every Telegram message logs `telegram extras:` (Person icons, RemoteInput keys, wearable actions). **Not walked on the phone.**
- [ ] **M2. Keyboard spike** — whether the IME reaches the canvas once it drops `FLAG_NOT_FOCUSABLE`, and whether the IME insets reach an overlay. Decides M7's design. **The reference island answers the first half (R1):** it clears `FLAG_NOT_FOCUSABLE` on its full-width, `FLAG_NOT_TOUCHABLE` accessibility-overlay draw window and sets `SOFT_INPUT_ADJUST_NOTHING` while a reply is open, and the keyboard comes up (`service/IslandService.kt` `setInputFocus`). It reads the keyboard's visibility off `windows` (`TYPE_INPUT_METHOD`), which needs `flagRetrieveInteractiveWindows` and `canRetrieveWindowContent` — both off in `bubble_service.xml` — so the insets are still the half to test. Trap it records: every key press on the IME arrives as `ACTION_OUTSIDE` on a `FLAG_WATCH_OUTSIDE_TOUCH` window, so an outside touch must not close the reply while the keyboard is up.
- [x] **M3. Bubble and Clock** — the messaging bubble in `pill.html`, pulled out of the Clock by a drag down and merged back in, as liquid; its own proxy and pane; the "VADOS Messaging" launcher entry toggles it. Taken before M2. **Not walked on the phone.**
- [ ] **M4. Free drag** — momentum edge snap, the dismiss target, the overflow.
- [ ] **M5. Stack** — several conversations with one leading, the unread badge, a new message bringing its bubble up.
- [ ] **M6. Thread** — the history, open in Telegram, mark as read, collapse on back, home or outside.
- [ ] **M7. Reply** — RemoteInput send with the keyboard; the sent message joins the thread. From the reference (R1): fill every free-form input's `resultKey`, `RemoteInput.addResultsToIntent`, `actionIntent.send(context, 0, fill)` (`core/Controls.kt` `sendReply`). The messenger reposts the notification carrying the reply, so swallow the next update for that key after sending and treat a last message with no sender, or whose `sender_person` matches `EXTRA_MESSAGING_PERSON`, as one's own — or alert stacking announces it back (`service/Messages.kt` `ownLastMessage`, `onReplied`). Mark as read is the non-reply action titled "read" / "gelesen".

## Phase R — from the reference island

Taken from [Akira9021/Dynamic-Island-](https://github.com/Akira9021/Dynamic-Island-) (v1.6.5, `3c3d9d1`, cloned at `C:\Users\vn\source\Dynamic-Island-`), a Compose island in an accessibility overlay with the same two-window shape as this one: a full-width untouchable draw window and a touch window kept to the island. Paths are relative to its `app/src/main/java/com/akira/island/`. What it has and this project already does — downloads, charging, torch strength, equalizer, artwork colour, the second-activity bubble, screen wake, recording, Bluetooth battery (the same `BATTERY_LEVEL_CHANGED` broadcast, so nothing new for its loss), the RemoteViews walk (`DbWatch.remoteTexts`) — is not listed. Left out on purpose: its Clock screen reader and own timer (the timer here is Clock's notification and its actions), the sleep dial (the alarm does nothing, see `states.md`), the navigator screen reader (needs `canRetrieveWindowContent`), the system-banners screen (`HeadsUp.kt` suppresses globally), the update checker, keep-alive, schedule and language. Every item that reads a notification this project has not seen starts with a dump on the phone, the `DbWatch.dump` way.

- [ ] **R1. Reply in place** — is M2 and M7 above; the reference's answers are written into them. Opus.
- [ ] **R2. Incoming call** — the Call mod gains a ringing face: avatar and two round buttons, the connected face unchanged. Answer, decline and hang-up are `android.answerIntent`, `android.declineIntent`, `android.hangUpIntent` in a CallStyle notification's extras, the name and avatar `EXTRA_CALL_PERSON`; incoming is no chronometer and an answer intent present (`service/NotifListener.kt` `parseCall`, `core/Controls.kt` `answerCall` / `endCall`). Dump the Samsung dialer's incoming notification first, and see what One UI shows for an incoming call while heads-up is off. Contracts: state (the Call row is "a connected call"; what Push means while it rings), motion (ringing → connected is a face handover), window (the proxy grows for the buttons only while it rings). Sonnet.
- [ ] **R3. Navigation** — a `navigating` mod and a Nav tab for Google Maps, rides and deliveries, read by a `NavWatch` shaped like `DbWatch`: ongoing and `CATEGORY_NAVIGATION` or a navigation package; distance, instruction, arrival and the maneuver arrow (the large icon); hold fires `contentIntent`; stolen onto the lock Now bubble like DB. The parsing is `service/LiveParser.kt` (distance, ETA and minutes patterns, `instructionOf`, `detectTurn`) and `LiveApps.kind` in `service/NotifListener.kt`. Open question: whether Android 16's promoted ongoing notifications (Live Updates, what One UI's Now Bar shows) are the general entry for any app instead of package lists — the dump should log `FLAG_PROMOTED_ONGOING` and the `ProgressStyle` extras to answer it. Contracts: state (mod and tab rows, `LOCK_STEALS`), motion (the arrow is the glyph), mirrored widths. Opus.
- [ ] **R4. Screenshot without the bubble** — hide the stage, wait 250ms, `performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)`, show it again once taken (`service/IslandService.kt` `screenshotWithoutIsland`). Triggered from a launcher entry for a Good Lock gesture, like VADOS Messaging, or a Dashboard toggle; Power + Volume cannot be intercepted. Contract: window (`setStageHidden` closes the Dashboard, the Notifications menu and a focused alert — decide whether a screenshot should). Sonnet.
- [ ] **R5. Tap-to-pay** — "hold near reader" on `TYPE_WINDOW_STATE_CHANGED` from `com.google.android.gms` with a class containing `tapandpay`, which this service already subscribes to; "paid" with the amount from the wallet's or bank's transaction notification rather than an ordinary alert (`service/PayMonitor.kt`, `service/PayScreen.kt` `amount`). Not its screen reading. Needs which wallet is used; Samsung Wallet needs its pay screen's class dumped. Sonnet.
- [ ] **R6. Synced lyrics** — LRCLIB by title, artist and duration (`lyrics/LyricsRepo.kt`, without NetEase), cached per song and sent with the song payload. Needs a place on the Media tab first: the artwork is the tab and the names never move. Sends title and artist to lrclib.net. Sonnet, after the design call.
- [ ] **R7. Small ones** — ring mode (`RINGER_MODE_CHANGED_ACTION`) as a Status announcement; a quick-settings tile that turns the service off for a banking app and back on through Shizuku (`service/IslandTile.kt` can only turn it off), only if an app refuses to run; the next alarm (`AlarmManager.nextAlarmClock`) as a lock-screen or Dashboard reading; Spotify's like through `PlaybackState.customActions`, once the Media tab has a gesture free. Sonnet.

## Phase V — Compose braindump (2026-11-25)

Folded from `BUBBLE/Improvements.md` in the VADOS Gallery vault. All of it lands on the `compose` branch, not on the WebView build; the screenshots it cites sit at the vault root under the names given. Parity first: subtle animations stay as the WebView build has them, the big ones (Media opening, the mod handovers) are the ones being redone.

- [ ] **V1. One typewriter.** Built, unverified on the phone. Only Media expanded and the lock Now bubble had a caret, in the WebView build; the Compose `TypedText` had none anywhere, and the dark alert typed through a loop of its own. Every typed text — the Notifications menu, the player, the Now bubble, the Dashboard date, the dark alert — now draws through `TypedRun` in `bubble/Type.kt` with one caret: the spec is V/AS `components/09-typewriter.md` §10 (there is no "symbol-typewriter" by that name), a sharp bar 0.08em wide (§3 — the 0.42em block of §10 read as a block cursor, not a `|`), blinking at 250ms, shown only while typing. Media labels (player, Now bubble) type at 60ms a character as `js/mods/media.js` did, and the player starts after `CONTENT_DROP`: at the menu's 6ms the title was finished before the face had faded in. Contracts: motion. Sonnet. !
- [ ] **V2. Volume slider knee at ~60%.** ! Built, unverified on the phone. `Dashboard.valueAt` / `positionOf` take the level's name now; volume is two straight runs meeting at `VOLUME_KNEE_POSITION` 62% of the bar = `VOLUME_KNEE_VALUE` 30%. The music stream has 15 steps, so the bottom 62% covers steps 0–4, about 12% of the bar each; the top 38% covers 5–15. Brightness and call volume keep the eased ends. Round two (0.7.27): the share was floored onto the 15 steps, so the bottom tenth of a visible fill already sat on step 0 and muted; `SystemToggles.volumeIndex` rounds up, so only an empty bar mutes. Sonnet.
- [ ] **V3. A colour per Dashboard toggle.** Built, unverified on the phone. `Palette.toggles` in `vas/Palette.kt` holds the vivid set chosen with the user (hotspot `#30D158`, plane `#FF9F0A`, mobile `#64D2FF`, gps `#FF375F`, wifi `#0A84FF`, bluetooth `#5E5CE6`, augenkomfort `#FFB340`, modus `#BF5AF2`, dim `#8E8CFF`, recording `#FF453A`, rotate `#63E6BE`, mic `#30D158`, saver `#FFD60A`, usb `#AC8E68`); `ModeButton`, `Knob` and `UsbBubble` in `bubble/DashboardView.kt` draw their on state in it instead of the set accent, the comdirect opener keeps the accent, and the battery cell's saving edge takes the saver yellow. Sonnet.
- [ ] **V4. Media closed face like the reference.** !!! Built, unverified on the phone. The tile was the glyph's height with 5 around it; it is the pill's height less `MEDIA_TILE_INSET` 3 on top, bottom and left (`mediaTileHeight`), still 1.5× as wide as tall, and the player fold lands on the same rect. Artwork as a wide tile at the left (1.5× the glyph), the visualizer kept at the right. Padding is equal on every side and the tile's radius is concentric with the pill's. A new song slides the old tile out to the left through a fade at the left edge and the new one in from the left. The hole gap is 26 (was 40) and the reserved hole 20 (was 34), so Main rests at about 89 wide with Media leading at the 28 height and 72 with any other mod (was 115 and 86). `bubble/ClosedFaces.kt`, `MainBubble.modFloor`. Contracts: state (Media closed), the punch-hole corridor. Sonnet.
- [ ] **V12. Player gestures, Dashboard corner pops, vitals rising.** !!!!!! Opening showed the wave fully played until its last frame: `Wave` drew every bar whole for any bar count but 54, so the bars counting up stayed filled; only the ratio decides now, and only the close fills it. A song that changes by itself carries the old art out to the right and the new one in from the left (`PlayerSwipe.carry`, `heldArt`); a skip by swipe keeps its own throw. Opening and closing fold the player: `foldInto` in `Panels.kt` lerps the art from the whole panel to the small tile's rect and the timeline from its band to the small wave's square (its bars counting down from 54 to 5), closing drops the text at once, and `faceTransition` keeps the player over the whole `LONG_GROW` collapse before the Media face fades in over it. The skip drag lagged and jumped: the gesture was read inside the art it translates, so the shift fed back into the finger's position; it is read before the `graphicsLayer` now. The player title and artist type with `ScrambleText` (`Type.kt`), a port of the shell's `ScrambleText.qml` and `Scramble.js` (symbols `&$~|=+-/\#*%`, 45 stagger, 260 spin, settle 0.65, one turn, four cycles); V/AS has no symbol typewriter. A pull down shows the pause or play mark it will set (`PlayPauseMark`): it slides down with the finger, ticks when armed at `PLAYER_PULL` and flashes on release. Timeline drag crashed (the grown band's bottom padding went negative in the shorter player; it is offset now), and a swipe let the panel hold run out and open the app (`MainBubble.onMove` ends the hold once a panel touch travels past `HOLD_BLOCK`). Skip drag reworked: arms at 74 (was 105), follows the finger one to one, bounces and ticks when armed while an arrow slides in from the opposite side, and on release throws art and arrow out and brings the next artwork in from the other side (`PlayerSkip` in `Panels.kt`). Built, unverified on the phone. A crash on swipe is fixed: a one-line typed text cut by `maxLines` asked for its caret on a line the layout never kept (`Type.kt`). The player closes on a tap, a swipe up and a tap anywhere beside it (`PanelShield` covers the player as it does the menu); a swipe right is next, left previous, down pause or play. On opening the Dashboard the corner clock's seconds and date pop in from scale 0 character by character (`PopText`), the settings and power glyphs each pop from their own centre (`Modifier.popIn`), and the storage and RAM rows rise from below in a fade with their lines filling from empty. `bubble/Panels.kt`, `Bubbles.kt`, `DashboardView.kt`, `Type.kt`. Contracts: window (shield region), motion. Sonnet.
- [ ] **V11. Player shorter, swallowing Clock and Status, in the set accent.** ! Clock and Status no longer move or shrink: they stay put, their characters and glyphs turn out one by one (`popAway`, `AwayText` in `Type.kt`) while the player is open and pop back in when it closes; only their touch regions are withdrawn. Built, unverified on the phone. The expanded player is 30% shorter (213, was 304) and rises into the Clock and Status row; while it is open both slide inward and shrink into it, and come back out when it closes. The visualizer, the artist line and the Now bubble's media text use the set accent instead of the app's brand colour. `MainBubble.kt` (`PLAYER_HEIGHT`), `Bubbles.kt` (`FloatingBubble`), `ClockBubble.kt`, `StatusBubble.kt`, `Models.kt`. Contracts: window (touch regions removed while eaten), motion, liquid. Sonnet.
- [ ] **V13. Main bounces on expand and close.** ! Built, unverified on the phone. Expanding a mod rode `Curves.grow` (1.12) and had almost no bounce; the Clock's `Curves.bubble` (1.7) was a little too much, so it rides `Curves.open` (1.5). Closing rode `Curves.reach` (1.24), which bounced too hard, and 1.1 too little; it rides `Curves.settle` (1.18). The player fold in `Panels.kt` follows the same two curves so the art and wave stay inside the clip. `bubble/MainBubbleView.kt`, `vas/Motion.kt`. Contracts: motion. Sonnet.
- [ ] **V14. Flashlight from Main, at thumb height.** !!!!! Built, unverified on the phone. Round two (0.7.23): `TORCH_RISE` 72%, slots 48 with 16 gap and pad (80 tall), Off 96×46 in `Palette.danger` at 0.86; each slot passed while dragging sets the level at once; Off leaves toward Main's closed centre instead of the torch's; a tap outside folds it (`isTorchFolded`, `Size.TorchIdle` / `Face.TorchIdle`: torch glyph left, step/steps right), a tap or pull down past `PULL_TRIGGER` reopens it, a sideways swipe steps a level per `TORCH_SWIPE_STEP` 36 (floor 1). The fold survives the Dashboard and clears when the torch goes off. Round six (0.7.30): the level squares start popping at 80% of the opening travel (`POP_START`), and the rail's alpha layer has `GOO_ROOM` around it so an overshooting square is only cut by the torch pill. Round five (0.7.26): Off is a 52 circle with the struck-through torch (`Glyphs.torchOff`) in `Palette.danger`, leaving the flashlight's centre `OFF_DELAY` 300 after it opens. Closing, both pills fly to `mainRect().center` over `TORCH_FLIGHT` 420, rounding off early (`ROUNDING` 2.5) and closing to one circle of `lentSide()` (0.8 of the pill's height). Main changes only when the flight lands (`syncTorch`, `isTorchFlying`, `isTorchDocked` now gates `Mod.Torch`): with no mod of its own Main is lent to the torch as a hidden circle (`isLent`) the torch grows out of and lands back into, then bounces from the circle into its pill; with a mod it keeps it and swells on contact (`land()`, `LAND_SWELL` 0.1 over 460ms). The folded level text is 0.52. Round four (0.7.25): the open flashlight is no longer a size of Main but its own liquid pill (`TorchView`, `Region.Torch`), upright at the right edge (`TORCH_WIDTH` 80, `TORCH_EDGE` 14, centred at `TORCH_RISE` 60%, slot 0 at the bottom, slid by its own pointer input); it travels out of `mainRect()` and back, so Main keeps its mods while it is open and they become satellites only once it folds into `Mod.Torch`. The Off pill (`Region.TorchOff`) stands left of it and travels as a whole box between `mainRect()` and `torchOffRect()`, its label gone in 70ms on the way out; `Size.Torch`, `Face.Torch` and the delayed Main growth are gone. Round three (0.7.24): folded, the torch is `Mod.Torch` at the head of `liveMods` so an active Media no longer hides it and every other mod becomes a satellite (`Size.TorchIdle` takes the mod row's box); open, `liveMods` is empty. Opening delays the pill's size and top by `TORCH_CLEAR` 120 so the outgoing face clears first, and `TorchFace` pops each slot from the middle outward (`POP_STAGGER` 70, 320ms on the bubble curve, turning in from -90°) after `TORCH_CLEAR + LONG_GROW`. Round one: A lit torch is Main's own `Mode.Torch` / `Size.Torch` / `Face.Torch` (`MainBubble.toClosed` lands there while `isTorchShown`); the Clock no longer owns it (`NowMod` is only Recording). The pill is the level row plus `TORCH_PAD` 14 (68 tall, was the Clock's 190), centred at `TORCH_RISE` 60% of the screen height; Main's touch pad starts a grab above it rather than at the screen's top. A press anywhere on it slides the dot to the finger and it follows until release (`slideTorch`, a tick per slot), then rounds and sets the level. `TorchFace` in `bubble/Torch.kt` draws the WebView's slots (rail at 0.24, slots filling as the dot nears) through a blur-and-threshold `RenderEffect` copied from `#switch-goo`. `TorchOffView` is a liquid pill 84×40 a gap above, rising out of Main with its own `Region.Torch` proxy; a tap sets step 0. While lit, `isLive` drops every mod and `onNotice` is ignored; with the Dashboard open the torch yields and Main is its usual self. `MainBubble.kt`, `MainBubbleView.kt`, `Torch.kt`, `ClockBubble.kt`, `Bubbles.kt`, `Dashboard.kt`, `Island.kt`, `BubbleService.kt`. Contracts: state, motion, window, liquid. Opus.
- [ ] **V15. Player artwork sinks with the play/pause pull.** Built, unverified on the phone. A pull down on the expanded player moved only the mark; the artwork now sinks with it (`PlayerSwipe.sink`, rubber-banded to `ART_SINK` 20) and springs back up once the pull lands (damping 0.4, stiffness 420), or eases back if it does not. `Panels.kt`. Contracts: motion. Opus.
- [ ] **V16. Notification Center without its heading, count beside the trash.** Built, unverified on the phone. The NOTIFICATIONS label and the count above the list are gone and the rows start at the top (`notificationsHead` removed from `fitNotifications`); the count stands in a 34 circle of its own 6 right of the trash, dropping and growing with it. `NotificationsFace.kt`, `Bubbles.kt` (`ClearButton`), `MainBubble.kt`. Contracts: liquid, motion. Opus.
- [ ] **V17. Media mod entrance and a wave that settles on pause.** ! Built, unverified on the phone. When the Media face appears the artwork tile slides in from outside the pill's left edge (`entry`, `MORPH` on `Curves.sweep`) and the equalizer pops in on a bouncy spring, its bars rising from dots (`isRising`). Pausing fades the wave's motion over about half a second (`energy[2]`) instead of freezing it. Round two (0.7.29): the tile stands 5 further in from the left edge (`MEDIA_TILE_LEAD`). `ClosedFaces.kt` (`MediaFace`, `Wave`). Contracts: motion. Opus.
- [ ] **V18. Outside taps close on touch, not on release.** Built, unverified on the phone. The shield over an open Notification Center or player calls `onOutsideTap()` on the first down and swallows the rest of the gesture. `Bubbles.kt` (shield). Contracts: window, touch. Opus.
- [ ] **V19. Landscape Dashboard.** ! Round two (0.7.34): battery 200 wide and 62 tall at the top-left with the weather under it, the transfer strip beside it at the top, the knob row lifted 40 with faded ends instead of a cut, the mode grid moved left of the levels by 70, spread 18 and grown 1.15. Portrait in the same round: corner bubbles 34 tall (status 82 wide, clock unscaled, icons 22), weather below the vitals and battery, grid grown 1.1, knob row lowered (lift share 0.55). Built, unverified on the phone. The Dashboard launcher shows the stage in landscape (`showLandscapeStage`) and the stage is let go once the close has played (`Island.onDashboardLeft`); only the Dashboard, the scrim, the liquid and the corner bubbles are composed in landscape, and only the Dashboard, Clock and Status proxies take touches (`LANDSCAPE_REGIONS`). `PanelGeometry.isWide` lays the panel out as pill.css did: stats 260 wide top-left without the vitals, knob row along the foot up to a vertical divider, system section at the right end fitted to the height (`systemFit`). Not ported: the bottom-right corner double tap, the Now bubble in the landscape panel. `BubbleService.kt`, `Stage.kt`, `Dashboard.kt`, `DashboardView.kt`. Contracts: window, touch, stage. Opus.
- [ ] **V23. Punch hole, call slider, side pills toggle, Alert growth.** Built, unverified on the phone. GPS shares the plane's colour; Main with no mod shrinks to a punch-hole circle while the Dashboard is open; a held level during a call grows to the full column and centres like a lone one, its drag read against the column so the fill stays under the finger (0.7.43); the clock places its time for the corner's seconds and date from the start of the grow, the big seconds pop in, then the date; the notifications menu no longer sends Clock and Status away (0.7.44); for testing, the Alert's glass reaches the screen's top and side edges while its content stays where it was, and the messaging bubble with its launcher entry is removed (0.7.45); the clock's layout crashed while the date was hidden, fixed (0.7.46); the Alert's glass overhangs the top and sides by 40 dp so its border stays off-screen (0.7.47); opening the notifications menu over a live mod keeps a wobbling pill with the mod's face where it stood and the menu grows out of it (`StayPill`), and the menu's scroll drifts after release, also when released over a row (0.7.48); a tap inside the menu that no row takes no longer closes it (0.7.49); the clock date takes no room and the time eases up instead of jumping; a 'Clock and status pills' setting drops their glass and inks their content black or white off a once-a-second screenshot of the bar (`canTakeScreenshot`); any opened Main sends Clock and Status away, faster (90 ms, 8 ms stagger); Alert and Image grow from the bar like a mod instead of from below it. `Palette.kt`, `MainBubble.kt`, `DashboardView.kt`, `Bubbles.kt`, `Type.kt`, `Island.kt`, `Appearance.kt`, `Preferences.kt`, `BubbleService.kt`, `panel.html`, `bubble_service.xml`. Contracts: motion, window. Opus. 0.7.50: the Dashboard's battery and stats pills fade in from a 16 dp drop over 480 ms instead of being thrown in from past the screen top (`PopKind.Top`, `DashboardView.kt`). 0.7.51/0.7.52: the timer reads the chronometer's exact end before the minute-rounded summary (`TimerWatch.kt`); the stay pill's face stays composed while a mod is live so its icons do not replay on the menu opening; a disabled side pill body stays off in the Dashboard; a black or white gradient scrim fades down from the bar while the side pill bodies are off (`Stage.kt`); the Alert is back to its own size, grown by 2% (`ALERT_GROWTH`). 0.7.53: with the side pill bodies off the clock and status text and icons grow 15% (`BARE_GROW`), the status reading follows the bar ink, and glyphs snap to whole pixels (`Glyph.kt`).; connector and toggle spins carried into the Dashboard exit, icon swap dips to 70% instead of vanishing, a size slider for clock and status without pills, larger bare battery (0.7.54); bar scrim always black at 60% with white side-pill ink, Bluetooth charge read from the device on connect (0.7.55); bar screenshot sampling and canTakeScreenshot removed (0.7.56); thinner Bluetooth charge ring with a larger glyph (0.7.57); Bluetooth charge ring shrunk to 84% (0.7.58); Dashboard Bluetooth shows a charge ring around its icon instead of the number (0.7.59); Bluetooth rings back to full size with thinner lines, 1dp in the status pill and 1.2dp in the Dashboard (0.7.60); Dashboard Bluetooth charge ring moved inside the pill, under the ring text (0.7.61); closed Media artwork round and unfaded (0.7.62); Dashboard connectors and sliders raised 12dp so the room above and below them is balanced (0.7.63); system section raise cut to 4dp so it sits centred between the weather and the Now pill (0.7.64); the compact Now pill in the Dashboard sits centred between the sliders and the toggles (0.7.65); Now pill flights follow the rest and Main boxes while flying, the panel pill eases between rests, expanding no longer recomposes every frame, and its labels symbol-type (0.7.66); the Dashboard Now rest is taken from the settled layout so the pill no longer chases the room-making animation (0.7.67); battery and stats pills slide in from past the screen top over 620ms starting at 88% scale (0.7.68); battery and stats pills enter over 480ms from 70% scale (0.7.69); Now pill tappable as soon as it lands; connectors and sliders raised by 5% of the screen height; the expanded Now pill centres between the sliders and the toggles instead of pushing the toggles off-screen (0.7.70); Main stays hidden while the Now pill flies home from the Dashboard, so the drop becomes Main instead of meeting a second pill (0.7.71); Now pill swipes flash the player's skip arrow or play-pause mark over a dark scrim inside the pill (0.7.72); Now pill homes with less overshoot, caught media face stands in place and only its wave pops, closing Notifications keeps the media face still, Notifications burst faster and stronger (0.7.73); Swapping a satellite into Main carries its glyph over and pops the right-hand elements in, satellites 20% smaller with no border colour (0.7.74); Closing Notifications with a live mod keeps the stay pill as Main until the menu is home, no redraw (0.7.75); Fixed 0.7.73-0.7.75 doing nothing: the unseen stay-pill face took the caught, still and swap entrances before Main's face; caught wave no longer regrows after Notifications (0.7.76)
- [ ] **V24. Download and upload as Main's transfer mod.** Built, unverified on the phone (0.7.81). `Mod.Transfer` leads Main while a file is in flight: arrow drops in (upload: rises), pulses, white ring fills counter-clockwise from 12 in `Palette.download`/`Palette.upload`, check and sparkle on done, arrow exits, mod leaves. A leading mod yields first (readings pop out, glyph slides, shot out as a satellite) and merges back after; failed or cancelled merges back without the check. Detection widened (indeterminate, `CATEGORY_PROGRESS`, transfer apps, EN/DE words) and the end is published once as done/failed. Status bubble transfer mark removed. Debug stages: Download, Upload, Download over media, Upload over timer, Download cancelled. `NowWatch.kt`, `IslandNotificationListener.kt`, `Models.kt`, `MainBubble.kt`, `MainBubbleView.kt`, `ClosedFaces.kt`, `TransferFace.kt`, `Torch.kt`, `Glyphs.kt`, `StatusBubble.kt`, `DashboardView.kt`, `vas/Palette.kt`, `DebugStage.kt`, `panel.html`. Contracts: state, motion, liquid, mirrored constants (`TRANSFER_*` states). Opus.
- [ ] **V22. Dashboard, status, clock and notifications polish.** Built, unverified on the phone. Stats row 8 higher; during a call the two volume bars each grow 20% (call upward, media downward); the charge outline is stroked inset on its own squircle; status glyphs larger with tighter padding; Bluetooth charge is a colour-coded ring round its glyph; status battery reading is two-tone over the fill with a bolt while charging; clock seconds larger and closer; clock widths measured up front so the corner grow no longer retargets; system notifications stand at the screen's foot with colour-coded rows; the menu scrolls from anywhere with a fling, rows cap at 20% of the screen, a tap expands a row with its own actions plus Open and Dismiss. `DashboardView.kt`, `Bubbles.kt`, `StatusBubble.kt`, `NotificationsFace.kt`, `MainBubble.kt`, `Models.kt`, `IslandNotificationListener.kt`. Contracts: motion, window (system pill region). Opus.
- [ ] **V21!. Now pill in the Dashboard.** Built, unverified on the phone. 0.8.41: every sling out of Main draws its arc's depth (`ARC_BEND_RANGE`) and peak (`ARC_PEAK_RANGE`) at random, and the catch bumps Main over 300 ms with a 6 % spread and 3.6 % squash (`bumpStretch`) instead of a loose 420 ms wobble. Expanding keeps the pill's top and pushes the knob row down by the growth (`knobPush`); compact corners are a stadium like idle Main and expanded corners 26 like the grown panels; the arrival sling runs 1.6 times slower; the leave overshoots 0.4 as far and is held on screen; the artwork during the ball phase stays a circle the ball's size and is gone by 60% of the unfold. Opening lag traced to the main thread (frame stats: 17% janky, 99th percentile 89 ms, GPU 6 ms): every open composed the whole panel from nothing; it now stays composed and hidden after the first open (0.7.39). `NowBubble.kt`, `NowView.kt`, `DashboardView.kt`. Contracts: liquid, motion. Opus.
- [ ] **V20. System notifications in their own pill.** ! Round three (0.7.36): each row's background fades in (`BACKING_FADE` 320) `BACKING_AFTER` 260 after the row has arrived. Round two (0.7.35): rows start at 70% of the menu's grow (`ROW_ENTER_SHARE` read off `Curves.open` over `LONG_GROW`), and the system pill is 64 tall for one row (row 44, pad 10) so its 26 corners read like the menu's instead of a full stadium. Built, unverified on the phone. The shade read now also returns system-package and ongoing notifications (wireless debugging, device security) marked `isSystem`; the menu lists only real ones, newest first, and the system ones sit in `SystemPill` under the menu, above the clear button, each row opening its notification (`Region.System`). Rows' icons pop in with a -26 degree turn, and ages are always minutes. `IslandNotificationListener.kt`, `Models.kt`, `MainBubble.kt`, `Bubbles.kt`, `NotificationsFace.kt`. Contracts: touch, liquid. Opus.
- [ ] **V5. Settings colour picker to V/AS.** Rework the colour selection the way VADOS SHELL and VADOS NOTES do it. The panel is still `panel.html` (ledger item 7 in `compose-rebuild.md`), so this either waits for the panel port or is written in Compose as part of it — decide with the user. Opus.
- [ ] **V6. Main and Now become one entity.** So the handovers between them (the sling, the catch, the melt home) cannot go wrong, because nothing travels between two bubbles. Replaces the `isStolen` / `CATCH_ENTERED` split in `NowBubble.kt`, `Sling.kt`, `MainBubble.kt`. Design call first: what the lock-screen and Dashboard positions become when there is one bubble. Contracts: state (Now's own mods, `LOCK_STEALS`), motion, window. Opus.
- [ ] **V7. Satellites replaced by a paged pill.** From the five screenshots (`…132213…crop 2`, `…132217…crop 2`, `…132219…crop 2`, `…132221…crop 3`, `…132220…crop`): Main shows one activity; the next one peeks as a thin arc at the far edge, the previous as dots at the near edge. A sideways swipe slides the current icon out, the pill pinches into two (a dot left, the incoming segment right), and the next activity (Facebook in the frames) settles in with the arc now on the other side. Removes satellites and the hidden dot from the inventory. Contracts: state (Satellite and Hidden rows in `states.md` and the inventory above), motion (the split is liquid), window (the proxy follows the one pill). Opus, after V6.
- [ ] **V8. Bubbles joined to the screen edges.** Clock and Status connected to the screen's edges instead of floating. Design call; may fold into V9. Opus.
- [ ] **V9. Curves, fonts and icons fitted to the S25's screen bounds.** Corner radii matched to the display's own rounded corners and cutout. Marked "for later" in the braindump. Opus.
- [ ] **V10. Emulator verification on Windows.** The braindump asks for every ported feature to be run on a Windows emulator and checked for faulty animations, glitches, crashes and bugs. An `s25` AVD already exists (`~/.android/avd/s25.avd`, SDK under `dependencies/android-sdk`). An emulator has no accessibility overlay above a Samsung status bar, no punch hole and no One UI blur, so it can catch crashes and layout but not the liquid or the blur; the phone stays the check for those.

## Phase W — phone feedback (2026-11-29)

Reported from the phone on 0.8.0, traced to the code before being written down. Several reports
share one cause and are one item here; each item names which reports it absorbs. Sessions run in
order: bugs, then behaviour, then visual polish. **⚑** marks an item that needs a design decision
from the user before work starts; the questions are at the end of this phase.

### W·1 — bugs: Main's circle, the battery, the Clock (one session)

- [ ] **W1. Main's punch-hole circle: fixed at Y 6, always ringing the cutout, never over a live
      mod.** Absorbs three reports: the circle's Y follows the settings, its border vanishes under
      some settings, and Main shrinks to a circle while a mod (media) runs. **Cause:** one frame,
      `MainBubble.punchFrame()` (and its copy in `frame()` for a lent `Size.Idle`), takes its side
      from `appearance.compactHeight * TORCH_LANDING` (0.8) and its top from `appearance.grab`, so
      a height under 25 makes a circle narrower than the 20dp cutout (`HOLE_WIDTH`) and the border
      sits under the hole; and `target()` returns `punchFrame()` for `Size.Notifications` without
      the `liveMods.isEmpty()` test `isPunched` already applies to the Dashboard. Fix: one circle
      frame with a fixed top of 6 and a side that always clears `HOLE_WIDTH` plus the border,
      shared by `punchFrame` and the lent Idle; a live mod keeps its pill while the menu is open.
      This reverses the recorded choice in the comment above `target()` ("Main always shrinks to
      the punch hole") — update that and `decisions.md`. W7 (Alert) reuses this frame, and W8 must leave it untouched by the settings.
      `MainBubble.kt` (`punchFrame`, `frame`, `target`, `lentSide`), `MainBubbleView.kt`
      (`isPunch`, `faceShown`). Contracts: state, motion, window (the Main touch pad is derived
      from `target()`), blur. Opus.
- [ ] **W2. Charging stops showing at full charge.** **Cause:** `BatteryWatch.read` sets
      `isPlugged` from `EXTRA_PLUGGED` alone, so a phone at 100% on the cable still reads as
      charging everywhere `Charge.isPlugged` is read: the status battery's bolt and green
      (`Bubbles.kt` `MiniBattery`, `StatusBubble.chargeColour`), the Dashboard battery's border,
      bolt and charge bubbles (`DashboardView.kt` `BatteryBubble`), the time-to-full. Fixed at
      the source: charging is plugged *and* `EXTRA_STATUS` not `BATTERY_STATUS_FULL`, so every
      reader follows. `BatteryWatch.kt`. Contracts: state. Sonnet.
- [ ] **W3. ⚑ The Clock does not move when the Dashboard opens.** **Cause:**
      `ClockBubble.target()` returns a `Dashboard.CORNER_*` frame while `isCornered`
      (`CORNER_INSET` 10 top and left, `CORNER_TALL` 34, `CORNER_RADIUS` 15) instead of its
      resting frame (`appearance.grab`, `compactHeight`, `CLOCK_LEFT`), so it shifts down and
      right and grows. `StatusBubble.target()` corners the same way. Fix: the Clock keeps its
      resting frame; only its content changes (the seconds, `Bubbles.kt` clock face).
      `ClockBubble.kt`, `Dashboard.kt` (corner constants), `DashboardView.kt` (anything laid out
      against the cornered Clock). Contracts: state, motion, window (the Clock's region).
      Decision: Status too, or the Clock alone? Sonnet.

### W·2 — bug: system notifications listed twice (one session)

- [ ] **W4. One row per system notification; the timer counts down.** Absorbs: charging listed
      once on its own and once as Samsung's "More notifications", and a running timer listed
      twice. **Cause, probable:** `IslandNotificationListener.shade()` admits
      `belongsInList(it) || isSystemEntry(it)`, and `isSystemEntry` has none of the group
      handling `belongsInList` has — a summary (`FLAG_GROUP_SUMMARY`) whose children are also
      active is listed beside them, which is exactly a group posted by `android`/SystemUI or an
      ongoing clock-app group. Confirm first by logging each `shade()` entry's key, `groupKey`
      and flags on the phone. Fix in `isSystemEntry` (drop a summary with children), then any
      remaining duplicate by `groupKey`. The timer row is drawn from the generic `describe()`,
      which carries no end time; route a timer through `TimerWatch.describe` (its `endsAt`) and
      draw the remaining time ticking in the system pill (`Bubbles.kt` system rows).
      `IslandNotificationListener.kt`, `TimerWatch.kt`, `Bubbles.kt`, `Models.kt` (`Notice`).
      Contracts: state. Sonnet.

### W·3 — behaviour: Notifications menu gestures (one session)

- [ ] **W5. ⚑ Row and group gestures: tap opens, swipe down shows actions, groups follow the
      finger.** Absorbs five reports: the group pull lags then jumps; tap opens a notification at
      once; swipe down reveals its quick actions; tap on a group expands it; remove the
      swipe-right pull-down; swipes only trigger past a threshold near the row's vertical centre.
      **Cause:** one touch is read twice — `NotificationsFace.kt` `NotificationRow`'s
      `pointerInput` (tap → `bubble.toggleGroup` expand, hold → `openGroup`, across →
      trash, any vertical move past `SWIPE_SLOP` 10 → scroll) and `MainBubble.onMove`'s
      `ScrollMode` (Across / Pull / Along past `SCROLL_SLOP` 8) — so the two decide on different
      slops and neither knows where in the row the finger is. The pull is not live because
      `clusterPull` is a single 0–1 share of a fixed `CLUSTER_PULL_SPAN` 150, staggered per row
      (`unfolded()`, `PULL_STAGGER` 0.15 capped at 0.5) and never tied to the rows' real heights,
      so rows lag the finger, then `settleClusterPull` animates the rest on `CLUSTER_SETTLE`
      while `hidden` changes under the row and the stack edges (`stackOut`) reset — the jump.
      Fix: one gesture decider per row; the pull moves each hidden row by the finger's distance
      against the summed row heights, both directions, settling from the velocity; tap = open
      (`openGroup`) for a single row and expand for a group; swipe down on a row = actions
      (replaces tap-to-expand, `expandedGroup`); the axis is decided only once the finger
      passes a band around the row's vertical centre. `NotificationsFace.kt` (`NotificationRow`),
      `MainBubble.kt` (`onMove` Notifications branch, `beginClusterPull`, `settleClusterPull`,
      `toggleGroup`, `openGroup`, `pressCluster`). Contracts: state, motion, window (touch). Opus.
- [ ] **W6. "Open link" in a notification's expanded actions.** **Cause:** nothing reads links;
      `IslandNotificationListener.describe()` sends title, text and lines only. Find the first
      URL in the title, text, big text and messages (`Patterns.WEB_URL`), send it as `link`, and
      add an "Open link" pill beside the actions (`NotificationsFace.kt`, the `isExpanded`
      `PillButton` row) that opens it with `ACTION_VIEW` and closes the menu.
      `IslandNotificationListener.kt`, `Models.kt` (`Notice`), `NotificationsFace.kt`,
      `MainBubble.kt` (an `openLink` beside `groupAction`). Contracts: state. After W5, since
      W5 moves where the actions appear. Sonnet.
- [ ] **W7. System notices centred and lower; the Now pill under the menu.** Asked 2026-12-16. Built in 0.45.1 (first written in 0.40.1 against the old notice rows beside the clear button, and redone on the icon row when it was merged), unverified on the phone. The icon row is as wide as its icons and stands centred; it drops to `SYSTEM_ICON_FOOT` (14) above the screen's foot while `nowMenuBottom` keeps the pill where it stood, so the icons never push it. A tap on the Now pill while the menu is open plays no haptic. `nowTop()` reads the pill's drawn top (`NowBubble.standingTop`), so the menu follows it frame by frame. Closing a notice face lurched the pill sideways: a swap's centred fold read the rest size it was heading to, and now reads the drawn box. `MainBubble.kt`, `Bubbles.kt`, `NowBubble.kt`, `NowView.kt`. Contracts: motion, window (`Region.System`). Opus.

### W·4 — behaviour: the Alert enters like the menu (one session)

- [ ] **W7. System notices centred and lower; the Now pill under the menu.** Asked 2026-12-16. Built in 0.45.1 (first written in 0.40.1 against the old notice rows beside the clear button, and redone on the icon row when it was merged), unverified on the phone. The icon row is as wide as its icons and stands centred; it drops to `SYSTEM_ICON_FOOT` (14) above the screen's foot while `nowMenuBottom` keeps the pill where it stood, so the icons never push it. A tap on the Now pill while the menu is open plays no haptic. `nowTop()` reads the pill's drawn top (`NowBubble.standingTop`), so the menu follows it frame by frame. Closing a notice face lurched the pill sideways: a swap's centred fold read the rest size it was heading to, and now reads the drawn box. `MainBubble.kt`, `Bubbles.kt`, `NowBubble.kt`, `NowView.kt`. Contracts: motion, window (`Region.System`). Opus.
      Alert *is* Main: `MainBubble.onNotice` sets `size = Size.Alert` and `frame()` grows Main's
      own glass to `ALERT_WIDTH * ALERT_GROWTH` at `grab`. The ask: Main plays the menu's purge
      (its sweep to a bare dot, `MainBubbleView.kt` `isPunch`/`faceShown`), the Alert is a card
      at the very top just under the status bar, dropping out of Main as the menu's cards do
      (`NotificationsFace.kt` drop `Blob`), and Main stays a circle (W1's frame) unless a mod is
      live. That moves the Alert out of Main's frame into a card of its own: `MainBubble.kt`
      (`onNotice`, `frame` `Size.Alert`/`Size.Image`, `alertBand`, `onAlertDown/Move/Up`,
      `dismissAlert`), `MainBubbleView.kt`, `Bubbles.kt` (where the Alert face is drawn),
      `Island.kt` (`showDarkAlert` stays centred). Contracts: state, motion, window (the Alert
      band and touch pad), blur. After W1. Opus.

### W·5 — behaviour: settings split, lock-screen media swipes (one session)

- [ ] **W8. ⚑ Settings: Y, width and height per bubble — Main, and Status/Clock — and no X.**
      **Cause:** one set of keys drives every bubble: `Preferences.WIDTH`, `HEIGHT`,
      `VERTICAL_OFFSET` → `Appearance.compactWidth`, `compactHeight`, `grab`, read by
      `MainBubble.frame`, `ClockBubble.target` and `StatusBubble.target` alike, and
      `HORIZONTAL_OFFSET` moves the whole canvas window (`BubbleService.horizontalOffset`,
      three `canvasParams.x` writes). Split into Main and side keys with their own
      `Appearance` fields, delete `HORIZONTAL_OFFSET` and `horizontalOffset()`, and replace the
      four `Axis` sliders in `panel.html` (`horizontalOffsetDp`…`heightDp`) with two groups.
      Status and Clock size their width to their content today (`contentWidth + 9.6`,
      `timeWidth`), so their width setting needs a meaning. `Preferences.kt`, `Appearance.kt`,
      `BubbleService.kt`, `ClockBubble.kt`, `StatusBubble.kt`, `MainBubble.kt`,
      `assets/panel.html`. Contracts: window (canvas x), mirrored constant (panel keys ↔
      `Preferences`), state. Sonnet.
- [ ] **W9. Lock Now media swipes animate like the expanded player.** **Cause:** the live
      swipe — art following the finger, `SkipArrow`, `PlayPauseMark`, art sinking with the pull
      — is `PlayerSwipe`, private to `Panels.kt`; the lock Now bubble reads the same gestures in
      `NowBubble.swipe` only on release, firing the control and a `flashMark`. Lift
      `PlayerSwipe` and its marks out of `Panels.kt` and drive them from the lock Now bubble's
      touch stream (`NowView.kt`), keeping `NowBubble.swipe`'s outcomes. `Panels.kt`,
      `NowBubble.kt`, `NowView.kt`. Contracts: motion. Opus.

### W·6 — visual polish: Dashboard, status bar, notification header (one session)

- [ ] **W10. ⚑ Dashboard colours: connection toggles and their ring in the inverse accent;
      white borders on the bottom knobs.** `DashboardView.kt` `ModeButton`: the glyph is
      `appearance.accent` when on and the text ring (`Ring`) is `Palette.toggles[name]`. `Knob`:
      a 2dp ring in `Palette.toggles[name]` over a 1dp `Palette.border` — the ring becomes white.
      `DashboardView.kt`. Contracts: none beyond the look. Sonnet.
- [ ] **W11. Status icons: off-white ink and the Wi-Fi glyph optically centred.** Every status
      ink is pure `Color.White`: `Bubbles.kt` `StatusSlotContent` (`ink`), `StatusSlotView`
      (the reading), `MiniBattery` (outline and cap), `StatusSlot.Mark`'s default tint in
      `StatusBubble.kt` — to one soft off-white (`Palette.textBright` #F0F0F0 unless the user
      picks another). The Wi-Fi glyphs (`Glyphs.wifi`, `wifiGood`, `wifiFair`, `wifiWeak`,
      `wifiAlert`, `wifiOff`) draw in about y 5–21 of their 24 box, so they sit low; lift them
      a few px in the glyph's own box, which also moves the Dashboard's wifi toggle
      (`modeGlyph`), so check it there. `Bubbles.kt`, `StatusBubble.kt`, `Glyphs.kt`.
      Contracts: none beyond the look. Sonnet.
- [ ] **W12. ⚑ Notification header: app name 90%, time 10%.** `NotificationsFace.kt`
      `NotificationRow` header row: `RevealLabel` (already a `FadingLine`, fading not
      ellipsised) at `weight(1f, fill = false)`, then the count chip, a spacer, the `+hidden`
      chip and `agoText`. Becomes the name at 90% with its fade over its last 5%, and the age
      right-aligned in the last 10%. The count and `+N` chips have no place in that split.
      `NotificationsFace.kt`, `Type.kt` (`FadingLine` fade length). Contracts: none beyond the
      look. Sonnet.

### Open questions for Phase W

1. **W5 — "tap again to close should not work"**: does tapping an open group leave it open (no
   close by tap at all), or is closing by tap currently broken and should work?
2. **W7 — the Alert's circle**: is it the same Y 6 circle as W1, or a different retract?
3. **W5 — "remove the swipe-right pull-down"**: which gesture is it? Today a sideways swipe on a
   row arms the trash on either side, and a vertical drag on a folded group pulls it open.
4. **W5 — swipe down on a folded group**: actions or the pull that unfolds it? Both are a
   downward drag.
5. **W3 — Status**: does Status keep its Dashboard corner, or stay put like the Clock?
6. **W8 — Status/Clock width**: a fixed width, or a minimum their content can grow past?
7. **W10 — "inverse of the accent"**: the accent's complement (RGB inverted), or the two
   colours swapped (glyph in the toggle's own colour, ring in the accent)?
8. **W12 — the count and +N chips**: dropped, or moved (into the 10%, or beside the icon)?

## Phase L — the lock cover (2026-11-30)

Our own lock screen over Samsung's keyguard: it takes every touch, the fingerprint unlocks, and an
invisible bottom-left button drops it for any other way in. The design is
[`lock-cover.md`](lock-cover.md); read it before any item. Items run in order — each needs the one
before it on the phone.

- [ ] **L1. The cover: the lock wallpaper over the keyguard, nothing on it yet.** Built with L2 in
      0.8.25; 0.8.26 cut the touch around the sensor after the fingerprint was found acquiring and
      never authenticating under it. Unverified. Read
      `FLAG_LOCK` (fallback `FLAG_SYSTEM`), allow `MANAGE_EXTERNAL_STORAGE` in `grant.ps1`, crop,
      measure and name `KEYGUARD_SCRIM`, re-read on wallpaper change and screen-on. Laid when the
      keyguard locks (screen still off), gone instantly when it goes. Its full-screen touch proxy
      swallows everything. **First check: the fingerprint still unlocks under it**; if not, cut a
      hole over the sensor. Verified by One UI's clock never flashing on wake, the cover matching
      the wallpaper, no swipe or shade pull reaching the keyguard. `BubbleService.kt`, `Stage.kt`,
      `Island.kt`, `grant.ps1`. Contracts: window (one new, full-screen, lock only), state. Opus.
- [ ] **L2. The escape.** Built with L1 in 0.8.25; 0.8.26 stops the cover coming back under the bouncer. Unverified. An invisible `ESCAPE_SIDE` button bottom-left drops the cover and its
      touch window until screen-off or unlock, leaving Samsung's lock screen usable.
      `Stage.kt`, `BubbleService.kt`. Contracts: state, window. Sonnet.
- [ ] **L3!!!!!. Clock, date and weather on the cover.** Built in 0.8.26; 0.8.41 staggers a carry right to left, 50 ms a figure; 0.8.29 puts the date line at the very top under the punch hole and the clock top-left with stacked seconds and a slide-and-fade tick; 0.8.30 stacks hours over minutes with the seconds between them on the right; 0.8.31 sets it in Turnaround; 0.8.32 raises it, gives every figure the same cell and rolls changes through a blur. Unverified. Untouchable, no proxies. `Stage.kt`, a new
      `bubble/LockCover.kt`. Contracts: state. Sonnet.
- [ ] **L4!!!!!!!!!!!. The notifications on the cover: the menu's list with the menu's gestures.** Built in 0.8.26; 0.8.41 lets the visible cards rise 18 dp and fade in on a stagger on wake instead of dropping out of Main, and stops a stale clear-button proxy blocking the bottom right corner after a screen-off; 0.8.38 restores the edge pull, lightens the fade blur, lengthens the bottom fade without slicing cards and drops only the visible cards on wake; 0.8.37 gives the cards the pills' fill, drops them out of Main on wake, homes them on unlock and resets everything at once on screen off so each wake enters fresh; 0.8.36 slows the scroll, snaps it to card edges, lets a drag anywhere on the cards scroll and lengthens a long card's fade; 0.8.35 fits the scroll viewport below the clock so a short list still scrolls, and fades long cards at the cap instead of slicing them; 0.8.34 drops the end snap, which threw every scroll back to the bottom, for the free fling; 0.8.33 ends the fade at the clock's bottom, softens the blur, drops the lower fold, snaps the scroll to its ends and opens actions from either edge; 0.8.32 masks the fade over the whole list so swiped or pulled cards are not cut, fades sooner and blurs with distance; 0.8.30 gives them a light frost and a bottom fade past the floor; 0.8.29 floors them
      just over the sensor, lets them reach the top of the screen behind the clock fading as they rise, moves the Now pill
      to its Dashboard height, drops the right-edge pull and decodes the wallpaper whole; 0.8.28 makes them
      standalone (no frost, no punch hole, no clear button or system notices, rising in place instead of dropping out
      of Main) and stacks them up from the Now pill, which now wears the Dashboard's small and bigger pill with its
      tabs and moves the cards when it opens. Unverified. Needs W5.
      Touch through the cover's own proxy (no `NOTES_PROXIES`), `keepAwake` on touch. Closes compose-rebuild parity
      item 3's notification part. `NotificationsFace.kt`, `LockCover.kt`, `BubbleService.kt`.
      Contracts: state, window (touch), blur. Opus.
- [ ] **L5. The enter.** Built in 0.8.26, unverified. On screen-on: clock rises out of a blur, date line follows, notifications
      slung down out of Main. Reset to hidden on screen-off. Contracts: motion, liquid. Opus.
- [ ] **L6. The exit.** Built in 0.8.26, unverified. On the keyguard going: notifications fly up into Main and merge, the cover
      fades with the unlock. Clock, date and weather per the open question. Contracts: motion,
      liquid, window. Opus.
- [ ] **L7!. Swipe up to unlock.** Built in 0.8.28; 0.8.41 lowers `THRESHOLD` to 100 dp; the armed kick is unchanged. Unverified. An upward swipe off the cards lifts the clock, date,
      cards and Now pill by its distance (each at its own share), shrinking and fading them; past `THRESHOLD` they
      snap with a bounce and a haptic, and letting go there stands the cover aside and asks the keyguard to dismiss
      (`UnlockActivity`): a trusted keyguard unlocks, a secure one shows Samsung's PIN or pattern.
      `bubble/LockSwipe.kt`, `Stage.kt`, `LockFace.kt`, `NowView.kt`, `NotificationsFace.kt`, `BubbleService.kt`.
      Contracts: motion, state, window (activity over the keyguard). Opus.
- [ ] **L8!!. Tap a lock card to open it after the unlock.** Built in 0.8.39; 0.8.40 holds the card at the bottom and shrinks the pill; 0.11.7 stands it under the clock's spread line, grows its icon, blurs the wallpaper, keeps the Now pill and makes the unlock pill a circle. Unverified. A tap on a cover
      card focuses it (`LockFocus`): it rises under the clock, whose figures spread into one line, the other cards
      fade out, and a circle pops in at the fingerprint sensor (`UnlockPill`). The notification opens on
      `ACTION_USER_PRESENT`; a second tap on the card revokes it. With extended unlock (`!isDeviceLocked`) the
      sensor's square is taken by a fifth cover window, and holding the pill 0.2 s stands the cover aside and
      dispatches a swipe up on the keyguard (`swipeUnlock`, falling back to `UnlockActivity`).
      `bubble/LockFocus.kt`, `NotificationsFace.kt`, `LockFace.kt`, `NowView.kt`, `MainBubble.kt`,
      `LockCover.kt`, `BubbleService.kt`. Contracts: motion, state, window (the sensor hole). Opus.

Open questions are at the end of `lock-cover.md`.

### L·x — Dashboard connections scroll in a loop (2026-11-30)

- [ ] **Connections: taller, scrolling, looping, set from Settings.** Built, unverified on the
      phone. `DashboardView.kt` `Connections` (window `GRID_TALL + GRID_RISE`, `CONNECTION_FADE`
      edges, rows composed only while in view, `Dashboard.connectionShift` + `glideConnections`),
      `pop()` lets a row born after the open stand in place; `Dashboard.CONNECTIONS` adds `nfc`
      (`svc nfc`, read from `NfcAdapter`), `usb` and `quickshare` (global
      `mcf_quick_share_visibility`, restored from `QUICK_SHARE_BEFORE_OFF`). Order and visibility
      are the String preference `connections`, mirrored by `CONNECTIONS` in `panel.html`'s
      Connections grid (tap hides, drag moves). Contracts: mirrored constant (the three lists),
      the push-to-close gesture (`isConnectionTouch`). Model: Opus.

### L·p — Lock-screen notifications as pills (2026-12-09)

- [ ] **L·p1. Notification pills mode.** Asked 2026-12-09: a toggle that shows lock notifications in the Now pill's shape — icon left, sender right with a smaller content preview under it, ~20 % larger than the small Now pill, the app's colour along the bottom like the Now pill's edge wave; a tap expands one like the Now pill and pushes the others aside, the expanded pill has the whole content, a swipe down on it shows actions. *Built in 0.19.0, unverified on the phone.* `bubble/LockPills.kt` (new), `Stage.kt`, `LockSwipe.kt` (`lockPillBounds` never starts the unlock), `LockFace.kt` (the card menu is not opened in this mode), `Appearance.kt`, `Preferences.kt` (`lockPills`), `panel.html`. Contracts: mirrored constant (`PILL_WIDTH`/`PILL_HEIGHT` are `NowBubble.COMPACT_*` × 1.2), blur (each pill lends its box to a pane through `Island.glass`), motion (grow on `NowBubble.GROW` / `Curves.grow`). Opus.

## Phase H — the launcher (2026-12-02)

VADOS Home: a home screen, app drawer and pull-down search in the V/AS look, in the same APK as the
bubble. The design is [`launcher.md`](launcher.md); read it before any item. Set as the default home
app by hand on the phone before walking any of these.

- [ ] **H1. Home pages, dock and drawer.** Built in 0.9.0, unverified. 4 × 6 pages swiped sideways with
      dots, a glass dock of four seeded with dialer, messages, browser and camera, a pull up that the
      drawer follows (alphabetical pages of 24, swiped sideways, closed by a pull down), the window blur
      and scrim behind it, scale-up app launches, home button closing everything or returning to page 1.
      `home/HomeActivity.kt`, `home/HomeScreen.kt`, `home/HomeState.kt`, `home/Apps.kt`,
      `home/Layout.kt`, `AndroidManifest.xml`, `res/values/themes.xml`. Contracts: window (a new
      activity, wallpaper-showing, its own blur). Opus.
- [ ] **H2. Holding and moving.** Built in 0.9.0, unverified. Hold lifts an icon or widget
      (`home/Lift.kt`, Initial pass), the drop ghost shows the cell, a lone icon swaps, anything else
      takes the nearest free cell, a side edge turns the page after 520 ms and makes a new page past the
      last, the top band removes, a release without moving opens the tile menu. Drawer apps drag onto
      home. Contracts: state (`HomeState`), motion. Opus.
- [ ] **H3!. Widgets.** Built in 0.9.0; 0.39.0 rounds them for real (no default padding, outline clip on the view and its background), gives a not-yet-ready provider a host view instead of a blank stand-in, keeps a widget being configured across a recreated launcher and adds Widget settings to the menu. Unverified. Hold empty home → Widgets → picker → bind dialog →
      configure → placed at the first free spot; moved and removed like icons. `home/Widgets.kt`,
      `HomeActivity.kt`. Contracts: window (`AppWidgetHost` listening only while started). Opus.
- [ ] **H4. Search with on-device AI.** Built in 0.9.0 on Gemini Nano, moved to Gemma 4 E4B on LiteRT-LM
      (GPU) in 0.9.4, to the user's Gemma 4 E4B Uncensored GGUF on llama.cpp (CPU, `app/src/main/cpp/`) in
      0.10.0, unverified; the chat is kept 1 minute after search closes. 0.10.1: both models kept, a `⇄` pill
      in the chat header switches between them. Pull down anywhere on home: field, local calculator, timer and alarm
      pills, apps, Gemma answers streamed with an action pill, MediaStore files, web search. AI services
      is a setting (Settings → AI, off by default); turning it on the first time offers the 3.7 GB
      download. **First check: the download finishes and the card reaches Ready, then the first answer's
      speed.** `home/Search.kt`, `home/Assistant.kt`, `home/Gemma.kt`, `home/Calculator.kt`,
      `MainActivity.kt`, `app/build.gradle.kts` (NDK, CMake, `litertlm-android`). Contracts: none shared with the
      bubble; the timer pill feeds the bubble's timer mod. Opus.
- [ ] **H5. Widget resizing.** Built in 0.39.0, unverified: Resize in a widget's tile menu shows a frame with
      handles; dragging a handle snaps to cells, `updateAppWidgetSize` follows the new size. Sonnet.

### H·2 — the Quicknotes sketch (2026-12-02)

Built together in 0.9.6, unverified on the phone. `launcher.md` § Pulls, The Now dock, Folders, Launcher
settings and Search.

- [ ] **H6. Pulls driven by the finger.** !!!!!!! 0.10.8: closing search runs on home's scope (`HomeState.closeSearch`); on the panel's own scope the close bounce dipped below 0, unmounted the panel, cancelled itself and left search stuck under 0, so the Now pill went untouchable after leaving search. 0.10.3: a let-go pull returns to the rest it left instead of its mid-spring start, so search can no longer rest a sliver open and leave the Now pill untouchable; the Now pill's press squeezes body and face as one layer; home and the drawer share one row of page dots. 0.9.24: every pull towards search aims the field afresh (`aimField`), so a pull during the close bounce still rises. 0.9.22: home/drawer swipe is a bottom-up fade sweep with rise and shrink, the drawer close mirrors it; search pull aims at the keyboard, no snap overshoot. 0.9.15: smaller gather with fade and a random lean, spin-out at the threshold, from the drawer too; search closes with a bounce. 0.9.13: pulling down gathers icons and widgets to the centre and pops them away spinning.! 0.9.8: threshold 44%, was 35%. 0.9.7: the view changes at the threshold without a release;
      elements travel with the finger, then pop; the drawer closes upwards and pulls down into search. Pull down: home elements pop out top first while the grid
      retracts (width more than height), the Now pill moves to the centre, or is slung into Main when media
      is on it. Pull up: elements pop out bottom first, the drawer's pop in, the Now pill is pressed down
      and kicks back up at the threshold. `HomeScreen.kt`, `NowDock.kt`, `HomeState.kt` (`nowSquash`).
      Contracts: motion. Opus.
- [ ] **H7. The Now dock.** !!!!! 0.10.0: the unlock snap-back measures its start against home's live rest, so a pill whose rest barely moves no longer jumps mid-spring. 0.9.23: a long unlock pull onto home springs once from the drawn spot to home's rest, the rest box held still and the face returning. 0.9.22: Remove is a red face on the Now pill while an icon is lifted; unlocking onto home snaps the drawn pill back with a bounce. 0.9.11: slung only for apps opened from home; lock, Dashboard and the system swipe only move it. 0.9.7: the pill is the overlay's own Now bubble on a home stand, the dock has
      no glass. The dock becomes the Now pill with a corner app each side; a tap expands it
      into a player and the corners pop out. `NowDock.kt`, `Layout.kt` (`DOCK_SLOTS` 2, reflow).
      Contracts: state (reads `Island.media`, `Island.actions`). Opus.
- [ ] **H8. Search over black.** !!!!!!!!!!!!!! 0.10.2: chat lines start at the top in message containers, a bare bigger ⇄, new chat fades out and the card shrinks on a spring, the chat no longer re-wraps while it leaves, the orb sits lower, pops in from its middle, swells out and falls in on leave, and thinks higher. 0.10.0: a pull down always opens search, never the chat; the chat collapses with the close on a slower spring instead of hanging out of the pill. 0.9.21: search docks like the chat, the overlay pill follows the docked field (one pill), no red grip, home gesture plays the close, no centre-out blur. 0.9.20: chat a little taller, note smaller and fainter in the gap without moving the field. 0.9.19: orb higher, expanded chat taller, note "AI can make mistakes." under the field. 0.9.18: AI mode survives closing search. 0.9.17: orb fixed size at the top, chat stops below it and fades, AI note above the chat. 0.9.16: drag follows the finger with the keyboard; orb fixed, AI-only, dots in and out, chat wraps around it; placeholder types back out. 0.9.15: closing carries the docked field back into the pill; glyph switches search/AI; grip on the edge, orb inside the expanded chat. 0.9.14: a dot-matrix orb replaces the rays, bubbling while Gemma answers. 0.9.13: placeholder centred, in the symbol typewriter. 0.9.12: asking opens a chat that remembers, `+` for a new one, a white grip expands it to full height. 0.9.11: Enter on a `?` query asks Gemma; the field grows into the answer and docks above the keyboard. 0.9.7: the field is the Now pill pulled up and widened, at 30% height. 0.9.8: at 36%, no late jump on landing, the found row shrinks away when the query is cleared. Field above the keyboard with pulsing accent rays, cycling placeholder, mic,
      found row of five, Enter opens the leftmost, a handle dragged up for everything, AI only on demand,
      and `setting`/`level`/`settings` actions. `Search.kt`, `Assistant.kt`. Opus.
- [ ] **H9. Folders.** Drop an app on another's centre; open, rename, carry out. `HomeState.kt`,
      `HomeScreen.kt`, `Layout.kt`. Opus.
- [ ] **H10!. Launcher settings.** 0.39.0: a sheet that blurs home, leaves with an animation, segmented grid tracks and icon buttons; the edit bar and tile menu are icon capsules, the menu grows from the finger and stays clear of the Now pill. ⋮ in the drawer: home and drawer grid 4 × 6 | 5 × 6 | 4 × 5 (default),
      folder grid 4 × 5 | 4 × 4 | 3 × 5 (default) | 3 × 4 | 4 × 3. `Layout.kt` (`LauncherSettings`),
      `HomeScreen.kt`. Sonnet.

## Phase Q — braindump (2026-12-03)

Folded from the user's braindump of 2026-12-03, traced to the code before being written down.
Items keep the braindump's numbers (Q1–Q41). Sub-phases Q·A to Q·F are the braindump's batches A–F,
one session each. Within a sub-phase, items that route through the same function sit together and
the function is named, since the same bug is usually live in every sibling that calls it. **⚑** marks
an interpretation the code could not confirm; settle it with the user before building. None of
these duplicates a ticked item.

### Q·A — Dot Matrix (one session)

The matrix is `Orb` in `home/Orb.kt`: a 420-dot Fibonacci sphere drawn per frame in one
`points.forEach` loop, driven by `isThinking` and `isShown` from `SearchPanel` (`home/Search.kt`).
Q1 and Q2 share its state input. Q2–Q4 share the per-dot draw loop.

- [ ] **Q1!. ⚑ State label under the matrix in the symbol typewriter.** Built 0.11.0; 0.11.4 moves the label above the orb in Clash Semibold; the label now un-types as the orb leaves instead of staying until it vanished. Unverified. Under the orb, show the
      state (Starting, Thinking, Executing Command, Checking, Browsing). It types in through
      `ScrambleText` (`bubble/Type.kt`). On a change, the old label un-types from its end
      (`isAway`, `isAwayFromEnd = true`) before the new one types, as `Placeholder` in `Search.kt`
      already does. **Shared:** `Orb(accent, isThinking, isShown, …)` takes one state value instead
      of `isThinking`. That state is derived in `SearchPanel` (today
      `assistant.chat.lastOrNull()?.isStreaming`). **⚑ Only two states have a source in code:**
      Starting = `AssistantStatus.Loading`, Thinking = the last `Answer.isStreaming`. `Assistant`
      runs no commands, checks or browsing; it parses one `ACTION` line after the answer
      (`AssistantAction.parse`). Executing Command, Checking and Browsing need Q6's step model
      first. `Orb.kt`, `Search.kt` (`SearchPanel`, orb `Box`), `Assistant.kt`, `Type.kt`.
      Contracts: state (the AI state vocabulary is new; add it to `launcher.md`), motion. Opus.
- [ ] **Q2!. ⚑ An animation per state, each a continuous loop.** Built 0.11.1; 0.11.5 keeps the turn while Off; 0.11.6 spikes only a third of the dots per cycle. Unverified. **Held until Q6 (user, 2026-12-03):** Executing Command's blast and Checking/Browsing's ring are not built, since nothing can enter those states yet; Q6 builds them together with the states. Off: stationary, with no breath
      or ripple (today `IDLE_RISE` and `BREATH_DEPTH` always move it). Starting: dots extrude as
      spikes from the surface. Thinking: unchanged (`bubble()` at full rise). Executing Command:
      periodically blasts some dots outward and retracts them. Browsing and Checking: a ring of
      dots circles clockwise with stop-and-go traffic motion. **Shared:** the per-dot `reach` and
      dot size in the `points.forEach` loop, plus `bubble()`, which today mixes only idle and
      thinking through `thinking`. Each state becomes its own share, cross-faded like
      `THINK_RAMP`. **"Ring", settled 2026-12-03:** a band of dots around the matrix that turns
      on its own axis in 3D, apart from the sphere's turn, and travels "forward" along itself. `Orb.kt`. Contracts: motion.
      After Q1. Opus.
- [ ] **Q3!!. Matrix above the chat, following its height, each dot bouncing into place.** Built 0.11.2; 0.11.5 narrows the spring spread so a move no longer runs two ways, makes the chat's top edge a floor the dots are repelled from and bounce off, and holds the orb in place while the chat closes; after 0.12.0 its highest stand moves 16 dp up (`ORB_TOP` 0 dp) and the chat's full height grows with it. Unverified. Today
      the orb is fixed at the top: `chatFrame()` puts `orbCentre` at `statusBars + ORB_TOP`, and
      the chat stops `ORB_GAP` below it. Instead the orb stands above the chat's top edge, at the
      gap it has when the chat is fully expanded, and moves with the live window from `chatCut()`
      (`rest + (full - rest) * expand`). Each dot is pulled up or down on its own and snaps into
      place with a slight bounce: a per-dot spring lagging the orb's centre, staggered by
      `point.seed`. **Shared:** `chatFrame` / `chatCut` also drive the card height, the drag
      `travel` and Q18's empty height, so build Q18 against the new frame. `Search.kt`
      (`chatFrame`, `chatCut`, the orb `Box` layout), `Orb.kt`. Contracts: motion. Opus.
- [ ] **Q4!. ⚑ Leave: each dot pushed out, then pulled into the centre, outermost ring first.** Built 0.11.3 (ring = the enter's `middle`); lengthened from 720 to 1100 ms, so each dot's own leave runs ~500 ms; after 0.12.0 reopening mid-leave plays the leave backwards from where it stands instead of restarting, and the leave never lags the close, so it no longer vanishes mid-leave. Unverified.
      Today the whole surface swells by `LEAVE_SWELL` and falls in together (`leaveReach`). The
      new leave applies `leaveReach` per dot, with a start delay by ring, from the outermost
      inwards. It mirrors the enter, which already staggers by `middle` with `ENTER_SPREAD`.
      **⚑ "Ring"** as in Q2; the enter's `middle` (projected distance from the centre) is the
      likeliest reading. `ORB_LEAVE_MILLISECONDS` is mirrored by `ORB_LEAVE` in `Search.kt`, which
      times `orbPresence`; lengthen both together. `Orb.kt`, `Search.kt`. Contracts: motion,
      mirrored constant (`ORB_LEAVE_MILLISECONDS` ↔ `ORB_LEAVE`). Sonnet.

### Q·B — AI chat (one session)

The chat is in `home/Search.kt`: `SearchPanel` (header, field, send row), `ChatBody` (window,
scroll, fade), `ChatLines` (messages). The model side is `home/Assistant.kt` and `home/Gemma.kt` /
`cpp/llama_bridge.cpp`. Q9 through Q15 share `ChatLines`. Q10 through Q19 share the `expand`
Animatable and `chatCut()`. Q20, Q8 and Q17 share `ask()` / `submit()` and the `SendGlyph` row.

- [ ] **Q9. No typing caret in AI messages.** Built on the Q·B branch, unverified. Replies draw through `WaveText` (Q7), which has no caret; `TypedRun` keeps its caret everywhere else. The caret is `TypedRun`'s (`bubble/Type.kt`), drawn
      while `isTyping`; `ChatLines` passes `answer.isStreaming`. Stop passing it from the chat only;
      every other `TypedRun` keeps the caret (V1). `Search.kt` (`ChatLines`). Contracts: none
      beyond the look. Sonnet.
- [ ] **Q7. Reply characters fade in as a wave while they generate.** Built on the Q·B branch, unverified. `WaveText` in `Search.kt`: each new character gets an arrival time `WAVE_STEP` (10 ms) after the one before (never more than `WAVE_LAG` 400 ms ahead) and fades in over `WAVE_FADE` (320 ms); only the characters still fading get their own span. `ChatLines` draws
      `TypedRun(answer.text, answer.text.length, …)`, so each streamed piece appears at once. New
      characters fade in over a short wave behind the newest one (an alpha ramp over the last N
      characters, by arrival time). This replaces `TypedRun` in the chat, so build it with Q9.
      `Search.kt` (`ChatLines`), `Type.kt` if the wave becomes a shared run. Contracts: motion.
      Opus.
- [ ] **Q12. ⚑ Message containers shaped and at most 90% wide from their side.** Built on the Q·B branch, unverified. Read as: `MESSAGE_SHARE` 90% of the chat's inner width from the message's own side, and the squircle's bottom corner on the sender's side tightened to `MESSAGE_TAIL` (5 dp); `SquircleShape` takes `bottomEnd`/`bottomStart`. Today both
      bubbles are `widthIn(max = MESSAGE_WIDTH)`, a fixed 290 dp, clipped to
      `SquircleShape(MESSAGE_CORNER)`. Replace it with 90% of the chat's width, anchored to the
      message's own side: the query to the right (`CenterEnd`), the reply to the left. Neither
      reaches the opposite side. **⚑ "Get a shape":** they already have an 18 dp squircle. Read
      as a side-specific shape (a tighter corner on the sender's side), unconfirmed.
      `Search.kt` (`ChatLines`, `MESSAGE_WIDTH`). Contracts: none beyond the look. Sonnet.
- [ ] **Q15. Long-press a message to copy it, with a haptic.** Built on the Q·B branch, unverified. `Modifier.message`: `detectTapGestures` with a long press that copies and plays `Haptic.Toggle`; it consumes no drag, so `ChatBody` still scrolls from a message. `ChatLines` messages take no
      touch at all. Only `AnswerCard` copies, on a tap through `pressable`. Add a long-press on
      both the query and the reply bubble that copies its text through `LocalClipboardManager`
      and plays a haptic (`Haptics.play`). It must not steal the vertical scroll in `ChatBody`.
      `Search.kt` (`ChatLines`). Contracts: touch. Sonnet.
- [ ] **Q10. Remove the "New chat" string.** Built on the Q·B branch, unverified. `ChatLines` draws `BasicText("New chat", …)` when
      `assistant.chat.isEmpty()`. Delete it. Do it with Q18, which depends on the empty chat
      measuring 0. `Search.kt`. Contracts: none. Sonnet.
- [ ] **Q18. No messages: the chat window is 0 tall, leaving only the input and the model
      header.** Built on the Q·B branch, unverified. `ChatLines` draws nothing for an empty chat, so it measures 0 and `chatCut`'s rest is 0; the drag travel is then the full height. With Q10 done, `ChatLines` still pads `bottom = 4.dp`, so `chatCut()`'s `rest`
      (`minOf(content, ANSWER_HEIGHT, full)`) stays above 0. Make an empty chat 0, so the card
      is `CHAT_HEADER` plus the field, and its drag `travel` stays sane at 0. `Search.kt`
      (`ChatLines`, `chatCut`, `ChatBody`). Contracts: motion (the card's spring from 0). Sonnet.
- [ ] **Q11. Fade the bottom of the chat like the top, with slight padding at both ends.** Built on the Q·B branch, unverified. Mirror `DstIn` gradient at the bottom; the lines are padded `CHAT_FADE` at the bottom and `CHAT_FADE - MESSAGE_GAP` at the top (the first message's own gap makes up the rest).
      `ChatBody`'s `drawWithContent` draws one `DstIn` gradient over the top `CHAT_FADE` 18 dp.
      Draw the mirror at the bottom, and pad the scroll content at the top and bottom so the first
      and last messages can scroll clear of the fades. `Search.kt` (`ChatBody`, `ChatLines`
      padding). Contracts: none beyond the look. Sonnet.
- [ ] **Q14. Tapping the chat outside the input enlarges it.** Built on the Q·B branch, unverified. A tap on `ChatBody` or a short tap on a message runs `expand.animateTo(1f)`. Only the header's vertical drag
      moves `expand`, and the panel's `Column` swallows taps (`detectTapGestures { }`). A tap on
      the chat body (not a message long-press, not the field) runs
      `expand.animateTo(1f, spring(DAMPING, STIFFNESS))`. **Shared:** `expand`, the Animatable
      that the header drag and Q19 also drive. `Search.kt` (`ChatBody`, header `pointerInput`).
      Contracts: touch, motion. Sonnet.
- [ ] **Q19!. Pressing + shrinks the chat back to small.** Built 0.12.0; pressing `+` repeatedly crashed (the chat's height spring overshot below zero and the window was measured negative), fixed by clamping the measured height. Unverified. `startOver(isShrinking)`: only `+` shrinks; the model switch does not (the default the item names). `+` calls
      `startOver { assistant.newChat() }`, which fades the lines and leaves `expand` where it was.
      Animate `expand` to 0 as part of the new chat. **Shared:** `startOver` also runs the model
      switch (`⇄`). Decide with the user whether the switch shrinks too; by default only `+` does.
      `Search.kt` (`startOver`, `+`). Contracts: motion. Sonnet.
- [ ] **Q13. The switch icon centred with the model name.** Built on the Q·B branch, unverified. The `⇄` character is replaced by `SwitchGlyph`, two drawn arrows 13×10 dp, which `CenterVertically` centres on the title. The header `Row` sets `⇄` at
      `type(1.3f)` and the title at `type(0.62f)`. `CenterVertically` centres their line boxes,
      not their glyphs, so the arrow sits low. Align the glyph optically with the title's
      x-height, or lift it in its own box. `Search.kt` (chat header `Row`). Contracts: none beyond
      the look. Sonnet.
- [ ] **Q20. Sending a message dismisses the keyboard.** Built on the Q·B branch, unverified. `ask()` hides the keyboard and clears focus. `ask()` clears `query` and calls
      `showMore(false)`, but the keyboard stays. Call `keyboard?.hide()` there, and clear the
      field's focus so it does not reopen. The docked field then drops to the bars (`chatFrame`'s
      `bottom` follows `ime`), so check that the card does not jump. **Shared:** `ask()`, reached
      from `submit()`, Enter and `SendGlyph`. `Search.kt`. Contracts: motion (the dock falling
      with the keyboard). Sonnet.
- [ ] **Q8!. Animate the send.** Built 0.12.0: the send glyph kicks up `SEND_KICK_REACH` (5 dp, with a 12% swell) over `SEND_KICK` (360 ms) as it leaves. The query's flight from the field never showed on the phone (the field is outside the chat's clipped window); it now pops into place instead, rising `POP_RISE` (24 dp) from 60% size on a bouncy spring, and the reply pops in the same way. Unverified. Today the query clears and a bubble appears in `ChatLines`. The
      send plays as one gesture: the typed text leaves the field into the new query bubble, the
      send glyph kicks, and the bubble lands in the list. **Shared:** `ask()` and the
      `AnimatedVisibility` around `SendGlyph`. Build it after Q20, since the keyboard leaving is
      part of the same frame. `Search.kt` (`ask`, `SendGlyph`, `ChatLines`). Contracts: motion.
      Opus.
- [ ] **Q17. The send button may overflow.** Built on the Q·B branch, unverified. `expandHorizontally`/`shrinkHorizontally` take `clip = false`; the glyph's overshoot and kick stay inside the pill's padding (34 dp glyph in a 54 dp pill), so the field's clip is left alone. Two clips cut it. The `AnimatedVisibility` around
      `SendGlyph` enters with `scaleIn(spring)` plus `expandHorizontally`, and `expandHorizontally`
      clips to its animated bounds by default, cutting the spring's overshoot. The field
      `Column`'s `graphicsLayer { clip = true }` (the morph corner) also cuts anything past the
      pill. Unclip the visibility, and keep the glyph's overshoot inside the pill's padding or lift
      the clip for that row only. `Search.kt`. Contracts: motion. Sonnet.
- [ ] **Q16. ⚑ A 10% background blur behind the AI pill, the search pill and the app drawer.** Built on the Q·B branch, unverified. Built as the item's reading: `BLUR_RADIUS` 9 px for all three, fed `max(drawer, search)`. This also lowers the drawer's blur from 90 to 9 px.
      The only blur is the window's: `HomeActivity.blur(progress)` sets
      `setBackgroundBlurRadius(progress * BLUR_RADIUS)` with `BLUR_RADIUS` 90, fed only by
      `state.drawer` (`HomeScreen`'s `snapshotFlow`). Search and the AI chat get none. Feed
      `max(drawer, search)` into it. **⚑ "10%":** read as a radius of 10% of today's 90 (9 px)
      for all three. It could instead mean 10 dp, or 10% added to the drawer's. `HomeActivity.kt`,
      `HomeScreen.kt`. Contracts: blur (window background blur, cross-window blur gate). Sonnet.
- [ ] **Q5. Use GPU and CPU together for inference: report first, then change.** **Report (Q·B session, 2026-12-07):** (1) llama.cpp `b12931`'s OpenCL backend lists the
      Snapdragon 8 Elite as supported and, unlike older tags, has `MUL_MAT` kernels for Q4_K, Q5_K and Q6_K (all of a
      Q4_K_M file), with Adreno-tuned matmuls (`GGML_OPENCL_USE_ADRENO_KERNELS`, on by default). Building it needs the
      Khronos OpenCL headers and a link-time `libOpenCL.so` that is **not** packaged (the vendor's is loaded at run time,
      declared with `<uses-native-library android:name="libOpenCL.so">`), Python 3 for the embedded kernels, and
      `GGML_OPENCL_USE_ADRENO_BIN_KERNELS`/`…_FETCH` off unless Qualcomm's binary kernel licence is accepted. Offload is
      by layer (`n_gpu_layers`), so CPU and GPU split the model; the split point has to be measured. (2) The 8 Elite
      has eight big cores (2 prime + 6 performance, no efficiency cores); decode is memory-bound and gains little past
      six threads, the prompt (prefill) is compute-bound and scales to all eight. (3) LiteRT-LM 0.19.1 takes one
      `backend` per engine (plus vision/audio backends); there is no CPU prefill beside a GPU decode, so the Standard
      model stays `Backend.GPU()`. **Changed:** nothing was measured, since this session cannot install. The prompt now
      runs on all cores (`n_threads_batch = cores`, decode unchanged) and every answer logs
      `Gemma speed: prompt … t/s, answer … t/s` to `IslandBubble`, so the next step is measured: compare that line before
      and after, then build the OpenCL backend and sweep `n_gpu_layers`. What is there
      today: the Uncensored GGUF runs on llama.cpp **CPU only**. `cpp/CMakeLists.txt` builds no
      GPU backend (no `GGML_OPENCL`, no `GGML_VULKAN`), `llama_bridge.cpp` sets
      `n_threads = n_threads_batch = clamp(cores - 2, 2, 6)`, and no `n_gpu_layers` is set. The
      Standard model runs on LiteRT-LM with `Backend.GPU()` only. The session first reports what
      the S25's Adreno 830 can take: llama.cpp's OpenCL backend for Adreno with partial
      `n_gpu_layers` offload (CPU and GPU split by layer), a thread count across the
      Snapdragon 8 Elite's eight cores, and whether LiteRT-LM can run a CPU prefill beside its GPU
      decode. Then it changes only what measured faster. `cpp/CMakeLists.txt`,
      `cpp/llama_bridge.cpp`, `Gemma.kt` (`load`), `Assistant.kt` (`load`), `app/build.gradle.kts`.
      Contracts: none shared with the bubble. Opus.
- [ ] **Q6. ⚑ A check runs to its end and the answer is appended after it.** Built on the Q·B branch, unverified. **Reading built:** checks only read, so
      they run without a tap; actions stay tap-only. The model replies with only `CHECK <battery|storage|apps|wifi|
      bluetooth|mobile|plane|gps|rotate|saver|dim|brightness|volume>`; `Assistant.ask` (now a `Flow<AssistantStep>`)
      holds back a reply that may still be that line, reads the value, emits `Checking`/`Checked`, and sends
      `CHECK <name>: <result>` back as the next turn, at most `CHECK_LIMIT` (3) a question. The reply bubble lists each
      check as a muted line above the answer. `OrbState.Checking` is set while a check runs and draws the ring
      (`drawRing` in `Orb.kt`). **Not built:** Executing Command and Browsing — nothing the assistant does runs a command
      or browses; they need the user's call on which actions may run without a tap and whether the assistant may read
      the web. **⚑ There are no
      checks in code.** The assistant streams one answer, and an `ACTION` line becomes a pill the
      user taps (`AssistantAction`, `perform()`). Nothing runs on the phone and feeds back.
      Building this means a step model: the model emits a check, `Assistant` runs it (read a
      setting, a level, a file count), the result goes back into the conversation, and the
      answer continues in the same bubble. This is also what gives Q1/Q2 their Executing
      Command, Checking and Browsing states. **Q6 owns their orb animations too**, held from Q2:
      add the three to `OrbState` and its label, then build Executing Command's blast (some dots
      shot outward and retracted, periodically) and Checking/Browsing's ring (a band of dots
      around the matrix turning on its own axis in 3D, apart from the sphere's turn, travelling
      forward along itself with stop-and-go motion), each cross-faded like `THINK_RAMP`. `Orb.kt`. Design with the user first: which checks exist, and
      which may run without a tap. `Assistant.kt` (`ask`, `instruction`), `Search.kt` (`ask`,
      `Answer.absorb`, `perform`), `Orb.kt`. Contracts: state (the AI state vocabulary), motion. Opus.

### Q·C — Lock screen (one session)

The unlock swipe is `LockSwipe` (`bubble/LockSwipe.kt`). Q23, Q22 and Q21 all live in its
`follow()` and the getters the faces read (`faceRise`, `nowDraw`, `nowFace`, `nowFold`).
Q24 and Q25 share `LockFocus.toggle` (`bubble/LockFocus.kt`) and `NotificationRow.focused()`
(`bubble/NotificationsFace.kt`).

- [ ] **Q23. A held swipe without movement does not move the Now pill up.** Built on `claude/q-c-lock-screen-69cd6a`: the tension relaxes only over time the finger moves. Unverified. **Cause:**
      `LockSwipe.follow()` starts `tensionJob`, which eases `tension` from 1 to `TENSION_HELD`
      0.55 after `HOLD_EASE_AFTER` 600 ms. `nowDraw` multiplies the pull by `tension`, so a still
      finger lets the drawn-back pill creep up. Relax the tension only while the finger moves, or
      drop the easing for the pill and keep it for the cards. `LockSwipe.kt` (`follow`, `nowDraw`).
      Contracts: motion. Sonnet.
- [ ] **Q22. The clock keeps rising with the swipe, never stopping at a set distance.** Built on `claude/q-c-lock-screen-69cd6a`: `faceRise` follows at `FOLLOW` the whole pull. Unverified.
      **Cause:** `faceRise()` follows at `FOLLOW` 0.55 up to `FACE_REACH` 190 dp, then at
      `PAST_FOLLOW` 0.12, so it nearly stops. `chaseGone()` holds `gone` to `PULL_EFFECT` 0.1
      while the finger is down, so the clock's `leaveWave` barely starts. The clock characters
      (`LockFace.kt`, `clock.top - swipe.faceRise(CLOCK_LIFT)`) keep following the finger the
      whole way. **Shared:** `faceRise` also drives the weather (`WEATHER_LIFT`) and the date row,
      so change it for all three, not the clock alone. `LockSwipe.kt` (`faceRise`, `chaseGone`),
      `LockFace.kt`. Contracts: motion. Sonnet.
- [ ] **Q21. On the unlock swipe the Now pill's media icon is one element moving left to
      centre.** Built on `claude/q-c-lock-screen-69cd6a`: one travelling artwork (`artTravel`), the face tile stands aside. Unverified. **Cause:** there are two artworks. As the pull folds the pill (`nowFold`), the face's
      own `Art` tile fades out with the readings (`nowFace`). A second, separate `Image(media.art)`
      ball, placed at `frame().art` and clipped to a circle, fades in through `artShown()` /
      `pullArtShare()` (`PULL_ART_FROM` 0.1 to `PULL_ART_TO` 0.45). The icon is crossfaded, not
      moved. Draw one artwork that travels from the face's slot to the fold's centre and rounds
      into the ball, as the player fold does (`foldInto` in `Panels.kt`).
      **Shared:** `nowFold` / `nowFace` also feed the snap-back to home (`NowBubble.snapBack`,
      `showTakenFace`), so the home landing must show the same element. `LockSwipe.kt`,
      `NowView.kt` (media face under `ballShare`), `NowBubble.kt` (`snapBack`). Contracts: motion,
      liquid. Opus.
- [ ] **Q27. On lock-screen entry the Now pill scales in first and is never already there.** Built on `claude/q-c-lock-screen-69cd6a` without the phone log: `applyCover` tells the pill synchronously, a standing pill re-pops, clock and cards wait `NOW_LEAD`, the ball art scales with the pop. Unverified.
      The intended path already exists. Screen-off hides the stage (`BubbleService`, the
      `isHidden` branch), which calls `Island.now.vanish()`. Showing the stage calls
      `Island.now.settle()` → `arrive()` → `popIn()`, which starts at `poseScale` `POP_FLOOR`
      0.01 with `ballShare` 1 and unrolls the labels after. **Cause unconfirmed:** the report
      means some wake skips that, either a path where `phase` is not `Idle` when the stage shows
      (so `settle()` does not arrive) or one where `onCover(true)` lands after the stage is shown.
      Log `phase` and `isStageHidden` at `onCover` and at stage show on the phone first. Then it
      must scale in first, before the clock and cards (L5's order). Its ball artwork (`artShown()`
      in `NowView`) must scale with it rather than fade in at full size.
      **Shared:** `popIn` / `unrollIn` also run the Dashboard-on-lock path (`enterPanel`).
      `NowBubble.kt` (`onCover`, `vanish`, `popIn`), `NowView.kt`, `LockCover.kt`. Contracts:
      state, motion. Opus.
- [ ] **Q24. A tapped notification floods to 15% transparency from the tap point and holds it.** Built on `claude/q-c-lock-screen-69cd6a`. Unverified.
      `LockFocus.toggle` springs `progress` (`FOCUS_DAMPING` / `FOCUS_STIFFNESS`), and
      `NotificationRow.focused(fade)` lifts the focused card from its fade to fully opaque along
      that spring, evenly over the whole card. The new fill grows as a circle from the tap
      position and stops at 85% opacity. It keeps that while the card sits at the bottom after a
      tap or a long-press. The tap position has to reach `toggle`, which takes only the group
      today. `LockFocus.kt` (`toggle`), `NotificationsFace.kt` (`NotificationRow`, `focused`,
      `cardFill`). Contracts: state, motion. Opus.
- [ ] **Q25. With a card focused at the bottom, a background tap returns it to the list, and the
      other pills' blur scales with them.** Built on `claude/q-c-lock-screen-69cd6a`: the background tap already revoked (0.11.9); the stepping-back cards now shrink 15 % and their panes with them. Unverified. Today only a second tap on the card revokes
      (`LockFocus.toggle`). A tap on the cover's background revokes too. **Cause of the blur:**
      when the card moves down, the other cards only fade (`alpha *= 1 - focus.progress` in
      `NotificationRow`'s `graphicsLayer`), and the Now pill fades through `lockFade`. Each
      card's blur pane (`Island.glass[group.id]`, a `BlobShape` over the full `card` /
      `rowBounds` rect cut by `clipGlass`) fades its radius with `focused()`
      (`BubbleService`: `radius * shape.opacity`) but keeps its full size, so a full-size frost
      hangs there until the alpha is nearly 0. The other pills shrink as they leave, and their
      blur pane's rect shrinks with that same scale. `LockFocus.kt`, `NotificationsFace.kt`
      (`clipGlass`, `glassShown`, `focused`), `Stage.kt` (background tap on the cover).
      Contracts: blur, window (touch on the cover), motion. Opus.
- [ ] **Q26. ⚑ AOD-only notifications are blocked on the lock screen; new ones append from the
      bottom.** Built on `claude/q-c-lock-screen-69cd6a` as the likeliest reading: Samsung's AOD package refused at the source, `traceVerdict` logs visibility and Samsung extras to find the rest, a cover arrival rises in at the bottom. Unverified. **⚑ No AOD marker exists in code.** `IslandNotificationListener` admits by
      `belongsInList` / `isSystemEntry`, and nothing reads a Samsung AOD flag or package. The
      only "always-on" path is our own dark alert (`Island.showDarkAlert`,
      `BubbleService.kt:731`). First log which notifications the user means (package, channel,
      `visibility`, Samsung extras) on the phone, then filter them at the source, so the
      Notification Center follows. The cover list is built bottom-up from the Now pill
      (`clusters.values.reversed()` in `NotificationsFace`). An arrival must enter at the bottom
      and push the rest up, never insert at the top. `IslandNotificationListener.kt`
      (`belongsInList`, `shade`), `NotificationsFace.kt`. Contracts: state. Sonnet.

### Q·D — Launcher, drawer and search (one session)

Q28, Q29 and Q31 share `HomeState.commit` / `follow` / `release` and the sweep pair `leave` /
`arrive` / `sweep` in `HomeScreen.kt`, which `HomePage` and `DrawerLayer` both call. Q30 is
`gather()` and `retracting()`, also called by both. Q33 and Q35 are the drawer's chrome. Q34 and
Q32 are inside `SearchPanel`.

- [ ] **Q28. Pull-up sweep runs right to left.!** `sweep(progress, height, delay)` staggers by
      the tile's height share (bottom first). The fade in and out is staggered by column instead,
      right to left, at roughly today's `SWEEP_SPREAD` / `SWEEP_LENGTH` pace. **Shared:** `leave`
      and `arrive` take `height` from both `HomePage` and `DrawerLayer`; pass a horizontal share
      from both. `HomeScreen.kt` (`sweep`, `leave`, `arrive`, `HomePage`, `DrawerLayer`).
      Contracts: motion. Sonnet.
      **Built:** `sweep`/`leave`/`arrive` take `lag` from `sweepLag`: row by row from the bottom, right to left within a row (round 2: was by column only). `SWEEP_SPREAD` 0.4, `SWEEP_LENGTH` 0.2.
- [ ] **Q29. Pull-up from the drawer snap-bounces the home icons too.!** **Cause:**
      `HomeState.commit` opens with `spring(LAND_DAMPING 0.55)`, and the bounce comes from that
      overshoot through `arrive`. Closing the drawer takes the `else` branch,
      `spring(DAMPING 0.78)`, which barely overshoots, so home's icons land flat. The drawer close
      lands on a bouncy spring too, and `arrive` lets the overshoot read on the icons.
      `HomeState.kt` (`commit`), `HomeScreen.kt` (`arrive`). Contracts: motion. Sonnet.
      **Built:** `commit` lands the drawer on `LAND_DAMPING` both ways; `HomePage` passes the drawer's raw value so `arrive` lifts home's icons by the undershoot × `DRAWER_RISE` × `LANDING_LIFT` (0.5, round 2: was full and too strong); `isDown` ignores a drawer below 0. Home and drawer now share one per-icon rise (`DRAWER_RISE` 136 dp, the drawer's travel raised a little); the drawer container no longer translates.
- [ ] **Q31. ⚑ On pull-up from home the Now pill does not bounce; the snap vibration and the pop
      bounce stay.** The pill's bounce is `nowSquash`: `follow()` presses it with the pull's
      `reach`, `commit()` calls `bounceNow()` (`NOW_KICK`), and `release()` springs it back. Remove
      the press and the kick for the drawer pull. `Haptics.play(Haptic.Snap)` in `commit` stays,
      and so do the icons' pop. **⚑ Read as a request** (no bounce wanted), not a report that the
      bounce is missing. H6 describes the press and kick as built. `HomeState.kt` (`follow`,
      `commit`, `release`, `bounceNow`), `NowDock.kt`, `NowView.kt` (reads `squash`).
      Contracts: motion. Sonnet.
      **Built as a request:** `nowSquash`, `bounceNow`, `NOW_KICK`, `BOUNCE_DAMPING`, `HomeLink.squash`, `homeSquash` and NowView's `pressShare`/`pressed` are gone.
- [ ] **Q30. Pull-down: icons dip individually, then rise 75% before the snap; the background
      zooms out.!** `gather()` draws each tile toward the page centre with `GATHER * rise`, a
      random `Turn` lean and a fade. New shape: each tile first drops a little, by its own random
      offset (from `Turn`), then travels up to 75% of the way before the threshold pop. Lean,
      spin and fade stay. The wallpaper/background zooms out slightly with the pull. The scrim
      `Box` is plain black, so the zoom is on the home layer's `retracting()` or on the window,
      not on the wallpaper itself (an activity cannot scale the system wallpaper; check
      `WallpaperManager.setWallpaperZoomOut` on the phone). `HomeScreen.kt` (`gather`,
      `retracting`, `HomePage`, `DrawerLayer`), `HomeActivity.kt`. Contracts: motion. Opus.
      **Built:** `Turn.dip` (6–18 dp) over the first `DIP_SHARE` 30%, then `GATHER_REACH` 75% of the way by the threshold, the rest with the pop. Wallpaper zoom by reflection on `setWallpaperZoomOut` (`HomeActivity.zoom`, `WALLPAPER_ZOOM` 0.5); unchecked whether the phone allows it. Round 2: `commit` shuts the drawer only after search lands, so the drawer's icons scale out in place instead of sliding down.
- [ ] **Q35. Page dots pop in left to right and out right to left, on every change.!**
      `PageDots(pageCount, position)` gives every dot its own `animateFloatAsState` presence
      spring at once. Added dots stagger left to right, removed dots right to left. This includes
      the home ↔ drawer swap, where the count changes as the pager changes (`PageDots(state, home,
      drawer, …)`). **Shared:** `FolderView` uses the same `PageDots`. `HomeScreen.kt`
      (`PageDots` both overloads, `FolderView`). Contracts: motion. Sonnet.
      **Built:** each dot is an `Animatable` keyed by its offset from the page lit at the last side switch; it scale-pops (the slot opens, the dot only scales) outward from the lit dot, `DOT_STAGGER` (45 ms) apart. The drawer keeps its page when it shuts (A1).
- [ ] **Q33. The drawer's ⋮ dots animate in and out one by one, after the apps.!** `MoreGlyph`
      draws three circles in one `Canvas` that fades with the drawer layer. Each dot pops in on
      its own stagger once the apps' `arrive` has finished, and out the reverse way on close.
      `HomeScreen.kt` (`MoreGlyph`, `DrawerLayer`). Contracts: motion. Sonnet.
      **Built:** `MoreGlyph(isShown)`, shown once the drawer passes `MORE_FROM` (where `arrive` ends), each dot on its own `LAND_DAMPING` spring 45 ms apart. Round 2: the drawer container stopped translating, so the ⋮ no longer bounces with it; it fades with search.
- [ ] **Q34. No swipe-up inside the search pill; a pull down on the AI or search pill closes the
      view.** The swipe up is the "more" handle in `SearchPanel`: a `detectVerticalDragGestures`
      that drives `more` over `MORE_TRAVEL` 360 dp, plus a tap toggling it. Remove it and the
      `more` list it reveals if nothing else opens it; confirm with the user. Pulls down on the
      pill do nothing because the field `Column`'s `pointerInput` swallows them and
      `pullGestures.startPull` returns `null` for a downward pull while `search > 0.5`. A pull
      down on the pill closes search (and the chat). **Shared:** `startPull`, which also routes
      the drawer and home pulls. `Search.kt` (`more`, `showMore`, the field `Column`),
      `HomeScreen.kt` (`pullGestures`, `startPull`), `HomeState.kt` (`closeSearch`). Contracts:
      touch, motion. Opus.
      **Built:** the handle, `more` and its list are gone; its model download moved into the chat (`ModelStatus`). `startPull` closes search on a downward pull that starts inside `HomeState.pillBounds`.
- [ ] **Q32. Long-press an app in search: Delete / Find menu, or drag it onto home.!**
      `FoundItem` takes a tap only (`pressable { onOpen }`). A long-press lifts the app as the
      drawer does (`HomeState.lift` with `Payload.Fresh`). Released without moving, it opens the
      tile menu (`HomeState.drop` → `Menu`, `TileMenuView`) with Delete (uninstall,
      `ACTION_DELETE`) and Find. Find closes search, opens the drawer on the app's page and marks
      it. Dragging while still holding closes search and carries the app onto home, where it is
      placed like a drawer drag (`DragLayer`, `drop`). `Search.kt` (`FoundItem`),
      `HomeState.kt` (`lift`, `drop`), `HomeScreen.kt` (`TileMenuView`, `DrawerLayer`,
      `DragLayer`). Contracts: state (`HomeState.drag`, `menu`), touch, motion. Opus.
      **Built:** `Payload.Found`, `Menu.isFromSearch`, `HomeState.find` and `markedKey`; `SearchPanel` stays composed while a found app is held. Round 2: the square fades in after `MARK_DELAY`, the app wiggles, both clear after `MARK_HOLD`.

### Q·E — Now pill (one session)

Q36 and Q37 share the home stand in `bubble/NowBubble.kt` / `bubble/NowView.kt`. Q39 and Q38
share `MediaControl.select()`.

- [ ] **Q36. A lifted app released without moving: the Remove pill turns back into the Now
      pill.** Built (Q·E session): `isVeiled` no longer counts `menu`. Unverified. **Cause:** `HomeState.drop()` opens the tile menu when `travelled < MENU_TRAVEL`,
      and `HomeState.isVeiled` counts `menu != null`, so `NowView`'s `veil` fades the pill to 0
      while `RemoveZone` turns `showRemove(false)`. The pill vanishes instead of swapping back.
      Keep the pill unveiled for the menu a lift opens and let `swapFace` play back to the
      original face. `HomeState.kt` (`isVeiled`, `drop`), `HomeScreen.kt` (`RemoveZone`),
      `NowBubble.kt` (`showRemove`, `swapFace`), `NowView.kt` (`veil`). Contracts: state, motion.
      Sonnet.
- [ ] **Q37. After leaving an app, home pulls answer at once, interrupting the Now pill's
      flight.** Built (Q·E session): the Now proxy stands only at `Rest`; a pull or lift calls
      `NowBubble.interruptArrival()`, which hands the flight to `turnHome()`. Unverified. **Cause, probable:** `NowView`'s `isTouchable` holds `Region.Now` at `now.rest()`
      while `phase == NowPhase.Arriving`. The Now proxy covers the pill's rest on the canvas
      overlay for the whole flight, and a pull starting there never reaches
      `HomeScreen.pullGestures`. Confirm on the phone (which window takes the down), then let the
      flight be interrupted: a pull or a commit cancels or retargets `launchFlight` from its live
      pose, as `turnHome()` already does for a pill turning round. `NowView.kt` (`isTouchable`),
      `NowBubble.kt` (`arrive`, `launchFlight`, `turnHome`), `HomeScreen.kt` (`pullGestures`).
      Contracts: window (`Region.Now` proxy), motion. Opus.
- [ ] **Q39. Telegram media never reaches any pill.** Built (Q·E session): filtered in `attach()`
      and the listener's stand-in offer (`MediaControl.isIgnored`). Unverified. Telegram voice and video sessions reach
      `MediaControl` like any player. Drop `org.telegram.messenger` (and `.web`) sessions in
      `select()` / `attach()`, so Main, the satellites, the Now pill and the lock screen all
      follow. `Panels.kt:532` keeps a `SpeedToggle` for `media.app == "telegram"`, which becomes
      dead for Telegram: remove that half of the test. `MediaControl.kt`, `Panels.kt`.
      Contracts: state (Media mod eligibility). Sonnet.
- [ ] **Q38. The last music output persists in the Now pill and resumes even with the app
      closed.** Built (Q·E session): `Island.media` already kept the last song in memory; it is now
      stored (`Preferences.lastSong`), recalled at start (`Island.recallSong`), and a tap or play with
      no session resumes the stored package (`MediaControl.resume`). Unverified. When no session is offered, the Now pill shows the last song (title, artist, art,
      app) kept in `Preferences`. A tap resumes it: a media-button intent to the stored package
      (`ACTION_MEDIA_BUTTON` / `MediaBrowser` connect), which starts a closed player. **This
      reverses a ticked fix on purpose** ("The bubble expanded into the media mod with nothing
      playing", "Closing YouTube handed the bubble Spotify"). The persisted song is shown in the
      Now pill only and must never put Main into the Media mod. Keep it out of
      `select()`'s choice and publish it separately. **Shared:** `select()` with Q39, so filter
      Telegram before persisting. `MediaControl.kt` (`select`, `publish`, `command`),
      `Preferences.kt`, `Models.kt`, `NowBubble.kt`, `NowView.kt`. Contracts: state (Now's
      media face without a session; `states.md`), motion. Opus.

### Q·F — General (one session)

- [ ] **Q40. Warm-up on start, and an investigation of what degrades over a long run.** Built on
      the Q·F branch, unverified. **Measured 2026-12-07** on 0.11.11 with the process up 35 hours
      (`dumpsys meminfo`/`gfxinfo`, a heap dump after a forced GC, `dumpsys package dexopt`):
      - **No AOT code, ever.** The APK was `DEBUGGABLE` and its dex stood at `status=verify`. ART
        compiles a debuggable app to `verify` whatever is asked (`cmd package compile -m speed -f`
        answered Success and left `verify`) and saves no JIT profile for it, so every start ran
        interpreted and JIT-compiled with debuggable restrictions, and background dexopt never
        improved on it. This is the warm-up problem, and the likeliest long-run one too: JIT code
        is dropped and rebuilt as the code cache fills, while AOT code stays.
      - **Memory is not growing.** After GC: Java heap 22 MB; 252 bitmaps (170 launcher icons at
        168 px, 19 MB; ~30 pictures inside `Payloads`' 24 MB LRU; the 10 MB wallpaper); 21 view
        roots (stage, cover, proxies), 2 compositions, 0 WebViews, 0 dead `MediaController`s;
        `Island.glass` empty, `rowBounds` empty. The phone itself was at 9.3 of 11 GB with 6.7 GB
        of swap in use and 89 MB of ours swapped out, so a path untouched for a while can fault
        back in on its first frame; that is the device, not a leak.
      - **One unbounded cache:** `SamsungBlur.built` held 725 `SemBlurInfo`s, one per radius and
        corner pair ever passed through. Now an access-ordered map kept at 128.
      - **Small leftovers:** `MainBubble.rowTops`/`rowHeights` were never removed with their card
        (24 stale); `MediaControl.stop` never removed the active-sessions listener, so each
        service restart added one; `NowBubble.onCover` overwrote a running `away` timer without
        cancelling it, so the old one could still sling the pill off home. All fixed.
      - **No frame loop runs at rest:** 0 frames in 20 s on the keyguard. `Orb`'s loop lives only
        while search is shown; `LockSwipe.chaseGone` is cancelled by `reset`; the Dashboard's
        battery follow is cancelled on close. The pager's `beyondViewportPageCount = 8` keeps every
        page composed (4,000 layout nodes in the heap) but does not grow.
      - CPU: 63 min over 35 h (main thread 36, RenderThread 21), against SystemUI's 44 min over
        4.5 days; frames: 3.9% janky over the last 9 h, p90 8 ms, p99 25 ms.
      **Fix:** the debug build is `isDebuggable = false` (`app/build.gradle.kts`), so ART keeps
      profiles and background dexopt compiles the hot code, and the install is followed by
      `cmd package compile -m speed -f com.v.island` (`build-install.ps1`, `CLAUDE.md`), which
      takes effect from the next process start. `run-as` goes with debuggable, so
      `tools/dashboard-layout` reads the shifts from the layout dump, now written to the external
      files folder (`BubbleService.dumpLayout`). **Not built:** an off-screen pass over every
      stage at boot (compiled code and HWUI's on-disk shader cache already persist across starts,
      and an alpha-0 layer is never drawn, so it would compile nothing) and a baseline profile (a
      sideload only installs one through the `profileinstaller` dependency or a `.dm` file; the
      forced `speed` compile covers more). The day-long comparison against a fresh install is
      still to run once this is on the phone: `dumpsys gfxinfo com.v.island reset` after install,
      then `gfxinfo` and `meminfo` a day later. `app/build.gradle.kts`, `SamsungBlur.kt`,
      `MediaControl.kt`, `NotificationsFace.kt`, `NowBubble.kt`, `BubbleService.kt`,
      `tools/dashboard-layout/server.js`, `build-install.ps1`. Contracts: blur (pane infos), the
      layout tool's file path (mirrored in `server.js`). Opus.
- [ ] **Q41. The Dashboard volume slider steps by 1.** Built on the Q·F branch, unverified. Reported:
      it moves by 10. **Cause, measured on the phone (2026-12-07):** the guess that the read and
      the write disagreed was wrong; both were on the media stream's 15 public steps (`cmd
      media_session` says `[0..15]`, `getStreamMaxVolume` says 15). One UI's own slider moves on
      150 fine steps under them (`dumpsys audio`: `speaker: 3`, `remote_submix: 15h`), so
      one public step is ten of the phone's. **Fix:** `SystemToggles` reads and writes the fine
      scale through Samsung's `AudioManager.semGetFineVolume(stream)` /
      `semSetFineVolume(stream, index, flags)` by reflection (top = 15 × 10), and the level travels
      as a `Float` percent end to end (`Island.Actions.setLevel`, `BubbleService` intents,
      `DashboardView`'s drag with `LEVEL_STEP = 0.25`), since a whole percent is 1.5 fine steps
      and would still skip every third. The volume read moved out of the Shizuku shell into the
      process. V2's knee (`Dashboard.valueAt` / `positionOf`) is unchanged and still to walk
      together with this. `SystemToggles.kt`, `Dashboard.kt`, `DashboardView.kt`, `Island.kt`,
      `BubbleService.kt`, `Search.kt` (one `toFloat()`). Contracts: mirrored constant (one volume
      scale, 150, for the read and the write). Sonnet.

## Phase U — Dashboard, Now pill and notifications (2026-12-16)

One braindump batch, built in one session, none of it walked on the phone yet.

- [ ] Dashboard follows a vertical drag: each section on its own spring, the side the drag runs from leading (`Dashboard.stretch`, `STRETCH_*` in `DashboardView.kt`); the push up plays the whole leave by itself once it passes `PUSH_COMMIT` (32dp), with the finger still down, or on a throw.
- [ ] Dashboard's open Now pill grows up from the small one's bottom, as on home; the toggles rise with it.
- [ ] Home grid and page dots stand `NOW_OPEN_LIFT` (50dp) higher, clear of the open Now pill.
- [ ] Now pill: no skip buttons, title not retyped on open, tap never starts playback, shorter pause pull on the small pill.
- [ ] Main's player artwork unfolds in 340ms instead of 520.
- [ ] Notification center: clear and count beside the small Now pill and gone while it is open; the menu follows the pill's grow; cards run behind the bar and fade at the foot; system notices as icons with an opening card; no gap above a group's first bar.
- [ ] Lock screen: cards slid out of the band stay out of the unlock; the commit and the cards' flight carry the finger's flick (`LockSwipe.flick`).

## Phase U — unlock haptics, system notice pill (2026-12-17)

Built in 0.52.0, none of it walked on the phone yet.

- [ ] Lock: the unlock swipe and the sensor hold play a soft low-tick hum rising with the pull or the hold (`Haptics.startHum`, `LockSwipe.HUM_FLOOR`/`HUM_PEAK`), and the sensor hold's unlock plays a thud at 0.75 (`Haptic.Thud`) instead of the snap; the swipe keeps its snap at the threshold, and the Now pill's snap-back no longer plays a second snap on the release (0.52.1).
- [ ] Notifications menu: the system notice row stands 8dp lower (`SYSTEM_ICON_FOOT` in `MainBubble.kt`); a notice on the Now pill hides only the count (`isCountShown`), not the clear button.
- [ ] The notice pill stands centred on the small pill (`restBottom` in `NowBubble.kt`, the bottom on the height's curve in the menu), and the face folds about the drawn box rather than the target one, so closing it back into the Now pill no longer jumps (`NowView.kt`).
- [ ] Keyboard: . , ! ? ; : typed right after a space the keyboard added (a picked suggestion, an autocorrection, a shortcut) replaces that space and is followed by one (`isSpaceAdded`, `SPACE_TAKING_MARKS` in `KeyboardService.kt`, 0.52.2).
- [ ] Lock: quick sensor taps before a held unlock cancelled the clock's leave mid-way, so it came back half gone and still; a cover shown again resets the leave and replays the entrance (`LockFace` in `LockFace.kt`, 0.52.3).

## Phase S — the settings redesign (2026-12-17)

Built in 0.51.0, none of it walked on the phone yet.

- [ ] System is the start page, opened from the shield at the top right; its tabs stand on one page under headers that run a line to the right edge, as every group header now does. Its blue is lighter.
- [ ] The accent colour is a popup from the swatch left of the shield (`ColourPopup` in `SettingsApp.kt`).
- [ ] General: Main is Punch Pill, with the alerts moved in from Behaviour and a Type card holding the Punch Pill font, an Idle Mod font for Timer, Navigation and Torch and an Expanded Mod font for Media, Timer, Navigation, Transfer and the alert heading and text (`IDLE_MOD_FONTS`, `EXPANDED_MOD_FONTS` in `Preferences.kt`, `Appearance.idleType`/`expandedType`). Behaviour lost navigation; AI moved to System.
- [ ] Clock and Status: the pill switches are gone, Lock clock into pill is always on, the date format is a dropdown, Battery is its own card, and Status icons and Battery draw a demo of the status pill. Mobile data is split into Network (the bars) and Data connectivity (the type, `iconSizeGeneration`).
- [ ] Dashboard: Dashboard (backdrop, connections, toggles) and Modules (each module's position, size and font); the stats and connector fonts are gone.
- [ ] Keyboard: Try keyboard no longer crashes (its editor lives at the app's root). Setup & Vibration and Layout & Visuals; the keyboard switch has its own card, a new shortcut is typed at the top, Second characters are Swipe characters, Sizes are Keys, and Character positions lost its hint.
- [ ] Launcher: Home (the three grids, made-up apps) and Wallpaper (link home and lock, the image app), followed live by the home screen (`LauncherSettings.onChange`).
- [ ] Motion: Main is Punch Pill everywhere; the bar stays vertical, thickens 2.5 times while held, and the interpolator is a dropdown in the card's header.
- [ ] Every slider is horizontal under its card's name and thickens 2.5 times while dragged; − and + stand without circles; every font is a dropdown written in its own face; every clear and reset asks for a second tap, withdrawn by a touch anywhere else.

## Phase X — status bar, lock, widgets, clipboard (2026-12-17)

Built in 0.50.0, none of it walked on the phone yet.

- [ ] Status bar: the mobile bars stand before the generation with a 3dp gap, and the generation's ink is exactly as tall as the bars (`GenerationReading` in `Bubbles.kt`).
- [ ] Status bar: the generation's figure rolls like the clock, up on a step up, down on a step down.
- [ ] Status bar: the battery's outline is 1px thinner.
- [ ] Lock screen: the sensor hold takes 300ms (`HOLD_MILLIS`, was 200), the wallpaper creeps up while held (`LockSwipe.creep`) and the unlock slides on from there.
- [ ] Launcher: the Widgets sheet's outline follows its list's height however late the list arrives (`HomeSheet` reads its box as state); a search field at its foot filters by widget and app name, and the sheet stands over the keyboard.
- [ ] Keyboard: opening the clipboard and dragging its handle no longer resize the app underneath on every frame (`KeyboardState.insetReach`). ! 0.50.1: the handle drag read the panel's own growth as finger travel and jumped; the window stands at the tallest reach while the clipboard is open and the panel grows inside it (`panelTop`, the blur's top moved by `onPanelTop`). ! 0.50.3: pulled down past `CLIPBOARD_LEAVE` it closes back to the keys, and the whole top band is the handle so a pull beside it no longer closes the keyboard.
- [ ] Dashboard: the toggle row's Y in a call has its own setting for the expanded Now pill (`shiftTogglesCallOpenY`, 0.50.2).

## Phase K — the keyboard (2026-12-07)

Our own system keyboard, so nothing relies on the Samsung keyboard or Gboard: an
`InputMethodService` in this app (`keyboard/`), drawn in Compose. A floating, bordered panel
with Samsung's view blur (`SemBlurInfo`) behind the panel only, never the whole keyboard
window. Design and traps in `architecture.md` § The keyboard. One item per session.

- [x] **K1. The service and the floating frame.** !! Built in 0.13.0, unverified. Round two (0.13.1): the keyboard window is the full screen height, so the panel stood at its top under the status bar; it is anchored to the bottom (`Gravity.BOTTOM`). Round three (0.13.3): that did nothing, because the blur `View` at MATCH_PARENT measured itself to the window's full height and stretched the panel (the touchable region was the whole screen); it measures to zero unless handed an exact size. Round three also left search aimed under the status bar: `HomeState` kept the tallest keyboard height it had seen, the full-screen one; `settleKeyboard` now takes the height once the inset has held `KEYBOARD_SETTLE` 400 ms (0.13.4). `KeyboardService`
      hosts a `ComposeView` panel inset `PANEL_MARGIN` from the sides and the navigation bar; a
      plain `View` the panel's size behind it carries the blur (`BLUR_RADIUS`, corner `CORNER`).
      `onComputeInsets` reports only the panel: the app resizes to its top and the margins pass
      touches through. QWERTZ letters (10 columns; umlauts come with K2's swipe-down) and one
      symbols layer, shift once / double-tap lock / auto-capital at a sentence start, backspace
      repeating while held, enter as the field's action. Number and phone fields open on symbols.
      Enabled and selected over adb (`ime enable`, `ime set`). `KeyboardService.kt`,
      `Keyboard.kt`, `Keys.kt`, `AndroidManifest.xml`, `res/xml/keyboard.xml`. Contracts: window
      (insets, touchable region), blur. Opus.
- [ ] **K2. Swipe down for alternative keys.** !!!! Round six (0.15.3): no number row; the digits are the swipe down on q–p (~ on ü), @ moved to s and + to h so neither is lost, and the symbols page is back to four rows. Typing a swiped second character plays the Swipe vibration again on release, as well as when the swipe arms. Round five (0.15.2): Settings → Keyboard → Keys → Second characters is a small copy of the letters layer above a grid of 140-odd characters and None; tap a key, then a character. Changes are kept as a JSON object of key character to second character ("" for none) under `Preferences.KEYBOARD_ALTERNATES` (`Panel.setKeyboardAlternates`), a dot marks the Samsung default and picking it drops the change; `KeyboardState.alternateOf` reads them on the letters layer only, from `onStartInputView`. Round four (0.15.1): the letters layer copies Samsung's German keyboard: a number row 1–0 above the letters, and alternates @ + = / _ < > [ ] ~ on q–ü (none on e), / # $ % & * ( ) ! on a–ä (none on s and h), - ' ; : . , ? on y–m; the symbols layer gains a row % ^ ~ < > [ ] { } | so both layers stay five rows tall. Built in 0.13.5, unverified. Round two (0.13.6): the layout is the German one, 11 columns with ü after p and ö ä after l (shift and backspace 2 wide, space 6); alternates are 1–0 on q–p, @ ß # & - + ( ) / ' " on a–ä, * _ : ; € % = on y–m, ? on comma and ! on period. A Keyboard group in Settings picks the typing vibration (`KeyFeel`: Off, Tick, Soft tick, Click, Double; `Preferences.KEYBOARD_VIBRATION`) and its strength (`KEYBOARD_VIBRATION_STRENGTH`, 10–100%), read on each `onStartInputView`. Round three (0.13.7): eleven vibrations (`keyboard/KeyFeel.kt`: Off, Tick, Soft tick, Click, Double, Triple, Bubble, Rise, Fall, Spin, Thud, every primitive the S25 lists), chosen on a swipe strip; a tap on one plays it (`Panel.previewKeyboardVibration`) and a strength change plays the chosen one. Armed at `SWIPE_THRESHOLD` 22 below the press with a `Haptic.Toggle` tick, the gesture is read past the key's edge, and the pull springs back over 160 ms after release. Every key carries a second character drawn small
      in its corner; a press that travels down past a threshold types it instead (ü ö ä ß on u o
      a s, digits on the top row, punctuation on the rest). The second character slides down
      into the key's centre with the finger, the first fades. `Keys.kt`, `Keyboard.kt`.
      Contracts: motion. Opus.
- [ ] **K3. Clipboard like One UI.** Built in 0.13.8, unverified. `ClipboardHistory` (attached in the service's `onCreate`) keeps up to 40 unpinned clips plus every pinned one in the `clipboard` store, newest first with pinned on top; a copied text already there moves to the front, a clip marked `EXTRA_IS_SENSITIVE` (passwords) is never kept, images are copied into `files/clips/`. `Toolbar` (36 high) above the keys swaps the keys for `ClipboardPanel` at the same height: a three-column grid of 96-high cards (two columns of 64 until 0.36.0), favourites first and set off by a divider, a tap pastes (`commitText`, or `commitContent` through the `${applicationId}.clips` FileProvider when the field accepts the image's type, a `Haptic.Dismiss` when it does not), the star at a card's top right favourites it, a hold shows Favourite and Delete, and a red Clear all at the very bottom of the scroll, behind its own divider, drops everything but the favourites (it stood in the toolbar until 0.36.0). Text that runs out fades. `ClipboardHistory.kt`, `Clipboard.kt`, `Keyboard.kt`, `KeyboardService.kt`, `AndroidManifest.xml`, `res/xml/clips.xml`. A toolbar strip above the keys with a clipboard button
      opening a panel in place of the keys: history (text and images) from
      `ClipboardManager.addPrimaryClipChangedListener` — allowed because the default IME may read
      the clipboard — pinned clips kept on top, a tap to paste, a hold to pin or delete. Stored on
      the phone only. Contracts: window (the panel keeps the keyboard's height). Opus.
- [ ] **K6. Two-finger select-all-copy and paste.** !!!! Round five (0.15.10): the icon travelled `OVERLAY_TRAVEL` the pull's way and stayed there, off the centre; it now starts that far behind the pull and lands centred. Round four (0.15.7): the whole keyboard gives under the two fingers, as a bubble does under one: once armed it follows them `TWO_FINGER_GIVE` 40 dp (mirroring `DRAG_RADIUS` in `MainBubble.kt`) on the same rubber band, `give · past / (past + give)`, and on release springs home over `Durations.HOME` on `Curves.bubble`. Built in 0.13.9, unverified. Round two (0.14.0): fast typing rolls one finger onto the next key before the first lifts, which the gesture took as two fingers and consumed, losing both keys; it now engages only once every finger has travelled `TWO_FINGER_ARM` 16 the same way, and keys are cancelled and events consumed only from then. Round three (0.15.0): the pull is drawn (`TwoFingerOverlay`, `twoFingerPull` −1…1): a black shade over the keyboard deepening to `OVERLAY_SHADE` 0.6 with the fingers, and a copy icon (down) or paste icon (up) that comes `OVERLAY_TRAVEL` 36 the pull's way into the centre, pops when the gesture fires, holds `OVERLAY_HOLD` 260 ms and fades over `OVERLAY_FADE` 220 ms; it plays its own vibration (K7). A two-finger pull down anywhere on the panel selects the whole field and copies it, a pull up pastes (`performContextMenuAction` with `selectAll`, `copy`, `paste`), past `TWO_FINGER_TRAVEL` 40 with a `Haptic.Snap`. Read in `PointerEventPass.Initial` on the panel; once a second finger lands, `isTwoFingers` cancels whatever key the first one held (no character, backspace repeat stopped). `Keyboard.kt`, `KeyboardService.kt`. Contracts: touch. Opus.
- [ ] **K4. Text prediction.** !!!!!! Round seven (0.16.2): "wbats", "nixht", "firl" were missed: a diagonal neighbour cost 7.4 nats, past the ceiling, because the vertical spread was in key widths; it is now `SPREAD_DOWN` 0.45 rows and `SPREAD_ACROSS` 0.5 widths, ceiling 7. Deleting the last typed letter only reaches words that end there ("firl" no longer gives "first"), at most one edit under five letters and two from five, a corrected candidate pays `CORRECTED_COMPLETION` 0.8 per letter it adds past the typed ones (unless the cost stays under `CORRECTION_FREE` 0.4), `DOUBLED_LETTER` 1, and ae/oe/ue/ss spell ä/ö/ü/ß at `SPELLED_OUT` 0.5. de.txt gains Hallo, tschüss, tschüs, moin, servus, gehts, okay; en.txt lol. Tapped word: when the word at the cursor was not just typed (taps don't line up, or letters follow the cursor), the strip shows replacements for the whole word without the word itself; picking one jumps the cursor to the end of the next word after it that neither list nor `learned.json` (2+ uses, `KNOWN_COUNT`) knows, skipping all-caps and words beside digits, within `WRONG_WORD_REACH` 4000 characters. Autocorrect on space: an unknown typed word becomes the first suggestion when it leads the second by `CORRECTION_MARGIN` 1 nat and adds at most one letter; Backspace straight after puts the typed word back with its taps and keeps it as known (`Prediction.keep`). A 1×14 dp divider stands between suggestions. Checked on the PC by compiling `Prediction.kt` and `Keys.kt` against stub `Context` and `org.json` classes (scratch harness, not in the repo). Round six (0.16.0): a probabilistic engine instead of summed bonuses, no LLM. Score = ln P(word | context) − cost in nats. Touch: each letter tap is sent as a `Tap` (offset from its key's centre in key pitches and the row pitch) and scored against every letter by a Gaussian (`SPREAD_ACROSS` 0.42, `SPREAD_DOWN` 0.48 key widths), relative to the nearest, letters past `SPATIAL_CEILING` 6 dropped; per-letter aims learned from committed and corrected words (`AIM_RATE` 0.04, at most `AIM_LIMIT` 0.35, only taps within `AIM_REACH` 0.75). Search walks the sorted lists as a trie with substitutions, `MISSED_LETTER`/`EXTRA_LETTER` 3.6, `SWAPPED_LETTERS` 3, `DOUBLED_LETTER` 1.6, `MISSED_APOSTROPHE` 0.4 (im → I'm), `ACCENT` 0.8 (cafe → café); edits from three letters, budgets 1.5/4.5/7/9.5 by length, learned words searched the same way. Language model: table triple over pair over list frequency (absolute discount 0.75) per language weighed by the language share; the user's triple over pair over decayed word counts (Witten-Bell, half-life 20 000 words) at up to `USER_SHARE` 0.45 ramping with how much has been learned; `CACHE_SHARE` 0.05 for words already in the field (last 1000 characters, fading 0.97 per word); `NEAR_SHARE` 0.07 for content words the user wrote within 12 words of the ones in view (`near` in `learned.json`, 40 kept per word). Suggestions keep the dictionary's capitalisation (German nouns). Next letters are the posterior over candidates at temperature 2, and after a space the followers' first letters plus the list's first-letter distribution for the rest. `Prediction.kt`, `Keyboard.kt`, `KeyboardService.kt`. Round five (0.15.5): a word-sequence model. `tools/word-sequences/build.py` counts which words follow each word and each pair of words in Tatoeba (twice) and Leipzig web or news sentences, only over the word list's words and without Tom and Mary, and writes `dictionary/de.next.txt` (3.7 MB) and `en.next.txt` (5.4 MB): a word context keeps 8 followers if seen 8 times, a pair context 5 if seen 30 times. `Prediction` binary-searches the sorted lines; the context is the last two words of the current sentence, `<s>` standing for its start. Each language's chances are weighed by the language share, a pair context taking `TRIPLE_SHARE` 0.6 and the single word the rest, and a candidate gains `SEQUENCE_WEIGHT` 120 + 16·log2(chance) (never below 0). After a space the suggestions are the likeliest followers (the first capitalised at a sentence start) plus learned ones; what you type is learned for the word and the pair before it, sentence starts included. Round four (0.15.4): the language of what is being written is read from the last `CONTEXT_WORDS` 12 words before the cursor: each votes German or English by its frequency in each list (2^((frequency − 70) / 16)) and by the language a learned word was learned in, and the average (−1 English to 1 German, damped by one extra empty vote) adds ± `LANGUAGE_WEIGHT` 36 to every candidate of that language; a learned word is tagged with the language whenever the share is past `LANGUAGE_DECIDED` 0.3 (`learned.json` keeps it). The caps mode, the text read and the search moved to a `keyboard-prediction` thread with only the newest result applied, and learning reads the text there too, dropping the separator it was triggered by if the commit already landed. Round three (0.15.3): a tapped suggestion replaces the whole word at the cursor, the letters after it too (and one space after it, so the committed space is not doubled), not only the part before the cursor. Built in 0.14.0, unverified. Round two (0.15.0): a slip onto a neighbouring key lost the word ("hek" dropped "hello"); the search now walks the sorted list like a trie and may swap each typed letter for one within `NEIGHBOUR_REACH` 1.9 key widths on the letter layout (rows `ROW_PITCH` 1.45 apart), each swap costing its distance × `CORRECTION_PENALTY` 45, with no swap under two letters, `ONE_CORRECTION` 1.9 of distance under five and `TWO_CORRECTIONS` 3.8 from five on; learned words are matched the same way, and a word suggested a moment ago gets `STAY_BONUS` 60 while one more letter is typed so it stays put. The same scores weigh each likely next letter (`Guess.nextLetters`) for K11. `Prediction` loads `assets/dictionary/de.txt` and `en.txt` (the top 60 000 words of each AOSP LatinIME `*_wordlist.combined`, Apache 2.0, offensive and not-a-word entries dropped, `word<tab>frequency`) on a thread into one array sorted by lowercase key; a prefix is a binary search plus a scan. Score: frequency + 40 per time the word was typed + 80 per time it followed the previous word; words typed that are not in either list are suggested too. After a space the three most frequent followers of the previous word. The word is read from `getTextBeforeCursor` rather than kept as composing text, so a moved cursor never desynchronises it; a tap deletes the typed part and commits the word and a space. Learned on space, enter, punctuation and a tap, saved to `files/learned.json` when the keyboard hides; nothing is suggested or learned in password or no-suggestion fields, nothing learned with `IME_FLAG_NO_PERSONALIZED_LEARNING`. Shown in the toolbar beside the clipboard button, the first one brighter, a long word fading at the end. `Prediction.kt`, `Clipboard.kt`, `Keyboard.kt`, `KeyboardService.kt`. Three suggestions in the toolbar strip from a bundled
      word-frequency dictionary (AOSP LatinIME lists, Apache 2.0) plus word pairs learned from
      what is typed, stored on the phone; a tap replaces the word being composed
      (`setComposingText`). German and English (decided 2026-12-07): both dictionaries searched at once, ranked by frequency and what was typed before. Opus.
- [ ] **K5. Shizuku setup.** Partly done in 0.13.7 without Shizuku: the Keyboard group's VAD/OS Keyboard switch (`KeyboardSwitch`) enables the service component, adds it to `enabled_input_methods` and makes it `default_input_method` through the granted WRITE_SECURE_SETTINGS, keeping the previous default in `KEYBOARD_BEFORE`; Off gives that back and disables the component. Left: disabling the Samsung keyboard. Shizuku is installed (`moe.shizuku.privileged.api`); not done in 0.14.0 because a disabled Samsung keyboard leaves the switch's Off with no keyboard to return to, so it waits on the user's call. A Settings row that enables and selects the keyboard through the
      Shizuku shell (`ime enable`, `ime set`) and disables the Samsung keyboard
      (`pm disable-user com.samsung.android.honeyboard`) so it cannot come back, with the reverse
      to restore it. Sonnet.
- [ ] **K7. A vibration per kind of touch, and a clearer Settings.** Built in 0.15.0, unverified. Five vibrations, each a feel and a strength: Keys, Space and cursor, Function keys (shift, backspace, enter, the layer and clipboard buttons), Swipe down (the second character, and the close pull crossing its distance) and Two-finger copy and paste. `FeelFor` in `KeyFeel.kt` names each kind's pair of preferences (`KEYBOARD_VIBRATION*`); `KeyboardState.feels` holds the built effects, read on each `onStartInputView`; a held backspace plays the Function keys feel for every character or word it deletes. Settings: the Keyboard group has Vibration, Keys and Colours sections; a vibration is a row reading feel · strength that opens to the feel strip (a tap plays it, `Panel.previewKeyFeel`) and a strength slider that plays it when let go. Every numeric slider: name, value and Reset on one line over − track +, a detent tick (`Panel.tickHaptic`) per step or twentieth of the range and a firmer one at the default and the ends, a rubber-band stretch past the ends, − and + repeating faster while held, Reset shown only off the default. Colour rows fold to swatch, name, hex and Reset and open to the wheel with brightness (and opacity) nested. `KeyFeel.kt`, `Keyboard.kt`, `KeyboardService.kt`, `Clipboard.kt`, `Preferences.kt`, `MainActivity.kt`, `panel.html`. Contracts: mirrored constants (`KEY_FEELS`, the preference keys). Opus.
- [ ] **K8. How the keys look.** Built in 0.15.0, unverified. Key height 34–64 dp (`KEYBOARD_KEY_HEIGHT`, 46), where the character and the second character sit (`KEYBOARD_CHARACTER_X/Y`, `KEYBOARD_ALTERNATE_X/Y`, dragged on a sticky preview of three keys at twice their size, the middle one pressed), and the colours: keys with opacity, characters, second characters, tap outline with opacity. `KeyLook` is built from the preferences on each `onStartInputView`; function keys take the key colour at `FUNCTION_SHARE` 0.45 of its opacity, a pressed key is white 16 % over its colour with an `OUTLINE_WIDTH` 1.5 outline, and a pulled second character slides from its own offset to the character's. 0.44.0: three more colours, each defaulting to the old white — function keys (`KEYBOARD_FUNCTION_COLOR`, the marks and labels of shift, backspace, enter and the symbols key), the clipboard icon (`KEYBOARD_CLIPBOARD_COLOR`, both marks of the toolbar button) and the most probable word (`KEYBOARD_SUGGESTION_COLOR`, the first suggestion). Every Keyboard tab opens with its own Try keyboard card: a button over a zero-size editor, so the keyboard opens without a visible field. `Keyboard.kt`, `KeyboardService.kt`, `Preferences.kt`, `panel.html`. Contracts: mirrored constants (the preview mirrors `KeyCap`). Opus.
- [ ] **K9. Editing gestures.** Built in 0.15.0, unverified. Backspace held vibrates per deletion (K7). Shift + Backspace deletes words: shift held, or tapped once by hand just before; trailing spaces go with the word (letters, digits, apostrophes) or with a run of punctuation, a selection is deleted whole, and it repeats every `WORD_REPEAT_INTERVAL` 180 ms. Space held and slid moves the cursor one character per `CURSOR_STEP` 10 dp once it has travelled `CURSOR_ARM` 14, with the Space feel per step, and then types no space; with shift held (in either order) or tapped once before, it selects from where the cursor was. A shift used as a modifier does not toggle when it lifts. `Keyboard.kt`, `KeyboardService.kt`. Contracts: touch. Opus.
- [ ] **K10. Pull down to close.** Built in 0.15.0, unverified. A press on the panel's top edge (its padding and the toolbar, `PANEL_PADDING + TOOLBAR_HEIGHT`) that moves down past the touch slop, more down than sideways, drags the panel down with the finger (`panel.translationY`, set by the service); let go past `CLOSE_DISTANCE` 72 dp and the keyboard hides (`requestHideSelf`), short of it the panel springs back. Crossing the distance either way plays the Swipe down feel; a tap on a suggestion or the clipboard button is untouched until the finger moves. `Keyboard.kt`, `KeyboardService.kt`. Contracts: window, touch. Opus.
- [ ] **K11. The predicted key grows.** Built in 0.15.0, unverified. Key touches are hit-tested once on the panel (`detectKeyTouches` → `KeyTouches.keyAt`) instead of by each key: a touch inside a function key is that key; anywhere else the nearest key within `KEY_REACH` 24 dp wins, a letter's distance shortened by its next-letter weight (K4) × `KEY_GROW` 14 dp, so the likeliest next letter takes up to 8 dp of each neighbour past the 6 dp gap, and a touch in a gap or the padding still lands on a key. Only the touch area grows; nothing is drawn bigger; function keys are never taken. `Keyboard.kt`, `Prediction.kt`, `KeyboardService.kt`. Contracts: touch. Opus.
- [ ] **K12. A pressed key pops up above itself.** ! Round two (0.15.4): a cancelled gesture (two fingers, the close pull) left keys pressed and their pop-ups showing, because `cancelAll` released each key while the touches were still listed; the list is emptied first. Vibrations are played from a `keyboard-vibration` thread so the blocking vibrator call no longer delays the press frame. Built in 0.15.2, unverified. Every pressed character key shows a bigger copy of itself (`KeyPopups` over the rows): `POPUP_WIDEN` 6 dp wider each side, rising `POPUP_RISE` 48 dp above the key (the top row reaches into the toolbar, exactly its 36 dp plus the padding and gap), solid over `popupBase` with the tap outline, the character at 32sp; it shows the second character once the swipe down is armed. Fades in over 40 ms and out over 120 ms; it draws only, so touches still go to the keys. `Keyboard.kt`. Contracts: keyboard look. Opus.
- [ ] **K13. Suggestions scale in character by character.** Built in 0.15.6, unverified. `ScalingWord` draws each suggestion as one text per character, keyed by the word up to that character, so letters a slot keeps from its previous word stay put and only new ones animate: alpha 0→1 and scale `CHARACTER_SCALE_FROM` 0.6→1 over `CHARACTER_RISE` 160 ms, each new character `CHARACTER_STAGGER` 18 ms after the one before. A word wider than its slot starts at the left edge and fades out at the end. `Clipboard.kt`. Contracts: keyboard look. Opus. *Built in 0.17.0, unverified on the phone.*
- [ ] **K14. The close pull follows the finger.** Built in 0.15.7, unverified. The pull moves the keyboard's own view (`panel.translationY`), so the touch read in its coordinates lost whatever the keyboard had already moved and the keyboard trailed the finger by about half. `KeyboardState.panelShift` records the shift applied, and both the close pull and the two-finger pull add it back to their travel; one `panelHome` job returns the keyboard, so neither gesture's return fights the other's. `Keyboard.kt`, `KeyboardService.kt`. Contracts: touch. Opus.
- [ ] **K15. Auto capitalisation and function key widths in Settings.** Built in 0.15.8, unverified. Settings → Keyboard → Typing → Auto capitalisation (`KEYBOARD_AUTO_CAPITALISE`, on by default) gates the caps-mode shift in `refresh`; off, shift only changes by hand. Keys gains Shift, Backspace, Space, Symbols key and Enter widths (`KEYBOARD_*_WIDTH`, in tenths of a letter key; defaults 2.0, 2.0, 6.0, 1.5, 1.5), read by `KeyLook.weightOf`, which the rows, the pop-ups and the touch boxes all measure with, so what is drawn and what is hit stay the same. Both apply from the next time the keyboard opens. `Keyboard.kt`, `KeyboardService.kt`, `Preferences.kt`, `panel.html`. Contracts: mirrored constants (the preference keys). Opus.

## Phase T — the typing engine (2026-12-08)

What the big keyboards do, and what ours still lacks. Gboard decodes with a lexicon, an n-gram
model and a Gaussian spatial model, searched as one beam over omissions, insertions,
transpositions and an optional space ([FST decoding](https://arxiv.org/abs/1704.03987)); it
personalises key centres and spreads, backing off to the general model until a user has given
enough taps ([spatial personalization](https://arxiv.org/abs/2209.11311)); it measures itself
by replaying simulated typing and counting word errors, not by perplexity
([Remulation](https://research.google.com/pubs/archive/43272.pdf)). The iPhone grows the likely
key's touch area but anchors every key's own centre so a key can always be hit
([key-target resizing](https://www.microsoft.com/en-us/research/publication/usability-guided-key-target-resizing-for-soft-keyboards)),
shows the typed word in quotes beside the correction, marks an autocorrected word and lets a
tap on it bring the original back. Failed autocorrection is the largest source of typing
frustration ([Alharbi & Stuerzlinger, GI 2022](https://graphicsinterface.org/proceedings/gi2022/gi2022-16)),
so a correction must be sure, visible and one tap from undone.

Ours (K4, 0.16.2) already has the Gaussian touch model with learned aims, the trie search with
edits, the mixed n-gram model, autocorrect on space with Backspace undo, tap-to-replace and
key growth (K11). The order below is the stable one: measure first, so every later change is
judged by numbers on the PC before it reaches the phone. One item per session.

- [ ] **T1. A typing bench on the PC.** Turn the scratch harness that checked 0.16.2 into
      `tools/typing-bench/`: compile `Prediction.kt` and `Keys.kt` with the Gradle cache's
      Kotlin compiler against stub `Context` and `org.json`, replay held-out sentences (Leipzig,
      never the ones the tables were built from) as simulated taps — Gaussian noise around each
      key, plus omitted, doubled, swapped and space-adjacent slips at measured rates — and
      report word error rate after autocorrect, wrong autocorrections per 100 words, top-3
      suggestion hit rate, keystroke savings, and the 50th and 99th percentile guess time. A
      run writes one line per version to `tools/typing-bench/results.md`, so a change that
      makes it worse is seen before install. Needs `Prediction` free of Android: the
      `Context` reads move to `KeyboardService` (assets and the learned file handed in as
      streams). This is the one test harness in the project and needs the user's yes, since
      `code-quality.md` says there is none. Contracts: none on the phone. Opus. *Built in 0.17.0, unverified on the phone:* 200 sentences written for the bench (never in the tables), Gaussian noise 0.2 key widths across and 0.17 rows down, 1 % missed, 0.5 % doubled and swapped letters, 1.5 % missed spaces, 1 % c/v/b/n for space. Before Phase T: 11.0 % word errors from 18.4 % typos, 1.6 wrong corrections per 100 words, 3 right words broken, p99 26 ms.
- [ ] **T2. Sure corrections only.** Replace the 1-nat margin with a calibrated decision:
      autocorrect when P(correction) / P(typed as it stands) clears a threshold tuned on T1 for
      at most 1 wrong autocorrection per 200 words. Never correct: a capitalised word
      mid-sentence (a name), anything holding `@`, `/`, `.` inside, digits, URLs, an all-caps
      word, or a word the user reverted once (`refused` pairs in `learned.json`, never
      corrected again). Fields with `TYPE_TEXT_VARIATION_URI`, `EMAIL_ADDRESS` or `FILTER`
      suggest but never correct. `Prediction.kt`, `KeyboardService.kt`. Opus. *Built in 0.17.0, unverified on the phone:* tuned to 1.5 nats over the second and over −16 nats for the typed word; 0.5 wrong per 100 words, none broken. Known words are corrected only to a spelling variant of themselves (im → I'm). A capital mid-sentence counts as a noun, not a name, in German context, since the list holds nominalised verbs only in lower case.
- [ ] **T3. The correction is visible and one tap from undone.** While a correction is about
      to happen, the strip shows the typed word in quotes as the last slot (tapping it keeps it
      and remembers it, like the Backspace undo), and the correction in the first, brighter
      slot. After a correction the corrected word is held as a composing region
      (`setComposingRegion`) for `CORRECTED_MARK` 1.5 s so the app underlines it; a tap on it
      within the session offers the original first, then the alternatives (a per-field list
      of committed corrections with their positions, dropped when the text moves). The
      suggestion tap and the Backspace undo share one `revert`. `KeyboardService.kt`,
      `Clipboard.kt`. Contracts: keyboard look. Opus.
- [ ] **T4. Space slips.** The decoder treats space as optional and as a tap: an unknown run
      ("thisis", "ichbin") is split into the most likely words by the n-gram model, and a
      tap on c/v/b/n between two known word halves ("thisbis") is read as a space. German
      compounds the lists lack ("Donaudampfschiff") count as known when they split into two
      or three known nouns with an optional linking s, so they are neither flagged by the
      wrong-word jump nor autocorrected ([compounding](https://arxiv.org/abs/2201.06469)).
      `Prediction.kt`. Measured on T1 before and after. Opus. *Built in 0.17.0, unverified on the phone:* separable verbs and regular German verb forms of a listed word count as known too, because the list lacks most second-person and imperative forms and corrected them away.
- [ ] **T5. The previous word is still open.** When the word after a correction makes the
      corrected one unlikely ("in the **form** of" after "fomr"), the engine re-scores the
      last two words together and may swap the previous correction once, never a word the
      user typed exactly or picked. Gboard's decoder does this through its beam; ours keeps
      the last committed correction and its alternatives. `Prediction.kt`,
      `KeyboardService.kt`. Opus. *Built in 0.17.0, unverified on the phone:* 2 nats over the kept correction; on the bench 5 swaps, 4 right.
- [ ] **T6. Anchored key growth and personal spreads.** K11's growth gets an anchor: a touch
      inside the inner 60 % of a drawn key is always that key, however likely its neighbour.
      The touch model learns a spread per key as well as an aim (running variance, backing off
      to the general spread until a key has 50 taps), and taps are weighted by how fast they
      came (a tap under 120 ms after the last is noisier). Aims and spreads are shown nowhere
      and reset with the learned words. `Keyboard.kt`, `Prediction.kt`. Contracts: touch.
      Opus. *Built in 0.17.0, unverified on the phone:* the personal spread scales the general one by the measured spread over a typical 0.2 key widths, kept between 0.7 and 1.5 times.
- [ ] **T8. The user stays in charge of what it learned.** A long press on a suggestion asks
      to forget it (it leaves `learned.json` and is never suggested again unless typed twice
      more); a word is learned only after `KNOWN_COUNT` uses and never from a password,
      `NO_PERSONALIZED_LEARNING`, URL or email field, nor from pasted text. Settings → Keyboard
      gains Clear learned words. `Prediction.kt`, `Clipboard.kt`, `KeyboardService.kt`,
      `Preferences.kt`, `panel.html`. Sonnet. *Built in 0.17.0, unverified on the phone:* the long press turns the slot into Forget, a tap on it forgets; the setting is Settings → Keyboard → Typing → Learned words, which needs no preference.
- [ ] **T9. Fast on every key.** The first letter still scores ~14 000 entries (30 ms on the
      PC). Keep the previous key's candidate set and only re-score it when a letter is added;
      store the word lists as one binary file (sorted keys, frequencies, a trie index)
      written by a tool next to `word-sequences`, loaded without parsing. Target from T1:
      99th percentile under 8 ms on the phone, logged once per field to `IslandBubble`.
      `Prediction.kt`, `tools/`. Opus. *Built in 0.17.0, unverified on the phone:* a cached child index for trie nodes over 16 words, flat cost tables instead of boxed maps and a linear top 8 instead of sorting every candidate: p50 1.6–1.8 ms, p99 7.7–9.6 ms on the PC between runs. The binary word list was not built: attach takes 0.44 s on the PC on the prediction thread; the phone logs both to `IslandBubble`.

- [ ] **T10. Grammar in the suggestions.** Asked 2026-12-08: how words are formed and the tense in use. *Built in 0.17.2, unverified on the phone:* `Grammar.kt` gives participles, infinitives, past forms and subject agreement small bonuses from the sentence; regular German verb forms and noun compounds are built when the list lacks them. Bench unchanged (9.1 % word errors, 0.5 wrong corrections per 100 words). `Prediction.kt`, `Grammar.kt`. Opus.
- [ ] **T11. The cursor slide clicks per word, softly; Backspace does not stop the next correction.** Asked 2026-12-08. *Built in 0.17.2, unverified on the phone:* one soft tick when the cursor reaches a word, none per character or over spaces; Backspace after an autocorrection no longer keeps the word, so space corrects it again. `Keyboard.kt`, `KeyboardService.kt`. Sonnet.
- [ ] **T12. Text shortcuts, keyboard transparency, the cursor up and down, vibration in 1 % steps.** Asked 2026-12-08. *Built in 0.18.2, unverified on the phone:* Typing › Text shortcuts replaces a shortcut on space and Backspace takes it back; Colours › Transparency sets the panel tint's alpha; sliding up or down on space moves a line per 28 dp; the strength dials step by 1. `panel.html`, `Preferences.kt`, `MainActivity.kt`, `Keyboard.kt`, `KeyboardService.kt`. Sonnet.
- [ ] **L1. Lock-screen cards blur out across the fade; the bar scrim 20 % shorter.** Asked 2026-12-08. *Built in 0.18.3, unverified on the phone:* through each fade band a card's glass is three strips whose blur follows the fade (`glassPieces`), `BLUR_PANES` 24 and `Island.glass` a list per owner; `BAR_SCRIM_REACH` 0.8. `NotificationsFace.kt`, `Bubbles.kt`, `Island.kt`, `BubbleService.kt`, `Stage.kt`. Contracts: blur, window. Opus.

A neural model stays out until T1 shows the n-gram model is what limits the word error rate;
then the step is a small on-device LSTM rescoring the top 20 candidates, never generating
text ([neural search space](https://arxiv.org/abs/2410.15575)).

## Phase S — Settings (2026-12-08)

- [ ] **S1. Settings rework.** ! Asked 2026-12-08: a more dynamic navigation at the top, no background slices, view-by-view staggered entrances, Settings split into General (Colour, Main, Clock and Status, Behaviour) and Dashboard, a grouped layout, half-circle sliders with min and max under them and an entry between. *Built in 0.18.0, unverified on the phone:* six screens (Keyboard and Motion got their own, since neither belongs to General or Dashboard); icon tabs at the top where the current one grows to show its name under a gliding marker, a group row below that jumps and follows the scroll; titled groups of hairline-divided cards; switches for on/off settings; every number a dial (`buildArc`) dragged along its band or typed in; fonts and status icons sit with the bubble they style, alerts and AI search under Behaviour. `MainActivity` hands the page the status and navigation bar heights (`Panel.readInsets`, `window.onInsets`) so the top navigation clears the status bar. Round two (0.18.1): − and + back under every dial, repeating while held; only the thumb drags and the band takes a clean tap, so a swipe across a dial no longer sets it. `panel.html`, `MainActivity.kt`. Contracts: mirrored constants (`TAB_GROW` ↔ the active tab's `flex-grow`), none of the preference keys changed. Opus.
- [ ] **S2. Settings in Compose, the gallery's navigation, one bar for every number.** ! Asked 2026-12-14: the settings app set up as VADOS Gallery is, its nav bar and transitions an identical copy, and every arc dial replaced by one bar on the left driving whichever property box is picked, + above it, − under it, the picked name and a reset under the boxes. *Built in 0.31.0, unverified on the phone:* `MainActivity` is a `ComponentActivity` drawing `settings/SettingsApp.kt`; the bottom glass pill is the gallery's `NavBar`/`SectionBar` (wash sliding lead-then-trail, label grown 1.06, accent on the cut), screens change by the gallery's section cut (out 120 ms, in 260 ms from 1/40 below on the back curve) and cards land in the gallery's entrance cascade; titles sweep in with the gallery's `LabelReveal`. Every run of numbers in a card is one `PropertyEditor` (`Controls.kt`); fonts, vibration strength and colour brightness/opacity use it too. Glass is drawn with a `GraphicsLayer` copy of the content blurred under the pill instead of the gallery's haze, so no Compose upgrade reaches the overlay. Round two (0.31.1): the Motion screen is Compose (`MotionScreen.kt`: the previews drawn on a canvas, every knob a property box) and `panel.html` is deleted; the ground is darkest and cards and controls lighter in front of it; two property boxes per row; Dashboard is cyan (#00C8FF) instead of General's green; the nav glass's dark veil is 10 % instead of 45 %; group titles are in the screen's accent. `settings/*.kt`, `MainActivity.kt`, `Tuning.kt`. Contracts: mirrored constants (`Tempo` ↔ the gallery's `Motion`, `FIELDS` ↔ `Preferences.kt`), no preference keys changed. Opus.

## Content marking

Added 2026-08-28.

- [x] **Time and dates highlighted like a marker, light blue.** `.time` in `pill.css`, `TIME_PATTERN`
      in `js/mods/notification.js`. German formats, since the phone is German: `27.08.2026`, `27.08.`,
      `14:30`, `3. September`, ISO. Deliberately only concrete tokens — "heute" and "morgen" are time
      words too, but a highlighter drawn over every one of them stops meaning anything.
- [x] **Money highlighted like a marker, yellow.** `.money`, `MONEY_PATTERN`. Symbol either side,
      because both are written: `7,80€` and `$5.00`. The symbol is part of the match — a bare number
      is not money.
- [x] **Google apps in Google colours, except Gmail.** `AppStyles.kt`. Calendar, Drive, Photos,
      Keep and Maps now wear the same treatment Wallet does — each app's own primary as the flat
      accent for the nine places in `pill.css` that can only take one colour, and the shared
      four-colour gradient for the two that can take more. Gmail is off Google yellow and on its
      own product red: of all the Google apps it was the only one already wearing a Google colour,
      and it is the one that was asked not to.
      **This settles the open question below as reading 2**, which is what Wallet had already
      shipped as — accent *and* gradient, rather than accent alone. It is five lines to revert if
      the other reading is wanted.

### The Google item's open question, as answered

Answered by what shipped: reading 2, accent plus gradient, which is what Wallet was already
carrying. The paragraphs below are kept because the *measurement* in them is still the reason —
`--app-accent` is read into `color`, `border-color`, `background` and `border` at nine sites, and
a gradient cannot go into `color` or `border-color` at all. That is why the treatment is two
values rather than one, and why any future identity that is genuinely several colours has to
carry both.

### Open question on the Google item

Gmail is currently `#fbbc04`, which *is* Google yellow — so today it is the one Google app already
wearing a Google colour, and the ask is to take it off. Two readings, and they build differently:

1. **Each Google app gets its own official brand colour** (Drive green, Calendar blue, Maps
   green-blue, Photos multicolour), and Gmail is excluded — keeping something of its own, presumably
   its red `#EA4335`, or a neutral.
2. **All Google apps share one four-colour Google treatment** — a gradient or a multi-stop accent
   across blue/red/yellow/green — and Gmail alone stays flat.

Reading 2 is the harder one, and now measured rather than guessed: `--app-accent` is read into
`color`, `border-color`, `background` and `border` at **nine sites** in `pill.css`. A gradient cannot
go into `color` or `border-color` at all without rewriting each of them, so the four-colour treatment
is not a colour change — it is a change to how the accent is consumed everywhere. Wallet was shipped
under reading 1 for that reason; it is reversible if you want reading 2.

Google Wallet is now in `AppStyles` beside Gmail. Whichever reading wins, the rest of the item is
adding the other Google apps that actually notify — Calendar, Drive, Photos, Keep, Maps.

Worth noting the two features meet: a Wallet notification is a payment, so `7,80 € bezahlt bei REWE`
gets the yellow money marker inside a Google-blue bubble without either feature knowing about the
other.

---

## Working rules

- One item at a time; name the contracts it touches (state, motion, window, blur, mirrored constant)
  before editing.
- Docs change in the same task, never afterwards.
- **Everything pushes to `claude/ios-dev-plan-progress-xnyhqr`.** `main` is never pushed to.
- A move never travels with a fix — one thing per commit, each independently revertable.
- Load-bearing comments travel with their code; most record a platform trap that cost an afternoon.
- Fix the cause, not the caller: the same bug is usually live in every sibling routing through the
  same function.


---

## What Phase A and B actually found

Three of these were not the bug that was reported, and are worth remembering as a class.

- **The camera corridor existed in one place only** — the alert head row — and in none of the
  resting states, which are the ones parked over the hole for hours. Discord's name looked
  centred because the call face was three flat children under `space-between`, so "midway
  between the avatar and the clock" *is* the middle of the bubble.
- **`meltBy` measured the canvas as one line.** The lock bubble is nearly full-width at the
  bottom, so against anything on the row it reported a gap of most of the screen negative,
  pinned the deviation at its ceiling, and welded the row into one bar for as long as the
  keyguard was up. Nobody reported this; it fell out of auditing B2's coverage.
- **The blur on the locked bar was a disagreement, not a failure.** The host clears every pane
  at screen-off because a transparent view goes on blurring; the page kept believing the panes
  were there and said nothing on wake, since `sendBlurFrame` dedupes and the geometry was
  identical. "Sometimes" was whether anything moved while the phone slept.

And two near-misses worth the same memory: `#now.pressing` already existed at 1.08 further down
the file, so a second rule would have been dead on arrival; and `#battery-face` had a `gap`
that would have quietly won on source order and put its reading back over the camera.
