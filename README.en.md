# MingCha 明察

[中文说明](README.md) | English

[![Build APK](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml/badge.svg)](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

An Android tool for inspecting app behaviour and cleaning known telemetry components. Inspection is read-only and needs no root; cleaning needs Shizuku (startable via wireless debugging on Android 11+) and asks you before every uninstall. It takes facts the system already knows but never translates for you and lays them out: which permissions each app asked for, which "special access" it holds, how long it was in the foreground today, how much traffic it used.

> **Design premise: the app does not request `INTERNET`.** Data cannot leave because the system does not grant the capability — not because the app promises to behave.

**Download:** [latest release](https://github.com/finebear-lang/mingcha/releases/latest) — requires Android 8.0 or newer

## Features

| Screen | Contents |
|---|---|
| Home | Privacy score (expandable explanation of the formula), installed app count, high-risk count, foreground time and traffic today, **a 7-day trend**, the five riskiest apps, the most-requested permissions |
| Apps | Search, sort by risk / usage today / name; each row shows a risk level and a permission summary |
| App detail | Risk bar with an **expandable breakdown (where every point comes from)**, foreground time today, traffic today, **a 14-day trend (time / traffic)**, APK size, special access (accessibility / notification listener / device admin / overlay / usage access / battery whitelist), permission list, installer and install date, **a facts card for known reporting components (shown when the package name matches or the APK contains a known address, with collection fields and sources)**, shortcut to the system app-info page |
| Permissions | Grouped by permission: how many apps hold each one, tap to see the list |
| Reporting | Whether the known carrier / system reporting components are present on this phone, split into package-name hits and APK-content hits (including the app that matched); uninstall / disable commands (PC + ADB required), addresses to block and caveats |
| Cleanup | Status of TelemetryCleaner's 14-package list for the current user; installs the bundled Shizuku manager v13.6.0 if it is missing; uninstall / disable / restore through Shizuku, showing the command, exit code and output; every uninstall asks for confirmation, and buttons are disabled until authorised |
| About | The three rules, current status (including APK content scan progress), **appearance (follow system / dark / light)**, JSON export via the system share sheet |

## Risk model

Permissions are first grouped by category, so "many permissions" no longer means "maximum score" by itself:

- Within a category, the heaviest permission counts in full and the rest at 30% (categories: location / camera & mic / contacts / messages & calls / files & media / system & overlay / sensors / network)
- Special access (accessibility 25, device admin 25, notification listener 15, overlay 12, usage access 10, battery whitelist 6) is added separately
- Known reporting components: package-name hit adds 25; a known address found only inside the APK adds 8
- System apps are scaled by 0.85
- The raw score is compressed into **0–97**: `100 × (1 − e^(−raw / 80))`

A heavy app with 29 permissions lands around 88–95 rather than every one pinning at 100, so the ranking stays useful. Bands: ≥60 high, 30–59 medium, <30 low.

Privacy score = `100 - average risk × 1.1`, clamped to 15–97.

**The number is not a black box:** on an app's detail page, "how is this score calculated?" lists the points per category, each special access separately, the raw total, the system-app discount and the saturation curve. The screen and the model share one implementation (`RiskModel`); the home screen exposes the overall formula the same way.

## Reporting components

Since 1.5.0 the app ships a small facts table of known reporting components (`app/src/main/assets/carrier-telemetry.json`, 4 facts and 14 cleanable package names). It stores only factual fields — package names, domains, IPs, collected fields, conditions and sources — with descriptions written independently and no article text copied. The carrier package list is ported from [TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner) (MIT). Scope and maintenance are in [docs/carrier-telemetry.md](docs/carrier-telemetry.md).

Since 1.6.0 the bottom bar has a dedicated "Reporting" tab. It summarises each component on this phone, and for components that matched it shows uninstall / disable and restore commands (ADB), the domains / IPs to block, and side-effect notes. The commands are for copying only; the system-settings uninstall / disable switch is still the user's own action.

Since 1.7.0 the bottom bar also has a "Cleanup" tab. Through [Shizuku](https://github.com/RikkaApps/Shizuku), it calls the package manager service as shell (UID 2000, or UID 0 when Shizuku was started with root) with `uninstall` / `disable-user` / `install-existing` / `enable`. A failed uninstall falls back to disable. Operations affect only the current user (user 0); the system partition copy remains and can be restored. Every uninstall asks for confirmation, and the app remembers packages it removed so they stay restorable. ROM-protected components such as vivo's `com.vivo.devicereg` are blocked under plain shell identity; the page marks them and they need root or Dhizuku.

If Shizuku is not installed, the Cleanup tab shows "Install bundled Shizuku": the app ships an unmodified Shizuku manager v13.6.0 APK (2,571,773 bytes, SHA256 `6e273ab0…b790f`). The button hands it to the system PackageInstaller, which still asks for confirmation. Afterwards you still have to open Shizuku and start its service via wireless debugging; Android does not let MingCha start a privileged service for you.

Detection has two layers:

- **Package-name match** against installed apps (the 14 known packages across the three carriers).
- **Static APK scan**: the installer archive is opened read-only and `classes*.dex`, `resources.arsc` and text resources are searched for known domains, IPs and code packages. Results are cached locally and invalidated by the app's update time; scanning runs in background batches and does not block the app list.

The detail screen shows the match evidence, reporting addresses, collected fields, conditions, frequency, transport, notes and sources; the Reporting tab rolls this up by component and also lists components that were not hit. **No hit does not prove absence** (strings in `.so`, or encrypted/obfuscated strings, are not scanned), and a hit does not prove anything was uploaded. This still requires no `INTERNET`. Shizuku grants only shell identity, not network access.

## Screenshots

Rendered from the real Compose code with Paparazzi + layoutlib — not mockups. Sample data is for demonstration:

| | |
|---|---|
| ![Home](dist/screenshots/01-首页.png) | ![Apps](dist/screenshots/02-应用清单.png) |
| ![App detail](dist/screenshots/03-应用详情.png) | ![Permissions](dist/screenshots/04-权限总览.png) |
| ![Light theme](dist/screenshots/06-浅色首页.png) | ![Score breakdown](dist/screenshots/07-算分过程.png) |
| ![上报组件](dist/screenshots/08-上报组件.png) | ![Reporting tab](dist/screenshots/09-上报专栏.png) |
| ![Cleanup tab](dist/screenshots/10-清理页.png) | ![Install bundled Shizuku](dist/screenshots/11-安装Shizuku.png) |

Real-device screenshots: [1.5.0 facts card](dist/screenshots/device-1.5.0-regservice.png) · [1.5.0 breakdown](dist/screenshots/device-1.5.0-breakdown.png) · [1.6.0 Reporting tab](dist/screenshots/device-1.6.0-reporting.png) · [1.6.0 handling guidance](dist/screenshots/device-1.6.0-reporting-guide.png)

## Permissions

Three business permissions:

- `QUERY_ALL_PACKAGES` — required on Android 11+ to list every installed app
- `PACKAGE_USAGE_STATS` — a special access the user grants in system settings; without it the app still works, usage and traffic simply show as not granted
- `REQUEST_INSTALL_PACKAGES` — only used to install the bundled Shizuku manager v13.6.0; Android asks you to allow MingCha to install apps and then confirms the install once more

The Shizuku SDK also brings in `moe.shizuku.manager.permission.API_V23`, used to request Shizuku authorisation; it has no effect when Shizuku is not installed. AndroidX automatically adds a `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` used only by this app.

**No** `INTERNET`, and no runtime permissions for storage, contacts or location.

## Privacy and security

| | |
|---|---|
| Network | No `INTERNET` in the manifest — not a promise, a missing capability. It cannot upload even if it wanted to |
| Data | Local SQLite, daily aggregates, 90-day retention, one-tap wipe | Only "how long app X ran on day Y and how many bytes it moved" — no events, pages or content; the database lives in app-private storage and is never uploaded |
| Export | Uses the system share sheet (`ACTION_SEND`); whether it leaves, and to whom, is the user's decision |
| Exported components | The launcher is `exported="true"`; the Shizuku provider is exported as required by Shizuku and protected by `INTERACT_ACROSS_USERS_FULL` |
| Cleanup | Only fixed operations on package names from the built-in list; every uninstall asks for confirmation; only the removed-package record is stored in local SharedPreferences | Command arguments are generated from the list and never accept external package names; the operation log is only displayed, never written to disk |
| Bundled installer | The only bundled binary is an unmodified Shizuku v13.6.0 APK; a unit test pins its size and SHA256; it is installed through PackageInstaller and nothing else is installed | The user must allow and confirm the install; MingCha still has no network access and cannot start Shizuku's privileged service |
| Permissions | Three business permissions plus the Shizuku API permission, none of them a runtime-sensitive one | No camera, microphone, contacts or location |

## Build

Requires JDK 17 and the Android SDK (compileSdk 35 / build-tools 35.0.0). From the repository root:

```bash
# 1. Point Gradle at your SDK (or just open the project in Android Studio)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# 2. Build
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

- Kotlin 2.0.21 / AGP 8.7.3 / Gradle 8.9 (wrapper included) / JDK 17
- minSdk 26 (Android 8.0), targetSdk 35
- R8 minification + resource shrinking on release; single module, no ads, no analytics; the only third-party SDK is Shizuku (API plus the bundled manager APK v13.6.0)

Build output lands in `app/build/outputs/apk/release/`. The signed APK is attached to [Releases](https://github.com/finebear-lang/mingcha/releases/latest); the repository only keeps the Paparazzi-rendered screenshots under `dist/screenshots/`.

### Signing

The repository ships **no signing key**, and the code contains no default password. The build reads them from your local `~/.gradle/gradle.properties`:

```properties
MINGCHA_STORE_FILE=/absolute/path/to/mingcha-release.jks
MINGCHA_STORE_PASSWORD=your-password
MINGCHA_KEY_ALIAS=mingcha
MINGCHA_KEY_PASSWORD=your-password
```

```bash
./gradlew assembleRelease   # the output is signed with that certificate
```

Without a configured key, release builds fall back to the debug certificate so CI and throwaway builds still produce an APK; CI renames such artifacts to `*-DEBUG-SIGNED.apk` so they cannot be mistaken for a release.

> **1.0.1 switched to a new release certificate.** 1.0.0 used a temporary key, and the two are not interchangeable: anyone on 1.0.0 must uninstall once before installing 1.0.1 or later.

### Screenshot regression

Screenshots come from Paparazzi rendering the real Compose tree through layoutlib:

```bash
./gradlew recordPaparazziDebug      # regenerate app/src/test/snapshots/images/
./gradlew verifyPaparazziDebug      # compare against the reference images; UI changes fail the build
```

### CI

`.github/workflows/build.yml` builds the release APK on every push / PR and guards one thing:
**if the APK manifest ever contains `INTERNET`, the build fails.** The promise in this README is enforced by CI, not by good intentions.

## Usage

```bash
# the build output
adb install app/build/outputs/apk/release/app-release.apk
```

Or grab the signed APK from [Releases](https://github.com/finebear-lang/mingcha/releases/latest) (named `MingCha-<version>.apk`) and open it with a file manager on the phone.

On first launch, tap the amber banner on the home screen and grant **Usage access** in system settings — that is what makes today's screen time, traffic and trends appear. The app list and risk scores do not need it.

## Project layout

```
app/src/main/java/com/mingcha/app/
├── MainActivity.kt   app shell and navigation
├── Repo.kt           read-only data layer: permissions, special access, usage, traffic
├── Carrier.kt        reporting-component facts table, parsing and matching
├── CarrierScanner.kt static APK string scan and its local cache
├── CarrierScreen.kt  reporting-component tab and handling guidance
├── Cleanup.kt        cleanup actions and fixed commands
├── CleanupRepo.kt    package-state reads, uninstall and restore
├── CleanupRoute.kt   Shizuku listeners and Cleanup tab state
├── CleanupScreen.kt  Cleanup tab (confirmation, log, guidance)
├── Privilege.kt      Shizuku state and package-manager service calls
├── ShizukuInstaller.kt  installs the bundled Shizuku through PackageInstaller
├── ShizukuInstallReceiver.kt  receives the system install status
├── Models.kt         AppEntry / Snapshot and friends
├── HomeScreen.kt     home
├── AppsScreen.kt     app list
├── DetailScreen.kt   app detail
├── PermsScreen.kt    permission overview
├── AboutScreen.kt    about
├── Components.kt     score ring, risk pills, icon loading
├── Theme.kt          colours and type
└── Util.kt           formatting helpers
```

## Design notes

The UI went through a review against Apple's eight HIG principles (purpose, agency, responsibility, familiarity,
flexibility, simplicity, craft, delight). Findings and the checklist live in [docs/design.md](docs/design.md).
Two fixes came out of it: consistent wording, and 48dp touch targets.

## Tech stack

- Kotlin 2.0.21 / Jetpack Compose (Material 3)
- AGP 8.7.3 / Gradle 8.9 / JDK 17
- R8 (release minification + resource shrinking)
- SQLiteOpenHelper for history, no third-party database or chart library
- Shizuku API 13.1.5 + bundled manager APK 13.6.0 (Apache-2.0, used only by the Cleanup tab)
- minSdk 26 (Android 8.0) / targetSdk 35
- Single module, no networking library, no ad SDK

## License

[Apache License 2.0](LICENSE) — use it, change it, redistribute it; keep the copyright and licence notices.

Third-party components (AndroidX / Jetpack Compose / Kotlin / Shizuku) and their licences are listed in [NOTICE](NOTICE); TelemetryCleaner's package list and package-manager call reference are used under its MIT licence.

## Boundaries (plain talk)

- Inspection is read-only: it will not revoke permissions, kill background apps or fake system state. Cleaning is separate: only on the Cleanup tab, only after you confirm, and only through Shizuku.
- Traffic figures come from `NetworkStatsManager`; some ROMs restrict the mobile query without a SIM, in which case it is skipped silently.
- The risk score is a heuristic for ordering, not a verdict: it only answers "who should I look at first".
- History comes from the system's daily aggregates: it is lost when you change device, clear data or reinstall, and there is no cloud sync. Some ROMs drop days; the UI does not pretend otherwise.
- Cleaning needs Shizuku: it must be restarted after every reboot, and on Android 10 or lower it needs a computer to start via ADB. If Shizuku is not installed, the Cleanup tab can install the bundled v13.6.0, but you still have to allow and confirm the install and start the service yourself; without it the cleanup buttons are disabled. Whether disable / uninstall works depends on the model and ROM; ROM-protected components are blocked under plain shell identity and need root or Dhizuku.
- Commands on the Reporting tab still need a computer and ADB; the Cleanup tab uses Shizuku and needs no computer on Android 11+.
- `QUERY_ALL_PACKAGES` is a sensitive permission for Google Play. This build is meant for sideloading and personal use, not for a Play listing; because it bundles the Shizuku APK, F-Droid inclusion needs an extra policy check.

## Verified / not verified

**Verified on a real device:** installed and run on a Xiaomi M332BF (Android 17, API 37); went through Home, Apps, Detail and Permissions; checked both the granted and revoked states, the 14-day backfill, the time/traffic toggle and history rebuild, and the numbers match the system's usage events. 1.5.0 verified RegService package-name detection, the facts card and the "reporting component 25" risk part on the same phone; the APK content scan finished for 454 apps (about 5 minutes). 1.6.0 verified the new Reporting tab: four components hit (two by package name, two only by addresses inside APKs), with uninstall / disable commands, blocking addresses and the general guidance rendered correctly.

**Verified in the build:** Gradle build, R8, APK signature, three business permissions plus the Shizuku API permission with no `INTERNET`, a unit test pinning the bundled Shizuku size / SHA256, screenshot tests, CI. For 1.7.0 the Cleanup tab and bundled-install flow build and pass unit and screenshot tests, but real-device uninstall is not verified yet (as of 2026-12-15, awaiting Shizuku authorisation).

**Not verified:** how other vendors' ROMs aggregate usage (Huawei / OPPO / Samsung may bucket differently), Android 8–10 devices, 90-day rolling performance, and the time/heat cost of a full APK scan on other devices.

## Changelog

| When | Version | What changed |
|---|---|---|
| 2026-12-15 | **1.7.0** | New "Cleanup" tab: uninstall / disable / restore telemetry components under the current user via Shizuku, no root (14-package list from TelemetryCleaner); bundles the Shizuku manager v13.6.0 APK and guides installation through the system installer; a failed uninstall falls back to disable; every operation asks for confirmation and shows the command, exit code and output; adds `REQUEST_INSTALL_PACKAGES` and `moe.shizuku.manager.permission.API_V23` (the latter brought in by the SDK) |
| 2026-12-14 | **1.6.0** | New "Reporting" tab in the bottom bar: per-component package-name hits, APK-content hits and misses; uninstall / disable / restore commands, domains and IPs to block, and caveats; read-only, it never executes them |
| 2026-12-14 | **1.5.0** | Known reporting-component detection: four documented carrier/system components, package-name matching plus static APK scanning for domains / IPs / code packages, a facts card with collection fields and sources, and a new risk-score item "reporting component / address trace" |
| 2026-12-11 | **1.4.0** | Light theme (follow system / dark / light); score breakdown expandable on Home and Detail, with a single `RiskModel` implementation |
| 2026-12-11 | **1.3.0** | Design review: unified the "screen time" wording; touch targets raised to 48dp (visuals unchanged); added [design notes](docs/design.md) |
| 2026-12-10 | **1.2.0** | Risk scoring reworked: permissions are grouped by category then compressed, so heavy apps no longer all pin at 100; today's usage is computed from live events; a history schema bump clears and recomputes old rows |
| 2026-12-10 | **1.1.3** | Fixed history accounting: durations were double-counted (a week could show 160 hours) and traffic backfill piled onto one day; existing rows are dropped and recomputed on upgrade |
| 2026-12-10 | **1.1.2** | The About screen now reads the version from the system instead of a hardcoded string (1.0.0–1.1.1 wrongly showed 1.0.0) |
| 2026-12-10 | **1.1.1** | Unauthorised state: metrics that need Usage access now read "Needs permission" with a shortcut to grant it instead of showing 0; app count and risk scores are unaffected |
| 2026-12-10 | **1.1.0** | History: local SQLite records each app's daily foreground time and traffic for 90 days; 7-day trend on Home, 14-day trend on the detail screen; first launch backfills 14 days from the system; one-tap wipe in About; 明察 itself is excluded from the stats |
| 2026-12-10 | **1.0.1** | New release certificate (1.0.0 used a temporary key); signing credentials now come from `~/.gradle/gradle.properties`, with no default password in the code; CI labels debug-signed artifacts |
| 2026-12-10 | **1.0.0** | First release: app list, permission and special-access inspection, privacy score, usage and traffic today, permission overview, JSON export |

---

Other projects by the same author: [FatCat IPTV Player](https://github.com/finebear-lang/iptv-player-android)
