# Essentials by Nes0x

**English** · [Polski](README.pl.md)

This is my version of [Sameera Sandakelum's Essentials](https://github.com/sameerasw/essentials). I mostly work on the Island, the small area around your camera, so you can decide which notifications open, which stay as icons and how long they stay on screen.

[Download the stable APK](https://github.com/Nes0x/essentials/releases/latest) · [See the project and examples](https://nes0x.github.io/EssentialsProjects/?lang=en#projects)

## What this fork changes

- **Choose what opens.** Keep chat messages as icons, show one line from another app or hide alerts in full-screen apps. Open **Island → Display rules** and use **Check behavior** to see how a rule applies.
- **Give yourself time to read.** Set how long alerts from each app stay on screen. There's also an optional notification panel you can open by holding an icon.
- **Read without leaving the Island.** The notification panel previews message text and photos, and expands full details in place. You can still remove one notification or clear all dismissible ones.
- **Use it in Polish.** I've reworked Polish labels and search terms so settings are easier to find.
- **Status without clutter.** A question mark shows help, and warning and error icons open the details without repeating them below the setting.

I also tune existing features, such as the flashlight and timers. The original tools are still part of the app. See the [Island guide](docs/ISLAND_FORK.md) or the [original Essentials wiki](https://github.com/sameerasw/essentials/wiki).

## Version 23 preview

The source is synced to upstream **23.0**. The [stable download](https://github.com/Nes0x/essentials/releases/latest) is still **22.1, Build 75** until the fork's 23.0 release is published. Read the [reviewed changes since Build 75](docs/releases/23.0.md).

### From the original Essentials

- Share and browse configurations in the community gallery, search for apps inside Brief and split the Island bubbles across both sides of the camera.
- Use the redesigned music player, choose which media buttons are shown, and set which apps' notifications always expand.
- Trigger DIY actions from Tasker or MacroDroid. This is part of Essentials and doesn't require my separate Tasker add-on.
- Brief now has a redesigned layout with configurable sections and provider cards. Island apps can filter device alerts, keep Brief expanded, and show a timer peek when it starts.
- Beta 4 also improves Island bubble and carousel animations, adds Bluetooth actions for DIY, and lets compatible providers draw Brief cards. Tasker Island Integration remains a separate provider.
- Group timers from a single clock notification, find recently used apps in Brief, and copy actions between supported DIY editors.

Version 23 highlights mark changed settings. **Settings → App modules** groups features by category and keeps a separate list of updates. Before hiding a feature, the app shows whether any background tasks will pause.

[Original beta notes: beta 1](https://github.com/sameerasw/essentials/releases/tag/v23.0-beta.1) · [beta 2](https://github.com/sameerasw/essentials/releases/tag/v23.0-beta.2) · [beta 3](https://github.com/sameerasw/essentials/releases/tag/v23.0-beta.3) · [beta 4](https://github.com/sameerasw/essentials/releases/tag/v23.0-beta.4)

### What I've added in this fork

- **Fewer things in the menu.** Hide features you don't use, including by holding some feature cards. Supported features, such as screenshot cleanup, also stop their background work without losing your settings. [Module changes](https://github.com/Nes0x/essentials/pull/59)
- **Fewer duplicate rules.** A single Island rule can cover several apps, item types or screen modes. [Display rules](https://github.com/Nes0x/essentials/pull/54)
- **More predictable notifications.** There's better handling for edited messages, and a queued notification set to icons only or a short preview no longer inherits the previous alert's expanded card. [Edited messages](https://github.com/Nes0x/essentials/pull/60) · [Notification queue](https://github.com/Nes0x/essentials/pull/67)
- **More control over effects.** Choose a performance preset or adjust blur, animations and rim lighting yourself. Brief can still show the clock and date on separate lines. On Motorola, you can hide the IMS/VoLTE icon without turning off the service. [Visual settings](https://github.com/Nes0x/essentials/pull/52) · [Motorola icons](https://github.com/Nes0x/essentials/pull/64)

## Installation

1. Download the [signed APK](https://github.com/Nes0x/essentials/releases/latest). The app supports Android 8 or later; some features need a newer version or extra permissions.
2. If you already use this fork, you can normally update over it without losing settings. If you're switching from the original Essentials or another build signed with a different key, **export your settings first**. Android may require uninstalling the old app, which can erase its data.
3. Open Essentials, turn on **Island** and grant the permissions for the features you want to use.

Settings explain what each option does right below its name. Tap an icon for a technical status or a warning, such as missing calendar access.

### Updating the fork

The app offers updates for this fork. It shows the original version separately for reference. [Installation details and system requirements](https://github.com/sameerasw/essentials/wiki/Installation#system-requirements)

## Using Island and Tasker

Want to show something of your own on the Island, like a battery reading from Tasker? Install [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) separately, then enable it under **Island → Island apps**.

## Screenshots

Original Essentials screenshots, by the upstream project:

<p align="center">
<img width="32%" alt="Upstream Essentials screenshot 1" src="https://github.com/user-attachments/assets/d57ae349-b2f1-45a6-bd37-df17c7fbcbeb" />
<img width="32%" alt="Upstream Essentials screenshot 2" src="https://github.com/user-attachments/assets/3352826c-6bac-4f7a-b521-8d93e7f69da3" />
<img width="32%" alt="Upstream Essentials screenshot 3" src="https://github.com/user-attachments/assets/34b9d52b-4c8-9a71-4f167fdf88d2" />
</p>

## About this fork and AI-assisted development

I started this fork for my own phone and used Codex and GitHub Copilot to learn how to build and maintain my changes. The original Essentials was made by [Sameera Sandakelum](https://github.com/sameerasw) and its [contributors](https://github.com/sameerasw/essentials/graphs/contributors).

[Report a fork bug](https://github.com/Nes0x/essentials/issues) · [Documentation](docs/README.md) · [Development and builds](docs/DEVELOPMENT_GUIDE.md) · [MIT License](LICENSE) · [PR checks and Build](docs/RELEASING.md#pr-readiness-and-build)
