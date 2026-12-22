# Island in the Nes0x fork

[Host architecture](ISLAND.md) · [Maintenance](FORK.md)

## Upgrading to 23.1

Open the gear beside **Show notifications** in Island settings, then choose the preferred panel in **Notification panels and gestures** and bind individual bubble gestures. Holding the bubble opens the preferred panel by default. This screen also contains the Essentials shade theme. The expanded notification stack also offers a shortcut to the shade. Try undo before closing it. The shade can list silent alerts separately even when their icons are hidden. Display rules, DND and lock-screen restrictions still apply.

Choose the notification preview style in **Display rules → Defaults → Notifications**. Old preview links open that screen. Inline previews keep the side bubbles visible. Existing line preview and conversation settings are preserved.

## Upgrading to 23.0

Brief now supports ordered and hidden sections, provider cards and alternate card layouts. The fork retains its two-line header and device battery-style settings. Existing values are preserved; review Brief after updating to customize the new layout.

In **Display rules → Defaults → Bubbles and add-ons**, split sides and expanded bubbles have separate switches. This is also where you enable app attachments. **Position and size** contains geometry only. Enabling split sides keeps your chosen side. Open **Media** to adjust the wider pill and artwork. Existing links to these settings still work. Line peek and Island chips keep their saved values and default to off.

With line peek enabled, use **Always expand for** to select apps that should skip the line preview. Explicit display rules take priority. The app list stays local when you share an Island configuration. Before submitting a gallery update, check the preview for private content.

The CI debug APK is for a separate test device or emulator. Keep your installed release and its data. An in-place update requires an APK signed with the same release certificate.

## Playback indicator and landscape gestures

**Notifications → Media chip** uses a small overlay below the configured camera area. After upgrading, allow display over other apps and notification access. The existing duration, new track, resume, excluded apps and optional pause button are preserved. The banner shares artwork and accent with the music pill. A tap skips only while the same player still supports Next. The separate Island line peek retains its original behavior.

In landscape, the selected gesture area is ready even if the status bar is hidden. A pull that starts while it is hidden must travel farther to open the panel. A short swipe from the native edge can reveal Android's bar without opening the Essentials panel. Once the bar is visible, a normal pull opens the selected panel. Below-bar placement reserves the physical top for Android. Some devices claim the first top-edge touch for the system; if so, use a second pull or start below the bar.

## Display rules


Open **Display rules → Defaults → By source → Edit all sources** to apply selected defaults to all compatible sources. Leave unused options on **Leave unchanged**. This changes only the chosen defaults for the sources shown on the list, including enabled add-ons. Individual display rules are unchanged.

Open **Defaults** for focused pages: Visibility (screen, lock, item count and status bar), By source, Notifications (filters, previews, Android conversation bubbles, chats, queue, codes and privacy), Bubbles and add-ons, Daily overview, and Timing. **By source** is inside Defaults and contains per-source lock screen, home screen, orientation, Brief, bubble and capsule settings where supported. **Timing** in Defaults controls preview, expanded card and icon duration plus app-specific times. Existing choices use the same preferences as before; conditional rules remain separate.

In Island settings, open **Display rules**. From the list, choose **Test rules** to preview a single orientation and full-screen state. Change the source and foreground app to test a match. Use the help icon for preview limitations. Open a rule to edit it. Choose What (item and source app), When (screen mode and app you are using), and How (standard, expanded, line, icons only, or hidden). The expandable sections show the current scope, timing and action as you edit. Expand one section at a time for exact filters, display options and exceptions. Expand Priority and defaults to see inherited notification fields. Save directly from this screen; Cancel or Back closes the editor without saving. The optional name labels the rule without affecting priority. The list identifies the selected apps by name and icon. Select one or more items, source apps, screen modes and foreground apps in a single rule. Choices within a field are alternatives (OR); the four fields must all match (AND). No individual selection means unrestricted for that field. Use the same rule for several apps instead of duplicating it. Pause a rule with its switch without deleting it. Saving the same target replaces its rule.

The policy sorts by source specificity first, then exact add-on item ID, offered view, foreground app, notification text, group and screen mode (exact combination > full-screen state > orientation > any). The first match wins, even Standard. Grouping uses the first matching non-hidden rule with an explicit grouping choice. Both in-app panels retain the screen mode from opening while applying current rules and notification updates. Automatic landscape and fullscreen suppression do not hide manual panel rows. Owner hiding, explicit Hide rules and privacy restrictions still apply. Multi-select alternatives have the same priority as equivalent single selections; only the matching screen mode contributes specificity. Equal priorities retain the saved order. Choose visibility exceptions independently: landscape, full screen, and while using the source app. Unselected hiding settings still apply; if two restrictions are active, both must be allowed to show the item. Existing rules with the old exception enabled retain all three. The display preview tests this policy, not availability of the underlying service, lock screen, notification shade, foldable constraints or individual item restrictions.

The group icon, arrival pulse, Quick panel layout and Essentials carousel layout each inherit the first explicit choice in priority order. A pulse responds to a live message. Reopening the panel, refreshing the hub and receiving an edit do not generate another pulse. An app-icon rule can override themed icons or chat pictures once the displayed group reaches its chosen count. A single or separately displayed notification counts as one. Existing app-icon rules start at two; below the threshold the normal icon stays visible, and the notification image stays in the content.

Layout choices apply after visibility filtering. Group by app keeps single rows. Groups only requires at least two eligible entries from the same package. Ongoing and explicitly separate notifications cannot form a group. The panel header expands to show individual actions. Tap a carousel group to list its members and choose a notification. Clear all applies to the represented entries, including collapsed groups. Android controls its own notification shade.

For **Icons only** rules covering notifications or the whole Island, choose **Notification icon placement**. Existing rules use the secondary bubble when enabled and fall back to the Island when disabled. Choose **Always on the island** to keep notification icons on the Island even when other items use the bubble. The selected notification determines placement for the stack.

Choose **Add-ons** and a source app such as Tasker Island Integration to target the provider without matching its Android notifications. Enter the exact, case-sensitive **Item ID** from the add-on (for example, `weather`, with no package prefix). The view filter matches what the item offers; one item can have both a pill and an expanded view. A rule with an ID or view filter can open a supported view when a new item arrives. Refreshing existing items or reconnecting does not open them again. Explicit Brief item rules show or hide cards in Brief without auto-opening a page.

Rules affect automatic requests; icons can still be opened manually when visible. Missing line/expanded content cannot be fabricated. Hidden entries are filtered individually, including mixed notification stacks.

Examples:
- In fullscreen, choose Notifications + a specific messenger + One line; enable the full-screen exception to show that messenger despite default fullscreen hiding.
- Choose a foreground video app and Entire Island + Icons only to reduce automatic popups while watching.
- Select a source app and Hide to filter it from Island without cancelling its Android notification.

## Notifications

Under **Conversations and repeats**, turn on **Group conversation messages** to retain successive messages and recognized edits in one conversation. **Show separately** prevents grouping different notifications in the layout; it no longer disables history for one recognized conversation. Explicit **Group** rules still enable history for their matches. When a messaging app changes the timestamp, the Island checks the sender and surrounding messages. A single message with a new timestamp and no matching history can still appear as new. **Queue and timing** links to **Timing** for touch pause, app durations and icon retention. Android bubble filtering is under **Which notifications**.

With grouping enabled, a correction can follow a changed Android notification key when the app supplies the same conversation shortcut. An edit keeps the original position in the hub and pending queue. If the update also includes a new reply, only the reply is appended. Older Android posts cannot overwrite a newer correction.

Select **Quick panel** as the preferred panel and assign **Touch and hold** to it. Hold a notification icon on the Island. Each row previews its text and available photo; tap a row to expand or collapse its details in place without opening the source app or closing the Island. Tap the icon to launch the source app. The cross removes one notification from Android, and Clear all applies only to dismissible entries in the list, including those off screen. The panel is unavailable when content is concealed on the lock screen.

Open the Island notification settings. The fork separates queue lifetime from visibility. Hidden entries may reappear when conditions change; stable strip ordering is preserved while a card is open. The queue prefers evicting archived hub entries over waiting live messages or the open card.

- **Group conversation messages** (off by default): append messages in a conversation to one card and restart its display timer; detection depends on notification metadata.
- **Don't repeat shown notifications** (on): avoid replaying active notifications already displayed.
- Touch pause (on): holding a notification pauses the monotonic countdown, resuming remaining time on release. A replacement during a hold receives its full duration afterward.
- Quick reply pauses automatic collapse while you write, even with touch pause disabled. Sending or cancelling restarts the timer. The card can still disappear if the app removes the notification.
- App duration: choose 2–60 seconds; removing the override restores the global duration. OTP timing takes precedence when present.
- Bubble mode: show (default), open (hide suppressed/open bubbles), all (also keep other bubble notifications hub-only while unlocked). Suppressed bubbles are hidden in open/all modes. Locked-device behavior and other filters still apply.

These controls do not replace Android's notification permissions, DND or app-level settings.

## Built-in sources

Timer/stopwatch detection handles supported clock notification formats and custom views; timer options can include screen recording. Calendar reports missing permissions/no matching events, flashlight reports unsupported/unavailable/observation problems, and navigation distinguishes waiting and Android Auto suppression. Availability varies by device and notification implementation. Force flashlight controls only if you understand the risk of camera conflicts.

## Providers and automation

Install [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) separately and approve its Island provider in the host. The fork's SDK adds optional expandedTimeoutMs and onExpandedTimeout on IslandItemPayload and onDismiss in IslandInteractionsPayload. See [provider contract](ISLAND_PROVIDERS.md#fork-provider-extensions). General external controls are a different interface ([External Control](EXTERNAL_CONTROL.md)).

Items published by Tasker Island Integration stay visible while the app is open, even when Island hides content from the foreground app. Screen settings and explicit display rules still apply.

## Troubleshooting

If Island is missing, verify accessibility service, source permission, enabled source, screen state and display rule preview. For notifications check notification listener access, app filters, bubbles and conversation settings. For Tasker verify provider approval, that the provider publishes an item and that rules do not hide external integrations. Report Android version, device, fork build, reproduction and relevant settings; redact personal notification data.

See the [fork regression map](FORK.md#fork-regression-map).

### Square Brief cards show up wide

In **Island → Brief → Sections → Edit**, choose the square layout for the add-on. This applies to every card from that add-on. A square card may still fill the row when it has no neighbor. To check the square layout, add two square cards with different IDs. This setting changes the cards in Brief, not the page that opens when you tap one.

### Finding Island settings

The main Island screen groups sources by purpose. Use **Show notifications** under communication sources to turn notifications on or off. Tap its gear for the panel and gestures; use **Display rules → Defaults → Notifications** for notification display settings and **Timing** for duration. In **Daily overview**, the Brief settings appear below its switch when enabled. Turning it off hides the controls without resetting their values. Grouping does not change display priority. Edit priorities to reorder sources or restore hidden ones; saving applies the order and hidden entries. Cancel order changes leaves the saved order unchanged; source switches still apply immediately.

### Consistent notification order and timing

Compact notification icons, the expanded strip and the notification panel use the same visual ordering; groups stay contiguous while expanded. Automatic popup delivery retains its own queue. Opening the notification bubble selects its leading icon. The Timing page groups the brief preview, expanded card, icon retention and per-app durations. With the hub enabled, active icons remain until removed; dynamic sorting uses the stored retention time to pin the latest previewed notification instead. On non-foldable devices landscape visibility is controlled in **Display rules → Defaults**. **Position and size** keeps geometry settings without duplicating that switch. Foldable orientation profiles retain their own controls. Stored preferences are unchanged.

Enable **Keep notifications open while reading** in Timing → Expanded card to stop the timer only for manually expanded ordinary notifications. Incoming alerts wait while reading; closing the card allows normal delivery to resume. Removal, privacy rules, and OTP behavior are not overridden. Disabled by default for compatibility.

Manual browsing follows the same visible order, including archived hub entries. Long notification text can be scrolled; the Island can only show content supplied by Android and the source app. Explicit edits and anchored changes in a native message window update conversation history without reopening an archived alert; indistinguishable updates without stable metadata cannot always be classified.

The expanded notification strip matches the physical left-to-right order of the compact overlapping icons, including centered cameras and both bubble sides. The compact order is frozen when the user requests expansion, before the asynchronous controller transition. Selecting a visible icon does not scroll a strip that already fits. The entire notification body (text and images) is scrollable, with a scroll indicator and interaction keep-alive; card gestures remain available outside the body. Android conversation bubble handling has a separate settings group with the same persisted modes. Only text supplied by Android is available.

When notifications from the app on screen are hidden, new eligible arrivals wait until that app is left. Still-active notifications then use the current display rules and timing; Android removals cancel waiting alerts. Explicit Hide rules and screen/privacy restrictions do not create deferred alerts. With the queue disabled, the newest eligible waiting alert is delivered.

Notification circles shrink and fade when removed, while the other icons keep their order and move smoothly into the available space. The animation respects the Island motion speed.
