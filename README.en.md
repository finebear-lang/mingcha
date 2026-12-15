# MingCha 明察

[中文说明](README.md) | English

[![Build APK](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml/badge.svg)](https://github.com/finebear-lang/mingcha/actions/workflows/build.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

MingCha is an Android tool that shows what each app asks for and how it behaves — permissions, special access, foreground time and traffic — and can clean up known carrier and system telemetry components when you choose to.

- **Inspection is read-only**: it does not revoke permissions, kill background apps or fake system state.
- **Cleaning is explicit**: it happens only on the Cleanup tab, through Shizuku as shell, with no root; every uninstall asks for confirmation.
- **No `INTERNET` permission**: data cannot leave, not because of a promise but because the capability is absent.

**Download:** [latest release](https://github.com/finebear-lang/mingcha/releases/latest) — requires Android 8.0 or newer

## Getting started

1. Install the APK.
2. For screen time and traffic, follow the prompt on Home and grant **Usage access** in system settings. The app list, permissions and reporting detection work without it.
3. To clean telemetry: open **Cleanup** → if Shizuku is missing, tap **Install bundled Shizuku** (the system installer asks once more) → open Shizuku and start it under **Wireless debugging** in Developer options → return to MingCha and request permission.
4. Pick a component on Cleanup and uninstall it. If uninstall fails, the app tries disable; the page shows the command, exit code and result, and you can restore later.

Shizuku has to be started again after every reboot. On Android 11 and newer you can start it on the phone; on Android 8–10 you need a computer with ADB.

## Features

| Screen | Contents |
|---|---|
| Home | Privacy score (expandable explanation), installed app count, high-risk count, foreground time and traffic for today, 7-day trend, the five riskiest apps, the most-requested permissions |
| Apps | Search and sort by risk / usage today / name; each row shows a risk level and a permission summary |
| App detail | Risk score with an expandable breakdown, foreground time and traffic today, 14-day trend (time / traffic), APK size, special access, permissions, installer and install time, reporting-component facts card, shortcut to system app info |
| Permissions | Grouped by permission: how many apps hold it, tap to see the list |
| Reporting | Whether the built-in carrier / system reporting components are present, split into package-name hits and APK-content hits; ADB commands, addresses to block and caveats |
| Cleanup | Status of TelemetryCleaner's 14 packages under the current user; install or open Shizuku; uninstall / disable / restore; confirmation, command, exit code and result |
| About | The three rules, current status (including APK scan progress), appearance (follow system / dark / light), JSON export |

## Risk score

- Permissions are first grouped by category: the heaviest permission in a category counts in full, the rest at 30%.
- Special access is added separately: accessibility 25, device admin 25, notification listener 15, overlay 12, usage access 10, battery whitelist 6.
- Known reporting components: package-name hit adds 25; a known address found only inside an APK adds 8.
- System apps are scaled by 0.85.
- The raw score is compressed into 0–97: `100 × (1 − e^(−raw / 80))`. Bands: ≥60 high, 30–59 medium, <30 low.
- Privacy score = `100 - average risk × 1.1`, clamped to 15–97.

The app detail screen expands every item; the screen and the model share `RiskModel`, so there are not two versions of the calculation.

## Telemetry detection and cleanup

The app ships a facts table (`app/src/main/assets/carrier-telemetry.json`, 4 facts) and 14 cleanable package names. It stores only package names, domains, IPs, collected fields, conditions and sources; descriptions are written independently and no article text is copied. The carrier package list and verification notes are ported from [TelemetryCleaner](https://github.com/Eynnzerr/TelemetryCleaner) (MIT). Maintenance details are in [docs/carrier-telemetry.md](docs/carrier-telemetry.md).

Detection has two layers:

- **Package name match**: an installed package matches a known component (the 14 known packages across the three carriers).
- **Static APK scan**: the installer archive is opened read-only and `classes*.dex`, `resources.arsc` and text resources are searched for known domains, IPs and code packages. Results are cached locally and invalidated by the app's update time; scans run in background batches and do not block the app list.

A miss does not prove absence (`.so`, encrypted or obfuscated strings are not scanned); a hit only means the component is present or the string exists in an installed APK, not that anything was uploaded.

The Cleanup tab performs fixed operations on those 14 packages:

- The main operation is `uninstall --user 0 <package>`; if it fails, the app tries `disable-user --user 0 <package>`.
- Restore uses `install-existing` (uninstalled for this user) or `enable` (disabled).
- Operations affect only the current user (user 0). The system partition copy remains; uninstalling clears the component's data for this user. Every uninstall asks first; buttons are disabled until Shizuku is authorised, and each operation shows the command, exit code and output.
- Package names can only come from the built-in list; nothing external is accepted. The app remembers packages it removed so the restore entry survives on ROMs that stop returning package info.
- ROM-protected components in the list (vivo's `com.vivo.devicereg`) are expected to be blocked under plain shell (UID 2000); the page marks them. They need root (Shizuku started with root) or Dhizuku; Dhizuku is not integrated yet.

### Why Shizuku still has to be installed / started

MingCha already bundles Shizuku's client library and the v13.6.0 manager APK, but Shizuku's server must run as shell, and Android does not let a normal app elevate itself. The first start therefore remains with you: Wireless debugging in Developer options on Android 11 and newer, ADB from a computer on Android 8–10, or root if available (Shizuku can also be started with root). Installing the bundled Shizuku still requires you to allow installs from MingCha and confirm the system prompt. After that, MingCha requests Shizuku authorisation and uses the package-manager service for the fixed commands.

## Permissions and privacy

Three business permissions:

- `QUERY_ALL_PACKAGES` — to list every installed app on Android 11+.
- `PACKAGE_USAGE_STATS` — usage access, granted in system settings; without it the app still works, but today's time and traffic show as not granted.
- `REQUEST_INSTALL_PACKAGES` — only to install the bundled Shizuku manager v13.6.0; Android asks you to allow MingCha to install apps and then confirms once more.

The Shizuku SDK also brings in `moe.shizuku.manager.permission.API_V23` to request Shizuku authorisation; it does nothing when Shizuku is not installed. AndroidX adds `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, used only by this app.

There is **no `INTERNET`**, no runtime permissions for storage, contacts or location, and no root request.

| Item | What it does | Why |
|---|---|---|
| Network | No `INTERNET` in the manifest | The system does not grant the capability, not a promise |
| Data | Local SQLite, daily aggregates, 90-day retention, one-tap wipe | Only "how long app X ran on day Y and how many bytes it moved" — no events, pages or content |
| Export | System share sheet (`ACTION_SEND`) | Whether it leaves, and to whom, is your tap |
| Cleanup | Only fixed operations on names from the built-in list; every uninstall is confirmed; the operation log is only shown on screen | Arguments are generated from the list; nothing external is accepted |
| Remembered packages | Names of packages the app removed are stored in local SharedPreferences | Keeps restore reachable when a ROM stops returning package info |
| Bundled installer | The only bundled binary is an unmodified Shizuku v13.6.0 APK; a unit test pins its size and SHA256; it is installed through PackageInstaller | The user must allow and confirm the install; MingCha cannot start Shizuku's service for you |
| Exported components | The launcher is `exported="true"`; the Shizuku provider is exported as required and protected by `INTERACT_ACROSS_USERS_FULL` | Other apps cannot open detail or permission screens |

## Screenshots

Rendered from the real Compose code with Paparazzi + layoutlib; sample data is for demonstration:

| | |
|---|---|
| ![Home](dist/screenshots/01-home.png) | ![App detail](dist/screenshots/03-detail.png) |
| ![Reporting tab](dist/screenshots/09-reporting-tab.png) | ![Cleanup tab](dist/screenshots/10-cleanup.png) |
| ![Install bundled Shizuku](dist/screenshots/11-install-shizuku.png) | ![Light home](dist/screenshots/06-light-home.png) |

Real-device screenshots: [1.5.0 facts card](dist/screenshots/device-1.5.0-regservice.png) · [1.5.0 breakdown](dist/screenshots/device-1.5.0-breakdown.png) · [1.6.0 Reporting tab](dist/screenshots/device-1.6.0-reporting.png) · [1.6.0 handling guidance](dist/screenshots/device-1.6.0-reporting-guide.png)

## Build

Requires JDK 17 and the Android SDK (compileSdk 35 / build-tools 35.0.0):

```bash
# 1. Point at your Android SDK (or let Android Studio create this)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# 2. Build
./gradlew assembleRelease
# output: app/build/outputs/apk/release/app-release.apk

# 3. Tests
./gradlew testDebugUnitTest
./gradlew verifyPaparazziDebug
```

Signing keys are not in the repository: configure `MINGCHA_STORE_FILE`, `MINGCHA_STORE_PASSWORD`, `MINGCHA_KEY_ALIAS` and `MINGCHA_KEY_PASSWORD` in your local `~/.gradle/gradle.properties`. Without them, release falls back to the debug certificate; CI renames such artifacts to `*-DEBUG-SIGNED.apk`.

- Kotlin 2.0.21 / AGP 8.7.3 / Gradle 8.9 / JDK 17
- minSdk 26 (Android 8.0), targetSdk 35
- R8 minification + resource shrinking; single module, no networking library, no ads, no analytics
- The only third-party SDK is Shizuku (client library 13.1.5 + bundled manager APK 13.6.0, Apache-2.0)
- Paparazzi for screenshots (test only, not in the APK)

`recordPaparazziDebug` regenerates `app/src/test/snapshots/images/`; `verifyPaparazziDebug` compares against the baselines. CI builds a release APK on every push / PR and fails if `INTERNET` ever appears in the manifest.

## Project layout

```
app/src/main/java/com/mingcha/app/
├── MainActivity.kt   app shell and navigation
├── Repo.kt           data layer: permissions, special access, usage, traffic
├── Models.kt         AppEntry / Snapshot and friends
├── HomeScreen.kt     home
├── AppsScreen.kt     app list
├── DetailScreen.kt   app detail
├── PermsScreen.kt    permission overview
├── Carrier.kt        reporting-component facts, parsing and matching
├── CarrierScanner.kt static APK string scan and its local cache
├── CarrierScreen.kt  Reporting tab and handling guidance
├── Cleanup.kt        cleanup actions, fixed commands and bundle constants
├── CleanupRepo.kt    package-state reads, uninstall and restore
├── CleanupRoute.kt   Shizuku listeners and Cleanup tab state
├── CleanupScreen.kt  Cleanup tab (confirmation, log, guidance)
├── Privilege.kt      Shizuku state and package-manager service calls
├── ShizukuInstaller.kt  installs bundled Shizuku through PackageInstaller
├── ShizukuInstallReceiver.kt  receives the system install status
├── AboutScreen.kt    about
├── Components.kt     score ring, risk pills, icon loading
├── Theme.kt          colours and type
└── Util.kt           formatting helpers
```

The UI design checklist is in [docs/design.md](docs/design.md).

## Verification

**Verified on a real device:** a Xiaomi M332BF (Android 17, API 37) ran Home, Apps, Detail, Permissions and Reporting. Usage access was granted and revoked, 14-day backfill, time / traffic switching and history rebuild were checked, and the numbers matched the system's usage events. 1.5.0 verified RegService package-name detection, the facts card and the "reporting component 25" part of the score; the APK content scan completed 454 apps (about 5 minutes). 1.6.0 verified the Reporting tab: four components hit (two by package name, two only inside APKs), with commands, blocking addresses and general guidance rendered correctly.

**Verified in the build:** Gradle build, R8, APK signature, screenshot regression and unit tests; the APK has three business permissions plus the Shizuku API permission and no `INTERNET`; a unit test pins the bundled Shizuku size and SHA256.

**Not verified yet:** the 1.7.0 real-device path — installing the bundled Shizuku and the Cleanup tab actually uninstalling / disabling / restoring after Shizuku authorisation. Only the build, unit tests and screenshot regression have passed. Usage aggregation on other vendors' ROMs, Android 8–10 devices, 90-day rolling performance and full APK scan cost on other devices are also unverified.

## Known limitations

- The risk score is a heuristic for ordering, not a verdict; it only answers "who should I look at first".
- Traffic comes from `NetworkStatsManager`; some ROMs restrict the mobile query without a SIM, and it is skipped silently.
- History comes from the system's daily aggregates; it is lost when you change device, clear data or reinstall, with no cloud sync. Some ROMs drop days; the UI does not pretend otherwise.
- Cleaning needs Shizuku: it must be restarted after every reboot; on Android 8–10 starting it needs a computer with ADB. ROM-protected components need root or Dhizuku; Dhizuku is not integrated. Whether disable / uninstall works depends on the model and ROM.
- Commands on the Reporting tab need a computer with ADB; the Cleanup tab uses Shizuku and needs no computer on Android 11+.
- `QUERY_ALL_PACKAGES` and `REQUEST_INSTALL_PACKAGES` are Google Play sensitive permissions. This build is meant for sideloading and personal use, not a Play listing; bundling the Shizuku APK also means F-Droid inclusion needs an extra policy check.

## Changelog

| When | Version | What changed |
|---|---|---|
| 2026-12-15 | **1.7.0** | New Cleanup tab: uninstall / disable / restore telemetry components under the current user via Shizuku, no root (14 packages from TelemetryCleaner); bundles the Shizuku manager v13.6.0 and guides installation through the system installer; a failed uninstall falls back to disable; every operation is confirmed and shows the command, exit code and output; adds `REQUEST_INSTALL_PACKAGES` |
| 2026-12-14 | **1.6.0** | New Reporting tab: per-component package-name hits, APK-content hits and misses; uninstall / disable / restore commands, addresses to block and caveats |
| 2026-12-14 | **1.5.0** | Known reporting-component detection: four documented carrier / system components; package-name matching plus static APK scanning for domains / IPs / code packages; facts card; new risk item for reporting components |
| 2026-12-11 | **1.4.0** | Light theme; expandable score explanation on Home and Detail; single `RiskModel` implementation |
| 2026-12-11 | **1.3.0** | Design review: unified wording; touch targets raised to 48dp |
| 2026-12-10 | **1.2.0** | Risk scoring reworked: permissions grouped then compressed; today's usage from live events; history schema bump clears and recomputes |
| 2026-12-10 | **1.1.3** | Fixed history: durations are no longer double-counted, and traffic backfill no longer piles onto one day |
| 2026-12-10 | **1.1.2** | The About screen reads the version from the system |
| 2026-12-10 | **1.1.1** | Unauthorised metrics consistently say "needs permission" with a shortcut, instead of showing 0 |
| 2026-12-10 | **1.1.0** | History: local SQLite records daily foreground time and traffic per app for 90 days; 7-day home trend, 14-day detail trend; first launch backfills 14 days |
| 2026-12-10 | **1.0.1** | New release certificate; signing credentials from `~/.gradle/gradle.properties`; CI labels debug-signed artifacts |
| 2026-12-10 | **1.0.0** | First release: app list, permissions and special access, privacy score, usage and traffic today, permission overview, JSON export |

## License

[Apache License 2.0](LICENSE) — use it, change it, redistribute it; keep the copyright and licence notices.

Third-party components (AndroidX / Jetpack Compose / Kotlin / Shizuku and others) are listed in [NOTICE](NOTICE); TelemetryCleaner's package list and package-manager call reference are used under its MIT licence.

---

Other projects by the same author: [FatCat IPTV Player](https://github.com/finebear-lang/iptv-player-android)
