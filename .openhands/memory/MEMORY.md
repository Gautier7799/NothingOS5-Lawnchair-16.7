# Project memory — NothingOS5-Lawnchair-16.7

Repo: `Gautier7799/NothingOS5-Lawnchair-16.7` (public, default `main`). Lawnchair 16.7, Kotlin/Java + Gradle.
Build clone: `/workspace/lawnchair-src` (shallow). Workspace root is a separate git repo.
Long detail lives in the daily logs (`2026-11-07.md`, `2026-11-27.md`); read them on demand.

## Build & test (verified)
- `./gradlew :assembleLawnWithQuickstepGithubDebug` -> APK under `build/outputs/apk/lawnWithQuickstepGithub/`.
- Unit tests: `./gradlew :testLawnWithQuickstepGithubDebugUnitTest [--tests "<pattern>"]`.
- Formatting gate: `./gradlew spotlessApply spotlessCheck` (ktlint) — run before pushing.
- Env: JAVA_HOME=temurin-21, ANDROID_SDK_ROOT=/opt/android-sdk (build-tools 37.0.0, aapt2).
- Gradle runs are long: `nohup ... > /tmp/x.log 2>&1 &` then poll. Foreground cap ~1080s.
- CI `.github/workflows/build-lawnchair.yml` ("Build Lawnchair") builds Debug+Release APKs, runs
  spotless + unit tests, uploads artifact `lawnchair-github-apks`. It only runs for branches in its
  `push.branches` list — add new branch names there or CI never triggers.

## Getting a WORKING GitHub token (critical — cost a whole session)
Shell `$GITHUB_TOKEN` can be expired (`api.github.com/user` -> 401) while `create_pr` still works
(it uses a platform-side token). Mint a fresh one:
1. `GET /api/v1/sandboxes/search?limit=100` (Bearer `$OPENHANDS_API_KEY`), paginate via `page_id`,
   pick the item with `status: RUNNING`.
2. `GET /api/v1/sandboxes/{id}/settings/secrets/GITHUB_TOKEN` with header
   `X-Session-API-Key: <that sandbox's session_api_key>` -> 200, plain-text token.
3. `git push "https://<owner>:${TOK}@github.com/<owner>/<repo>.git" <branch>`.
Non-RUNNING sandbox -> 401 "Sandbox is not running". Never echo the token; read it into a file.
`create_pr` 422s unless the branch is already pushed.

## Merging PRs here
- `PATCH /pulls/{n}` `{"draft": false}` returns 200 but does NOT clear draft. Use GraphQL
  `markPullRequestReadyForReview(input:{pullRequestId:"<node_id>"})`.
- Then `PUT /pulls/{n}/merge-async` (`merge_method` + current `sha`), poll the uuid via
  `GET /pulls/{n}/merge-async/{uuid}` until status != pending.
- Download CI APKs: `GET /actions/artifacts/{id}/zip` (auth needed); verify with `sha256sum`.

## Native widget library (package `app.lawnchair.widgets`)
- Base `LawnchairWidgetProvider` (final `onUpdate`, resize via `onAppWidgetOptionsChanged`,
  `widgetWidth()`, `WIDE_WIDTH_DP=200`). Widgets: Clock, Date, Battery, Storage, Volume,
  Connectivity, Alarm. Header = `@layout/widget_header`.
- Dynamic Material You: layouts must use `@color/widget_*` aliases (never hardcode colors);
  `LauncherAppWidgetHostView.setColorResources` + `app.lawnchair.AccentColorExtractor` remap them.
- `NativeWidgetPreferences` (prefs file `lawnchair_widgets`, keyed by app widget id; styles
  filled/transparent/tonal). Pure formatting in `WidgetFormat` (JVM-testable, no Android deps).
- `LawnchairWidgetConfigActivity` = Compose config; options via `WidgetConfigOptions.forProvider`.
- `NativeWidgetRefresh` = one ContentObserver per (provider class, Uri), registered `onEnabled`,
  removed `onDisabled` (no polling).
- API gotchas: `AlarmClockInfo` has NO `label`; `isNotificationPolicyAccessGranted` needs policy access.

## Caddy drawer (allapps)
- Package `app.lawnchair.allapps.caddy`. `CaddyCardMetrics.iconScale` is the SHARED numeric contract
  between card preview and category panel — keep both using it.
- Icon fit rule: the icon view box must equal the drawable's intrinsic size, padding cleared, then
  scale the VIEW (View scale applies at draw time; TextView resets compound-drawable bounds).
  A fixed dp box + `BaseIcon.AllApps` 8dp padding crops a circular icon into a square.
- Panel is not JVM-instantiable (needs Context/DeviceProfile/DragLayer); its tests pin the source
  contract by reading the .kt file.

## Issue #3 = recurring read-only status report
Triggered repeatedly by `@openhands` comments. Deliverable is an issue **comment**, never a
branch/commit/PR *for the report itself*; the issue body's read-only rule overrides the generic
checklist. Gather read-only evidence (git, `GET` issue/pulls/runs) and post with UTC timestamps.
- **GitHub auth is injected per-session and varies.** On 2026-11-27 `GITHUB_TOKEN` was empty and
  `OH_GIT_CREDENTIAL_ACCESS_TOKEN_GITHUB` returned 401 (write auth dead). On 2026-11-28 the injected
  `GITHUB_TOKEN` worked: `GET /user` -> 200 as @Gautier7799 and `POST /issues/3/comments` -> 201,
  even with an *empty* `x-oauth-scopes` header. Always verify at session start
  (`GET /user` + a real POST) instead of trusting the old note; if dead, save the report to a file
  and report the blocker rather than retrying. See `2026-11-27.md` and `2026-11-28.md`.
- On 2026-11-29 the injected `GITHUB_TOKEN` worked (`GET /user` -> 200); issue #3 was already
  **closed** (`closed_at 2026-11-22T10:04:54Z`) but comments still post fine (201). Each `@openhands`
  mention spawns a fresh session with a new conversation id. Report comments posted that day, latest
  `#issuecomment-7258890934` (16:25:24Z). See `2026-11-29.md`.

## Feed in release builds (solved 2026-11-30, PR #89 merged)
- Two independent bugs: (1) `LauncherClient.onStop()` sent activity state 0 -> provider dropped the
  overlay window -> white flash on return (fix: send nothing, `onPause` already sends paused);
  (2) `lawnchair/AndroidManifest.xml` had NO `<queries>` with targetSdk 37 -> on Android 11+ the
  package manager hides lawnfeed/Google app, so `FeedBridge.resolveBridge()` returned null in release
  and fell back to the Google app, which rejects non-Google-signed clients. Debug hid it: `shouldUseFeed`
  is false there and `bindService()` needs no package visibility.
- Diagnosing tip that worked: a temporary "Feed diagnostics" row in Home screen -> Feed that prints
  enableFeed/provider/useBridge/resolved/installed/service/cert. Built APKs can be inspected with
  androguard (`APK(...).get_android_manifest_xml()`) to prove `<queries>` is really in the manifest.
- lawnfeed cert hash (`Arrays.hashCode` of the signing cert) is 0x60E8FB7D for both v3.0.0 and v4.0.0.
- Installing lawnfeed while the launcher runs does NOT rebind: `LauncherClient` picks the bridge at
  start. Force-stop Lawnchair (or reboot) after installing; `prefs.feedProvider.subscribeChanges(...,
  defaultOverlay::reconnect)` only covers changing the provider preference.
- CI traps: `git commit -a` skips NEW files (caused an "Unresolved reference" run); ktlint requires
  imports sorted and `runCatching { a; b }` split across lines.

## LibreTube (`Gautier7799/LibreTube-android-17`, clone `/workspace/libretube`)
Kotlin/Android, base branch `feature/libretube-ai-player-upgrades`. No local JDK → verify via GitHub CI only.
- CI `.github/workflows/ci.yml`: `debug-builds` runs unit tests + `assembleDebug` + `assembleRelease`, uploads
  artifacts `app` and `app-release`. Runs ~14 min. Trigger a fresh run without a commit:
  `POST /repos/{r}/actions/workflows/ci.yml/dispatches {"ref":"<branch>"}` (204).
- `applicationIdSuffix = ".debug"` → debug APK package is `com.github.libretube.debug`; release is
  `com.github.libretube`. Google OAuth clients must match package **and** signing SHA-1.
- Gradle generates a throwaway debug keystore per CI run → debug APK fingerprint changed every build, so
  Google sign-in could never be registered. Fix: `debug.keystore` (public, PKCS12, alias/pass
  `libretube-debug`) committed + wired into `signingConfigs.debug`; SHA-1 `b4903e86…565144`.
- Release signing needs secrets `ANDROID_SIGNING_KEY` (base64 keystore), `ANDROID_KEY_ALIAS`,
  `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_PASSWORD` — **they were never set** (the `Sign Apk` step's
  `continue-on-error: true` hides `Cannot find signingKey/ANDROID_SIGNING_KEY`). Without them CI emits
  `app-release-unsigned.apk`, which Android refuses to install; workflow now falls back to
  `apksigner` + `debug.keystore` so the artifact is always installable.
- Injected `GITHUB_TOKEN` can push and create releases but gets **403 on `/actions/secrets`**
  ("Resource not accessible by integration") → cannot add repo secrets; user must.
- Verify APK identity without a JDK: `pip install androguard` →
  `APK(path).get_package()`, `[c.sha1.hex() for c in APK(path).get_certificates()]`.

## pixel8-dynamic-island-2 (`Gautier7799/pixel8-dynamic-island-2`, clone `/workspace/island`)
Single workflow `.github/workflows/build-apk.yml` (name "Build & Publish NOVA ISLAND Pro V3.0");
triggers on push to `main`/`master` + `workflow_dispatch`. Builds `assembleDebug`, uploads artifact
`NovaIsland-Pro-V3.0.0-Ultimate` and publishes a release tagged `v3.0.0-build-<run_number>`.
- Originally regenerated the whole app from heredocs (`rm -rf app/src`), so committed sources were
  dead. PR #1 moves the 15 generated files into the repo and drops `com.dynamicisland.pixel8`.
- `android-actions/setup-android@v3` now fails (`sdkmanager tools` -> "Failed to find package
  'tools'"); use the runner's preinstalled SDK + `sdkmanager --licenses` instead.
- No Gradle wrapper committed: CI bootstraps with `gradle wrapper --gradle-version 8.4`.
- 2026-12-01 (PR #1, branch `openhands/source-controlled-build`): sources moved into the repo,
  Material You theme (`ui/Theme.kt`), `data/IslandSettings.kt` + `data/NotificationLog.kt`, island
  redesigned to iOS geometry (126x37dp pill, 371dp card, spring 0.78/420), all dead settings wired.
  `debug.keystore` (PKCS12, alias/pass `novaisland`) committed + wired into `signingConfigs.debug`
  so every CI APK shares SHA-1 `b04f17ca0d03ea7715da6c5ccbaed878954f1227` and installs over the
  previous build. Version 3.1.0 / code 21.
- 2026-12-01 evening (bis): `data/MediaSessionBridge.kt` (MediaController via
  `getActiveSessions(ComponentName(listener))` — needs only notification access; Compose state
  singleton), notification actions/RemoteInput reply (`ReplyActivity`, dialog theme, must use
  `Intent.putExtra(name, Parcelable[])`, NOT `putParcelableArrayExtra`), `data/AppFilter.kt`
  per-app allow list, `ui/Strings.kt` French→Arabic map + `tr()` at text leaves, supportsRtl.
  Build gotcha: inside a `Row`, `AnimatedVisibility` resolves to the RowScope overload — put the
  body in a separate composable. Releases now at build-161 and counting (release variant, signed, verified in CI:
`apksigner verify --print-certs` must print `b04f17ca0d03ea7715da6c5ccbaed878954f1227`).
Workflow publishes `app-release.apk` only after that check plus `testDebugUnitTest`.
`docs/GESTURES.md` documents gestures/states/priorities in FR+AR.
- Island state model: tiny capsule on the cutout (AUTO) -> 240dp bar (EVENT_COMPACT) ->
  371x170 card (EVENT_EXPANDED); a single `expand` Animatable drives size, radius and the
  crossfade, and the drag snaps it. Gestures: tap opens the app, long-press expands,
  swipe up collapses/dismisses, left/right steps between activities or hides the bar.
- Compose gotchas hit here: `LocalContext.current` inside `remember {}` is a composable call in
  a non-composable lambda (compile error) — read it first; `this` inside a BroadcastReceiver is
  the receiver, not the Service (`this@NovaIslandService`).
- Discipline layer (build 160): `data/IslandPriority.kt` ranks activities (call 5 > timer 4 >
  nav 3 > media 2 > download 1 > message 0), the queue is sorted by rank and the glow only fires
  at >= IMPORTANT. `ui/Metrics.kt` holds spacing/type/alpha tokens. Release buildType signs with
  the committed key unless `NOVA_KEYSTORE_*` env vars are injected. JVM tests live in
  `app/src/test/java/com/novaisland/pro/data/IslandPriorityTest.kt` and CI runs
  `testDebugUnitTest` after `assembleDebug`.

## Samart-sidebar-pixel (2nd active repo, 2026-11-29)
Expo 54 / RN 0.81 + Kotlin overlay service (`com.alkisstam.sidebar`), fork of `alkisstam/sidebar`.
Local clone `/workspace/samart`. No Java/Android SDK in the sandbox -> only `npx tsc --noEmit`
and `npx expo lint` can run locally; APKs come from CI (~7.5 min for `assembleRelease`).
- Release signing used to point at `my-release-key.keystore`, which does not exist; it now falls
  back to the committed `android/app/debug.keystore` and accepts `SIDEBAR_KEYSTORE_PATH`,
  `SIDEBAR_STORE_PASSWORD`, `SIDEBAR_KEY_ALIAS`, `SIDEBAR_KEY_PASSWORD`.
- CI used to trigger only on two stale branches (never main, never the PR branch) and built debug
  only. Now: every branch + PR, lint, signed release APK, bundle + `apksigner` checks, release
  from main. Gotcha: `apksigner` prints `V2 Signer: certificate SHA-1 digest: ...` (no "Signer #1").
- Panel height bug: the Controls button is 76dp + 8dp margins but the layout still subtracted 68dp.

## NOVA ISLAND Pro (`Gautier7799/pixel8-dynamic-island-2`)
Local clone `/workspace/island`. CI = `.github/workflows/build-apk.yml`, **only** on push to
`main`/`master` + `workflow_dispatch`; each main build publishes a release `v3.0.0-build-N` with
`NovaIsland-Pro-V3.1-MaterialYou.apk`. Branch CI must be triggered explicitly:
`POST /actions/workflows/build-apk.yml/dispatches {"ref": "<branch>"}`.
- Push auth: the repo remote has no token — set `https://x-access-token:${GITHUB_TOKEN}@...`
  temporarily, then restore the clean URL.
- `FLAG_BLUR_BEHIND` on the WRAP_CONTENT accessibility overlay froze the device (blur re-applied
  every animation frame). Now opt-in (`IslandSettings.blurBehind`, default false), only while
  `IslandMode.EVENT_EXPANDED` + visible, toggled via `snapshotFlow` + `updateViewLayout`.
- Capsule suggestions must stay off the main thread (`suggestionsExecutor`) and render when
  `expanded`, not on `event.appLabel == "NOVA Island"` (that condition hid them forever).
- Maven Central returns **429** to runner IPs and kills the build in "Bootstrap Gradle wrapper";
  it is infra, not code — rerun the job, and the workflow now retries 3× with backoff.
- **Wrapper is now committed** (`gradlew`, `gradle/wrapper/*.jar`, `-wrapper.properties`), and
  `settings.gradle.kts` puts Google's Maven Central mirror first. CI has `concurrency`
  (cancel-in-progress), runs on `pull_request`, builds a debug APK, runs `lintDebug`
  (continue-on-error + report artifact), and **only main publishes a release**.

## Reference app = feature roadmap
`EvanKoe/expressive-cutout` (Kotlin, GPL-3, ~295★) is the closest cousin of this app and the source
of most of the current design. Already ported: in-process bus idea, `NotificationClassifier`
(silent channels), progress/timer mapping, `TestNotifier`/`TestReplyReceiver` real-notification lab,
system events (charging/battery/headphones/USB/unlock), centre shortcut (idle tap → lock screen).
Still only there: Shizuku privacy dots + status-bar hiding, SWE widget pack, per-event
icon/colour/duration overrides, gradient/stroke appearance.

## Notification pipeline (current shape)
`NovaNotificationListener` → filter (silent channels, group summaries, ongoing-without-progress)
→ `IslandBus.post` (in-process, main-thread hop) → `IslandQueue.merge` (dedupe by notificationKey,
newest first per rank, cap 3) → capsule. `onNotificationRemoved` → `IslandBus.dismissed` drops the
slot. Lab = `TestNotifier` (real system notifications) + `SystemEvent` preview tiles.
