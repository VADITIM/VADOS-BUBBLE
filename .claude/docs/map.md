# Map

Where everything is. To change X, look in Y.

| Path | Purpose |
|---|---|
| `app/src/main/java/` | Kotlin services, watchers, windows and the WebView bridge |
| `app/src/main/java/com/v/island/keyboard/` | The system keyboard: `KeyboardService` (window, insets, blur, key handling), `Keyboard` (the Compose panel), `Keys` (layouts) — Phase K |
| `app/src/main/java/com/v/island/home/` | The launcher: `HomeActivity`, the grid, drawer, folders and settings (`HomeScreen`, `HomeState`, `Layout`, `Lift`), the Now dock (`NowDock`), widgets, search, calculator and the on-device assistant |
| `app/src/main/assets/` | The interface: `dna.css` (tokens), `pill.html` (every bubble), `panel.html` (control panel), `fonts/` |
| `tools/word-sequences/` | Builds the keyboard's next-word tables from Tatoeba and Leipzig sentences |
| `tools/typing-bench/` | The prediction engine's bench: simulated sloppy typing over held-out sentences, scored per version in `results.md` |
| `app/build.gradle.kts` | The build, and the version (`versionName`) |
| `build-install.ps1`, `grant.ps1` | Windows build-and-install, and first-install permission grants |
| `design/icon.html` | The app icon source |
| `docs/showcase/` | Recorded clips the README links |
| `.github/workflows/build.yml` | Debug build, versioned release on a manual run |
| `RELEASE_NOTES.md` | Text of the latest release |
| `.obsidian/` | Vault settings for the notes opened from this folder |

## Agent docs (`.claude/`)

| Path | Purpose |
|---|---|
| `CLAUDE.md` | Orientation, commands, key decisions, release mode |
| `docs/architecture.md` | Kotlin/WebView split, watchers, windows, bridge |
| `docs/decisions.md` | The long form: what every state is, why each gesture lives where it does, what the platform forced, debug hooks, device facts |
| `docs/quirks.md`, `docs/known-issues.md` | Traps; open bugs and debt |
| `docs/roadmap.md` | The phase plan with what is done |
| `docs/verification.md` | Where each phase stands on the phone: walked, came back, left to check |
| `docs/lock-cover.md` | The lock cover: our own lock screen over Samsung's keyguard (planned, Phase L) |
| `docs/launcher.md` | VADOS Home: the launcher's grid, gestures, widgets and the search with Gemma 4 E4B (llama.cpp) on the phone (Phase H) |
| `docs/compose-rebuild.md` | The Compose rebuild on the `compose` branch: what replaced the WebView, and the parity ledger |
| `docs/rules/` | Bubbles, states, motion, code quality |
| `hooks/` | Shell hooks wired in `settings.json` |
| `skills/` | Vendored skills (provenance in `skills/SOURCES.md`); `skills/vas/` is the git-ignored V/AS clone |

To change a state or a mod: `docs/rules/states.md`, then `pill.html`. To change a window or the bridge: `docs/architecture.md`.
