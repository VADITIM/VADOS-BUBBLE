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
- **One `ComposeView`, five layers in one `Box`:** the scrim, the home pages with the dock, the drawer, the
  search panel and the drag layer. Menus, the edit bar, the remove zone and the widget picker sit between search
  and the drag layer.
- **The blur is the window's own.** `Window.setBackgroundBlurRadius` blurs the wallpaper behind the window,
  driven every frame by `max(drawer, search)` up to `BLUR_RADIUS` (90 px), under a black scrim of up to 42%.
  If the blur does not show on the phone the scrim alone still separates the drawer from the wallpaper.

## The grid

- **4 × 6 cells per page, and a dock of 4.** `Cell(page, column, row, width, height)`; the dock is page
  `DOCK` (-1), one row. Apps are 1 × 1, widgets take `targetCellWidth/Height` or their minimum size in cells.
- **Stored as JSON** in the `home` preferences (`HomeStore`), one object per tile: an app by
  `component|userSerial`, a widget by its `appWidgetId`. Empty pages are dropped on every commit
  (`withoutEmptyPages`), so pages are always `0..n` with no holes.
- **First run** seeds the dock with the default dialer, messages, browser and camera, resolved from their
  intents rather than package names.
- **An uninstalled app** loses its tile on the next catalogue load.

## Gestures

| Where | Gesture | What it does |
|---|---|---|
| Home | swipe sideways | next / previous page (`HorizontalPager`) |
| Home | pull up | the drawer follows the finger over 42% of the screen height; released past 35% or flung, it opens |
| Home | pull down | the search panel drops in over 220 dp and the keyboard comes up |
| Drawer | swipe sideways | drawer pages, alphabetical, 24 apps a page |
| Drawer | pull down | closes the drawer (the drawer's own search pill opens search) |
| Search | pull up on empty space, tap on empty space, back | closes search |
| Icon | tap | opens the app with a scale-up from the icon |
| Icon or widget | hold | lifts it; carried, it drops on the cell under it, swaps with a lone icon, or takes the nearest free cell |
| Lifted tile | held at a side edge for 520 ms | turns the page; past the last page a new one is made |
| Lifted tile | dropped on the top band | removed (a widget's id is deleted) |
| Lifted tile | released without moving | the tile menu: App info, Uninstall, Remove (Add to home from the drawer) |
| Empty home | hold | the edit bar: Widgets, Wallpaper |
| Home button | while home | closes whatever is open, or returns to page 1 |

**The hold is read on the Initial pass** (`Lift.kt`). A widget's own views consume the press before any
Main-pass long press sees it, so a widget could never be lifted; reading it ahead of the content and eating
every event after the lift sends the widget a cancel instead.

**Drag state lives in `HomeState`, not in the tile.** Every home page stays composed while anything is held
(`beyondViewportPageCount`), so turning the page does not dispose the composable whose pointer handler owns
the gesture. A drag from the drawer keeps the drawer composed (invisible) until the drop for the same reason.

## Widgets

`AppWidgetHost` id `0x56AD`, listening between `onStart` and `onStop`. Adding one: `allocateAppWidgetId`,
`bindAppWidgetIdIfAllowed`, else the system's bind dialog (`ACTION_APPWIDGET_BIND`, once per provider unless
"always allow" is ticked), then the provider's configure activity when it has a required one, then the first
free spot on the current page. Each widget is told its real size in dp (`updateAppWidgetSize`) whenever its
cell rect changes. Resizing is not built yet (H5).

## Search

Pulled down from anywhere on home, or the pill at the top of the drawer. Results, top to bottom:

1. **Calculation** (`Calculator.kt`): a local recursive-descent parser for `+ - × ÷ ^ %`, brackets, implicit
   products, `sqrt sin cos tan log ln pi e`. Shown only when the query has an operator and parses whole; a
   tap copies the result.
2. **Quick action**: "timer 5 min", "alarm 7:30", "wake me at 6 am" become a pill without asking the model.
   A timer is set with `EXTRA_SKIP_UI`, so it starts silently and the bubble's timer mod picks it up.
3. **Apps**: suggested by launch count while the query is empty; otherwise prefix, word start, substring,
   then subsequence, ties broken by launch count.
4. **VADOS · Gemma 4 E4B**: shown only while AI services are on (Settings → AI, `aiServices`, off by
   default). Gemma 4 E4B-it (`litert-community/gemma-4-E4B-it-litert-lm`, `gemma-4-E4B-it.litertlm`,
   3.7 GB) runs through LiteRT-LM (`com.google.ai.edge.litertlm:litertlm-android`) on the GPU with
   speculative decoding, streamed into the card with the typewriter caret. Asked on the keyboard's search
   key, a tap on Ask, or by itself 900 ms after typing stops when the query reads as a question (ends in
   `?`, opens with a question or command word and has three words, or has five) and the model is loaded.
   The system instruction asks for at most three short sentences and, for a request to do something, one
   `ACTION <kind> <argument>` line first — `timer`, `alarm`, `open`, `call`, `web`, `map` — which becomes
   a pill the user taps. **Nothing the model says is ever run without that tap.** Each question is its own
   conversation.
5. **Files**: `MediaStore.Files` by display name, newest first, six at most; works because the app already
   holds `MANAGE_EXTERNAL_STORAGE`.
6. **Search the web** for the query, a tap away.

**The model lives only while search is open.** `Assistant.open()` loads the engine when the panel settles
open (`search > 0.9`), and `close()` frees it the moment search closes, so nothing of it stays in the
process the bubble shares. Loading blocks in native code for up to a few seconds and cannot be interrupted;
an engine that finishes after search closed is closed at once (`NonCancellable`, `isOpen`). The card shows
the state: not on the phone (with a Download pill), downloading with a percentage, loading, or the failure.

**The download is the system's** (`Gemma.kt`): `DownloadManager` into the app's external files dir, Wi-Fi
only, with its own notification, its id kept in `gemmaDownload` so it is picked up again after the app
restarts. Turning AI services on in Settings for the first time offers it in a dialog
(`MainActivity.offerGemma`); "Later" leaves the setting on and the search card offers the download
instead. A failed download deletes the partial file.

## What is not built

- Widget resizing, folders, app shortcuts in the tile menu, notification dots on icons, hiding apps from the
  drawer, a grid size setting. Each is a roadmap item when asked for, not before.
