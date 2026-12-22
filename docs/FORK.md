# Maintaining Nes0x/essentials

[Island behavior](ISLAND_FORK.md)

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
| Release automation | `scripts/release_notes.py`, `.github/scripts/release_candidate.py` | `test_release_notes.py`, `test_release_candidate.py`. Check [beta and stable ranges, preview, versions and reuse](RELEASING.md). |
| Status bar icons | StatusBarIconRegistry, StatusBarIconUtils, StatusBarIconHandler, StatusBarIconViewModel | StatusBarIconBlacklistPolicyTest: preserve entries from SystemUI Tuner/other tools across setting changes, reset and network updates; verify Motorola-only IMS visibility (on = shown, off = hidden), reset, master-control baseline restoration and persistence across process/device restart without disabling IMS. |
| Island rules | IslandDisplayPolicy, IslandRuleEditor, IslandCoordinator, IslandController | IslandDisplayPolicyTest, IslandControllerTest, NotificationOptionsTest. IslandRuleEditorTest: open the full-screen list, check the single read-only preview in all four modes, open the editor, expand What, When and How in a single editor, change presentation and visibility exceptions, verify inherited fields under Priority and defaults, open each section and check that only one is open, then save directly and return to the list (no separate review page). Verify names, source app labels/icons and inheritance for overlapping rules. Test the same item ID from two providers, pill capability, Brief visibility, rule changes while open, and the absence of popups after reconnect. On a device, also check add, cancel, rotation and the Polish layout with large fonts. Compare app and notification images with themed icons, mixed group and single pulses, silent snapshot refresh, paused text overrides, independent Quick and carousel layouts, opening the full list from a group icon and selecting a non-leading alert without launching its app and clearing only represented rows. Check preview vs rotation, fullscreen, foreground app changes, mixed-source stacks; case-insensitive title/message filters and two notifications from the same app; COMPACT vs COMPACT_INLINE with the secondary bubble on/off |
| Island settings | IslandSettingsUI, IslandSubSettingsUI, IslandVisibilityOptions | DeepLinksTest and IslandSourceGroupsTest. Open old shade and timing links. Check that the navigation shortcut leads to the single owner switch. Toggle bubbles, chips, Brief, transparency, the notification hub and timer filters off and on. BriefSettingsSectionTest checks inline controls appear only when enabled, without a settings gear. Verify old bubble, attachment and Brief links open Defaults; verify notification display links open the Notifications default category, panel options open from the source gear, and Timing is in Defaults; check retained values, icon count with only the hub active, and English and Polish at large font sizes. IslandSourceBulkEditorTest: confirm a partial update without changing other settings or rules. |
| Daily overview | BriefPlugin, BriefSections, BriefMoreRow, BriefScrollableSections, NextAlarm | BriefSectionBehaviorTest, BriefPersonalizationTest, NextAlarmTest, PendingClockAlarmTest and PendingClockAlarmAndroidTest. The static ICU regex check catches syntax rejected by Android but accepted by desktop Java. The Android 14 smoke opens the enabled Brief settings route and checks its rendered personalized header. A denied, disconnected or unsupported alarm service must leave the time unavailable without closing settings. Toggle every header part, media and its artwork, live source types, provider cards, battery and calendar sections and both lists independently; scroll to the last section in portrait and landscape, preserve order and saved choices, and confirm the rest of the Island is unaffected. Reorder and save with a missing provider; share a preset with hidden parts and media order. Test the list fallback and pull-to-search at the top. On a single-user Android device, set a clock alarm tomorrow and enable Tasker reliable alarms; with already-authorized Shizuku recover a verified clock alarm from the pending store, otherwise show no false time and explain why. Repeat with denied/unavailable Shizuku, multi-user output, expired alarms and a changed alarm. Never change Tasker settings or read another profile. |
| Island visuals | IslandBriefSettingsUI, BriefHeader, IslandGlowOptionsBottomSheet, IslandCoordinator, MediaSurface | Upgrade in place with a two-line Brief header and rim light off; verify both settings persist and toggling them changes only the header layout or inner rim. |
| Compact position | IslandRoot, CompactTemplate | CompactPositionTest, collapse with and without notifications, toggle visual centering, check both bubble sides |
| Panel gestures | IslandCoordinator, NotificationGestures, NotificationEdge, NotificationPanel, IslandShade | NotificationGesturesTest, NotificationEdgeFrameTest, QuickNotificationPanelTest and IslandShadeClearAllTest. Cold-start with the Essentials accessibility service enabled and reconnect it after an in-place update. Check that the Quick panel can open and that no extra compact icon appears. In YouTube, compare the left half in portrait, landscape and immersive playback with a different hold override. Check Android passthrough, rotation, Back and lock. With Keep notifications open enabled, let the bar disappear while reading a card. Repeat with hidden text, a grouping exception and a live replacement. Check the preferred panel and hold summary after a gesture override. Check that the common controls and each panel’s settings are in one sheet, and that search opens the targeted Quick or Essentials setting even when that panel is not selected. Upgrade with old tap and sideways-swipe overrides and verify the notification opens on tap and can still be browsed or dismissed by swiping sideways. Choose Android with a quick panel override and verify the edge controls hide without losing the saved side. Select Right half, adjust the width to 70%, reopen Settings, and confirm the right anchor and width remain. On device, pull down from the clock/icon height on the selected side; verify the opposite side still opens Android. Pull down directly on a side or inline Island notification icon on the selected side and verify tap, hold and horizontal swipes still work. Repeat outside the configured width, above the below-status-bar start and with the gesture off. Check that the gesture area highlight leaves the interactive pill clear. Tap and hold it, then try straight and slightly diagonal downward swipes from just above a newly appeared pill, inside the highlighted area. A horizontal or upward swipe should not open the panel. If Android reserves the bar, test the below-status-bar option, including rotation, lock and fullscreen suppression. In fullscreen landscape, a short pull from the native edge should reveal Android's status bar without opening either Essentials panel. A longer pull in the assigned area should open the preferred panel even with the bar hidden if Android delivers the touch. Once the bar is visible, a normal shorter pull opens the preferred panel. Verify the below-bar fallback, opposite-side Android Quick Settings, all three start choices, left/right widths, and Island taps and holds. Open each panel and let the transient system bars hide. Verify that the chosen layout, rows and open details remain, Android removals still update the list, and Back, switching apps and locking close the panel. Check empty lists, photo taps, expanded rows, reply focus and protected rows. |
| Quick panel motion | IslandSurfaceMotion, QuickPanelMotion, IslandShadeWindow | IslandSurfaceMotionTest and QuickPanelMotionTest; compare pull-down and hold opening with Island expansion. Close via Back, outside tap or the collapse button; the underlying app must receive input immediately. Reopen quickly during exit. Switch apps, rotate or lock during exit; contents must disappear immediately. Disable Android animations and verify both transitions snap. |
| Notifications/bubbles | NotificationView, NotificationListener, NotificationsPlugin, BubblePolicy, NotificationRepostFilter | ConversationNotificationTest, ManualPanelNotificationsTest and HubSnapshotTest; verify four native notifications sharing one shortcut remain available in the enabled notification hub and its carousel, and in both manual panels. Confirm one removal does not clear unrelated entries; open both manual panels with the hub disabled, one popup queued, and four active notifications from the same app; the native keys must remain accessible after popup expiry and grouped rows must retain all their members. Check successive Messenger messages with Show separately and conversation history enabled, then check another chat remains separate. Test messages sharing a timestamp, restamped edits in larger native snapshots and subsequent replies, four separate non-message alerts sharing an app shortcut, stable icons, change app while multiple icons are present, restore hidden stack, enter an owner app while its alert is expanded with another queued, repost, open bubble, lock and DND; panel previews and image thumbnails, tap to expand/collapse details without opening the source app, remove one or clear all. With the quick panel off, hold the bubble and verify shade grouping, replies, snooze, undo and clear. Tap Clear all once and verify undo still works when enabled. Check that hidden, protected and updated alerts survive clear and that silent entries do not leak into the strip. Dismiss the last child of an Android notification group in both fork panels: the count header must not become an alert, and newly posted children must still appear. |
| Queue/timing | NotificationQueue, PopupCountdown, IslandController, NotificationTimingSettings | IslandControllerTest; hold, per-app time, global fallback; remove or time out an expanded alert with icons-only or one-line alerts queued; preserve manually opened cards |
| Playback indicator | MediaChipController, PlaybackIndicator, MediaChip, MediaSessionSource | PlaybackIndicatorTest, PlaybackBannerTest. Enable Media chip independently of the Island line peek. Check the first snapshot, rapid skips, resume, exclusions, delayed artwork, title and artist without an app label, pill accent, pause button, duration and a session change. Verify no Next means no banner action. Disable overlay access and lock the phone. Check that the original Island line and compact tap behavior remain intact. |
| Clock/recording | ChronometerRepository, ClockNotification, ScreenRecordingNotification | ClockNotificationTest, ScreenRecordingNotificationTest and TimerLabelsTest. Switch app and system languages independently between Polish and English. Check the recording preview, panel, actions and original custom timer names. Start, pause and stop on device. |
| Island plugins | CalendarPlugin, FlashlightPlugin, TimerPlugin, NavigationPlugin | On-device availability, update and disappearance; descriptions stay visible; status, warnings and errors open from icons; permission actions stay available |
| Settings messages | FeatureMessage, MessageIcon, IconToggleItem, ConfigPickerItem | FeatureMessageTest; check that the Island calendar has no subtitle, its missing-access warning appears once under the icon, and its switch opens the permission prompt. Check that progress notifications also have no subtitle but keep the settings button, switch and status icon. Navigation, timers and flashlight restore the description when their status clears; verify slider descriptions and values stay visible. |
| SDK/Tasker | IslandPayload, PayloadValidator, RemoteItemMapper | Older payloads; expandedTimeoutMs, onExpandedTimeout and onDismiss |
| Remote surfaces | RemoteSurfaceSession, RemoteSurfaceLifetime, IslandColorBridge | RemoteSurfaceLifetimeTest and IslandColorBridgeTest. Verify disconnect/reconnect, resize and release. In a provider panel without a custom accent, switch between fixed and automatic Island colors and change tracks; the reported accent should follow the Island. |
| Optional modules | ModulePreferences, ModuleRegistry, ModuleCatalog | ModulePreferencesTest, ModuleRegistryTest, ModuleNewsTest and WhatsNewRegistryTest. Verify the 23.2 display defaults, rules, notification panels and hub, daily overview, playback indicator and module news cards in English and Polish, as well as upstream layout and animation changes. Check the rule/defaults/notification/daily overview highlights, separate activity glow and arrival pulse, and source attribution without resetting read module news. Toggle one tab with unknown IDs saved and restore a category with exclusions. Check that long-press and profile confirmations separate hidden items, paused tasks and restored features. Check the Polish layout at large font sizes. |
| Module news screen | ModuleNewsScreen, ModuleNewsGroups, ModuleNews | ModuleNewsGroupsTest and ModuleNewsScreenTest. Open from App modules, check one short row per module, drill into a module and return with Back. Opening alone must not clear badges; mark the current module as read and verify other modules stay unread. Mark all explicitly, then reopen history. |
| Text/search | values/strings.xml, values-pl/strings.xml, FeatureRegistry | Validator, DeepLinksTest, search and Polish number forms |

## Island preferences

ForkNotificationSettings.kt is the source of truth; SettingsRepository preserves existing constant aliases. Update the table and ForkNotificationSettingsTest when adding keys. Check migrations before changing key names or types.

| Key | Type/default |
| --- | --- |
| `island_display_rules_v1` | String, empty. Lines contain screen mode, group, source package, foreground package and presentation; each of the first four fields can contain comma-separated alternatives (empty group/app fields are unrestricted). Single-value rules retain the original encoding. Older versions do not support multi-value fields; optional SHOW allows all three visibility exceptions; SHOW_LANDSCAPE, SHOW_FULLSCREEN and SHOW_OWNER select them independently. OFF pauses a rule. COMPACT_INLINE keeps notification icons on the Island even with the secondary bubble enabled; existing COMPACT rules retain their behavior. An optional TEXT flag adds a literal notification title/body condition. GROUP_NOTIFICATIONS and SEPARATE_NOTIFICATIONS override Island grouping for matching alerts. An optional VIEW flag stores group icon, arrival pulse, Quick panel layout and carousel layout in that order. Optional ID and KIND fields scope add-on rules; the optional NAME only labels a rule. Readers skip unsupported flags to avoid broadening rules. |
| `island_bubbles` | String, show; alternatives open and all. |
| `island_notif_touch_pause` | Boolean, true. |
| `island_notif_conversations` | Boolean, false. |
| `island_notif_hub_panel` | Legacy Boolean, used when no panel choice has been saved |
| `island_notification_gestures_v1` | Preferred panel, hold, edge width percent, right anchor and optional below-status-bar placement. The retired tap and sideways-swipe slots are ignored and written as DEFAULT to keep the v1 format compatible. Excluded from shared profiles to keep edge interception opt-in. Defaults to Essentials, preferred panel on hold and no edge overlay. |
| `island_notif_skip_shown` | Boolean, true. |
| `island_notif_keep_reading` | Boolean, false; manually expanded notifications stay open. |
| `island_notif_durations` | JSON string, empty map; package → 2000–60000 ms. |

The first active matching rule wins; specificity is source, foreground app, notification text, group, then mode (exact combination, fullscreen state, orientation, any). Only the selected exceptions bypass default landscape/fullscreen/source hiding; all other restrictions still apply. Legacy SHOW continues to mean all three exceptions. Screen lock, shade, foldable orientation and item constraints remain independent. Preview assumes those conditions are met. See [Island fork guide](ISLAND_FORK.md).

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

See [environment setup](DEVELOPMENT_GUIDE.md#environment-setup), [verification](../AGENTS.md#verification) and [release policy](RELEASING.md). [Documentation & Validation](../.github/workflows/validate-translations.yml) checks fork settings and translations on every PR.

Review workflow changes after every upstream migration. The fork omits upstream-only contribution, translation, issue and Telegram jobs. Keep their deletions when resolving modify/delete conflicts. Check enabled workflows with `gh workflow list --all -R Nes0x/essentials`.

CI uses Maven Central first to reuse Gradle and Robolectric caches. For transient dependency failures `scripts/ci_gradle.py` tries the Google Cloud mirror and then the original endpoint. Compilation and test failures stop the build. Internal PR cache writes are scoped to merge refs. External forks have read-only access.

## SDK compatibility

[Compatibility Tests](../.github/workflows/compatibility.yml) exercises this SDK with current and baseline Tasker clients on SDK PRs and manual runs. The daily baseline runs here and Tasker runs the daily main-to-main comparison. For coordinated PRs select the SDK branch and pass the companion branch as `companion_ref`. Record both SHAs. To reproduce locally use separate sibling checkouts and run from TaskerIslandIntegration:

```bash
./gradlew -PessentialsDir=../essentials :app:testDebugUnitTest :app:assembleRelease
```

Keep the release pin intact. Verify rendering and intents on a device.

## Visual performance

App settings offer independent new-feature glow and animated-glow switches (both default on). Disabling animation keeps the static highlight; disabling glow removes the rendering layer without changing feature availability or search highlighting. The existing app blur setting also controls feature-card menu blur. Island backdrop updates only submit changed drawable parameters; the selected blur radius is unchanged. Check expanded/compact transitions, asymmetric corners, hiding, reattachment, and scrolling with blur on/off on a real device.

App blur intensity (25–100%, default 100%) scales the progressive edge, navigation underlay and feature-card blur; scroll motion blur remains independent. Disabling app blur also disables navigation underlay blur while preserving dimming and navigation geometry. Island progressive pulse blur is omitted while its radius is zero; the actual background radius remains independently adjustable. Verify scrolling and predictive back with blur disabled, reduced and full, and verify Island pulse onset/end and steady state on hardware.

The optional lightweight app edge effect replaces native blur only where an edge gradient is already drawn (e.g. top and bottom bars). The Island progressive pulse now defaults to a feathered-outline approximation without a viewport-wide filter; precise progressive blur retains the original renderer and is independently selectable. Existing on/off preferences and cross-window backdrop blur radius are unchanged. Compare both progressive modes during notification pulses and expansion on hardware; the approximation is intentionally not pixel-identical.

Visual quality presets atomically adjust only the five decoration quality preferences; they do not enable or disable Island plugins, gestures, the global blur switch or backdrop blur. The lightweight animation switch halves directional shader samples and reduces Island particle density and decorative update frequency. All scroll blur collectors suspend while idle, including lists, grids, pagers and regular scroll states. Glow masks use surface bounds and are omitted when glow is disabled. Compare regular/fling/pager scrolling and Island transitions on hardware with exact and lightweight effects. Follow the [performance measurement protocol](PERFORMANCE.md).

Opt-in adaptive visual quality (Android 10+) temporarily uses light edges, caps app blur, reduces decorative samples and selects lightweight Island progressive blur when thermal severity is severe. The saved settings and backdrop blur are not changed. The 10-second frame timing diagnostic records the app window only and is removed automatically; it is not an overlay FPS measurement.

Light progressive blur now fades the actual silhouette in six bounded rings, strongest at the bottom, instead of drawing a faint external outline. Strength (0–100%, default 85%) and reach (6–32 dp, default 18 dp) are independent of backdrop blur and stored with Island visual preferences. Opening a layered card triggers the light pulse; a local settings preview uses the same renderer. Exact blur and notification timing are unchanged. Compare the preview and real Island over bright and dark backgrounds, including camera clearance.

## Status bar icons

Changing or resetting icon visibility preserves entries outside Essentials’ control, including custom entries from SystemUI Tuner. On Motorola devices, the IMS visibility switch is on by default and follows the other icon switches: on allows the icon, off hides it. The saved hide preference remains compatible with older builds. Disabling master icon control restores the original IMS blacklist entry. Other manufacturers do not manage the IMS slot. IMS and VoLTE services are unchanged.

## Upgrade checks

Phone updates require a higher Nes0x build with a matching APK, including on beta. Wear updates use the separate watch repository.

Brief-only items can be opened manually. Check notification order with media on both sides, split bubbles, and collapse with balancing on and off. The media width preference overrides the new expanded bubble default. Live updates retain the 1–3 limit.

Island file sharing keeps display rules and app-specific durations. Rules may contain package names, labels, provider item IDs and user-entered search terms, and durations may contain package names. Both are omitted when submitting to the public gallery. Test file import and full backup separately. Check feather strength and reach, exact blur and thermal fallback on hardware.

## Optional modules

Hold a feature card in the menu, search results or a group to hide it or pause its tasks. The same action appears on Quick Settings tiles linked to a feature. The confirmation separates paused tasks from hidden or restored features. Expand the affected settings list to see indexed settings. Select **Only disabled and hidden items** in Settings → Optional modules to restore features or tabs. Hiding a favorite preserves its pinned position.

Watch notifications, calls, sound mode control and journey progress can be paused separately. Phone tracking continues. Hiding Screenshots stops detection and cancels pending automatic cleanup, including shared screenshots. Restoring it skips images captured during the pause. It does not recreate canceled cleanup jobs.

Open Settings → Optional modules. Tap a category name to see its features. Its switch preserves individual exclusions. Turning on a child restores its required parents. The three feature profiles replace the feature selection and leave toolbar sections and DIY rules alone. Choices are local to the device and separate from settings backups. Changing a tab preserves unknown tab IDs. The confirmation shows watch and live wallpaper exceptions only when the corresponding features become unavailable.

The profile row shows the matching profile or a custom selection. Expand it to choose another profile. Related features appear below their parent within each category. A hidden feature lists the disabled requirements it will restore. Restoring one visibility-only item takes effect immediately. Review dependent changes and background activity before applying them. Background activity is at the bottom of the sheet.

DIY pauses new rule execution. Modes may still need automation components. Watch device data, watch calendar sync, Pocket mode, dynamic status bar icons, the battery notification, Stay on weak Wi-Fi and Daily Wallpaper support runtime suspension. A live wallpaper can still need image downloads, and the flashlight can still need proximity. Other switches control discovery only. Existing system changes, security controls, watch commands, Island providers and backups may remain active.

Background activity shows registered components and scheduled work, not CPU use. On a device, test pause, process restart and resume with saved rules, overlapping Modes, flashlight use and a live wallpaper. Check that shortcuts and favorites return and that a paused calendar does not schedule another sync.

Module news is device-local and independent of availability. Append immutable change IDs to `ModuleNews.entries` for significant user-visible improvements, with English and Polish descriptions; never reuse IDs. Unread entries survive skipped releases and are acknowledged explicitly. The initial catalog describes recent runtime suspension improvements, including on fresh installations. Reading news never changes exclusions or starts services. `ModuleNewsTest` covers acknowledgement and effective availability.
