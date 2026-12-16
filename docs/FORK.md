# Maintaining Nes0x/essentials

[English](FORK.md) · [Polski](FORK.pl.md) · [Island behavior](ISLAND_FORK.md)

[Repository](https://github.com/Nes0x/essentials) · [Actions](https://github.com/Nes0x/essentials/actions) · [Fork APKs](https://github.com/Nes0x/essentials/releases) · [Upstream releases](https://github.com/sameerasw/essentials/releases)

## Branches and issues

| Work | Working branch | Target |
| --- | --- | --- |
| Fork fix/feature | `fix/<topic>` or `feat/<topic>` | PR to Nes0x/essentials:main |
| Upstream release migration | `migration/<tag>-<sha>` | Review and merge into main, preserving upstream ancestry |
| Upstream contribution | Separate branch based on upstream | sameerasw/essentials:develop; follow [upstream rules](https://github.com/sameerasw/essentials/blob/main/CONTRIBUTING.md) |

Keep one purpose per PR. Describe user-visible changes, tests and regression risks. Track work in [Issues](https://github.com/Nes0x/essentials/issues); report build number, Android version, steps, expected and actual behavior. Check duplicates and use Closes #number when appropriate. See [AGENTS.md](../AGENTS.md) for session startup.

## Fork regression map

Locate classes with `git ls-files '*ClassName.kt'`. Application source lives in [the Essentials package](../app/src/main/java/com/sameerasw/essentials).

| Area | Code | Regression checks |
| --- | --- | --- |
| Updates | UpdateRepository, AppUpdateWorker, SettingsActivity | UpdateRepositoryTest, stable and prerelease channels, independent outages. Only a higher fork build with its matching APK can trigger a download. The upstream version is informational. |
| Status bar icons | StatusBarIconRegistry, StatusBarIconUtils, StatusBarIconHandler, StatusBarIconViewModel | StatusBarIconBlacklistPolicyTest: preserve entries from SystemUI Tuner/other tools across setting changes, reset and network updates; verify optional Motorola `ims` hiding persists across process/device restart without disabling IMS. |
| Island rules | IslandDisplayPolicy, IslandRuleEditor, IslandCoordinator, IslandController | IslandDisplayPolicyTest, IslandControllerTest; preview vs rotation, fullscreen, foreground app changes, mixed-source stacks; COMPACT vs COMPACT_INLINE with the secondary bubble on/off |
| Compact position | IslandRoot, CompactTemplate | CompactPositionTest, collapse with and without notifications, toggle visual centering, check both bubble sides |
| Notifications/bubbles | NotificationView, NotificationListener, NotificationsPlugin, BubblePolicy, NotificationRepostFilter | ConversationNotificationTest; messages sharing a timestamp, restamped edits and subsequent replies, stable icons, change app while multiple icons are present, restore hidden stack, repost, open bubble, lock and DND |
| Queue/timing | NotificationQueue, PopupCountdown, IslandController, NotificationTimingSettings | IslandControllerTest; hold, per-app time, global fallback |
| Clock/recording | ChronometerRepository, ClockNotification, ScreenRecordingNotification | ClockNotificationTest, ScreenRecordingNotificationTest; start, pause and stop on device |
| Island plugins | CalendarPlugin, FlashlightPlugin, TimerPlugin, NavigationPlugin | On-device availability, update and disappearance |
| SDK/Tasker | IslandPayload, PayloadValidator, RemoteItemMapper | Older payloads; expandedTimeoutMs, onExpandedTimeout and onDismiss |
| Remote surfaces | RemoteSurfaceSession, RemoteSurfaceLifetime | RemoteSurfaceLifetimeTest; provider disconnect/reconnect, stale callbacks, bounded retries, resize and release |
| Optional modules | ModulePreferences, ModuleRegistry, ModuleCatalog | ModulePreferencesTest, ModuleRegistryTest. Toggle one tab with unknown IDs saved, restore a category with exclusions and check the confirmation for each profile. |
| Text/search | values/strings.xml, values-pl/strings.xml, FeatureRegistry | Validator, DeepLinksTest, search and Polish number forms |

## Island preferences

ForkNotificationSettings.kt is the source of truth; SettingsRepository preserves existing constant aliases. Update the table and ForkNotificationSettingsTest when adding keys. Check migrations before changing key names or types.

| Key | Type/default |
| --- | --- |
| `island_display_rules_v1` | String, empty. Lines contain screen mode, group, source package, foreground package and presentation; each of the first four fields can contain comma-separated alternatives (empty group/app fields are unrestricted). Single-value rules retain the original encoding. Older versions do not support multi-value fields; optional SHOW allows all three visibility exceptions; SHOW_LANDSCAPE, SHOW_FULLSCREEN and SHOW_OWNER select them independently. OFF pauses a rule. COMPACT_INLINE keeps notification icons on the Island even with the secondary bubble enabled; existing COMPACT rules retain their behavior. |
| `island_bubbles` | String, show; alternatives open and all. |
| `island_notif_touch_pause` | Boolean, true. |
| `island_notif_conversations` | Boolean, false. |
| `island_notif_hub_panel` | Boolean, false |
| `island_notif_skip_shown` | Boolean, true. |
| `island_notif_keep_reading` | Boolean, false; manually expanded notifications stay open. |
| `island_notif_durations` | JSON string, empty map; package → 2000–60000 ms. |

The first active matching rule wins; specificity is source, foreground app, group, then mode (exact combination, fullscreen state, orientation, any). Only the selected exceptions bypass default landscape/fullscreen/source hiding; all other restrictions still apply. Legacy SHOW continues to mean all three exceptions. Screen lock, shade, foldable orientation and item constraints remain independent. Preview assumes those conditions are met. See [Island fork guide](ISLAND_FORK.md).

Test full app backup separately from Island configuration sharing, including all eight keys and importing from upstream. Full replacement can remove missing keys. Package names may reveal installed apps; use fictional examples.

## Upstream release migration

1. [Upstream check](../.github/workflows/upstream-check.yml) checks published releases, including beta releases, daily. A commit on upstream main/develop alone does not trigger migration.
2. Review the generated migration branch, translation checks and conflicts. Conflicts or workflow-file changes stop automatic branch publishing. Open a PR into main manually.
3. Review the regression map. Keep Polish strings in values-pl; values-pl-rPL/strings.xml has an empty resources element so Android inherits Polish strings.
4. Merge preserving parents; squashing loses the ancestry used by git merge-base --is-ancestor.

To inspect the latest published release without switching branches (Git and authenticated GitHub CLI required):

```bash
(
  set -eu
  tag=$(gh api repos/sameerasw/essentials/releases --jq '[.[] | select(.draft == false)] | max_by(.published_at).tag_name')
  git fetch --no-tags https://github.com/sameerasw/essentials.git "refs/tags/$tag"
  release=$(git rev-parse 'FETCH_HEAD^{commit}')
  echo "$tag $release"
  git log --oneline "HEAD..$release"
  git diff --stat "$release...HEAD"
)
```

The log shows missing release commits; the three-dot diff shows fork changes since the common ancestor. Fetch full history for shallow clones.

## Build, checks and releases

For fork work, follow the CI-first verification policy in [AGENTS.md](../AGENTS.md). Run the static checks locally; the Gradle command below is an optional full local diagnostic, not a per-task requirement. Final Android verification belongs to the existing PR CI. Use JDK 21, Android SDK 37 with minor 1 and the Gradle wrapper (see [app/build.gradle.kts](../app/build.gradle.kts)). Minimum runtime API 26; target API 37.

```bash
git diff --check
python3 scripts/check_fork.py
python3 scripts/validate_strings.py --strict
bash gradlew --no-daemon testDebugUnitTest :app:assembleDebug
```

For docs-only changes, check links, diff and the fork validator. For translations, validate strings. For SDK changes, test older clients. Unit tests do not establish device behavior.

| Workflow | Purpose |
| --- | --- |
| [Android CI & Release APK](../.github/workflows/fork-release.yml) | Code PRs to main or manual build, draft or explicit publication; no Android build on a documentation-only PR |
| [Documentation & Validation](../.github/workflows/validate-translations.yml) | Preference/documentation agreement and strict resource checks, including translation PRs |
| [Copilot Setup Steps](../.github/workflows/copilot-setup-steps.yml) | Prepare the Copilot cloud agent toolchain and warm caches; see [environment setup](CODEX_ENVIRONMENT.md) |

Merge code PRs with a merge commit. CI retains the unsigned APK for seven days. A manual run on main looks up the second parent and reuses a successful same-repository PR build only when the Git tree and version inputs match, unit tests and the Android 14 emulator check passed, and the artifact is available. The release keeps the original build number. Missing or expired candidates and direct main changes require a fresh build and tests. A checksum mismatch stops signing. Source archives and release notes always come from main. Documentation-only PRs run Documentation & Validation without compiling Android.

For another fork build of the same upstream version, keep versionName and versionCode. The updater compares FORK_BUILD. Ensure it exceeds the published build number and never lower versionCode. Review upstream version changes in the original PR.

Release builds the unsigned APK and validates preferences and translations in parallel with a separate job that runs unit tests and builds Debug. The Android 14 emulator starts as soon as the Debug job succeeds. Signing requires both the Release job and the emulator check to pass. Signing on main uses the existing key; default build mode never publishes. Explicit release modes create and verify a draft before publication. Missing signing credentials fail without publication. See [release policy](RELEASING.md). Tags use fork-vVERSION-build.RUN_NUMBER; Android upgrade compatibility depends on signing and versionCode, not the run number.

Before retrying, inspect existing runs for the commit:

```bash
gh run list -R Nes0x/essentials --commit "$(git rev-parse HEAD)" --json workflowName,event,status,conclusion,url
```

Prefer retrying the failed job over starting duplicate releases. scripts/release_notes.py includes up to 12 first-parent commit subjects since the previous fork tag when available, plus comparison link; publish adds APK SHA-256.

Upstream automation files remain for compatibility. The existing maintenance policy disables Apply Community Translations, Contribution Gate, Issue Fields, Issue Type and Telegram Notify in this fork. After migration check actual status with `gh workflow list --all -R Nes0x/essentials`; enabled states do not travel with a clone.

CI first uses the normal Maven Central endpoint to preserve Gradle's cache identity. For recognized transient dependency failures, `scripts/ci_gradle.py` switches to the documented Google Cloud Maven Central mirror, including Robolectric's separate resolver, before one final bounded attempt at the original endpoint. Release and debug builds share this policy and retain Gradle and Robolectric caches. Internal PR cache writes are scoped to their merge refs; external forks are read-only. Actual compile/test failures are not retried. Signing and publication gates remain unchanged.

## Visual performance

App settings offer independent new-feature glow and animated-glow switches (both default on). Disabling animation keeps the static highlight; disabling glow removes the rendering layer without changing feature availability or search highlighting. The existing app blur setting also controls feature-card menu blur. Island backdrop updates only submit changed drawable parameters; the selected blur radius is unchanged. Check expanded/compact transitions, asymmetric corners, hiding, reattachment, and scrolling with blur on/off on a real device.

App blur intensity (25–100%, default 100%) scales the progressive edge, navigation underlay and feature-card blur; scroll motion blur remains independent. Disabling app blur also disables navigation underlay blur while preserving dimming and navigation geometry. Island progressive pulse blur is omitted while its radius is zero; the actual background radius remains independently adjustable. Verify scrolling and predictive back with blur disabled, reduced and full, and verify Island pulse onset/end and steady state on hardware.

The optional lightweight app edge effect replaces native blur only where an edge gradient is already drawn (e.g. top and bottom bars). The Island progressive pulse now defaults to a feathered-outline approximation without a viewport-wide filter; precise progressive blur retains the original renderer and is independently selectable. Existing on/off preferences and cross-window backdrop blur radius are unchanged. Compare both progressive modes during notification pulses and expansion on hardware; the approximation is intentionally not pixel-identical.

Visual quality presets atomically adjust only the five decoration quality preferences; they do not enable or disable Island plugins, gestures, the global blur switch or backdrop blur. The lightweight animation switch halves directional shader samples and reduces Island particle density and decorative update frequency. All scroll blur collectors suspend while idle, including lists, grids, pagers and regular scroll states. Glow masks use surface bounds and are omitted when glow is disabled. Compare regular/fling/pager scrolling and Island transitions on hardware with exact and lightweight effects. See the performance measurement protocol in docs/PERFORMANCE.md.

Opt-in adaptive visual quality (Android 10+) temporarily uses light edges, caps app blur, reduces decorative samples and selects lightweight Island progressive blur when thermal severity is severe. The saved settings and backdrop blur are not changed. The 10-second frame timing diagnostic records the app window only and is removed automatically; it is not an overlay FPS measurement.

Light progressive blur now fades the actual silhouette in six bounded rings, strongest at the bottom, instead of drawing a faint external outline. Strength (0–100%, default 85%) and reach (6–32 dp, default 18 dp) are independent of backdrop blur and stored with Island visual preferences. Opening a layered card triggers the light pulse; a local settings preview uses the same renderer. Exact blur and notification timing are unchanged. Compare the preview and real Island over bright and dark backgrounds, including camera clearance.

## Migration to v23.0-beta.1

The phone uses versionCode 80 and still requires a higher Nes0x build with a matching APK, even on beta. Wear updates use the separate watch repository. The Island SDK and Tasker package identifier are unchanged.

Brief-only items can be opened manually. Check notification order with media on both sides, split bubbles, and collapse with balancing on and off. The media width preference overrides the new expanded bubble default. Live updates retain the 1–3 limit.

Island file sharing keeps display rules and app-specific durations. Both may contain package names and are omitted when submitting to the public gallery. Test file import and full backup separately. Check feather strength and reach, exact blur and thermal fallback on hardware.

## Optional modules

Hold a feature card in the menu, search results or a group to hide it or pause its tasks. The same action appears on Quick Settings tiles linked to a feature. The confirmation lists affected features, indexed settings and tasks. Select **Only disabled and hidden items** in Settings → Optional modules to restore features or tabs. Hiding a favorite preserves its pinned position.

Watch notifications, calls, sound mode control and journey progress can be paused separately. Phone tracking continues. Hiding Screenshots stops detection and cancels pending automatic cleanup, including shared screenshots. Restoring it skips images captured during the pause. It does not recreate canceled cleanup jobs.

Open Settings → Optional modules. Tap a category name to see its features. Its switch preserves individual exclusions. Turning on a child restores its required parents. The three feature profiles replace the feature selection and leave toolbar sections and DIY rules alone. Choices are local to the device and separate from settings backups. Changing a tab preserves unknown tab IDs. The confirmation shows watch and live wallpaper exceptions only when the corresponding features become unavailable.

The profile row shows the matching profile or a custom selection. Expand it to choose another profile. Related features appear below their parent within each category. A hidden feature lists the disabled requirements it will restore. Restoring one visibility-only item takes effect immediately. Review dependent changes and background activity before applying them. Background activity is at the bottom of the sheet.

DIY pauses new rule execution. Modes may still need automation components. Watch device data, watch calendar sync, Pocket mode, dynamic status bar icons, the battery notification, Stay on weak Wi-Fi and Daily Wallpaper support runtime suspension. A live wallpaper can still need image downloads, and the flashlight can still need proximity. Other switches control discovery only. Existing system changes, security controls, watch commands, Island providers and backups may remain active.

Background activity shows registered components and scheduled work, not CPU use. On a device, test pause, process restart and resume with saved rules, overlapping Modes, flashlight use and a live wallpaper. Check that shortcuts and favorites return and that a paused calendar does not schedule another sync.

Module news is device-local and independent of availability. Append immutable change IDs to `ModuleNews.entries` for significant user-visible improvements, with English and Polish descriptions; never reuse IDs. Unread entries survive skipped releases and are acknowledged explicitly. The initial catalog describes recent runtime suspension improvements, including on fresh installations. Reading news never changes exclusions or starts services. `ModuleNewsTest` covers acknowledgement and effective availability.
