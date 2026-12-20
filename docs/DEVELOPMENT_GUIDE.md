# Development Guide

For fork development and upstream submissions see [Contributing](../CONTRIBUTING.md) and the [regression map](FORK.md#fork-regression-map).

## Environment setup

Clone `https://github.com/Nes0x/essentials.git` for fork work. Use Android Studio or the Gradle wrapper, JDK 21 (Amazon Corretto for the daemon), Python 3.11+ and the Android platforms specified by the modules. With Android CLI tools installed, `bash scripts/setup.sh` prepares missing SDK packages, tests and builds Debug. See [Codex setup](CODEX_ENVIRONMENT.md) and [verification](../AGENTS.md#verification).

Some device tests require [Shizuku](https://shizuku.rikka.app/) or root. For UI work check Material 3, dynamic color, dark mode, scalable text, accessibility labels and errors in both languages.

## UI defaults

Use the fork's current Jetpack Compose and Material 3 Expressive screens as the reference. Start with the adjacent screen and shared `ui/core` components, not a new design system. The [README gallery](../README.md#screenshots) shows upstream Essentials; don't use it as evidence of fork-specific layouts.

- **Settings and modules:** Use rounded groups with comfortable space between sections. Reuse [`IconToggleItem`](../app/src/main/java/com/sameerasw/essentials/ui/core/cards/IconToggleItem.kt) for a normal setting and [`ModuleManagementSheet`](../app/src/main/java/com/sameerasw/essentials/ui/core/sheets/ModuleManagementSheet.kt) for the module layout. Keep a plain title and a short description when it adds meaning. The Island calendar switch intentionally has no subtitle. Keep hide, pause and restore distinct in confirmations.
- **Icons:** Reuse the project's Material-style rounded icons. Use a single semantic leading icon for a main setting or section, not another copy at every nested row or beside a switch that already conveys the action. Keep labels visible. Put status and actionable help next to the relevant control using [`MessageIcon`](../app/src/main/java/com/sameerasw/essentials/ui/core/cards/MessageIcon.kt) as described in [Settings messages](#settings-messages). Don't move useful descriptions or required warnings into a tooltip.
- **Theme and accessibility:** Use the existing Material color roles and shapes rather than fixed green or new color tokens. Verify light, dark, dynamic color and Pitch Black. Give icon-only buttons localized accessibility labels and a 48 dp touch target; decorative icons next to a label should not be announced twice. Keep actions readable at large font sizes and avoid using color alone for status.
- **Island-specific surfaces:** Reuse the existing Island/Brief layouts and distinguish icon or line previews from expanded content. Check wide and square cards against the [provider contract](ISLAND_PROVIDERS.md#6-brief-cards), and keep screen size and placement settings in mind. Check affected screens in English and Polish on a narrow device; record whether evidence is from previews, an emulator or a phone.
### Side-by-Side Debug Builds (Optional)

If you already have the signed release build installed and want to test a debug build without uninstalling it or losing data, select the **`sideBySide`** build variant in Android Studio or run:

```bash
./gradlew :app:installSideBySide
```

This builds with package ID `com.sameerasw.essentials.debug` and scopes the custom permission names in `AndroidManifest.xml` via `manifestPlaceholders` so both apps install side-by-side. It falls back to the `debug` variant for library modules (`:stub`, `:island-sdk`, `:island-sdk-compose`).

The `debug` and `release` build types keep the original `com.sameerasw.essentials` package ID and permission names unchanged (including `com.sameerasw.permission.ESSENTIALS_AIRSYNC_BRIDGE`), and existing CI tasks like `assembleDebug` and `testDebugUnitTest` are unaffected. Note that signature-based integrations (such as AirSync and Wear OS companion pairing) won't match the `.debug` build unless paired with a matching build.

---

## Core Architectural & Development Principles

### 1. State Management & ViewModel Integration
- **Complete End-to-End Pipeline**: Ensure any new UI control or `FeatureRegistry.kt` entry is backed by a complete state flow:
  - Provide typed getter and setter methods in [`SettingsRepository`](../app/src/main/java/com/sameerasw/essentials/data/repository/SettingsRepository.kt).
  - Expose reactive state (`mutableStateOf`) and mutator functions in the corresponding ViewModel (e.g. `MainViewModel`, `NetworksViewModel`).
  - Connect the UI composable and `FeatureRegistry.onToggle` directly to these ViewModel methods.
- **Centralized Preference Keys**: Define all preference keys and helper accessors inside `SettingsRepository` to keep keys uniform and discoverable.
- **Database & Persistent Properties**: Maintain clean migrations for persistent properties to preserve built-in configuration export and import integrity.

---

### 2. Service Decoupling & Modularity
- **Preserve Shared Services**: Keep shared background services (such as `ScreenOffAccessibilityService`) lightweight and focused on their core responsibilities.
- **Use Dedicated Handlers & Controllers**:
  - Encapsulate feature-specific listeners (e.g. connectivity changes, sensor observers, audio events) in dedicated controllers or handlers under `domain/controller/` or `services/handlers/`.
  - Connect external events to shared services through clean adapters or listeners to maintain clear separation of concerns.

---

### 3. Privileged Execution & Error Feedback
- **Transparent Execution**: When executing shell commands (`ShellUtils.runCommand`), system APIs, or Shizuku binders:
  - Check command return codes and handle permission exceptions gracefully.
  - Provide clear UI feedback (such as guidance sheets, permission cards, or status indicators) if privileged execution cannot be completed.
- **Pre-Flight Permission Checks**: Verify required permissions (`WRITE_SECURE_SETTINGS`, Shizuku, Root, Accessibility) before initiating restricted actions.

---

### 4. Component Reuse & Design System
Leverage the rich design system components in `app/src/main/java/com/sameerasw/essentials/ui/core/` to maintain a consistent Material 3 Expressive interface:
- **Containers (`ui/core/containers/`)**:
  - `RoundedCardContainer`: Use for grouping related settings items.
  - `RoundedCardLazyContainer`: Use for scrolling list containers.
- **Cards & Settings Items (`ui/core/cards/`)**:
  - `IconToggleItem`: Use for standard toggle rows with an icon, title, description, and switch. Always supply `index` and `count` for seamless shape morphing.
  - `ConfigPickerItem`: Use for settings rows opening picker dialogs or bottom sheets.
  - `FeatureCard`: Use for highlighted feature banners using pastel background palettes (`ColorUtil.getPastelColorFor`) and vibrant icons (`ColorUtil.getVibrantColorFor`).
  - `PermissionCard`: Use for consistent permission status displays and action triggers.
- **Pickers (`ui/core/pickers/`)**:
  - `SegmentedPicker`, `MultiSegmentedPicker`: Use for connected button groups with built-in tactile feedback.
- **Bottom Sheets (`ui/core/sheets/`)**:
  - `EssentialsBottomSheet`, `PermissionsBottomSheet`, `FeatureHelpBottomSheet`: Use for modal sheets and feature guidance.

> [!TIP]
> Always check `ui/core/` before creating custom cards, list items, or containers to ensure visual harmony and maintainability.

---

### 5. Jetpack Compose & Material 3 Expressive Conventions
- **Top-Level Package Imports**: Place all class and symbol imports at the top of the file and reference items by their simple names.
- **Structured Grouping**: Group related settings into `RoundedCardContainer` blocks to maintain visual hierarchy.
- **Material 3 Expressive Theming**:
  - Use `surfaceContainer` for outer card containers and `surfaceContainerHigh` for modal bottom sheets.
  - Ensure compatibility with Dynamic Color and Pitch Black (pure `#000000` AMOLED) token palettes.
- **Supportive Disabled States**: When a feature is inactive or missing requirements, use `enabled = false` paired with `onDisabledClick` to present an explanatory guidance sheet.

---

### 6. Iconography & String Localization
- **String Resources**: Place all user-visible text in `app/src/main/res/values/strings.xml` and access them via `stringResource(R.string...)` or `context.getString(R.string...)`. Check existing entries first to avoid duplicates.
- **Drawable Resources**: Use rounded drawable resources (`R.drawable.rounded_*`) across UI elements and Quick Settings tiles.

---

### 7. Tactile Haptic Feedback (`HapticUtil`)
- **Interactive UI Feedback**: Integrate appropriate haptic responses on buttons, switches, sliders, segment pickers, and tiles using `HapticUtil` (`performUIHaptic`, `performVirtualKeyHaptic`, `performHeavyHaptic`, `performLightHaptic`).
- **Background & Tile Actions**: Use `HapticUtil.performHapticForService(context)` inside background services and QS tile interactions.
- **Feature Haptic Preferences**: Respect user-configured haptic profiles when available.

---

### 8. Quick Settings Tile Integration
- Follow the step-by-step developer guide in [ADD_QS_TILE.md](ADD_QS_TILE.md) when adding new tiles.
- Declare the service in `AndroidManifest.xml`, register in `QsTileRegistry.kt`, support headless execution in `QsTileActionRouter.kt`, list in `QuickSettingsTilesSettingsUI.kt`, and test on the **Favorite QS Tiles Glance Widget**.

### 9. External Control
- To let automation apps and ADB control a feature, add a handler as described in [EXTERNAL_CONTROL.md](EXTERNAL_CONTROL.md).

---

### 10. Universal Search Integration (`FeatureRegistry.kt`)
- Register configurable settings in `FeatureRegistry.kt` using `SearchSetting(...)` entries.
- Attach `Modifier.highlight(highlightSetting == "key")` to composables so universal search can smoothly navigate to and highlight target items. The highlighted item is scrolled into view automatically, and `IconToggleItem`, `ConfigSliderItem`, `ConfigPickerItem` and `FeatureCard` get a "Copy link" long-press entry for that key. Custom rows can opt in with `Modifier.linkKey(key)` plus `rememberCopyLinkAction(modifier)`.
- Route to features with `Destinations.openFeature` / `Destinations.featureRoute` instead of building intents by hand.
- Deep links come for free: every feature gets `https://sameerasw.com/essentials/open/<feature-slug>/<setting-key>` (or `essentials://open/...`), handled by `DeepLinks` and `DeepLinkActivity`. Run `DeepLinksTest` to catch slug collisions (fix with `DeepLinks.slugOverrides`) and to regenerate `docs/DEEP_LINKS.md`. If a feature id is renamed, add the old slug to `DeepLinks.legacySlugs`.
- Rows in the app's own Settings tab are keyed in `AppSettingsRegistry`. Add new rows there and attach `Modifier.settingRow(key, highlightSetting)` so they show up in search and get a `settings/<key>` link.

---

### 11. Code Style & Technical Documentation
- Write clean, concise, and idiomatic Kotlin.
- Use clear, technical comments where complex architecture, system settings, or low-level hardware interactions benefit from explanation.

## Settings messages

Show a short description of what each feature does under its title, alongside values or other useful supporting text. Use an adjacent `MessageIcon` only for technical status, limitations and errors:

| Severity | Icon | Examples |
| --- | --- | --- |
| Information | Question mark | Waiting for directions or a timer |
| Warning | Warning triangle | Filtered items, missing access, device limitations |
| Error | Error symbol | A failed operation or a feature blocked on this device |

Use `description` for the inline explanation and `statusMessage` or `infoText` for the separate icon message. A technical message must not repeat as a subtitle or hide an independent description. The Island calendar switch intentionally has no subtitle; its title is sufficient. A permission dialog can still be opened from the row, its switch or an existing action button without opening the message first.

Keep independent screen instructions, security-critical warnings shown before consequential changes, and confirmation or recovery prompts visible where the user needs to act. Verify the icon and the original action separately, including on disabled rows.
