# Quirks

Traps, written as the symptom someone will arrive with. Most platform workarounds are recorded in `decisions.md` and `architecture.md`.

## Samsung's call chip and DND icon in the status bar (2026-12-08)

SystemUI draws its own call pill beside the clock and a Do Not Disturb icon, doubling what the bubble shows. Both are switched off by secure settings the app holds `WRITE_SECURE_SETTINGS` for: `quickstar_indicator_hide_ongoing_chip=1` (Good Lock QuickStar's "hide ongoing chip", honoured without QuickStar) and the slots `zen` and `dnd` in `icon_blacklist`. `StatusBarPolicy.hideSamsungChips` writes them on every `BubbleService` start, adding to the blacklist rather than replacing it, since it also holds the user's own hidden icons.

## `cmd package compile -m speed` reports Success and the app stays at `verify` (2026-12-07)

ART compiles a debuggable app to `verify` whatever filter is asked for, and a debuggable app saves no JIT profile, so background dexopt never compiles it either: `dumpsys package dexopt` showed `status=verify` two days after an install. Every start of the overlay ran interpreted until the JIT caught up. The debug build is built with `isDebuggable = false` since Q40 for that reason, which also means `run-as com.v.island` no longer works: `tools/dashboard-layout` reads the layout and the shift preferences from `/sdcard/Android/data/com.v.island/files/layout.json` instead, written on its `DUMP_LAYOUT` broadcast. A build installed over one that was debuggable installs normally; only `run-as` is gone.

## After a release install the Now pill sits higher, the lock screen has no wallpaper, and Shizuku revive asks to pair again (2026-12-02)

The release APK is a debug build signed with the CI runner's own debug key, and a build from the Windows machine is signed with that machine's key. Installing one over the other fails on the signature, and the uninstall that gets past it wipes the app's data and grants. Every layout value set from `tools/dashboard-layout` but never saved as a default is gone (the Now pill's shift was one, which is why the pill rose in the Dashboard and on the lock screen), and so is the all-files appop the lock cover needs for the wallpaper. Settings → System → All files grants it again, `grant.ps1` restores the rest, and the layout page's Save as defaults is what keeps a layout through the next one.

## Every CI build red on "setup" before Gradle runs (since 2026-09-17)

`android-actions/setup-android`'s default package list asks for the legacy `tools` package, which the SDK repository no longer carries, so `sdkmanager` exits 1. The workflow names `packages: platform-tools` explicitly.

## The whole Dashboard flashes back for a split second after it closes

This happens when the panel is closed within ~400ms of letting go of the brightness bar. `solo-in`, the modules swelling back after the hold, outranks the leave's `bubble-collapse` by one class. While it stood, the modules grew back over a closed panel. When it came off, the collapse replayed from full opacity. `closeStatusPanel` ends the hold through `endSolo`. Any new class that animates the modules has to be taken off there too. See motion.md, "A leave outranks every state the panel was standing in".

## `[probe]` lines in logcat

These come from an instrumentation pass that was left in the source. Each console line costs a hop to the host's main thread, the thread that paces the WebView's frames. Remove probes in the same task that reads their numbers.
