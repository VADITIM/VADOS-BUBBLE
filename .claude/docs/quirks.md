# Quirks

Traps, written as the symptom someone will arrive with. Most platform workarounds are recorded in `decisions.md` and `architecture.md`.

## Samsung's call chip and DND icon in the status bar (2026-12-08)

SystemUI draws its own call pill around the clock and a Do Not Disturb icon, doubling what the bubble shows. The DND icon is the slot `zen` (and `dnd`) in the secure `icon_blacklist`, which `StatusBarPolicy.hideDoNotDisturbIcon` adds on every `BubbleService` start; it adds rather than replaces, since the list also holds the user's own hidden icons. The call chip has no setting: `SamsungOngoingCallController.hasOngoingCall` shows it for any ongoing call notification while the call app is not in front. `quickstar_indicator_hide_ongoing_chip` looks like its switch but is not: it only hides the "ongoing activity" chip, and is inverted (0 hides, anything above 0 shows; 0.18.4 wrote 1). What hides the call chip is the status bar's ongoing-call disable flag (`0x04000000`), which needs `STATUS_BAR`: the Shizuku `ShellService` sends it in `hideCallChip` with a token of its own, and the flag lasts as long as that process does, so `ShizukuShell` sends it again on every bind.

## `cmd package compile -m speed` reports Success and the app stays at `verify` (2026-12-07)

ART compiles a debuggable app to `verify` whatever filter is asked for, and a debuggable app saves no JIT profile, so background dexopt never compiles it either: `dumpsys package dexopt` showed `status=verify` two days after an install. Every start of the overlay ran interpreted until the JIT caught up. The debug build is built with `isDebuggable = false` since Q40 for that reason, which also means `run-as com.v.island` no longer works: `tools/dashboard-layout` reads the layout and the shift preferences from `/sdcard/Android/data/com.v.island/files/layout.json` instead, written on its `DUMP_LAYOUT` broadcast. A build installed over one that was debuggable installs normally; only `run-as` is gone.

## After a release install the Now pill sits higher, the lock screen has no wallpaper, and Shizuku revive asks to pair again (2026-12-02)

The release APK is a debug build signed with the CI runner's own debug key, and a build from the Windows machine is signed with that machine's key. Installing one over the other fails on the signature, and the uninstall that gets past it wipes the app's data and grants. Every layout value set from `tools/dashboard-layout` but never saved as a default is gone (the Now pill's shift was one, which is why the pill rose in the Dashboard and on the lock screen), and so is the all-files appop the lock cover needs for the wallpaper. Settings → System → All files grants it again, `grant.ps1` restores the rest, and the layout page's Save as defaults is what keeps a layout through the next one.

The runner's key is not even kept between runs: it is made fresh on every CI run (v0.11.11 and v0.26.0 carry different certificates), so every release needed an uninstall. Since 0.27.0 `build.yml` signs with the key in the `DEBUG_KEYSTORE_BASE64` repository secret when it is set (the Windows machine's `~/.android/debug.keystore`, base64, makes releases and local builds one key), and `SettingsBackup` keeps the settings in `Documents/Dynamic Bubble/` so an uninstall no longer loses them.

## Every CI build red on "setup" before Gradle runs (since 2026-09-17)

`android-actions/setup-android`'s default package list asks for the legacy `tools` package, which the SDK repository no longer carries, so `sdkmanager` exits 1. The workflow names `packages: platform-tools` explicitly.

## The whole Dashboard flashes back for a split second after it closes

This happens when the panel is closed within ~400ms of letting go of the brightness bar. `solo-in`, the modules swelling back after the hold, outranks the leave's `bubble-collapse` by one class. While it stood, the modules grew back over a closed panel. When it came off, the collapse replayed from full opacity. `closeStatusPanel` ends the hold through `endSolo`. Any new class that animates the modules has to be taken off there too. See motion.md, "A leave outranks every state the panel was standing in".

## `[probe]` lines in logcat

These come from an instrumentation pass that was left in the source. Each console line costs a hop to the host's main thread, the thread that paces the WebView's frames. Remove probes in the same task that reads their numbers.

## Home ignores swipes for about a second after leaving an app

This is One UI Home's doing, not the launcher's. When an app is swiped home, One UI Home (HoneySpace) runs the go-home animation even when another app is the default home. For that whole time it turns on `recents_animation_input_consumer`, a full-screen focused window that system_server owns, and that window takes every touch. In a 2026-12-10 capture, the time from `enableInputConsumer` to `finish, toHome = true` was 930–1010 ms each time, and HomeActivity only got focus back after that. Our HomeActivity is already resumed about 0.9 s before that, and an accessibility overlay ranks above the consumer. So `HomeActivity.onResume`, when the window has no focus and the keyguard is not up, has `BubbleService.catchHome` stand a touchable catcher between the status bar and the navigation bar. The catcher hands every touch straight to home's decor view, so taps and pulls both work. It goes away once home has focus and the finger is up, or after `HOME_CATCH_MILLIS` (1.5 s). The keyboard waits for focus rather than for touches, so a search opened during the catch calls `lendKeyboard`. That makes the catcher focusable and relays the search field's input connection (`home.findFocus().onCreateInputConnection`). A catcher that lent the keyboard ignores the timeout and stays until search closes (`returnKeyboard`), relaying keys too, because handing focus back to home mid-search hid and re-showed the keyboard. Before blaming the launcher for a dead swipe after leaving an app, check `dumpsys input` for that consumer.
