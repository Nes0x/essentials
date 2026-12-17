# Essentials — Nes0x fork

[English](README.md) · [Polski](README.pl.md)

[Download APK](https://github.com/Nes0x/essentials/releases) · [Project showcase (EN / PL)](https://nes0x.github.io/EssentialsProjects/#projects) · [Issues](https://github.com/Nes0x/essentials/issues) · [Original project](https://github.com/sameerasw/essentials)

An independent fork of **Essentials**, Sameera Sandakelum's collection of tools, mods and workarounds for Pixels and other Android devices. This fork focuses on making the camera-cutout **Island** more configurable, improving its notification experience, expanding automation integration and maintaining Polish localization.

It retains the original app's features; the differences below describe changes in this fork, not features invented by the fork.

## What this fork changes

| Area | Changes |
| --- | --- |
| Island display rules | Control automatic presentation by screen mode, item group, source application and foreground application. Choose standard behavior, expanded, one line, icons only or hidden. Explicit exceptions can override default landscape, fullscreen and source-app hiding. Includes a behavior preview and a choice to keep notification icons on the Island or use the secondary bubble. |
| Notifications | Optional conversation grouping, stable notification icons, an improved queue, avoiding repeated display of already shown active notifications, improved handling of notification reposts and message edits, plus an optional notification panel opened by long-pressing an icon. Hiding an expanded alert in its owner app collapses it instead of replacing it with a queued alert. When the queue advances automatically, each alert uses its own display mode. |
| Timing | Pause notification countdown while touching, set an individual popup duration per app (2–60 seconds), fall back to the global duration and preserve special OTP timing. The Island stays expanded while writing a quick reply. |
| Android bubbles | Choose whether to show bubble notifications, hide those currently open/suppressed, or keep other bubble notifications in the hub while unlocked. |
| Clock and screen recording | Improved timer/stopwatch recognition, including supported custom clock notifications; detect screen recording sessions and optionally include them in Island timers. |
| Built-in Island sources | More reliable flashlight observation and status feedback; calendar and navigation state handling; refinements to media, timers, compact/expanded presentation, Live Updates and search. |
| External providers | Optional per-item expanded timeout, timeout action and dismiss action in the Island SDK; useful for the separate Tasker integration. Improved reliability of provider-drawn expanded views. |
| Status bar icons | Motorola-only IMS visibility switch, consistent with other icons; hides the icon without disabling IMS or VoLTE. |
| Updates | In-app updates offer newer compatible fork builds; the latest original Essentials version is shown separately for information. |
| Polish | Extensive Polish string updates, plural/formatting and search refinements; one canonical Polish resource directory. |
| Maintenance | Fork-specific signed APK workflow with English release notes from reviewed pull requests, upstream release review branches, translation and preference checks, unit tests and fork-specific issue routing. |

For setup examples and exact behavior, read [Island guide](docs/ISLAND_FORK.md). For maintenance, preference keys, migration and regression tests, see [Fork guide](docs/FORK.md).

## Installation

- Download a signed APK from **[this fork's releases](https://github.com/Nes0x/essentials/releases)**. The list includes prereleases; enable prerelease checks in the app if you want to receive those builds.
- Android 8.0 (API 26) is the application's minimum SDK. Individual features require newer Android versions, compatible hardware or additional permissions. See [build settings](app/build.gradle.kts) for the source version. Published fork builds have separate build numbers.
- The package is still `com.sameerasw.essentials`. Android requires a matching signing certificate and an acceptable version code for in-place updates. If switching from upstream or another build with a different signature, export your settings first, then uninstall the old app and install the fork if necessary. Uninstalling can erase app data. Restore and check permissions/settings afterward.
- Install only an APK you trust. Compare its SHA-256 with the value in the attached `SHA256SUMS.txt`. Android may restrict sideloaded apps' Accessibility or Notification Listener access. Review the system warnings and grant only the permissions needed. Do not disable protections indiscriminately.
- Enable Island in Essentials and grant the requested accessibility access; notification, calendar or privileged functions require their respective permissions. Use the app's permission screen for setup.

### Updating the fork

Settings shows the installed fork build and the latest original Essentials version separately. The in-app updater offers a newer published fork build with its matching APK; the original version is informational, not an offer to install upstream. Locally compiled builds without a fork build number are not offered automatic updates. Both checks respect the prerelease preference.

## Using Island and Tasker

Open **Island** in Essentials. Configure the sources to display, then use **Display rules** and the **Check behavior** preview for exceptions. Open the notification settings for timing, conversation grouping and bubble behavior. Enable the optional Notification panel in Notification Hub options to browse notifications by long-pressing an icon. For icons-only rules, choose **Always on the island** if you prefer the small Island instead of the secondary bubble.

[Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) is a separate companion project that can publish custom Island content from automations. Install it separately, approve its provider in Island apps and follow its own README. It is not bundled with Essentials and it is distinct from Essentials' general external-control API. Tasker provider items can remain visible while the companion app is open; screen settings and explicit rules still apply.

## Original Essentials features

The app retains upstream tools for display and status-bar customization, quick settings tiles, battery, sound, network, device controls, automation and other Android tweaks. Depending on the feature, use standard permissions, Shizuku or root. The [upstream wiki](https://github.com/sameerasw/essentials/wiki) is the reference for original features and [system requirements](https://github.com/sameerasw/essentials/wiki/Installation#system-requirements); fork-specific behavior is documented here and may differ.

## Screenshots

The following images show upstream Essentials, not a guarantee of the fork's current UI.

<p align="center">
<img width="32%" alt="Upstream Essentials screenshot 1" src="https://github.com/user-attachments/assets/d57ae349-b2f1-45a6-bd37-df17c7fbcbeb" />
<img width="32%" alt="Upstream Essentials screenshot 2" src="https://github.com/user-attachments/assets/3352826c-6bac-4f7a-b521-8d93e7f69da3" />
<img width="32%" alt="Upstream Essentials screenshot 3" src="https://github.com/user-attachments/assets/34b9d52b-4c8-9a71-4f167fdf88d2" />
</p>

## Documentation and development

Start with the [documentation index](docs/README.md). For build instructions, see [Fork guide](docs/FORK.md) and [Development guide](docs/DEVELOPMENT_GUIDE.md). Report fork bugs in [fork Issues](https://github.com/Nes0x/essentials/issues); use [Contributing](CONTRIBUTING.md) to choose the correct target repository.

## About this fork and AI-assisted development

I originally started working on this fork for my own use. The fork-specific changes were developed with the help of AI coding agents, including Codex and GitHub Copilot, because I wanted to learn how these agents work, how to collaborate with them and how to develop and improve Android applications using them. What started as a private learning project became something I thought others might find useful, so I decided to make it public.

The same approach led to my companion project, [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration). Feedback, bug reports and suggestions are welcome through [GitHub Issues](https://github.com/Nes0x/essentials/issues).

This refers to my fork-specific work, not the development of the original Essentials application.

## Credits and license

Essentials was created by [Sameera Sandakelum (sameerasw)](https://github.com/sameerasw) and its [contributors](https://github.com/sameerasw/essentials/graphs/contributors). Upstream community, original media, WearOS companion and acknowledgements are available in the [original repository](https://github.com/sameerasw/essentials). This independent fork is maintained by [Nes0x](https://github.com/Nes0x).

Released under the [MIT License](LICENSE), with original copyright retained.
