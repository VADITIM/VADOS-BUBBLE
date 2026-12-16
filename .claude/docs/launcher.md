# The launcher

VADOS Home: our own home screen, in the same APK as the bubble so it shares the V/AS tokens, the fonts, the
haptics and the timer the bubble already watches. Built in 0.9.0, unverified on the phone; Phase H in
`roadmap.md` tracks it. It is set as the default home app by the user (Settings → Apps → Default apps → Home
app → VADOS Home); nothing in the app asks for the role.

## Where it is drawn

- **An ordinary activity, not an overlay.** `home/HomeActivity.kt` carries `MAIN`/`HOME`/`DEFAULT`, is
  `singleTask` with an empty task affinity and `excludeFromRecents`, portrait, and shows the system wallpaper
  through its window (`@style/Home`, `windowShowWallpaper`). The bubble's stage stands above it like above any
  app, so the launcher leaves `BAR_ROOM` (28 dp) under the status bar and never draws its own bar.
- **One `ComposeView`, layers in one `Box`:** the scrim, the home pages, the drawer, the Now dock, the search
  panel, an open folder, then the edit bar, tile menu, launcher settings, widget picker and the drag
  layer.
- **The blur is the window's own, shared by the drawer and search.** `Window.setBackgroundBlurRadius` blurs the wallpaper
  behind the window, driven every frame by `max(drawer, search)` up to `BLUR_RADIUS` (9 px, 10% of the 90 it was; Q16),
  so the drawer, the search pill and the AI chat all stand on the same light blur, under a black scrim of up to
  42% for the drawer and 78% for search. A sheet (launcher settings, widget picker) adds its own: the window
  blur rises to `SHEET_WINDOW_BLUR` (60 px) with the sheet, and home's own layer (pages, drawer, dots, dock)
  is blurred by a `RenderEffect` up to `SHEET_BLUR` (18 dp), so the glass stands on frost rather than on sharp icons.

## The grid

- **4 × 5 cells per page by default**, 4 × 6 or 5 × 6 from the launcher settings (`LauncherSettings`, in the
  `home` preferences as `homeGrid`, `drawerGrid`, `folderGrid`). `Cell(page, column, row, width, height)`; the
  dock is page `DOCK` (-1), two slots: the corners beside the Now pill. Apps are 1 × 1, widgets take
  `targetCellWidth/Height` or their minimum size in cells, capped at the grid.
- **Every commit reflows** (`reflowed`): a tile that no longer fits the grid, or overlaps one placed before it,
  moves to the first free cell. That is what carries a layout across a grid change, and what moved the old
  dock's third and fourth apps onto the home page when the dock became two corners.
- **Stored as JSON** in the `home` preferences (`HomeStore`), one object per tile: an app by
  `component|userSerial`, a widget by its `appWidgetId`. Empty pages are dropped on every commit
  (`withoutEmptyPages`), so pages are always `0..n` with no holes.
- **First run** resolves the default dialer, messages, browser and camera from their intents rather than package
  names; the dialer and the camera take the corners, messages and browser the first row.
- **An uninstalled app** loses its tile on the next catalogue load.

## Gestures

| Where | Gesture | What it does |
|---|---|---|
| Home | swipe sideways | next / previous page (`HorizontalPager`) |
| Home | pull up | the drawer follows the finger over 42% of the screen height; at 44% it opens by itself, without a release |
| Home | pull down | the Now pill follows the finger up and becomes the search field; at 44% it snaps into place and the keyboard comes up |
| Drawer | swipe sideways | drawer pages, alphabetical, one grid of the drawer's size a page |
| Drawer | pull up | closes the drawer at 44%, its apps leaving upwards |
| Drawer | pull down | the Now pill becomes the search field, as from home, and the drawer goes |
| Drawer | ⋮ at the top right | the launcher settings |
| Now pill | everything | the Dashboard's and the lock screen's: tap expands it, sideways turns its tabs or skips, down is play/pause, hold opens the app. Expanded, the corner apps pop out; tap home or pull to close |
| Search | pull up on empty space (closes at 44%), pull down on the field or the chat card, tap on empty space, back | the field shrinks back into the Now pill; the found row keeps its open width and folds away with it, as the chat does. A pull down counts only when it starts inside the field's box (`HomeState.pillBounds`); a scrolling chat keeps its own drag |
| Search | hold a found app | lifts it (`Payload.Found`). Released without moving: a menu with Delete (uninstall) and Find, which closes search, then opens the drawer on the app's page where, once the drawer has arrived (`MARK_DELAY`), a soft square fades in behind it and it wiggles (`Mark`, `WIGGLE_SWINGS` × ±`WIGGLE_ANGLE` 9°); both clear after `MARK_HOLD` (1.4 s) or when the drawer shuts (`markedKey`). Carried past `MENU_TRAVEL`: search closes and the app drops on home like one from the drawer; the search panel stays composed (invisible) until the drop so the lift survives |
| Search | Enter | opens the leftmost found item; with nothing found, searches the web; only in AI mode does Enter ask the model. There is no list above the field any more (Q34): a model not on the phone shows its download at the top of the chat (`ModelStatus`) |
| Search | typing | every slot of the found row whose item changed pops in at once, each icon from its own random turn (12–40°, either way); a slot that kept its item stays still. A changed name scrambles out from its end and types the new one in with symbols, at three times the usual scramble pace (`FoundLabel`, `LABEL_PACE`) |
| Search | APPS / FILES left of the × | shows only apps or only files in the found row; tapping the lit one shows everything again |
| Icon | dropped on the middle of another icon or a folder | makes a folder, or adds to it |
| Folder | tap | opens it; its name is edited in place; hold an app to carry it out |
| Icon | tap (home, dock, drawer, folder, search) | opens the app with the system clip reveal: its own content shows through a 9:16 window centred on the icon, whose edges reach the screen's edges together, so the far ones run faster (`Apps.launch`, `BURST_ASPECT`); the system can only reveal an app's content rectangularly, so the burst has no rounded corners |
| Icon or widget | hold | lifts it; carried, it drops on the cell under it, swaps with a lone icon, or takes the nearest free cell |
| Lifted tile | held at a side edge for 520 ms | turns the page; past the last page a new one is made |
| Lifted tile | dropped on the Now pill | removed (a widget's id is deleted); lifting turns the pill over to a red "Remove" face with an X (`showRemove`, the tab swap), which deepens and swells while the icon is over it (`REMOVE_REACH` 24 dp around the pill) |
| Lifted tile | released without moving | the tile menu: App info, Uninstall, Remove (Add to home from the drawer; Delete and Find from search; Resize and Widget settings first on a widget) |
| Empty home | hold | the edit bar: Widgets, Wallpaper, Launcher, each a glass capsule with its icon, popping up on a 40 ms stagger |
| Home button | while home | closes whatever is open, or returns to page 1 |

**The hold is read on the Initial pass** (`Lift.kt`). A widget's own views consume the press before any
Main-pass long press sees it, so a widget could never be lifted; reading it ahead of the content and eating
every event after the lift sends the widget a cancel instead.

**Drag state lives in `HomeState`, not in the tile.** Every home page stays composed while anything is held
(`beyondViewportPageCount`), so turning the page does not dispose the composable whose pointer handler owns
the gesture. A drag from the drawer keeps the drawer composed (invisible) until the drop for the same reason.

## Pulls

Every pull follows the finger up to its threshold, 44% of its travel (`HomeState.OPEN_SHARE`), and the
moment it crosses it the view changes by itself with a snap haptic (`HomeState.commit`); the rest of that
drag is ignored. Every animation of `search` runs on home's scope, never the search panel's: the panel unmounts the moment search drops below 0 (the close bounce does), and an animation on its scope would die there and leave search stuck off 0, which keeps the Now pill untouchable. Let go before it and it springs back to the rest it left, shut or open, unless it was flung
(`release`); a pull begun while the last one still springs is let go to that rest, never to the mid-spring
value it started at, since search resting a sliver open keeps the Now pill untouchable. `Pull` in
HomeScreen.kt is which value a drag moves, from where, and towards what.

- **Pulling up, the leaving side rises, shrinks and fades in a quick sweep, row by row from the bottom and
  right to left within a row** (`sweepLag`; `leave`: `DRAWER_RISE` + `TILE_RISE`, `LEAVE_SHRINK` 25%; each
  element's fade starts up to `SWEEP_SPREAD` (40%) of the pull later by its place in that order and lasts
  `SWEEP_LENGTH` (20%)), while the grid retracts (14% wide, 6% high); the arriving side rises in from
  `DRAWER_RISE` (136 dp) below with the pull plus `ARRIVE_RISE` (40 dp) in the sweep, growing from 85%,
  `ARRIVE_DELAY` (20%) later (`arrive`). Home and the drawer run the same per-icon motion; the drawer's
  container no longer moves, so its ⋮ stays put. Opening the drawer, home leaves and the drawer arrives;
  swiping up on the drawer to close it (`drawerSide` −1) swaps the roles. Both ways land on the bouncy
  `LAND_DAMPING` spring, and the overshoot past 1 lifts the arriving icons by `LANDING_LIFT` (50%) of its
  share of `DRAWER_RISE`.
- **Pulling down, the icons and widgets gather towards the page's centre** (`gather`). Each first dips by
  its own 6–18 dp (`Turn.dip`) over the first `DIP_SHARE` (30%) of the way to the threshold, then travels
  `GATHER_REACH` (75%) of its way — `GATHER` (22%) of its distance from the centre — by the threshold and the
  rest with the pop, shrinking by up to `GATHER_SHRINK` (30%), fading by up to `GATHER_FADE` (30%) and
  leaning 4–10° its own way; from the threshold each swells, then spins on the same way by 30–80° while
  shrinking and fading to nothing, top first. The direction is drawn again for every pull (`pullCount`,
  `Turn`). The drawer's icons do the same when it is pulled down into search; the drawer stays open until
  search has landed (`commit`), so they scale out in place instead of sliding down with the closing drawer. The wallpaper zooms out with
  the pull (`HomeActivity.zoom`, `WALLPAPER_ZOOM` 0.5 of the system's zoom-out); an activity cannot scale the
  system wallpaper, so this goes through `WallpaperManager.setWallpaperZoomOut`, which is not in the public
  SDK and is reached by reflection — logcat says `wallpaper zoom unavailable` or `refused` if the phone
  blocks it.

**App names run round their icons** (`RingLabel`), clockwise from nine o'clock in the system face, still, as
the Dashboard's connection names circle their buttons; a name longer than `RING_ARC` (320°) fades out over
its last `RING_FADE` (40°). Folder names and the search's found row keep a straight line, in the system face.
- **Pulling up, the Now pill stays still.** The pull used to press it and kick it at the threshold
  (`nowSquash`); that was taken out (Q31). The snap haptic and the icons' pop stay.
- **One row of page dots serves home and the drawer** (`PageDots` in HomeScreen.kt), above the dock: it
  counts the drawer's pages once the drawer is more than half open and home's otherwise. Dots are keyed by
  their place relative to the page lit when the row last switched side: on a switch the lit dot stays put
  and the other side's dots scale-pop in (and the old side's out, outermost first) from the lit dot
  outward, `DOT_STAGGER` (45 ms) apart; the slot opens with the pop, the dot itself only scales. Folders use
  the same row. The drawer's pager is held by `HomeScreen` and keeps its page when the drawer shuts.
- **The drawer's ⋮** (`MoreGlyph`) pops in dot by dot from the top once the apps have arrived (the drawer
  past `MORE_FROM`, where `arrive`'s sweep ends), and goes bottom first as the drawer starts to close.
- **Pulling down, the Now pill becomes the search field.** See Search.

## The Now dock

`NowDock.kt` is two corner apps and the gap between them, with no background. **The pill in the gap is the
overlay's own Now bubble**, not a launcher copy: home is its third stand beside the Dashboard and the lock
screen (`NowBubble.isOnHome`, `NowStand.isOnHome`), so it has their tabs, compact and expanded faces,
swipes, play/pause pull, hold and sling. `HomeActivity` calls `Island.now.showHome` on resume and pause:
and while home is showing it steals the media mod from Main as the Dashboard does. Its expanded state is
`isHomeOpen`.

**The pill slings between Main and home only for an app**: thrown into Main at once when the launcher opens
one (`Apps.launch` calls `leaveHome`), and slung out again when that app is left for home. Every other way
on or off home only moves it between stands:

- **Home paused for another reason** (a notification, the screen going off) keeps
  the pill on home for `HOME_GRACE` (500 ms) before it leaves; home back within that time, and nothing moved.
- **The user leaving home** (the system swipe to recents, an app opened) is told apart by `onUserLeaveHint`, which
  arrives with the pause about 170 ms into the swipe: the pill leaves at once (`leaveHome`) instead of waiting out
  `HOME_GRACE`, and home recedes (`HomeState.recede`, 260 ms): its pages shrink by `RECEDE_SHRINK` (8%) and the
  wallpaper zooms out as the search pull zooms it. Resuming springs both back. The system gesture itself gives a
  third-party home no progress, so the recede is timed, not finger-driven. Coming back plays the app-exit entry whenever home was left this way (`HomeState.isAway`, 0.29.3); until then it was read off the recede having moved, and an app left before home drew a frame of it came back with none.
- **The lock screen over home** (`isHomeBehindCover`): unlocking expects home back and moves the pill from
  the lock stand to home; if home has not resumed after `HOME_WAIT` (1.5 s), it leaves for Main. The unlock
  pull that drew the pill back is taken over (`snapBack`) and springs from where the pull left it on the lock to home's rest with a bounce (`isSnappingBack` holds the rest box still so only the spring moves it), its face returning with it; its start is measured against home's live rest every frame, since the launcher reports where its pill rests a frame or two after the unlock
  instead of hanging drawn until something resets it.
- **An unlock that opens an app** (a focused lock card, or anything the lock screen launched:
  `Island.isLaunchPending`, set by `openNotification`/`openApp`/`openClock` while covered and by
  `LockFocus.onUnlocked`) is not a return to home: the pill slings into Main from the lock stand at once
  rather than setting in on home and leaving after `HOME_WAIT`.
- **A pill already flying into Main when home shows** (the Dashboard or the lock screen closed onto home
  before home resumed) turns round (`turnHome`) and moves to home instead of melting and slinging out.
- **A pill still flying out of Main onto home** (just after leaving an app) gives up nothing: its touch
  proxy only stands once it has landed (`NowPhase.Rest`), so a pull begun over its rest reaches the
  launcher at once, and the pull or a lift cuts the flight short (`NowBubble.interruptArrival`), easing
  it home from its live pose as `turnHome` does.

The launcher tells the overlay where things are through `HomeLink`, which `HomeState` implements: the
pill's bottom (`nowBottom`, from the dock's centre), the search pull
(`searchShare`), the search field's box (`field`), and `isVeiled` while a folder, sheet, picker or
lifted drawer or folder app is up. The tile menu does not veil it: the menu only opens from a lift let go
without moving, and the Remove face a placed lift showed turns back into the Now pill (`showRemove(false)`)
instead of fading out. The overlay stands above the launcher's window, so the pill fades and gives up its
touch proxy instead of covering them. With the bubble's service not running there is no pill on home.

## Folders

`FolderTile(name, keys)`. An app dropped within 30% of a cell's size from another app's or a folder's centre
makes or joins a folder; anywhere else it swaps or moves as before. A folder opens as a glass card of the
folder grid (3 × 5 by default; 4 × 5, 4 × 4, 3 × 4, 4 × 3), paged when fuller. Holding an app inside closes
the card but keeps it composed (invisible) until the drop, like the drawer, so the lift survives. A folder
left with one app becomes that app; an uninstalled app leaves every folder.

## The tile menu

A column of separate glass capsules, each an icon and a label (`MenuOption`, `HomeGlyphs`), Uninstall and
Delete in the danger red. It grows from the finger (`Menu.finger`), not the tile: downward when the finger is
in the upper half and the column fits below, upward when it is in the lower half and fits above, otherwise
towards the larger room. The capsule nearest the finger comes first, each next one `MENU_STAGGER` (28 ms)
later on a stiff spring (0.6 / 1100) from 60% scale and 16 dp back towards the finger; it hangs from the
finger's side of the screen (`SIDE_REACH` 28 dp past it). The column is kept between the status bar room and
the top of the dock (`DOCK_HEIGHT`): below that the Now pill's own touch window takes the taps, which is why
some menu buttons did nothing. A pill reads its own press to the release (`MenuPill`), so a press that drifts
past the touch slop still acts instead of being taken by home's pull; a pull that starts on the menu is
ignored, one that starts elsewhere shuts it. Shutting fades it out over `MENU_LEAVE` (130 ms).

## Launcher settings

The ⋮ in the drawer, or Launcher in the edit bar: home grid, drawer grid, folder grid as segmented tracks
whose white thumb slides to the choice, then Widgets and Wallpaper as icon buttons. It and the widget picker
are `HomeSheet`s: a glass card with a grip, rising from 94% and 60% of its height on a 0.78 / 420 spring and
leaving the same way over 200 ms (composed until the leave has played), over a 30% scrim and the sheet blur.

## Widgets

`AppWidgetHost` id `0x56AD`, listening between `onStart` and `onStop`. Adding one: `allocateAppWidgetId`,
`bindAppWidgetIdIfAllowed`, else the system's bind dialog (`ACTION_APPWIDGET_BIND`, once per provider unless
"always allow" is ticked), then the provider's configure activity when it has a required one, then the first
free spot on the current page. Each widget is told its real size in dp (`updateAppWidgetSize`) whenever its
cell rect changes.

- **Rounded corners.** The host makes `RoundedWidgetView`s: the system's default widget padding is refused
  (`setPadding` → 0), which had left the provider's square card inside the clip with its own sharp corners,
  and the view and its `@android:id/background` are clipped to a `WIDGET_CORNER` (22 dp) outline.
- **Never a blank stand-in.** A widget whose provider is not ready (after a reboot, mid-update) is still
  given a host view with no info; the host fills it in once the provider is back. A widget being bound or
  configured is kept in the home store (`pendingWidget`), so a launcher recreated behind the configure screen
  still places it, once home has been laid out.
- **Widget settings** in the tile menu reopens a provider's configure activity (transparency and the like
  live there for One UI's widgets).
- **Resizing (H5).** Resize in the tile menu frames the widget with a white handle on each edge it may
  move along (`resizeMode`); a handle dragged snaps to whole cells between the provider's min and max
  resize sizes (`SpanLimits`), refuses occupied cells, and the size reaches the widget through
  `updateAppWidgetSize`. A tap anywhere, a pull or a lift ends it.

## Search

Pulled down from anywhere on home or the drawer. **The field is the Now pill**: as the finger pulls, the pill
moves up and widens along `NowBubble.homeMorph` while its face fades (gone at 40%), and the launcher lays the
field out in the same box (`morphing` in Search.kt), its fill and content fading in from half way while the
pill's body fades out from 70%, so the two read as one element changing its content. At the threshold it
snaps into place on an under-damped spring and bounces, settling to a 0.0005 threshold (`SETTLED`) so the last few dp are not jumped; closing runs it backwards into the pill. The field
stands `FIELD_GAP` (16 dp) above the keyboard (`HomeState.field`): while it opens it aims at the keyboard's
height remembered from the last time it showed, kept across launches in the `keyboard` store (`KEYBOARD_GUESS` 40% of the screen only before it has ever shown), so the pull
travels only that far (`aimField` at every pull towards search forgets the keyboard of the last open) and the snap lands where the keyboard leaves it; once the keyboard is up it follows it, in
the pill's fill and hairline. The wallpaper fades
to black. In AI mode the orb (`Orb.kt`, up to 150 dp) stands above the chat: 420 accent dots on a Fibonacci sphere, tilted
the far side faint and small. Each state has its own continuous loop, cross-faded over 700 ms (`THINK_RAMP`): the orb turns once every 12 s in
every state; **Off** only turns, with no breath or ripple; **Starting** breathes (radius ±3.5%) and extrudes dots as spikes, each on its own phase, a fresh `SPIKE_SHARE` (30%) of them drawn every cycle, out to `SPIKE_REACH` (32%) past
the surface with a stroke back to it; **Thinking** breathes, and travelling swells push dots outwards by up to
`PROTRUDE` (26%) of the radius and grow them, so the surface bubbles. As AI mode starts it fades in over 560 ms with its dots popping
(an overshooting back-out) from the middle of the disc outwards; as it ends it leaves over `ORB_LEAVE_MILLISECONDS`
(1100 ms, mirrored by `ORB_LEAVE` in `Search.kt`, which times `orbPresence`) dot by dot, the outermost first: each dot
starts later the nearer it is to the middle of the disc (`LEAVE_SPREAD` 1.2, the enter's stagger reversed), swells
`LEAVE_SWELL` (22%) outwards for the first 35% of its own leave, then falls in on the centre and fades.
Above it a label names the AI's state (`OrbState`, derived in `SearchPanel`) in the symbol typewriter, set in Clash Semibold, and un-types as the orb leaves: **Off** (no label; nothing asked or answering), **Starting** (the model is loading, `AssistantStatus.Loading`), **Checking** (the newest answer is running a check, `Answer.checking`) and **Thinking** (the newest chat line is streaming). A change un-types the old label from its end before the new one types in, as the placeholder does. While Checking a ring of `RING_DOTS` (56) dots circles the orb at `RING_REACH` (1.24×) its radius, tilted `RING_TILT` on an axis of its own that turns every `RING_TURN_SECONDS` (6 s) apart from the sphere; the band travels along itself stop-and-go (moving for `RING_MOVE_SHARE` 55% of each 0.9 s period, standing for the rest), and each dot runs up to `RING_JAM` of a period behind its neighbours so it bunches and spreads like traffic. It is drawn in two halves around the sphere, so the sphere stands between its back and its front. Executing Command and Browsing are not built: nothing the assistant does yet runs a command or browses (roadmap Q6). It keeps one size, keyboard or not, and stands `ORB_GAP` (6 dp) above the chat's top edge
(`panelTop`), so it rises and falls with the chat's live height; at full height that is `ORB_TOP` (0 dp) under the status
bar and the Now pill (`chatFrame`), which it never goes above. Each dot follows the orb on its own under-damped spring
(`DOT_STIFFNESS` 260, scaled 0.8–1.2× by the dot's seed, `DOT_DAMPING` 0.6), so as the orb moves its dots trail,
arrive at staggered moments and settle with a slight bounce. The chat's top edge is a floor for the dots: within
`CHAT_REPEL_RANGE` (4 dp) of it they are pushed back (`CHAT_REPEL`), and one that reaches it bounces off at half its
speed towards it (`CHAT_BOUNCE`). Once the chat starts closing the orb is held where it stood and leaves from there
rather than following the collapsing chat down. Its leave is never behind the close: it stands at least as far gone as `chatLeave(search)` has pulled the chat away, so a close that ends first takes the orb fully away with it, and reopening mid-close brings it back along the same path. Shown again while it was still leaving, it plays its leave backwards from where it stands instead of entering afresh; only an orb that had fully gone enters from nothing. The search glyph switches by hand between search and
the chat (AI mode, `isChatting`); in AI mode it is a ring of accent dots
and the placeholder holds on Ask. A pull or tap closing search lands on a slightly under-damped spring
(`SNAP_DAMPING` 0.6), so the pill snaps back with a small bounce. The placeholder, centred on the pill, turns through Search, Launch, Ask in the symbol typewriter (`ScrambleText`): each word scrambles back out from its last letter (`isAwayFromEnd`) before the next types in; in AI mode it holds on Ask. Once the field holds text the placeholder scrambles out from its end the same way (it stays composed under the text rather than vanishing), and types back in when the field empties. In AI mode a send button (accent circle, up arrow) grows in at the far right while the field holds text, pushing the mic left; it submits like Go. The mic hands the field to the system's
speech recogniser. As soon as there is a query, the field grows a row of up to five found items: a quick
action, a calculation, apps, then files. The leftmost carries an accent ring, because Enter opens it.

**The AI runs only in AI mode**: Enter asks it only while chatting (or Ask on the card). Outside AI mode,
Enter opens the leftmost found item, and with nothing found searches the web, `?` or not. Nothing is asked by itself while typing.

**An asked question opens a chat and docks the field**: the field grows upwards into the chat (`ChatBody`,
up to `ANSWER_HEIGHT` 320 dp, scrolling past it and pinned to its newest line) and moves down to sit
`DOCK_GAP` (16 dp) above the keyboard, or above the navigation bar without one (`morphing`, `dock`). The
query empties after each question, the keyboard goes down and the field loses focus, and Enter asks whatever is typed while chatting.
The send plays as one gesture: the send glyph kicks up `SEND_KICK_REACH` (5 dp) as it leaves, and the query bubble pops into its place: it
rises `POP_RISE` (24 dp) from `POP_FROM` (60%) of its size at its bottom corner, fading in, on a bouncy spring (`POP_*`). The reply pops in the same way from its own corner the moment it first has something to show; messages restored when the chat reopens stand still. A flight from the field was tried first and never showed, since the field stands below the chat's clipped window and the keyboard moves it as it falls. The chat's height springs to what it holds and may overshoot, but the height it measures is held at zero or more: emptying the chat with `+` sprang it negative and crashed the layout.
Each message is its own container, at most `MESSAGE_SHARE` (90%) of the chat's width from its own side, with a `MESSAGE_CORNER` (18 dp) squircle
whose corner on the sender's side at the bottom is tight (`MESSAGE_TAIL` 5 dp): the user's on the right in the accent
over a `QUERY_TINT` (14%) accent fill, Gemma's on the left over the sunken fill. A reply washes in: each streamed character
fades in over `WAVE_FADE` (320 ms), `WAVE_STEP` (10 ms) after the one before it, with no caret. A long press on either message
copies it with a haptic; a short tap anywhere on the chat body enlarges the chat. An empty chat is 0 tall (no "New chat" line),
leaving only the header and the field; the lines are padded by `CHAT_FADE` at both ends and fade out at the top and bottom alike. The lines start at the top
of the card; only a chat taller than the card is held at its newest line. The card's height follows the
lines on a spring rather than jumping to them, and a new chat or a model switch (`startOver`) fades the lines
out, clears them, lets the card shrink, and fades the empty chat in. While search closes the chat is laid out
at the open field's width and clipped by the narrowing pill, so its text never re-wraps on the way out.

- **One conversation for the chat** (`Assistant.chat`, `isChatting`, the llama.cpp context and its message list
  held between questions), so Gemma remembers what was said. It lives while search is open and for `KEEP`
  (1 min) after it closes, released with the model; the search glyph brings it back within that time.
- **`+` at the top right starts a new chat**: the conversation is dropped, the chat shrinks back to small (`expand` to 0) and the field stays docked, empty. The model switch starts a new chat without shrinking it.
  A pull down always opens search, never the chat: closing search turns AI mode off (`isChatLeaving`), and the
  kept chat waits behind the glyph.
- **The model switch** stands where "VADOS · Gemma" stood: a drawn two-arrow switch glyph (`SwitchGlyph`, 13×10 dp, centred on the title) and the current model's name,
  that swaps between the two Gemmas (`GemmaModel`, kept in `gemmaModel`). The models remember nothing of each
  other, so a switch starts a new chat and frees the loaded model; the other loads on the next question.
- **The white grip sits on the card's top edge**, over the row with the model switch and `+`; dragging that row
  expands the chat by the finger to the full height between the status bar and the field (`expand`), and
  released past `CHAT_SHARE` (35%) it opens or closes. The card's top follows the finger exactly: the travel is
  the full height less the rest height, both from one frame (`chatFrame`, `chatCut`), so the keyboard shrinking
  the room can no longer make a drag jump. The orb rides `ORB_GAP` (6 dp) above the card at every height; the note
  ("AI can make mistakes.", small, at `NOTE_ALPHA` 70%) takes no room and stands in the `DOCK_GAP` under the field; its messages scroll in one window
  (`ChatBody`) and fade out at its top and bottom over `CHAT_FADE` (18 dp).
- **The chat and the dock leave as soon as search starts closing** (`isChatShown`), so a pull up carries the
  field back into the pill rather than shrinking it in place above the keyboard. The chat collapses with the
  close itself (`chatLeave`: its height and alpha follow `search` down to `CHAT_GONE` 0.3, so it never hangs
  out of the shrinking pill), and a close from an open chat runs on `closingSpring` (damping 0.78, stiffness
  `CHAT_LEAVE_STIFFNESS` 160) instead of the field's snappy one.
- **Search docks the same way**: the field is the one box above the keyboard (`HomeState.field`), shared with
  the overlay, so the overlay's Now pill and the field are one box throughout and the panel is laid out upwards from it (`morphing`). While the overlay
  pill is the field (`homeShare` > 0) it draws a plain body that fades whole instead of its liquid blob, which
  fades by shrinking from its outline and read as blurring open from the centre. The search has no visible
  grip; an invisible `HANDLE_HEIGHT` strip on top of the panel opens the full results.
- **The home gesture over open search plays the full close**: the launcher counts as animated from `STARTED`,
  since the gesture pauses it before the home intent lands.

Dragging the strip above the panel up (or tapping it) shows the full results above the field, and an
answer opens them by itself:

1. **Calculation** (`Calculator.kt`): a local recursive-descent parser for `+ - × ÷ ^ %`, brackets, implicit
   products, `sqrt sin cos tan log ln pi e`. Shown only when the query has an operator and parses whole; a
   tap copies the result.
2. **Quick action**: "timer 5 min", "alarm 7:30", "wake me at 6 am" become a pill without asking the model.
   A timer is set with `EXTRA_SKIP_UI`, so it starts silently and the bubble's timer mod picks it up.
3. **Apps**: suggested by launch count while the query is empty; otherwise prefix, word start, substring,
   then subsequence, ties broken by launch count.
4. **VADOS · Gemma 4 E4B**: shown only while AI services are on (Settings → AI, `aiServices`, off by
   default). Two models, switched from the chat's header (`GemmaModel`):
   **Gemma 4 E4B Uncensored** (`HauhauCS/Gemma-4-E4B-Uncensored-HauhauCS-Aggressive`, `…-Q4_K_M.gguf`,
   5.3 GB, in the phone's `Download/` folder) through llama.cpp (tag `b12931`, fetched by CMake and built
   into `libvados_llama.so`, `app/src/main/cpp/`) on the CPU (decode on `clamp(cores - 2, 2, 6)` threads, the prompt on all eight cores; each answer logs its prompt and answer speed to `IslandBubble` as `Gemma speed:`), 4096 tokens of context, the GGUF's own Jinja
   chat template with thinking off; and **Gemma 4 E4B** (`litert-community/gemma-4-E4B-it-litert-lm`,
   `gemma-4-E4B-it.litertlm`, 3.7 GB, in the app's external files dir) through LiteRT-LM
   (`litertlm-android`) on the GPU with speculative decoding. Either is streamed into the chat as a wave. Asked on the keyboard's search
   key, a tap on Ask, or by itself 900 ms after typing stops when the query reads as a question (ends in
   `?`, opens with a question or command word and has three words, or has five) and the model is loaded.
   The system instruction asks for at most three short sentences and, for a request to do something, one
   `ACTION <kind> <argument>` line first — `timer`, `alarm`, `open`, `call`, `web`, `map`, `setting <toggle>
   on|off` (through the bubble's `setToggle`: Wi-Fi, Bluetooth, mobile data, airplane, location, rotate,
   saver, extra dim, hotspot), `level <brightness|volume> <percent>`, `settings <page>` — which becomes
   a pill the user taps. **Nothing the model says is ever run without that tap.** To learn a fact about the phone the model
   replies with only `CHECK <battery|storage|apps|wifi|bluetooth|mobile|plane|gps|rotate|saver|dim|brightness|volume>`;
   `Assistant.ask` holds back a reply that may still be such a line, reads the value (battery and storage from the system,
   apps from the package manager, the toggles and levels through `SystemToggles.read`), shows it in the reply bubble as a
   muted line, and sends it back as the next turn, so the answer continues in the same bubble — at most `CHECK_LIMIT` (3)
   checks a question. Checks only read, so they run without a tap.
5. **Files**: `MediaStore.Files` by display name, newest first, six at most; works because the app already
   holds `MANAGE_EXTERNAL_STORAGE`.
6. **Search the web** for the query, a tap away.

**The model loads on the first question, not when search opens.** Loading it on every open froze the phone
for a second or two a few seconds into each search. `Assistant.ask` loads the engine if it is asleep (`AssistantStatus.Asleep`) and
the answer card says "Loading" meanwhile; `close()` keeps it for `KEEP` (1 minute) after search closes, so
follow-up searches answer at once, then frees it; `release()` frees it at once (the activity's destroy).
Loading blocks in native code and cannot be interrupted; an engine that finishes after search closed is
unloaded at once (`NonCancellable`, `isOpen`). Every native call holds one `Mutex`, so an unload never lands
between two tokens; each question re-renders the whole chat and only decodes past the tokens the cache
already holds. The card shows the state: not on the phone (with a Download
pill), downloading with a percentage, loading, or the failure.

**The download is the system's** (`Gemma.kt`): `DownloadManager` for the chosen model, into the public `Download/` folder or the app's files dir, Wi-Fi
only, with its own notification, its id kept in `gemmaDownload` so it is picked up again after the app
restarts. Turning AI services on in Settings for the first time offers it in a dialog
(`MainActivity.offerGemma`); "Later" leaves the setting on and the search card offers the download
instead. A failed download deletes the partial file.

## What is not built

- App shortcuts in the tile menu, notification dots on icons, hiding apps from the drawer.
  Each is a roadmap item when asked for, not before.
- "Total access on phone" from the 2026-12-02 sketch: the AI reaches only the actions listed above.
