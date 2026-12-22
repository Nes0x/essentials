# Essentials by Nes0x

**English** · [Polski](README.pl.md)

This is my version of [Sameera Sandakelum's Essentials](https://github.com/sameerasw/essentials). The Island is the part of the screen next to the camera. Use it to see notifications, timers and media without opening another app.

[See the project and examples](https://nes0x.github.io/EssentialsProjects/?lang=en)

## Installation

1. Use Android 8 or later and install the signed Nes0x APK. Some features need a newer Android version or extra permissions.
2. Open Essentials, turn on **Island** and allow access for the features you want.
3. Open **Island → Visibility and previews → Display rules**. Use **What**, **When** and **How** to edit the source, conditions and appearance on separate screens. For add-ons such as Tasker Island Integration, you can specify an exact item ID. Choose **Review** before saving. From the list, open **Test rules** to check one orientation and screen mode at a time. Each inherited notification option uses the first matching rule that sets it, then falls back to Island settings.

### Updating the fork

Update through Essentials if you already use the signed Nes0x fork. Your settings normally stay in place. **Export your settings first if you are switching from the original Essentials or another build:** Android can require uninstalling an app signed with a different key.

If Essentials closes on startup, install the newer signed Nes0x APK over the existing app. Keep your app data. After updating, check that the Essentials accessibility service is enabled if you use Island gestures.

## What this fork changes

- Choose which notifications appear on the Island, how they open and how long they stay. Expand a quick panel row for attachments, replies and app actions. Swipe the row sideways to dismiss a clearable alert. The Android group header stays hidden after dismissing its last alert.
- Hide tools you don't use in **App modules**. Where available, you can also pause their background tasks without losing settings.
- Read clearer Polish labels and use the small status icons for extra details or help.

### Finding Island settings

- **Notifications** controls app filters, panels, gestures and lock-screen privacy. The Essentials shade theme is in **Notification panels and gestures**. **Timing** controls preview duration, touch pause and per-app overrides.
- **Position and size** controls the camera cutout and bubbles. **Visuals** controls colors and effects. Enable transparency to adjust progressive blur.
- **Timers and stopwatches** includes screen recording. Use the settings button next to an enabled source to configure it. Turning a parent option off keeps its saved choices.

Enable **Notifications → Media chip** and grant notification access and permission to display over other apps. Shizuku is optional for the app and unnecessary for this feature. The music banner below the Island shows the title and artist with the same cover or icon and accent as the music pill. Tap to skip to the next track without opening the app. The banner ignores taps when the player does not support skipping. The optional pause button works independently. The Island line peek has its own settings.

## Notification panels and gestures

Choose how to open either panel and adjust its own settings from this one screen.

In **Island → Notifications → Notification panels and gestures**, choose which panel opens when you hold a notification. You can turn off opening on hold or restore defaults. Tapping and swiping sideways keep their usual actions. Tap **Clear all** to dismiss clearable notifications without holding. The optional pull-down area follows the status bar on the selected side. You can also pull down directly on the Island's notification icons on that side. In landscape with Automatic placement, swipe from the very top to reveal Android’s status bar. Once visible, swipe again on your chosen side to open the selected panel. You can also start just below the bar to open it directly. You can also choose the top edge or the below-bar strip in both orientations. Choose **Left half** or **Right half**, then adjust the width with the slider to keep part of the bar for Android. **Show gesture area** briefly highlights where the pull works without covering Island controls.

The Quick panel expands and collapses like the Island. It opens and closes immediately if Android animations are off. In the Quick panel, tap a row to expand or collapse its details. Tap the icon to open the source app. Swipe sideways to dismiss a clearable alert. The Essentials shade follows your tap-to-expand setting and offers Undo when enabled.

The top swipe uses the preferred panel even if you assign a different action to touch and hold. Choosing Android leaves the edge to the system. In either app panel, details stay open when the temporary status bar disappears during video playback. Back, switching apps, rotating between portrait and landscape, or locking the screen closes the panel.

### Group icons and new messages

In **Display rules**, choose an app or match the title or message. Set the group icon and choose whether new arrivals pulse for groups, individual alerts, both or neither. You can choose a different layout for the Quick panel and the Essentials carousel. Show each alert, group by app, or show only groups with at least two visible alerts. Tap a group to expand it in the panel. Tap a group icon on the Island to see its notifications, then tap a row to read it.

[Island guide](docs/ISLAND_FORK.md)

## Using Island and Tasker

To display something like your battery level from Tasker, install [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) separately. Enable it in **Island → Island apps**. [If a square Brief card looks wide](docs/ISLAND_FORK.md#square-brief-cards-show-up-wide). Compatible add-ons can follow the accent configured for the Island.

## Screenshots

Original Essentials screenshots, by the upstream project:

<p align="center">
<img width="32%" alt="Upstream Essentials screenshot 1" src="https://github.com/user-attachments/assets/d57ae349-b2f1-45a6-bd37-df17c7fbcbeb" />
<img width="32%" alt="Upstream Essentials screenshot 2" src="https://github.com/user-attachments/assets/3352826c-6bac-4f7a-b521-8d93e7f69da3" />
<img width="32%" alt="Upstream Essentials screenshot 3" src="https://github.com/user-attachments/assets/34b9d52b-4c8-9a71-4f167fdf88d2" />
</p>

## About this fork and AI-assisted development

I started this fork for my own phone and learned with Codex and GitHub Copilot. The original app is by [Sameera Sandakelum and contributors](https://github.com/sameerasw/essentials/graphs/contributors).

[Report a bug](https://github.com/Nes0x/essentials/issues) · [Documentation](docs/README.md) · [Development and builds](docs/DEVELOPMENT_GUIDE.md) · [MIT License](LICENSE)
