# Releases

What changed in each feature version. Planned work is in `.claude/docs/roadmap.md`. Patch versions (x.x.1, x.x.2 …) are fixes and small adjustments; they are folded into the feature version they belong to. `RELEASE_NOTES.md` holds only the text of the latest release.

## 0.52: Unlock haptics, steadier system notice pill (0.52.0–0.52.3)

- The unlock swipe and the sensor hold hum up to the unlock; the sensor hold ends in a soft thud, the swipe in its click.
- The system notice row stands lower, the clear button stays while the Now pill wears a notice, and the notice pill opens and closes about the small pill's centre without its face jumping.
- Keyboard: punctuation typed after an added space takes that space's place.
- Quick sensor taps before a held unlock no longer freeze the lock clock half gone.

## 0.51: Settings redesign (0.51.0)

- System is the start page from the top right, with the accent colour as a popup beside it; the tabs are regrouped (Punch Pill, Modules, Setup & Vibration, Layout & Visuals, Launcher's Home and Wallpaper).
- Each mod has its own idle and expanded font, the status icons have a live demo, and mobile data is sized as Network and Data connectivity apart.
- Horizontal sliders, dropdowns for fonts, the date format and interpolators, and a second tap for every clear and reset.
- Try keyboard no longer crashes.

## 0.50: Status bar network reading, slower sensor unlock, widget search, smooth clipboard (0.50.0–0.50.3)

- The mobile bars stand before the network type, which matches their height and rolls its figure like the clock; the battery outline is thinner.
- The sensor hold to unlock is longer and lifts the wallpaper while held.
- The Widgets sheet follows its list's height and can be searched.
- The clipboard grows and is dragged smoothly, its handle following the finger, and pulled down it returns to the keys.
- The toggle buttons have a Y in a call for the expanded Now pill too.

## 0.49: Taller clipboard, steadier Now pill, connector-style edit buttons (0.49.0)

- The clipboard history grows the keyboard and can be pulled taller with a handle.
- The Now pill keeps its place in the Notifications menu and after the back gesture closes the search keyboard; the trash sits on the system notice row.
- Holding an app in the drawer stays in the drawer until it is dragged.
- The lock screen enters fresh after a quick lock and wake.
- The edit buttons look like the Dashboard's connection buttons, and menus blur home lightly.

## 0.48: Wallpaper preview, Home and Lock wallpapers, debug notifications (0.48.0–0.48.2)

- The picked wallpaper is previewed full screen exactly as it will be set, with Cancel and Set pills at the bottom.
- The Wallpaper sheet switches between the Home and Lock wallpapers and can link them.
- Debug mode shows six made-up notifications in the Notifications menu.
- The Notifications menu darkens the screen behind it like the Dashboard.
- Launcher sheets are more opaque with one steady dim behind them, and the image app is chosen in the Settings app's Launcher section.
- The app is renamed VAD/OS, and the project moved to VADITIM/VADOS-ANDROID on `main`.

## 0.47: Launcher debug mode and the wallpaper image app (0.47.0–0.47.1)

- A debug mode fills home and the drawer with made-up apps on their own layout, for recording the launcher.
- The wallpaper is searched for in a chosen image app, VADOS Gallery by default.
- A short push up on the Dashboard plays its whole leave without waiting for the finger to lift.

## 0.46: Launcher sheets grow out of the Now pill (0.46.0–0.46.1)

- Editing home darkens it with a plain overlay instead of redrawing it.
- The launcher sheets hand the Now pill over in phases, face out, body grown, parts in, and shrink back into it on close or as the drag bar is pulled.
- 0.46.1: the Now pill keeps its home place when the Notifications menu opens; the notice icons sit under it.

## 0.45: Settings arrows and per-state Dashboard positions (0.45.0–0.45.1)

- Expandable settings rows carry a turning down arrow, the page subtitles are gone, and the Connections picker stands two to a row as in the Dashboard.
- The weather rows reveal one after another, and the toggle buttons and the Now pill have their own position while the Now pill is expanded.
- 0.45.1: the system notice icons in the Notifications menu stand centred and lower without pushing the Now pill; a Now pill tap under the menu does not vibrate; closing a notice on the pill no longer throws it sideways.

## 0.44: Keyboard colours and Try keyboard on every tab (0.44.0)

- Function keys, the clipboard icon and the most probable word each take their own colour.
- Each Keyboard tab has a Try keyboard card that opens the keyboard without a text field.

## 0.43: The Now pill in the Notifications menu and the launcher sheets (0.43.0–0.43.4)

- The Now pill joins the Notifications menu, slung out of Main away from home, with the system notices as icons under it; a tapped notice widens the pill and shows on its face, and a tap on the pill opens it.
- The launcher sheets are the Now pill itself, settling with a bounce, their name above them and a drag bar on top; their parts and the widgets come in one after another, and the Widgets sheet eases its height (0.43.1).
- The sheets stand at the screen's foot whatever size the Now pill is (0.43.2), and swipe gestures chosen in One UI are taken as the app's navigation mode at the service's start instead of being undone (0.43.3).
- The app applies the navigation mode only when it is changed in settings, never at the service's start; the sheets always grow from the screen's foot, and their bounce swells the whole sheet instead of cutting its glass (0.43.4).

## 0.42: Chrome-style settings, undone (0.42.0–0.42.1)

- The settings app was restyled after Chrome's menu (0.42.0) and put back to its previous look (0.42.1).
- The home edit buttons no longer crash the launcher's sheets, stand just above the Now pill over a more saturated home, the Dashboard pulls from anywhere eligible, and the empty battery is a dark well (0.42.2).

## 0.41: Navigation mode, network bars and more tiles (0.41.0–0.41.2)

- Settings, General, Behaviour switches between One UI gestures, three buttons and three buttons with the bar hidden, through Shizuku; a hidden bar comes back when the bubble service stops.
- 5G, 3G and 2G connection buttons, live mobile signal bars, faded missing bars and battery, and a stacked weather with Fahrenheit (0.41.1).
- The live generation replaces the 5G/3G/2G buttons, with non-standalone 5G read from the display override; twelve more toggles and six more connections from One UI's tiles (0.41.2).

## 0.40: Moving Dashboard, Now pill and notification center (0.40.0–0.40.10)

- The Dashboard's sections follow a vertical drag on staggered springs; a push up closes it past a distance or on a throw.
- The open Now pill grows up from the small one in the Dashboard as on home; home's grid stands clear of it.
- The Now pill loses its skip buttons, keeps its title on open, never starts playback on a tap and pauses on a shorter pull; Main's artwork unfolds faster.
- The notification center's clear button and count stand beside the small Now pill, the cards follow the pill's grow, run behind the bar and fade at the foot, and system notices are icons that open their notice.
- Group bars sit flush under their card; cards slid off the lock screen stay out of the unlock, which carries the finger's flick.
- The idle Now pill stands one small pill higher on home, the lock screen and in the Dashboard, its dock corners with it (0.40.1).
- The Dashboard follows a drag frame by frame, bouncing down and fading each section out on a push up; lost widgets rebind themselves; the edit actions are circles in the Now pill's fill with ring labels, spreading out of the middle; home and the drawer share one grid with the dots above the Now pill, and the open Now pill stands at the screen's foot (0.40.2).
- The Dashboard drops back under the lifted Now pill, its open pill stands at the screen's foot, and Wi-Fi bars sweep in and out from left to right (0.40.3).
- The closed Now pill drops half a small pill, status marks sweep when they change, the toggles hold still under an open Now pill, the Dashboard settings move every section, and the connection picker shows icons and offers nine more One UI tiles (0.40.4).
- The weather line on the lock screen and in the Dashboard ends with the wind speed and a wind glyph (0.40.5).
- The settings pickers look like the Dashboard's buttons, and the toggle row is chosen there too, apps included (0.40.6).
- The accent stands open beside its brightness bar, the weather puts its temperature above the condition, the launcher corners shrink into the screen corners, and the idle Now pill keeps the dock's height without the launcher (0.40.7).
- The status battery shows power saving with a yellow leaf, cuts its percentage out of the fill, and takes its own font (0.40.8).
- The weather centres its temperature under the punch hole between its glyph and a wind glyph that follows the speed, a push up plays the Dashboard's leave under the finger while a pull down takes the Now pill along, editing home darkens it, and the launcher's sheets grow out of the Now pill and blur only what is behind them (0.40.9).
- A sideways pull on home or in the drawer tugs the apps nearest the finger, which spring back on release, and the corner apps play the grid's motions (0.40.10).

## 0.39: Launcher widgets, menus and sheets (0.39.0–0.39.1)

- Widgets have truly rounded corners, survive a provider that is not ready and a launcher restart during setup, can be resized by handles and reopen their own settings.
- The hold menu and the edit bar are icon capsules that pop out fast, the menu from the finger towards the side with room and clear of the Now pill.
- Launcher settings and the widget picker blur home, animate in and out, and use segmented grid choices.
- 0.39.1: the status battery percentage is smaller and medium weight instead of bold.

## 0.38: Transfer only on Main (0.38.0–0.38.3)

- A transfer that restarts while its face is shown plays in afresh rather than standing invisible in a wide Main.
- The dashboard's transfer bar is gone.
- 0.38.1: the wifi icon is whole again (only straight-edged icons are rounded); the Bluetooth charge bar is thinner and hugs the glyph; the hotspot icon is redrawn.
- 0.38.2: the download panel puts the name and buttons at the top and a taller bar at the foot, with the reading above it; a long name shrinks to fit.
- 0.38.3: the Bluetooth charge bar sits in the icon's own margin instead of pushing it right.

## 0.37: Rounded icons and a fuller status bar (0.37.0)

- Notifications rise in counted from the lowest card present, so a short list arrives at once.
- No slashed wifi on the dashboard; Bluetooth, USB, hotspot and focus mode each take their own status slot, Bluetooth at the far left, its device charge a two-pill bar beside it.
- Every icon is drawn with rounded corners.

## 0.36: Settings rows with icons and a favourites clipboard (0.36.0)

- Settings numbers are compact rows, one per line: icon, name, value at the far right. Opening rows keep their value at the far right too.
- Keyboard → Keys can open and close the keyboard in place; character positions move only after a hold; choosable characters are grouped by kind, with many more symbols.
- The clipboard is a three-column grid of taller clips with a favourite star on each, favourites on top behind a divider, a hold for Favourite or Delete, and a red Clear all at the bottom.

## 0.35: Dashboard battery without the bolt (0.35.0–0.35.3)

- The weather line starts its sweep at half the entrance, ahead of the other readings.
- The dashboard battery has no bolt; charging shows as livelier bubbles that grow, sway, catch a highlight and burst at the fill's edge. Its cap stays white on a cable.
- Temperature sits under the battery on the right; on a cable the time to full and the wattage stand above it, one per row, right-aligned.
- The clear/restore mods button at the top right is gone.
- The connection buttons are centred on the sliders.
- 0.35.1: cards slid out of the lock screen's band stay off-screen under the unlock pull, rest instead of following it, and the rest follow on a stiffer spring with less lag.
- 0.35.2: a released unlock pull flies the cards on into the bubble as the same spring at the speed they had, instead of a staggered flight from rest, and slid-out cards no longer slide back in as the list leaves.
- 0.35.3: the released cards keep the pull's own outline curves on the way into the bubble, so they no longer squash flat the moment the finger lifts.

## 0.34: Battery percentage (0.34.0–0.34.1)

- A Battery percentage toggle in Clock and Status writes the level across the status battery in place of the bolt and exclamation marks: white, orange at 20 %, red at 10 %.
- 0.34.1: the number is sized to the cell and cut out by a thin gap rather than drawn huge with a coloured outline.

## 0.33: Swiped groups (0.33.0–0.33.2)

- Each settings screen is a pager of its groups, swiped left and right, with a second glass bar above the section bar naming them; cards, controls and borders are a little darker.
- 0.33.1: rows that open a body under them (colour wheels, keyboard rows) unroll down from their top rather than out of the top-left corner.
- 0.33.2: the nav glass is the darkest layer (#0A0A0A) and the background a little lighter (#131313).

## 0.32: Main pill tuning (0.32.0–0.32.1)

- Motion has a Main pill group: Now merging into Main, a mod opening, a mod closing and a second mod joining each have their own duration, overshoot and wobble numbers, with a preview.
- The navigation glass sits between the background and the cards in shade, with a fifth of the blur; the battery's exclamation marks are smaller.
- 0.32.1: each Motion card's slider stands beside its preview, the property boxes and interpolators run under them, the per-card reset gave way to the picked property's reset at the bottom left, and headers and labels are bigger.

## 0.31: Gallery navigation, one bar for numbers (0.31.0–0.31.2)

- The settings app is Compose with VADOS Gallery's bottom navigation, screen cut and card cascade; the Motion screen followed in 0.31.1.
- Every number is a property box driven by one bar on the left with + above, − below and a reset beside the picked name.
- Making the keyboard the default walks Samsung's enable, confirm and pick steps one tap at a time without secure-settings access (0.30.2).
- The Motion screen is Compose too and the old page is gone; the ground is darkest under lighter cards; two boxes per row, accent group titles, a cyan Dashboard and a clearer nav glass (0.31.1).
- The navigation glass is 90 % opaque under a card-grey veil (0.31.2).

## 0.30: One-press defaults (0.30.0–0.30.1)

- System › Access sets the app as the default launcher and keyboard in one press, through Shizuku or the system's one-tap prompt (0.30.0).
- The status battery wears one exclamation mark at 20 % and two at 10 %, the way it wears the bolt on a cable (0.30.1).

## 0.29: Everything kept, screenshot paste (0.29.0–0.29.9)

- The backup keeps every store, learned words and clipboard images; it restores once all-files access is granted, even after the app started.
- The settings set until 0.26 are applied on the first start whatever the access.
- A two-finger swipe up on the keyboard pastes the newest screenshot or copied image where the field takes images.
- Home's icons overflow the grid while they settle in after an unlock, and home plays its entry as soon as the keyguard goes, under the sliding lock wallpaper (0.29.1).
- Locking closes everything open in the bubble and on home; the stand-in waits for home to be in front; a repeated post no longer slides in twice; a conversation's card shows its newest message first (0.29.2).
- Pulling the lock cards past an end no longer slides one out, and leaving an app quickly still plays home's exit (0.29.3).
- The backup is never written over when it cannot be read, replaces the old build's file, and logs what it did (0.29.4).
- Settings can be saved to and imported from a file in System › Backup; an unlock into an app shows the app, not home's wallpaper (0.29.5).
- An unlock into an app settles its destination once as the slide starts and never plays home's entry under it; an app gone while locked unlocks cleanly into home (0.29.6).
- Locking mid go-home finishes home under the lock instead of leaving a recents card; search closed right after leaving an app no longer jumps or reopens the keyboard (0.29.7).
- Backspace deletes in search opened right after leaving an app (0.29.8).
- Home coming up drops the app's last screenshot, so a lock mid go-home never unlocks with the app over home (0.29.9).

## 0.28: Lock flick and pull, steady lock menu (0.28.0)

- The menu keeps its room with many system notices: they show three rows and scroll.
- Lock cards no longer slide in from the side on wake.
- On the lock screen a quick flick scrolls the cards; a slow pull opens a card, and a slow pull on the opened card opens the lock menu.
- Opening the lock menu keeps the cards in view where they are; older cards slide in from the left above, newer from the right below; scrolling up stops where the newest stood on wake.

## 0.27: Settings outlive a reinstall (0.27.0)

- Settings, tuning, the home layout and learned words are mirrored to `Documents/Dynamic Bubble/` and restored on a fresh install.
- The settings set until 0.26 are seeded once when no backup exists.
- Releases sign with a kept key when the `DEBUG_KEYSTORE_BASE64` secret is set.

## 0.26: Lock cards slide, open whole (0.26.0)

- A fingerprint unlock keeps the lock cards' layout and only fades their text.
- An opened card stands whole with its actions and is centred.
- A cut card never fades its first line.
- A lock pull opens the card, then shifts the list down until the menu snaps open.
- Cards leave and enter the band sideways, left at the top and right at the bottom.

## 0.25: Leaving the lock menu, three cards, group dividers (0.25.0)

- With the lock menu open a swipe up closes it first and then pulls the unlock.
- The wake veil blurs the lock wallpaper lightly.
- Three lock cards always stand; an opened card shrinks the others to a line and keeps its actions in view.
- An upward pull always closes an opened card.
- A group opens behind a divider named for its app, its cards fading in from the top under it.

## 0.24: Menu and lock screen as one entry (0.24.0)

- The menu's cards enter on the lock screen's wake entry, bottom up; system notices rise with them as small cards; the menu's foot stands above the Now pill.
- A card's height eases both ways as it opens and closes; actions are filled capsules rising in one after another.
- On the lock screen a short pull opens a card and a longer one the menu, whose cards slide off the screen's edges instead of fading and end above the Now pill.
- The wake veil reads dark again, the dimmed cards' blur panes fading with them.

## 0.23: One Notifications menu (0.23.0)

- The menu's cards rise in from below, top to bottom, the lock screen's own entry, instead of dropping out of Main as liquid.
- An arrow on each card's right opens and closes it; closed cards are held to a set height in the menu and to a third of the room on the lock screen.
- A pull down opens a card only while the list cannot scroll; the side swipes are gone.
- On the lock screen a pull down opens the menu over the clock, bringing in the cards that stood behind it.

## 0.22: Wake to the lock screen (0.22.0 – 0.22.6)

- **Wake to the lock screen** (a Behaviour › Alerts toggle, off by default): a dark arrival lights the lock screen instead of the always-on alert; lock cards always rise from below, bottom first; overflowing cards fade over one card's height without blurring; a slower, deeper wake fade (0.22.0). Focused cards smaller, without the darker fill and with an animated app name, the others sinking as they fade with no blur left behind; a dark veil over everything but the waking notification until the first touch; a same-app arrival shot from the Now pill into the newest card with a pop (0.22.1); no blur pane left under cards fading past the clock or the sensor (0.22.2); the clock-side fade starting lower and shorter (0.22.3); no Alert on the lock screen, arrivals rising into the cards, and cards at least 60 % in view standing whole with the ones behind hidden (0.22.4); hidden cards no longer blocking the unlock swipe (0.22.5); alerts dropped on lock, a silent call wave vanishing, the symbols key back to letters after a symbol, and lock cards held to a third of the room so three stand (0.22.6).

## 0.19: Lock-screen notification pills (0.19.0)

- **Lock-screen notifications as pills** (a Behaviour › Alerts toggle, off by default): Now-pill-shaped notifications a fifth larger than the small Now pill, icon left, sender and a content preview right, the app's colour along the bottom edge; a tap grows one to full width with the whole content and pushes the others aside, a swipe down on it shows Open, its actions and Dismiss (0.19.0).

## 0.18: Settings rework (0.18.0 – 0.18.5)

- **Settings rework:** General and Dashboard split out of Settings, with Keyboard and Motion as their own screens; navigation at the top with growing icon tabs and a group row that jumps and follows the scroll; titled groups of hairline-divided cards and switches; every number a half-circle dial with its minimum and maximum under it and a typed entry between; the background slices replaced by a row-by-row staggered entrance (0.18.0); − and + back under every dial, and only the thumb drags so a swipe across a dial scrolls instead of setting it (0.18.1); text shortcuts, keyboard transparency, the space slide moving the cursor up and down a line, and vibration strength in 1 % steps (0.18.2); lock-screen cards blur out in steps across their fades instead of ending in a hard line, and the bar scrim reaches 20 % less far (0.18.3); Samsung's status-bar Do Not Disturb icon hidden by the app on every start (0.18.4) and its call chip through the status bar's disable flag over Shizuku (0.18.5).

## 0.17: Typing engine (0.17.0 – 0.17.2)

- **Typing engine (Phase T):** a typing bench on the PC (`tools/typing-bench/`) that replays held-out sentences as simulated sloppy taps and scores every change; autocorrect only on a calibrated margin, never for names mid-sentence, addresses, words after digits or symbols, address fields, or a word once taken back; the pending correction first in the bar with the typed word quoted last, the corrected word underlined for 1.5 s and a tapped corrected word offering the original; missed spaces and c/v/b/n hit for space split into words, German compounds, separable verbs and regular verb forms counted as words; the previous correction swapped once when the next word contradicts it; anchored key growth, per-key spreads and quick taps trusted less; Forget on a held suggestion, learning only after two uses and never from pasted text or address fields, and Clear learned words in Settings; a cached trie index and flat cost tables for p99 under 8 ms on the PC (0.17.0). The sensor hold unlocks the way the swipe does, through `UnlockActivity`, so Samsung's own lock wallpaper no longer fades out after the slide (0.17.1). One soft click per word while the cursor slides, Backspace after an autocorrection no longer stopping the next one, suggestions leaning to the tense and the subject in use, with regular German verb forms and noun compounds built when the list lacks them (0.17.2).

## 0.16: Prediction engine (0.16.0 – 0.16.5)

- **Prediction engine:** a noisy-channel engine without a neural model: Gaussian touch model on real tap positions with learned per-letter aim, a trie search with missed, extra, doubled and swapped letters, apostrophes and accents, and a language model mixing the sentence tables, the user's own word, pair and triple counts with decay, a cache of the field's words and learned word associations (0.16.0); search Enter outside AI mode goes to the web instead of the model (0.16.1); diagonal slips, umlaut spellings, autocorrect on space with Backspace undo, replacements for a tapped word that jump on to the next misspelled one, and dividers between suggestions (0.16.2); lock screen cards held between the clock and the sensor, fading past either edge behind the clock and the Now pill instead of wrapping the clock, and their fade mask no longer left stale after a wake (0.16.3); the fingerprint unlock slides once without the lock wallpaper coming back, and an unlock into an app slides the app in instead of home's wallpaper (0.16.4); the fingerprint plays the swipe's slide instead of fading the lock wallpaper (0.16.5).

## 0.15: Keyboard gestures and looks (0.15.0 – 0.15.11)

- **Keyboard gestures and looks:** a vibration and strength for keys, space and cursor, function keys, the swipe down and the two-finger gesture, with a held backspace vibrating per deletion; key height, character positions dragged on a live preview, and key, character and tap outline colours; Shift + Backspace deletes words, a held space slides the cursor and with shift selects; pulling the top edge down closes the keyboard; the two-finger pull shades the keys under a copy or paste icon; neighbour-key typos keep their word suggested and the likely next letter's touch area grows; Settings in sections with folding rows and detent sliders (0.15.0); a number row and Samsung's German alternates on the letters (0.15.1); second characters chosen per key in Settings and a pop-up above the pressed key (0.15.2); the number row dropped for digits on the swipe down, a vibration when a swiped character is typed, and suggestions replacing the whole word at the cursor (0.15.3); stuck pop-ups fixed, prediction and vibration off the main thread, and German or English chosen from the sentence (0.15.4); a word-sequence model from Tatoeba and Leipzig sentences for next words and ranking (0.15.5); suggestion characters scaling in one after another (0.15.6); the close pull following the finger and the keyboard giving under two fingers (0.15.7); an auto capitalisation switch and widths for Shift, Backspace, Space, the symbols key and Enter (0.15.8); home's unlock started and held by the lock cover itself until the wallpaper copy has gone (0.15.9); the two-finger icon landing centred (0.15.10); the lock cover kept away after it has left for an unlock until the screen goes off, so a fingerprint unlock slides out once, and the Dashboard's weather in after 80 ms instead of 160 ms (0.15.11).

## 0.14: Keyboard prediction (0.14.0)

- **Word suggestions:** German and English suggestions in the keyboard's toolbar from bundled AOSP word lists plus the words and pairs you type, next-word suggestions after a space; two-finger copy and paste waits for both fingers to move so fast overlapping taps type (0.14.0).

## 0.13: Keyboard (0.13.0 – 0.13.9)

- **Own keyboard:** a system keyboard in the app, floating and bordered, with Samsung's blur behind the panel only, QWERTZ and symbols, shift and caps lock, sentence capitals and a repeating backspace (0.13.0); anchored to the bottom of the screen (0.13.1); an unlock whose release and fingerprint carry home's wallpaper on rising over a still lock wallpaper, with softer blurs, a stand-in that sharpens as it goes and home's unlock waiting for it (0.13.2); the panel only as tall as its keys, so it really sits at the bottom and no longer takes the whole screen's touches (0.13.3); search's remembered keyboard height comes down as well as up, so the pill sits above the keyboard again (0.13.4); the notification cards under the unlock pull become the liquid pill themselves instead of fading over a second one growing inside them (0.13.5).

## 0.12: Braindump Q (0.12.0 – 0.12.24)

- **Phase Q in one batch:** the orb's slower ring-by-ring leave with its label un-typing; the AI chat reworked (wave replies, shaped messages, copy, enlarge and shrink, send flight, shared blur, checks with a Checking ring, all-core inference); the lock screen's hold, clock rise, travelling art, pop-in first, tap flood and AOD filter; the launcher's right-to-left sweep, still Now pill, dipping pull-down with wallpaper zoom, staggered dots, pill pull-down closing search and a found-app hold menu; the Now pill's still-lift Remove return, interruptible arrival, no Telegram and a persisted last song; an ahead-of-time compiled build without long-run leaks and a volume slider that steps by 1 (0.12.0); AI chat messages that pop into place, a + that no longer crashes, an orb 16 dp higher whose leave follows the close (0.12.1); a Now pill at home's height on the lock screen and in the Dashboard, the Dashboard dropping with it but for the weather line (0.12.2); a first pull to search after a launch that aims at the remembered keyboard instead of bouncing (0.12.3); a Now pill that leaves at once for recents and a home that recedes as it goes (0.12.4); a media-only Now pill with skip swipes, a still-timed growing scrub wave and a hold that slings at once (0.12.5); an app that grows out of the Now pill on a hold and retracts into it on the way home (0.12.6); the launcher's second round: a row-by-row sweep from the bottom right, a subtler landing lift, drawer icons scaling out into search, popping page dots, a kept drawer page, still menu dots and a fading, wiggling find highlight (0.12.7); a Now pill on Media rather than the alarm that picks up songs at once (0.12.8); an Animations tuning page with live previews for the Now pill's flights and app morphs and the launcher's springs and recede (0.12.9); that tuning as an Animations tab in the app with true-to-scale 9:16 previews, the Now pill's search and open springs apart from the launcher's, and an unlock that lifts the lock screen off while home zooms into place and its icons settle (0.12.10); that unlock playing on every unlock onto home, a preview lock clock where and as the real one stands and leaves, and sticky, grid-free previews that restart at once on a tap (0.12.11); lock cards that each follow the unlock pull as their own spring toward Main, shrinking by how far they have really come while it is held, and motion simulated rather than played as a rule for everything after (0.12.12); a fingerprint unlock that plays the unlock too, and a lock wallpaper whose rounded bottom edge rises with the pull over home's (0.12.13); a Main that stays a pill instead of shrinking to a circle while the Now pill flies into it (0.12.14); an unlock slice that springs after the pull's distance and speed without limit, a blur crossing from home's wallpaper to the lock's, and a lock wallpaper that slides out past the top on every unlock instead of fading (0.12.15); a slide-out that no longer ends on a black frame (0.12.16); lock cards that merge into Main as liquid while the unlock is held, just as on its release (0.12.17); a home wallpaper stand-in at home's own zoom and blur that no longer fades, no lock wallpaper flash on a fingerprint unlock, unblurred cards while the pull is held, and no "Nothing waiting" (0.12.18); an Animations tab whose previews stop under the status bar, with its numbers as a grid of tiles with vertical sliders (0.12.19); a home wallpaper stand-in that leaves as soon as home's unlock plays, so the lock wallpaper slides off over the real home (0.12.20); Animations previews that halve as they pin, and settings containers the full width of the screen (0.12.21); a home wallpaper stand-in that goes the frame the lock wallpaper has slid past the top (0.12.22); Animations previews under their numbers, scrolling with the page (0.12.23), with the interpolator below them (0.12.24).

## 0.11: Dot Matrix (0.11.0 – 0.11.11)

- **The orb as the AI's face:** a state label under it, Starting and Thinking, in the symbol typewriter (0.11.0); a still orb while idle, spikes while starting and bubbles while thinking (0.11.1); an orb riding the chat's top edge, its dots bouncing into place (0.11.2); a leave dot by dot, pushed out and pulled into the centre from the outermost in (0.11.3); the label above the orb in Clash Semibold (0.11.4); an orb that turns while idle, dots that move together and bounce off the chat's top edge, and a leave from where the orb stood (0.11.5); fewer spikes while starting (0.11.6); a focused lock-screen notification standing under a clock spread into one line, with a larger icon, a blurred wallpaper, the Now pill kept, a 0.2 s hold and a circular unlock target, an app opened from the lock screen slinging the Now pill straight into Main, every launcher app launch revealing the app's content from a 9:16 window at its icon, and a search found row whose changed icons pop in from random turns with fast-scrambling names, APPS / FILES filters and a fold-away on close (0.11.7); a lock-screen focus whose blur snaps, whose clock reads HH:MM, whose card text grows and whose focus ends on any tap or pull down (0.11.9); a smaller focused icon, a centred HH:MM line and a focus without lag (0.11.10); a faint black veil fading in place of the focus blur (0.11.11).

## 0.10: llama.cpp (0.10.0 – 0.10.8)

- **On-device AI on llama.cpp:** the user's Gemma 4 E4B Uncensored GGUF in place of LiteRT-LM, a 1-minute chat, a pull down that always opens search, a chat that folds away with the close, and an unlock snap-back without a jump; the original LiteRT Gemma kept beside it, swapped by a ⇄ pill in the chat's header (0.10.1); chat messages in containers from the top, a smooth new chat, a leave without re-wrapping, and an orb that pops in from its middle and swells out before falling in (0.10.2); a Now pill on home that no longer goes deaf after quick swipes, a press that keeps its face still, and one row of page dots for home and the drawer (0.10.3); no crash on closing the drawer, and a faster orb that always breathes (0.10.4); a lock-screen unlock hold on a focused notification that always works and takes 0.12 s (0.10.5); the same hold on the fingerprint spot with no notification focused (0.10.6); a send button in the chat and an Ask placeholder that types itself out on input (0.10.7); a Now pill that stays tappable after leaving search (0.10.8).

## 0.9: VADOS Home (0.9.0 – 0.9.24)

- **Launcher:** home pages with a dock, apps and widgets lifted and carried on a grid, a pull-up app drawer in pages, and a pull-down search that calculates, sets timers and alarms, finds apps and files and answers with Gemini Nano on the phone. Kotlin 2.4 for the Gemini Nano library (0.9.1 – 0.9.2); an All files row in Settings for the lock wallpaper, and the Dashboard layout page saving its values as the app's defaults (0.9.3); an AI services setting with Gemma 4 E4B on the phone in place of Gemini Nano, and new default settings (0.9.4); Main scaling down in place instead of ringing the punch hole, a Debug call slider setting and the current settings as defaults again (0.9.5); finger-driven pulls that pop the grid out and the drawer in, a Now pill dock with corner apps, search over black with accent rays, a found row and Enter on the leftmost, AI on demand with toggle, level and settings actions, folders, and grid size settings (0.9.6); the overlay's own Now pill on home, pulls that change the view at the threshold, the drawer closing upwards, and search grown out of the Now pill (0.9.7); a lower search field with a clean landing and a longer pull threshold (0.9.8); the Dashboard transfer strip without the file name, and Clock and Status staying put while the transfer panel is open (0.9.9); Gemma loaded on the first question instead of on every search (0.9.10); asking with "?" into a field docked above the keyboard, and the Now pill slung only for apps opened from home (0.9.11); a chat with Gemma that remembers, with a new-chat + and a grip to expand it to full height (0.9.12); app names circling their icons, a pull down that gathers the home screen and pops it away spinning, and a typed placeholder (0.9.13); a dot-matrix orb in search that bubbles while Gemma answers (0.9.14); search closing into the pill with a bounce, a search/AI switch on the glyph, the orb inside the expanded chat, and the pull-down gather from the drawer (0.9.15); a chat drag that follows the finger, an orb that stays put in AI mode with the chat flowing around it, and a placeholder that types back out (0.9.16); the orb fixed at the top with the chat stopping below it, and an AI note above the chat (0.9.17); AI mode kept across closing search (0.9.18); a higher orb, a taller expanded chat and the AI note moved under the field (0.9.19); a still taller chat and a smaller note in the gap under the field (0.9.20); search docked like the chat and one pill with the Now pill, a full close on the home gesture without the centre blur (0.9.21); a bottom-up sweep between home and the drawer, Remove in the Now pill, a bounce on unlocking onto home, and a search pull that aims at the keyboard (0.9.22); one spring from a long unlock pull to home (0.9.23); a search pull that always rises (0.9.24).

## 0.8: Compose (0.8.0 – 0.8.24)

- **Native rebuild:** the bubble, Dashboard, Notifications menu, player and mods now run in Jetpack Compose instead of the WebView canvas; `compose` is the main branch. Notifications groups drag open with stacked layers, Dashboard sliders merge into a screen-centred hold, connection buttons rotate-pop, the clock's seconds are tightened, Main covers the punch hole while it bounces home, and the player's timeline wipes in beside a popping equalizer.
- **Main's circle (0.8.1):** the punch-hole circle is a fixed ring around the camera at Y 6 that no longer follows the size or Y settings, and a live mod keeps its pill while the Notifications menu is open.
- **Phase W (0.8.2 – 0.8.11):** the Alert is its own card dropped out of Main at the menu's top row, Main growing back after it, and a live mod's pill bouncing as it shoots the Alert or the menu out, and a swiped-away Alert shooting faster and deeper into Main; under the Dashboard Status's readings turn out before its actions pop in; one row per system notification with a ticking timer, row taps, actions pulled down from a row's icon and pushed back up on it, a finger-following group pull, "Open link" and a name/time header; separate Main and side-bubble placement settings without an X offset; charging stops at full; off-white status ink and lifted Wi-Fi glyphs; the Now bubble swipes like the player; swapped Dashboard toggle colours; each Dashboard group shifted live from a local adb page (`tools/dashboard-layout`), the toggle row with one height for an expanded Now pill and one for a closed one; the next alarm, uptime with running apps and the moon phase, first a Stats carousel and then the Dashboard Now pill's swiped tabs beside media, with previous/next buttons in its player (0.8.15) and its enter and leave flown by its leading icon with a magnetic snap from and to Main's own glyph or media's satellite slot (0.8.16 – 0.8.19), every tab expandable with more readings and the weather's condition named (0.8.19), the Battery pill sized from the same page, and the battery's temperature, charge rate and time to full typed under it, scrambling only on opening and closing, with the percentage centred and tinted (0.8.12 – 0.8.13); the call mod's timer replaced by a soundwave that moves only while you speak (0.8.18); a Mod width setting for how much Main grows while a mod is live (0.8.20); Main kept in place while the Dashboard is open, the Now pill's tab dots under it, and the layout page given a draggable phone (0.8.21); Main swelling as the Dashboard opens and a slower Now pill flight (0.8.22); toggle heights for an expanded Now pill and for a call, a promoted mod travelling into Main, a satellite popping in as the Now pill comes home to it, and a curved leave (0.8.23); the V/AS mark dropped from the Dashboard and the Now pill tabs looping (0.8.24); NFC, USB and Quick Share connection buttons in a taller grid that scrolls in a loop, shown and ordered from Settings → Connections (0.8.27); on the lock cover a top-left ticking clock, the date line under the punch hole, cards from the sensor to the top fading as they rise, the Now pill at its Dashboard height, a full-resolution wallpaper, and no right-edge pull on the notifications (0.8.29); the clock stacked hours over minutes, lighter frosted cards and a fade below the floor (0.8.30); the lock clock in Turnaround and a tick at the ends of the Dashboard sliders (0.8.31); the lock clock higher, in even-width figures with a blurred roll, and cards that are no longer cut off when swiped or pulled, fading sooner and blurring with distance (0.8.32); lock cards gone at the clock's bottom edge with a faint blur, no shortened card height, a scroll that snaps to the top or bottom, and actions pulled down from either edge of a card (0.8.33); the lock list scrolling freely again with momentum instead of snapping back to an end (0.8.34); long lock cards fading at their height cap instead of being sliced, and a lock list that scrolls from under the clock (0.8.35); a slower lock scroll that settles on a card edge, drags on any part of a card scrolling, and a longer fade at a long card's foot (0.8.36); lock cards in the pills' own fill dropping out of Main on wake and homing on unlock, the Now pill slinging out on every wake, and nothing animating when the screen goes off (0.8.37); the lock cards' edge pull back, a lighter fade blur, a longer bottom fade without sliced cards, and only the visible cards dropping on wake (0.8.38); a tapped lock card held up under the top with a pill at the fingerprint sensor, opening once unlocked, cancelled by a second tap, and a held pill unlocking when extended unlock leaves the sensor idle (0.8.39); the lock clock rolling in figure by figure and the date line rising in a character wave, the tapped card held at the bottom of the screen and a smaller, iconless reader pill a little above the sensor (0.8.40); the lock screen held back under the always-on alert, lock cards rising in from below on wake, the clock's carried figures rolling right to left, a shorter unlock swipe, a tighter Now catch that spreads Main, a random sling curve, and a stale clear-button window in the bottom right corner removed (0.8.41); the unlock snap's full bounce back and system notice icons held until their pill lands (0.8.42); lock cards wrapping around the clock as they scroll up, and a lighter fade only at the status bar (0.8.43); cards cut around the clock rather than narrowed, and a bottom fade only right above the Now pill (0.8.44); a cut that grows with the scroll and a Now pill notch, card content moving around them, a full-screen lock list with a longer pull and a staggered bounce at its ends, unlock from the bottom edge only, and edge gestures passed through (0.8.45); the Now notch on every card and following the pill, blur ending where the fades begin, a tappable Now pill on the lock screen, and a 25 ms bounce stagger (0.8.46); the Now pill popping and unrolling where it stands on wake instead of slinging out of Main, the Dashboard on the lock screen leaving it standing, and a status bar wake entrance with a typed clock, an unrolling Main and status icons popping in with a random spin (0.8.47); a bigger, tighter lock clock with the date above it, unlock from anywhere again, an unlock pull that shrinks and closes up the clock, waves the date and weather out and draws the Now pill back like a slingshot, and cards passing over the clock (0.8.48); on the pull the clock's seconds opening as the hours and minutes close, the date and weather leaving after the snap, the Now pill shedding its readings and narrowing as it is drawn and relaxing when held, and the notifications rising and shrinking toward Main instead of fading (0.8.49); the drawn Now pill following the finger and narrowing around its middle, an unlock swipe that also starts on cards at the list's end, and card content fading past the snap (0.8.50); the date rising with the clock and the weather barely, the clock's figures rolling out from the seconds to the hours instead of fading, and the drawn Now pill no longer drifting left (0.8.51); the lock wallpaper revealed from black on every wake by a feathered ellipse growing from 20 % above the bottom (0.8.52), replaced by a quick fade in from black while it zooms out from slightly enlarged (0.8.53), then a stronger zoom and a slower fade (0.8.54); the clock, date and weather leaving from the snap, each character rising and sliced off at its top instead of fading, with a small dark backdrop behind each (0.8.55); the unlock swipe heard from the fingerprint sensor too, observed without taking the touch from it (0.8.56); lock cards stopping above the Now pill instead of notched around it, actions growing them downward with no jump on close, held cards tappable over the Now pill, a popping wake entry, a higher clock with the date on the weather's line, and cards wrapping the clock as the pull moves it (0.8.57); media always in the Now pill, kept after the player closes, and on Main only while playing and for 2 minutes after (0.8.58); whole lock cards with no fade at their foot or at the list's foot, the top fade from the date and weather line, and one leave for the clock, date and weather, rising to the top and fading under the status bar, the clock from the hours to the seconds (0.8.59); an experimental setting that puts the date in the lock screen's Clock pill and carries the lock clock into it under the unlock pull, popping it in as the time at the snap (0.8.60); the lock Now pill's artwork waiting for the pill to open and held centred through the unlock pull, a small timeline wave on the compact media pill, and swipe right for the previous song, left for the next (0.8.61); a dark character backdrop on the opened player's text, and the small media pill's wave on its bottom edge (0.8.62); the experimental lock clock setting reworked: the date held in the Clock pill instead of on the lock screen, the pull leaving as normal, and the date typed over into the time once the lock screen is left (0.8.63); the lock clock, date and weather rising whole past the top without fading, and the experimental pill's date typed over into the time in place (0.8.64); the snappy leave back, a pull past the snap driving it at a tenth and the release finishing it (0.8.65); a faster leave on release, every figure clearing the top edge (0.8.66); the skip swipe's arrow reversed to match (0.8.66); the Now pill's play-pause pull sinking its whole face but the timeline (0.8.67); the pull sinking the times too and no longer the skip buttons (0.8.68).

## 0.7: One UI 9 (0.7.0 – 0.7.2)

- **One UI 9 fixes:** the hotspot button works again (One UI 9 silently ignores Samsung's own hotspot call from shell, so the AOSP tethering fallback now runs when the hotspot does not move); the fullscreen bottom-right Dashboard corner is gone; the Notifications menu closes on a tap above it, cannot be reopened by the tap or swipe that closed it, and takes taps while it is still opening; its rows arrive like SHELL's (staggered cards, spinning round icons, the app name swept in, the message typed). The title line is typed too, and the list runs 15% faster, messages type faster, highlights grow with their text, and the screen recorder closes the Dashboard.

## 0.6: messaging bubbles (0.6.0 – 0.6.8)

- **Messaging bubbles:** Telegram conversations collected into threads, with a hand-set list of the conversations allowed to bubble (Settings), and a Debug module that simulates a message or a reply, clears the threads and reads out each conversation. The bubble is pulled out of the Clock by a drag down, carried, and melts back into it; *VADOS Messaging* toggles it from a launcher gesture.
- **Always-on alert fix:** a notification the system lit the screen for, or that arrived before the keyguard had locked, played the normal bubble Alert instead of the always-on text; the screen state is now read when the notification is posted.
- **Charging sweep:** the battery sweep in the Status bubble is brighter and continuous, with no idle gap between passes.
- **Dashboard taps and toggles:** a hold on a connection button no longer leaves the bottom row of toggles deaf; the battery module opens the battery page; the energy saver holds the screen at 60Hz; extra dim and the saver apply from the tap; the hotspot tries every One UI overload; a tapped notification opens with this app's start rights regardless of which windows are standing.
- **Comdirect and hotspot buttons:** the Comdirect icon is centred; the hotspot button is no longer switched off by the read-back of its own tap. A refused One UI hotspot call falls back to Android's tethering service, and what both refused is shown on the Debug screen.
- **Main bubble handover:** its icon and reading shake out and turn in like the Status bubble's instead of sliding sideways, and the reading waits for the bubble to finish growing and is clipped to it, so the equalizer no longer draws outside the bubble while it resizes — including back from the Dashboard.
- **App icon (0.6.8):** the status row, clock, activity and mobile bubbles, on the V/AS squircle (`design/app-icon/icon.svg`).

## 0.5: lock screen, stages and the Dashboard (0.5.0 – 0.5.13)

- **Lock screen:** notification groups on the keyguard, each with its own bubble and a delete-all bubble.
- **Always-on alerts:** a message that wakes the dark screen is plain text rather than a bubble — the app name in its colour on the label sweep, the message typed out — slightly brighter, and can be simulated from Debug.
- **Stage reveal:** hidden, alert, revealed and leaving stages, so an Alert can come down over a hidden bubble and go back up.
- **Mods:** new DB Navigator trip mod; reworked call, media, timer and notification mods, the Status panel and the tabs.
- **Now bubble:** arrives cleanly in the panel and answers taps across its whole width; on the lock screen it sits low, clear of the fingerprint sensor.
- **Setup:** wireless ADB pairing from the app; runtime permissions granted through Shizuku.
- **Landscape:** no bubbles; the Dashboard opens from the Status launcher (the bottom-right double tap was removed in 0.7.0).
- **Dashboard:** toggle icons always show the phone's real state, volume and brightness sliders eased at both ends, brightness let go on close, no fade on entry.
- **Expansions:** no fade-in anywhere a bubble grows open (notifications, the player, mods, the slung Alert and Channel); the contents are whole from their first frame; the media player opens by uncovering its contents rather than stretching them, so it no longer lags, and its frost thickens in after it lands.
- **Polish:** per-state launcher icons, live press feedback and a second motion pass; the Alert's sender fades instead of scrolling, Discord alerts name only the person, the battery sweeps while charging, and the Alert pull zone drops its down-arrow (glow only).
