package com.sameerasw.essentials.island.plugins.notifications

import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.mutableStateMapOf
import com.sameerasw.essentials.island.model.GroupIcon
import com.sameerasw.essentials.island.model.NotificationOptions
import com.sameerasw.essentials.island.model.Presentation
import com.sameerasw.essentials.island.model.NotificationGrouping
import com.sameerasw.essentials.island.model.useNotificationBubble
import com.sameerasw.essentials.island.model.QueueOverflow

import com.sameerasw.essentials.island.model.QueueInfo
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.PanelAction
import com.sameerasw.essentials.island.model.IslandExpandedScope
import com.sameerasw.essentials.island.model.IslandShadeHost
import com.sameerasw.essentials.island.model.ShadeEntry
import com.sameerasw.essentials.island.model.ShadeGroup
import com.sameerasw.essentials.island.model.ShadeSection
import android.content.res.Configuration
import android.widget.Toast
import android.os.SystemClock
import kotlin.math.ceil
import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.graphics.Bitmap
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.islandTextContext
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.model.ActiveNotificationAlert
import com.sameerasw.essentials.domain.model.NotificationActionItem
import com.sameerasw.essentials.domain.model.isSameConversation
import com.sameerasw.essentials.domain.model.isConversationEditOf
import com.sameerasw.essentials.domain.model.isOlderPostThan
import com.sameerasw.essentials.domain.model.quietReplacement
import com.sameerasw.essentials.domain.model.withConversationHistory
import com.sameerasw.essentials.domain.model.readableNotificationText
import com.sameerasw.essentials.domain.model.hasNewPopupContentAfter
import com.sameerasw.essentials.domain.model.shouldReopenAfter
import com.sameerasw.essentials.domain.model.matchesCopiedOtp
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.CompactCell
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.ExpandedContent
import com.sameerasw.essentials.island.model.InteractionOverrides
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.state.MarqueeProgress
import com.sameerasw.essentials.island.model.LineContent
import com.sameerasw.essentials.island.model.PluginRequest
import com.sameerasw.essentials.island.plugins.BaseIslandPlugin
import com.sameerasw.essentials.island.plugins.tryLaunchPackage
import com.sameerasw.essentials.island.plugins.sendPendingIntent
import com.sameerasw.essentials.island.plugins.soften
import com.sameerasw.essentials.island.ui.components.IslandBitmap
import com.sameerasw.essentials.island.ui.IslandMotion
import com.sameerasw.essentials.island.ui.IslandStackOverlap
import com.sameerasw.essentials.island.ui.components.NotificationBitmap
import com.sameerasw.essentials.island.ui.components.NotificationGlyph
import com.sameerasw.essentials.island.ui.components.IslandIcon
import com.sameerasw.essentials.services.NotificationListener
import com.sameerasw.essentials.utils.HapticUtil

class NotificationsPlugin : BaseIslandPlugin() {
    override val id = "notifications"
    internal var automaticPresentation: (ActiveNotificationAlert) -> Presentation = { Presentation.NORMAL }
    private val presentationFor: (ActiveNotificationAlert) -> Presentation = { alert ->
        if (alert.privateOnLockScreen && !screenUnlocked) Presentation.HIDDEN
        else readingSession?.resolve(alert, automaticPresentation) ?: automaticPresentation(alert)
    }
    internal var manualPanelAvailable: () -> Boolean = { false }
    internal var capturePresentation: () -> (ActiveNotificationAlert) -> Presentation = { automaticPresentation }
    private var panelPresentation: ((ActiveNotificationAlert) -> Presentation)? = null
    internal var optionsFor: (ActiveNotificationAlert) -> NotificationOptions = { NotificationOptions.Default }
    internal var captureOptions: () -> (ActiveNotificationAlert) -> NotificationOptions = { optionsFor }
    private var panelOptions: ((ActiveNotificationAlert) -> NotificationOptions)? = null
    private val arrivals = mutableStateMapOf<String, Long>()
    private var quickSlots by mutableStateOf(emptyList<NotificationSlot>(), referentialEqualityPolicy())
        private set
    internal var captureGrouping: () -> (ActiveNotificationAlert) -> NotificationGrouping = { groupingFor }
    private var panelGrouping: ((ActiveNotificationAlert) -> NotificationGrouping)? = null
    internal var deferFor: (ActiveNotificationAlert) -> Boolean = { false }
    internal var groupingFor: (ActiveNotificationAlert) -> NotificationGrouping = { NotificationGrouping.DEFAULT }
    private val conversationGrouping = ConversationGrouping(::matchesPanelRules, ::keepsConversationHistory)
    private val deferred = DeferredNotificationQueue(MAX_QUEUE, conversationGrouping)
    private var checkingDeferred = false

    // Validate against Android before delivering. Identity checks protect against edits,
    // removal and key reuse while the asynchronous snapshot is being collected.
    private fun resumeDeferred() {
        val session = ctx ?: return
        if (IslandShade.isOpen || checkingDeferred || session.isContentSuppressed() || lockedOut()) return
        deferred.discardUnless { passesFilters(it) }
        val candidates = deferred.ready(::isVisible)
        if (candidates.isEmpty()) return
        val listener = NotificationListener.instance ?: return
        checkingDeferred = true
        listener.activeAlertKeysAsync { active ->
            if (ctx !== session) return@activeAlertKeysAsync
            if (active == null) {
                checkingDeferred = false
                return@activeAlertKeysAsync
            }
            val valid = candidates.filter { candidate ->
                if (candidate.key !in active) {
                    deferred.take(candidate)
                    false
                } else deferred.contains(candidate)
            }
            if (session.isContentSuppressed() || lockedOut()) {
                checkingDeferred = false
                return@activeAlertKeysAsync
            }
            val ready = valid.filter { isVisible(it) && passesFilters(it) }
            val delivery = if (queueEnabled()) ready else ready.takeLast(1)
            if (!queueEnabled()) ready.dropLast(1).forEach { deferred.take(it) }
            fun deliver(index: Int) {
                if (ctx !== session) return
                if (session.isContentSuppressed() || lockedOut()) {
                    checkingDeferred = false
                    return
                }
                val alert = delivery.getOrNull(index)
                if (alert == null) {
                    checkingDeferred = false
                    // A newer post/edit may have replaced a candidate during the snapshot.
                    resumeDeferred()
                    return
                }
                if (isVisible(alert) && passesFilters(alert) && deferred.take(alert)) onPosted(alert)
                // Let the preceding popup request reach the controller before enqueueing the next.
                session.mainHandler.post { deliver(index + 1) }
            }
            deliver(0)
        }
    }

    private var renderedView: NotificationView? = null
    private var renderedGrouping = emptyList<NotificationGrouping>()
    private var renderedOptions = emptyList<NotificationOptions>()

    private fun visibleOnIsland(alert: ActiveNotificationAlert) =
        presentationFor(alert) != Presentation.HIDDEN

    private fun includeInStrip(alert: ActiveNotificationAlert) =
        !alert.isSilent || !settings.isIslandNotifSkipSilentEnabled() ||
            hub() && (alert.ongoing || settings.isIslandNotifHubIncludeSilent())

    private fun matchesPanelRules(alert: ActiveNotificationAlert) =
        (panelPresentation ?: presentationFor)(alert) != Presentation.HIDDEN

    private fun quickIncludesSilent() = IslandShade.quick && IslandShade.gestures.quickShowSilent

    private val manualPanel = ManualPanelNotifications()
    private var panelGeneration = 0
    private var panelInFlight: Int? = null
    private val panelRefresh = Runnable { syncManualPanelAlerts() }

    private fun panelAlerts(): List<ActiveNotificationAlert> {
        val allowed = allowedPackages()
        val useHub = hub()
        return manualPanel.rows(alerts).filter {
            passesFilters(it, forHub = useHub, allowed = allowed, includeSilent = useHub || quickIncludesSilent())
        }
    }

    private fun panelVisible(alert: ActiveNotificationAlert) =
        matchesPanelRules(alert) && (!IslandShade.quick || includeInStrip(alert) ||
            alert.isSilent && quickIncludesSilent())

    private fun schedulePanelRefresh() {
        if (!IslandShade.isOpen || !panelAvailable()) return
        val handler = ctx?.mainHandler ?: return
        panelGeneration++
        handler.removeCallbacks(panelRefresh)
        if (panelInFlight == null) handler.postDelayed(panelRefresh, 80L)
    }

    private fun syncManualPanelAlerts() {
        if (panelInFlight != null || !IslandShade.isOpen || !panelAvailable()) return
        val listener = NotificationListener.instance ?: return
        val generation = ++panelGeneration
        panelInFlight = generation
        listener.hubAlertsAsync { active ->
            if (panelInFlight != generation) return@hubAlertsAsync
            panelInFlight = null
            if (!IslandShade.isOpen || !panelAvailable()) return@hubAlertsAsync
            if (generation != panelGeneration) {
                schedulePanelRefresh()
                return@hubAlertsAsync
            }
            manualPanel.replace(active, alerts, conversationGrouping)
            updateSummaries()
            syncShade()
        }
    }

    private fun isVisible(alert: ActiveNotificationAlert) = visibleOnIsland(alert) && includeInStrip(alert)

    internal fun onDisplayContextChanged() {
        val session = ctx ?: return
        val current = currentAlert()
        val hidden = current != null && !isVisible(current)
        val collapse = shouldCollapseHiddenNotification(showingHere() || reading, hidden)
        if (hidden) {
            if (reading) {
                endReading()
                scheduleTimeout()
            }
            // Never replace a hidden conversation under the same expanded Island key.
            autoExpanded = false
            manualPick = false
            pendingPopUp = false
            if (collapse) {
                alerts.filterNot(::isVisible).forEach { seen.add(it.key) }
                session.request(PluginRequest.Collapse(ITEM_KEY))
                syncShade()
                return
            }
        }
        resumeDeferred()
        if (alerts.isEmpty()) {
            syncShade()
            return
        }
        val view = NotificationView.project(alerts, currentIndex, ::includeInStrip, presentationFor)
        if (view == renderedView && view.visible.map(groupingFor) == renderedGrouping &&
            view.visible.map(optionsFor) == renderedOptions && !IslandShade.isOpen) return
        alerts.filterNot(::isVisible).forEach { seen.add(it.key) }
        render()
    }

    private fun presentation() = currentAlert()?.let(presentationFor) ?: Presentation.NORMAL

    override val settingKeys = setOf(
        SettingsRepository.KEY_ISLAND_CATCH_UP_ENABLED,
        SettingsRepository.KEY_ISLAND_NOTIF_PEEK_STYLE,
        SettingsRepository.KEY_ISLAND_NOTIF_PEEK_ON_LANDSCAPE,
        SettingsRepository.KEY_ISLAND_SECONDARY_BUBBLE,
        SettingsRepository.KEY_ISLAND_LINE_STAGE_ENABLED,
        SettingsRepository.KEY_ISLAND_SHOW_GLOW,
        SettingsRepository.KEY_ISLAND_NOTIF_THEMED_BUBBLE,
        SettingsRepository.KEY_ISLAND_THEMED_APP_ICONS,
        SettingsRepository.KEY_ISLAND_NOTIF_QUEUE,
        SettingsRepository.KEY_ISLAND_NOTIF_CONVERSATIONS,
        SettingsRepository.KEY_ISLAND_BUBBLES,
        SettingsRepository.KEY_ISLAND_NOTIF_SKIP_SHOWN,
        SettingsRepository.KEY_ISLAND_NOTIF_KEEP_READING,
        SettingsRepository.KEY_ISLAND_NOTIF_SKIP_SILENT,
        SettingsRepository.KEY_ISLAND_NOTIF_SHOW_TIME,
        SettingsRepository.KEY_ISLAND_NOTIF_FOLLOW_DND,
        SettingsRepository.KEY_ISLAND_NOTIF_FILTER_APPS,
        SettingsRepository.KEY_ISLAND_NOTIF_FILTER_APPS_LIST,
        SettingsRepository.KEY_ISLAND_SHOW_NOTIFICATIONS,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_ICONS,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_ORDER,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_CHAT_PICTURES,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_OVERFLOW,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_SILENT,
        SettingsRepository.KEY_ISLAND_NOTIF_DISMISS_ELASTICITY,
        SettingsRepository.KEY_ISLAND_NOTIF_PREVIEW_LINES,
        SettingsRepository.KEY_ISLAND_NOTIF_TAP_TO_EXPAND,
        SettingsRepository.KEY_ISLAND_NOTIF_SUMMARIES,
        SettingsRepository.KEY_ISLAND_NOTIF_DISMISSAL_UNDO,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_PANEL,
        SettingsRepository.KEY_ISLAND_NOTIF_HUB_GROUP,
        SettingsRepository.KEY_ISLAND_NOTIF_DISABLE_LOCKED,
        SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_LOCKED,
        SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_CHAT_PICTURES,
        SettingsRepository.KEY_ISLAND_OTP_ENABLED,
        SettingsRepository.KEY_ISLAND_OTP_TAP_TO_COPY,
        SettingsRepository.KEY_ISLAND_OTP_DISMISS_AFTER_COPY,
        SettingsRepository.KEY_ISLAND_OTP_BYPASS_FILTER,
        SettingsRepository.KEY_ISLAND_OTP_TIMEOUT_MS,
    )

    private val alerts = ArrayDeque<ActiveNotificationAlert>()
    private val strip = NotificationStrip(conversationGrouping)
    private val hubStrip = StableNotificationOrder()
    private val seen = HashSet<String>()
    private var currentIndex = 0
    
    private var manualPick = false
    private var readingSession: NotificationReading? = null
    internal val reading get() = readingSession != null
    internal var onReadingEnded: () -> Unit = {}

    internal fun endReading() {
        if (!reading) return
        readingSession = null
        onReadingEnded()
    }
    private var openingManually = false
    private enum class GroupSource { Hub, Carousel }
    private data class BrowsedGroup(val source: GroupSource, val packageName: String)
    private var browsedGroup by mutableStateOf<BrowsedGroup?>(null)
    
    private var pendingPopUp = false
    private var catchingUp = false
    private var pinnedKey: String? = null

    private fun busyElsewhere(): Boolean {
        val c = ctx ?: return false
        val stage = c.currentStage()
        return c.focusedKey() != ITEM_KEY && (stage == IslandStage.Line || stage == IslandStage.Expanded)
    }

    private var wasHere = false

    override fun onFocusChanged(stage: IslandStage, focusedKey: String?) {
        val here = focusedKey == ITEM_KEY && (stage == IslandStage.Line || stage == IslandStage.Expanded)
        val left = wasHere && !here
        val finishedReading = left && reading
        if (finishedReading) {
            endReading()
            manualPick = false
        }
        wasHere = here
        if (left && (autoExpanded || finishedReading) && !pendingPopUp && !manualPick && advanceToUnseen()) {
            pendingPopUp = true
            render()
        }
        if (left) {
            browsedGroup = null
            autoExpanded = false
            strip.clear()
            hubStrip.clear()
        }
        if (left && !pendingPopUp && alerts.isNotEmpty() && currentAlert()?.hubOnly == false && settings.isIslandCatchUpEnabled()) {
            val c = ctx
            if (c != null) {
                cancelTimeout()
                c.mainHandler.removeCallbacks(catchUpRunnable)
                if (!settings.isIslandCatchUpInfinite()) c.mainHandler.postDelayed(catchUpRunnable, settings.getIslandCatchUpTimeoutMs())
            }
            pinLatest()
            catchingUp = true
        }
        if (finishedReading && !pendingPopUp && !catchingUp && alerts.isNotEmpty()) scheduleTimeout()
        if (left || catchingUp) render()
        resumePendingPopup()
    }

    private fun resumePendingPopup() {
        val c = ctx ?: return
        if (IslandShade.isOpen || !pendingPopUp || c.isRevealing() || c.isContentSuppressed() || lockedOut()) return
        if (c.currentStage() == IslandStage.Line || c.currentStage() == IslandStage.Expanded) return
        pendingPopUp = false
        // A removed alert must never promote an older hub entry to a live popup.
        val next = alerts.nextUnseenIndex(currentIndex, seen, ::isVisible) ?: return
        currentIndex = next
        render()
        scheduleTimeout()
        popUp()
    }

    private fun currentAlert(): ActiveNotificationAlert? = alerts.getOrNull(currentIndex.coerceIn(0, (alerts.size - 1).coerceAtLeast(0)))

    private fun waitingInOrder(current: ActiveNotificationAlert, alerts: List<ActiveNotificationAlert>): List<ActiveNotificationAlert> {
        val index = alerts.indexOf(current)
        if (index < 0) return alerts.filter { it !== current }
        return alerts.drop(index + 1) + alerts.take(index).asReversed()
    }

    private fun markSeen() {
        currentAlert()?.let { seen.add(it.key) }
    }

    private fun cycles(from: ActiveNotificationAlert, to: ActiveNotificationAlert) = from.hubOnly || !to.hubOnly

    private fun advanceCurrent() {
        if (alerts.size < 2) return
        val start = currentIndex.coerceIn(0, alerts.size - 1)
        val from = alerts[start]
        for (offset in 1 until alerts.size) {
            val index = (start + offset) % alerts.size
            if (isVisible(alerts[index]) && cycles(from, alerts[index])) {
                currentIndex = index
                markSeen()
                return
            }
        }
    }

    private fun advanceToUnseen(): Boolean {
        val next = alerts.nextUnseenIndex(currentIndex + 1, seen, ::isVisible) ?: return false
        if (next == currentIndex) return false
        currentIndex = next
        return true
    }

    private fun select(key: String, group: GroupSource? = null) {
        val c = ctx ?: return
        val index = alerts.indexOfFirst { it.key == key }
        if (index < 0 || !isVisible(alerts[index])) return
        browsedGroup = group?.takeIf { screenUnlocked && !lockedOut() }
            ?.let { BrowsedGroup(it, alerts[index].packageName) }
        catchingUp = false
        val here = showingHere()
        if (here && c.currentStage() == IslandStage.Expanded && index == currentIndex) {
            beginManualReading()
            return
        }
        currentIndex = index
        markSeen()
        manualPick = true
        pendingPopUp = false
        if (here && c.currentStage() == IslandStage.Expanded) beginManualReading()
        scheduleTimeout()
        if (!here || c.currentStage() == IslandStage.Line) {
            autoExpanded = false
            requestManualExpansion()
        } else render()
    }
    private var registered = false
    private var autoExpanded = false

    private val countdown = PopupCountdown()
    var touchPaused = false
        private set
    var replying = false
        private set
    val ownsExpandedTimeout get() = autoExpanded || manualPick || replying || reading

    /** Only explicit expansion starts reading mode, never an automatic popup. */
    internal fun beginManualReading() {
        val alert = currentAlert() ?: return
        if (!settings.isIslandNotifKeepReadingEnabled() || isOtp(alert) || !panelAvailable()) return
        if (readingSession?.key != alert.key) readingSession = NotificationReading(alert.key, capturePresentation())
        manualPick = true
        autoExpanded = false
        pendingPopUp = false
        catchingUp = false
        markSeen()
        cancelTimers()
    }

    fun onTouchPauseChanged(paused: Boolean) {
        touchPaused = paused
        updateCountdownPause()
    }

    fun setReplyActive(active: Boolean) {
        if (replying == active) return
        replying = active
        updateCountdownPause()
        if (active && alerts.isNotEmpty()) {
            ctx?.mainHandler?.removeCallbacks(catchUpRunnable)
            // While held, start stores a full interval for send or cancel.
            scheduleTimeout()
        }
    }

    private fun updateCountdownPause() {
        val paused = touchPaused || replying
        if (countdown.held == paused) return
        val handler = ctx?.mainHandler ?: return
        val now = SystemClock.uptimeMillis()
        if (paused) {
            countdown.pause(now)
            handler.removeCallbacks(timeoutRunnable)
        } else {
            countdown.resume(now)?.let { handler.postDelayed(timeoutRunnable, it) }
        }
    }

    private val timeoutRunnable = Runnable {
        countdown.cancel()
        if (!IslandShade.isOpen) onTimeout()
    }
    private val catchUpRunnable = Runnable {
        if (IslandShade.isOpen) return@Runnable
        if (ctx?.isContentSuppressed?.invoke() == true) catchUpPaused = true else endSession()
    }

    private var catchUpPaused = false
    private var copiedAlert: ActiveNotificationAlert? = null
    private val copiedKey get() = copiedAlert?.key
    private var postedWhileCopied = false
    private val copiedRunnable = Runnable { finishCopy() }

    private val listener = object : NotificationListener.NotificationAlertListener {
        override fun onNotificationAlertPosted(alert: ActiveNotificationAlert) {
            val session = ctx ?: return
            session.mainHandler.post {
                if (ctx !== session) return@post
                val resync = snapshotPending
                val previous = alerts.getOrNull(findExistingAlert(alert))
                onPosted(alert)
                schedulePanelRefresh()
                // Snapshots and deferred delivery never enter this live listener.
                if (alert.isNewArrival(previous) && alerts.any { it.key == alert.key } &&
                    (isVisible(alert) || IslandShade.isOpen && panelVisible(alert)) && unlocked()) {
                    val now = SystemClock.uptimeMillis()
                    arrivals.entries.removeAll { now - it.value >= PULSE_WINDOW_MS }
                    arrivals[alert.key] = now
                }
                if (resync) syncNotifications()
            }
        }

        override fun onNotificationAlertRemoved(key: String) {
            val session = ctx ?: return
            session.mainHandler.post {
                if (ctx !== session) return@post
                onRemoved(key)
                // A snapshot captured before removal may still be in flight, even
                // when the key was not yet present in the queue.
                if (hub() || snapshotPending) syncNotifications()
                schedulePanelRefresh()
            }
        }

        override fun onManualPanelAlertsChanged(key: String) {
            val session = ctx ?: return
            session.mainHandler.post {
                if (ctx !== session || !IslandShade.isOpen) return@post
                // Invalidate old text/actions immediately; Android supplies the replacement.
                manualPanel.remove(key)
                syncShade()
                schedulePanelRefresh()
            }
        }

        override fun onNotificationAlertsInvalidated() {
            val session = ctx ?: return
            session.mainHandler.post {
                if (ctx !== session) return@post
                syncNotifications()
                schedulePanelRefresh()
            }
        }
    }

    // Dismissals made in the shade, held back until it closes so they can be undone
    private class Held(val entries: Map<String, ActiveNotificationAlert>, val snooze: Boolean = false)

    private val held = ArrayList<Held>()

    private fun isHeld(alert: ActiveNotificationAlert) = held.any { alert.samePanelVersion(it.entries[alert.key]) }

    private fun hold(entry: Held) {
        held.add(entry)
        if (!settings.isIslandNotifDismissalUndoEnabled()) commitHeld()
        updateSummaries()
        syncShade()
    }

    private fun commitHeld() {
        val pending = held.toList()
        held.clear()
        IslandShade.undoCount = 0
        if (pending.isEmpty()) return
        val current = panelAlerts().associateBy { it.key }
        pending.forEach { entry ->
            entry.entries.forEach { (key, original) ->
                // A notification that updated after it was swiped away is new content, so it stays
                if (current[key]?.let { it.samePanelVersion(original) && panelVisible(it) } != true) return@forEach
                if (entry.snooze) {
                    runCatching { NotificationListener.instance?.snoozeNotification(key, SHADE_SNOOZE_MS) }
                } else {
                    NotificationListener.dismissNotification(key)
                }
                onRemoved(key)
            }
        }
    }

    // While the shade is open the island only shows what arrived after it was opened
    private var openedWith = emptyMap<String, Long>()
    private var hideListed = false
    private val hideListedRunnable = Runnable {
        hideListed = true
        render()
    }

    private var publishedAlert: ActiveNotificationAlert? = null

    internal fun presentationForPublished(source: String?): Presentation? =
        publishedAlert?.takeIf { it.packageName == source }?.let(presentationFor)

    private fun publishAlert(item: IslandItem?, alert: ActiveNotificationAlert? = null) {
        publishedAlert = alert
        publish(item)
    }

    private fun renderUnlisted() {
        val fresh = alerts.filter { isVisible(it) && it.timestamp > (openedWith[it.key] ?: Long.MIN_VALUE) }.sortedByDescending { it.timestamp }
        val newest = fresh.firstOrNull()
        if (newest == null) {
            publishAlert(null)
            return
        }
        val stack = fresh.map { stackIconFor(it, current = it === newest) }
        publishAlert(itemFor(newest).withStack(queue = null, stack = stack), newest)
    }

    private val shadeHost = object : IslandShadeHost {
        override fun onShadeOpened() {
            cancelTimers()
            IslandShade.elasticity = settings.getIslandNotifDismissElasticity()
            IslandShade.previewLines = settings.getIslandNotifPreviewLines()
            IslandShade.tapToExpand = settings.isIslandNotifTapToExpandEnabled()
            panelPresentation = capturePresentation()
            panelGrouping = captureGrouping()
            panelOptions = captureOptions()
            updateSummaries()
            syncShade()
            if (!IslandShade.isOpen) return
            syncManualPanelAlerts()
            openedWith = alerts.associate { it.key to it.timestamp }
            // Lets an open card finish collapsing before its item leaves the island
            ctx?.mainHandler?.postDelayed(hideListedRunnable, IslandMotion.COLLAPSE_MS.toLong())
        }

        override fun onShadeClosed() {
            ctx?.mainHandler?.removeCallbacks(hideListedRunnable)
            hideListed = false
            if (panelAvailable()) commitHeld() else held.clear()
            IslandShade.undoCount = 0
            panelPresentation = null
            panelGrouping = null
            panelOptions = null
            quickSlots = emptyList()
            panelGeneration++
            panelInFlight = null
            ctx?.mainHandler?.removeCallbacks(panelRefresh)
            manualPanel.clear()
            render()
            if (alerts.isNotEmpty()) scheduleTimeout()
            resumeDeferred()
            resumePendingPopup()
        }

        override fun open(key: String) {
            val alert = currentEntry(key) ?: return
            openAlert(alert, fromShade = true)
            IslandShade.close()
        }

        override fun dismiss(key: String) {
            val alert = currentEntry(key)?.takeIf { it.panelClearable } ?: return
            hold(Held(mapOf(key to alert)))
        }

        override fun dismissGroup(keys: List<String>) {
            val entries = keys.mapNotNull { key ->
                currentEntry(key)?.takeIf { it.panelClearable }?.let { key to it }
            }.toMap()
            if (entries.isEmpty()) return
            hold(Held(entries))
        }

        override fun snooze(key: String) {
            val alert = currentEntry(key)?.takeIf { it.panelClearable } ?: return
            hold(Held(mapOf(key to alert), snooze = true))
            if (IslandShade.quick) commitHeld()
        }

        override fun undo() {
            held.clear()
            updateSummaries()
            syncShade()
        }

        override fun reply(key: String, action: NotificationActionItem, text: String) {
            if (currentEntry(key)?.actions?.contains(action) != true) return
            val sent = !action.remoteInputs.isNullOrEmpty() && NotificationListener.instance?.performNotificationAction(action, text) == true
            if (sent) Toast.makeText(context, R.string.island_reply_sent, Toast.LENGTH_SHORT).show() else open(key)
        }

        override fun runAction(key: String, action: NotificationActionItem) {
            if (currentEntry(key)?.actions?.contains(action) != true) return
            HapticUtil.performStrongTickHaptic(context)
            if (action.pendingIntent != null) NotificationListener.instance?.performNotificationAction(action)
        }

        override fun clearAll() {
            if (!panelAvailable()) return
            val dismissible = panelAlerts().filter { panelVisible(it) && it.panelClearable && !isHeld(it) }
            if (dismissible.isEmpty()) return
            hold(Held(dismissible.associateBy { it.key }))
        }
    }

    private fun shadeGroups(): List<ShadeGroup> {
        val (priority, others) = panelAlerts().filter { panelVisible(it) && !isHeld(it) }.partition {
            it.ongoing || it.isConversation && grouping(it) != NotificationGrouping.GROUP
        }
        val (silent, normal) = others.partition { it.isSilent && grouping(it) == NotificationGrouping.DEFAULT }
        val top = priority
            .sortedWith(compareByDescending<ActiveNotificationAlert> { it.isConversation }.thenByDescending { it.timestamp })
            .map { ShadeGroup(it.key, listOf(shadeEntry(it)), collapsible = false, section = ShadeSection.Priority) }
        val bottom = if (silent.isEmpty()) {
            emptyList()
        } else {
            listOf(
                ShadeGroup(
                    key = "${ShadeSection.Silent}",
                    entries = silent.sortedByDescending { it.timestamp }.map(::shadeEntry),
                    collapsible = true,
                    section = ShadeSection.Silent,
                ),
            )
        }
        return top + appGroups(normal, ShadeSection.Normal) + bottom
    }

    private fun appGroups(members: List<ActiveNotificationAlert>, section: ShadeSection): List<ShadeGroup> =
        members.sortedByDescending { it.timestamp }
            .groupBy { it.shadeBucket(grouping(it)) }
            .flatMap { (_, apps) ->
                val pkg = apps.first().packageName
                if (apps.size >= SHADE_COLLAPSE_COUNT ||
                    apps.size > 1 && apps.any { grouping(it) == NotificationGrouping.GROUP }) {
                    val newest = apps.first()
                    val groupIcon: @Composable (Dp) -> Unit = { size ->
                        AlertIcon(newest, newest.chatIcon ?: newest.appIcon ?: newest.icon, size,
                            circle = true, members = apps, panel = true)
                    }
                    listOf(ShadeGroup("$section:$pkg", apps.map(::shadeEntry), true, section, groupIcon))
                } else {
                    apps.map { ShadeGroup(it.key, listOf(shadeEntry(it)), collapsible = false, section = section) }
                }
            }

    private fun shadeEntry(alert: ActiveNotificationAlert): ShadeEntry {
        val hidden = concealed()
        val appName = appNameFor(context, alert)
        val (sender, message) = if (hidden) appName to "" else senderAndMessage(context, alert)
        val appIcon = alert.appIcon ?: alert.icon
        val chatIcon = alert.chatIcon.takeUnless { hidden && hidesChatPictures() }
        val conversation = alert.isConversation
        val face = if (conversation) chatIcon ?: appIcon else appIcon
        val appIconOnly = !hidden && (panelOptions ?: optionsFor)(alert).iconForDisplayedCount(1) == GroupIcon.APP
        return ShadeEntry(
            key = alert.key,
            appName = appName,
            title = sender,
            message = message,
            fullMessage = if (hidden) "" else alert.readableNotificationText(message, conversation && keepsConversationHistory(alert)),
            timestamp = alert.timestamp,
            accent = alert.appColor?.let { Color(soften(it)) },
            image = alert.image.takeUnless { hidden },
            actions = if (hidden) emptyList() else alert.actions,
            dismissible = alert.panelClearable,
            snoozable = alert.panelClearable && snoozeAvailable(),
            conversation = conversation,
            thumbnail = if (hidden) null else alert.image ?: chatIcon.takeUnless { conversation },
            badge = if (conversation && chatIcon != null && !appIconOnly) {
                { size -> AlertIcon(alert, appIcon, size, circle = true, panel = true) }
            } else null,
            shelfIcon = { size -> IslandBitmap(alert.smallIcon ?: appIcon, size, tint = LocalContentColor.current.takeIf { alert.smallIcon != null }, fallbackRes = R.drawable.rounded_notifications_unread_24) },
            icon = { size -> AlertIcon(alert, face, size, circle = true, panel = true) },
        )
    }

    private fun syncShade() {
        if (!IslandShade.isOpen) return
        IslandShade.previewLines = settings.getIslandNotifPreviewLines()
        IslandShade.undoCount = panelAlerts().count(::isHeld)
        if (!panelAvailable()) {
            IslandShade.groups = emptyList()
            IslandShade.close()
        } else if (IslandShade.quick) {
            val rows = panelAlerts().filter { panelVisible(it) && !isHeld(it) }
            val ordered = if (hub()) notificationDisplayRows(hubEntries(rows).map { it.alerts }, rows) else rows.sortedByDescending { it.timestamp }
            quickSlots = notificationSlots(ordered, ::grouping) { (panelOptions ?: optionsFor)(it).panel }
        } else {
            IslandShade.groups = shadeGroups()
        }
    }

    override fun onStart() {
        screenUnlocked = unlocked()
        IslandShade.host = shadeHost
        IslandShade.openPanel = open@{ action, origin, fromEdge ->
            if (replying || !panelAvailable()) return@open
            when (action) {
                PanelAction.QUICK, PanelAction.ESSENTIALS ->
                    IslandShade.open(origin, fromEdge, quick = action == PanelAction.QUICK)
                PanelAction.SYSTEM -> context.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                else -> Unit
            }
        }
        if (!registered) {
            NotificationListener.addNotificationAlertListener(listener)
            registered = true
        }
    }

    override fun onStop() {
        IslandShade.close()
        held.clear()
        ShadeSummaries.clear()
        IslandShade.host = null
        IslandShade.openPanel = null
        if (registered) {
            NotificationListener.removeNotificationAlertListener(listener)
            registered = false
        }
        deferred.clear()
        checkingDeferred = false
        clearAll()
        touchPaused = false
        replying = false
        countdown.resume(SystemClock.uptimeMillis())
        wasHere = false
    }

    override fun refresh() {
        if (ctx == null) return
        screenUnlocked = unlocked()
        if (!settings.isIslandShowNotificationsEnabled()) {
            deferred.clear()
            clearAll()
            return
        }
        deferred.discardUnless { passesFilters(it) }
        if (reading && !settings.isIslandNotifKeepReadingEnabled()) {
            endReading()
            scheduleTimeout()
        }
        val useHub = hub()
        val allowed = allowedPackages()
        alerts.filter { (!useHub && (it.hubOnly || it.ongoing)) || !passesFilters(it, useHub, allowed, includeSilent = useHub) }
            .forEach { removeQuietly(it.key) }
        if (alerts.isEmpty()) clearAll() else render()
        if (useHub) syncNotifications() else invalidateSnapshot()
        schedulePanelRefresh()
    }

    private fun hub() = settings.isIslandNotifHubEnabled() && settings.isIslandShowNotificationsEnabled()

    private fun maxQueue() = if (hub()) HUB_MAX_QUEUE else MAX_QUEUE

    private var hubSyncGeneration = 0
    private var snapshotPending = false

    private fun invalidateSnapshot() {
        hubSyncGeneration++
        snapshotPending = false
    }

    private fun syncNotifications() {
        invalidateSnapshot()
        val generation = hubSyncGeneration
        val session = ctx ?: return
        val listener = NotificationListener.instance ?: return
        if (!settings.isIslandShowNotificationsEnabled()) return
        snapshotPending = true
        if (hub()) {
            listener.hubAlertsAsync { live ->
                if (generation != hubSyncGeneration || ctx !== session) return@hubAlertsAsync
                snapshotPending = false
                if (hub() && live != null) applyHub(live)
            }
        } else {
            // Recover missed removals after a reconnect without replaying old notifications.
            listener.activeAlertKeysAsync { active ->
                if (generation != hubSyncGeneration || ctx !== session) return@activeAlertKeysAsync
                snapshotPending = false
                if (!hub()) alerts.missingAndroidKeys(active).forEach(::onRemoved)
            }
        }
    }

    private fun applyHub(allLive: List<ActiveNotificationAlert>) {
        val allowed = allowedPackages()
        val filtered = allLive.filter { passesFilters(it, true, allowed, includeSilent = true) }
        val live = filtered.distinctBy { conversationGrouping.threadIdentity(it) ?: "key:${it.key}" }
        val liveKeys = live.mapTo(HashSet()) { it.key }
        val eligibleKeys = filtered.mapTo(HashSet()) { it.key }
        val liveConversations = live.mapNotNullTo(HashSet(), conversationGrouping::threadIdentity)
        val stale = alerts.filter { stored ->
            !stored.key.startsWith("simulated_") && stored.key !in liveKeys &&
                !(stored.key in eligibleKeys && conversationGrouping.threadIdentity(stored) in liveConversations) &&
                !live.any { conversationGrouping.combines(it, stored) && it.isConversationEditOf(stored) && !it.isOlderPostThan(stored) }
        }
        stale.forEach { removeQuietly(it.key) }
        live.forEach { alert ->
            val index = findExistingAlert(alert)
            if (index >= 0) {
                val previous = alerts[index]
                // Leave fresh updates to the live event so it can also restart the timer.
                if (previous.hubOnly || alert.isConversationEditOf(previous) ||
                    (previous.key == alert.key && !alert.hasNewPopupContentAfter(previous))) {
                    replaceQuietly(index, quietUpdate(alert, previous))
                }
            } else {
                insertSilently(alert)
            }
        }
        if (alerts.isEmpty()) clearAll() else render()
    }

    private fun replaceQuietly(index: Int, updated: ActiveNotificationAlert) {
        val previous = alerts[index]
        alerts[index] = updated
        seen.transferSeenKey(previous.key, updated.key)
        if (pinnedKey == previous.key) pinnedKey = updated.key
    }

    private fun removeQuietly(key: String) {
        val index = alerts.indexOfFirst { it.key == key }
        if (index < 0) return
        val readingRemoved = reading && index == currentIndex
        if (readingRemoved) {
            endReading()
            manualPick = false
            ctx?.request?.invoke(PluginRequest.Collapse(ITEM_KEY))
        }
        currentIndex = alerts.removeKeepingCurrent(index, currentIndex)
        seen.remove(key)
        if (pinnedKey == key) pinnedKey = null
        if (readingRemoved && alerts.isNotEmpty()) scheduleTimeout()
    }

    private fun trimQueue(limit: Int, preserveNewest: Boolean = false) {
        while (alerts.size > limit) {
            val index = alerts.evictionIndex(currentIndex, preserveNewest)
            removeQuietly(alerts[index].key)
        }
    }

    private fun insertSilently(alert: ActiveNotificationAlert) {
        val at = alerts.indexOfFirst { it.timestamp < alert.timestamp }.let { if (it < 0) alerts.size else it }
        alerts.add(at, alert)
        if (at <= currentIndex && alerts.size > 1) currentIndex++
        seen.add(alert.key)
        trimQueue(maxQueue())
    }

    private fun addSilently(alert: ActiveNotificationAlert) {
        if (!passesFilters(alert, forHub = true, includeSilent = true)) {
            removeQuietly(alert.key)
            render()
            return
        }
        val index = findExistingAlert(alert)
        if (index >= 0) {
            val previous = alerts[index]
            if (previous.key == alert.key || previous.hubOnly) replaceQuietly(index, quietUpdate(alert, previous))
        } else {
            insertSilently(alert)
        }
        render()
    }

    private fun findExistingAlert(alert: ActiveNotificationAlert): Int =
        alerts.indexOfFirst { it.key == alert.key }.takeIf { it >= 0 }
            ?: alerts.indexOfFirst { conversationGrouping.combines(alert, it) }

    private fun grouping(alert: ActiveNotificationAlert) = (panelGrouping ?: groupingFor)(alert)

    private fun keepsConversationHistory(alert: ActiveNotificationAlert): Boolean =
        grouping(alert).keepsConversationHistory(settings.isIslandNotifConversationsEnabled())

    private fun quietUpdate(alert: ActiveNotificationAlert, previous: ActiveNotificationAlert) =
        alert.quietReplacement(previous, conversationGrouping.combines(alert, previous))

    override fun onSuppressionChanged(suppressed: Boolean) {
        val c = ctx ?: return
        if (suppressed) {
            if (!panelAvailable()) IslandShade.close()
            if (catchingUp) {
                c.mainHandler.removeCallbacks(catchUpRunnable)
                catchUpPaused = true
            }
        } else {
            if (catchUpPaused) {
                catchUpPaused = false
                if (alerts.isNotEmpty() && catchingUp && !settings.isIslandCatchUpInfinite()) {
                    c.mainHandler.postDelayed(catchUpRunnable, settings.getIslandCatchUpTimeoutMs())
                }
            }
            if (pendingPopUp) c.mainHandler.post { if (ctx === c) resumePendingPopup() }
            resumeDeferred()
        }
    }

    override fun onUserInteraction(focusedKey: String?) {
        if (alerts.isEmpty() || pendingPopUp || countdown.held) return
        if (focusedKey == ITEM_KEY) autoExpanded = false
        ctx?.mainHandler?.removeCallbacks(catchUpRunnable)
        scheduleTimeout()
    }

    override fun onScreenStateChanged() {
        screenUnlocked = unlocked()
        if (!screenUnlocked) browsedGroup = null
        if (hub()) {
            // Apply lock-screen redaction before waiting for Android.
            render()
            syncNotifications()
            resumeDeferred()
            return
        }
        if (!IslandShade.isOpen && ctx?.isContentSuppressed?.invoke() == true) clearAll() else {
            render()
            resumeDeferred()
        }
    }

    private fun allowedPackages(): Set<String>? =
        if (settings.isIslandNotifFilterAppsEnabled()) {
            settings.loadIslandNotifFilterApps().filter { it.isEnabled }.mapTo(HashSet()) { it.packageName }
        } else null

    private fun passesFilters(
        alert: ActiveNotificationAlert,
        forHub: Boolean = false,
        allowed: Set<String>? = allowedPackages(),
        includeSilent: Boolean = false,
    ): Boolean {
        if (!includeSilent && alert.isSilent && settings.isIslandNotifSkipSilentEnabled() && (!forHub || (!alert.ongoing && !settings.isIslandNotifHubIncludeSilent()))) return false
        if (alert.blockedByDnd && settings.isIslandNotifFollowDndEnabled()) return false
        if (isOtp(alert) && settings.isIslandOtpBypassFilterEnabled()) return true
        return allowed == null || alert.packageName in allowed
    }

    private fun otpCodeOf(alert: ActiveNotificationAlert) = alert.otpCode?.takeIf { settings.isIslandOtpEnabled() }

    private fun isOtp(alert: ActiveNotificationAlert) = otpCodeOf(alert) != null

    private fun timeoutMs(): Long {
        val alert = currentAlert() ?: return settings.getIslandTimeoutMs()
        return popupDuration(
            settings.getIslandTimeoutMs(),
            settings.islandNotificationDurations()[alert.packageName],
            if (isOtp(alert)) settings.getIslandOtpTimeoutMs() else null,
        )
    }

    private fun maskOtp(code: String) = formatOtp(code).map { if (it == ' ') ' ' else '•' }.joinToString("")

    private var screenUnlocked = false

    private fun unlocked() = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false &&
        context.getSystemService(PowerManager::class.java)?.isInteractive == true

    private fun lockedOut(): Boolean {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val asleep = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive == false
        return when (settings.getIslandLockMode(ITEM_KEY)) {
            SettingsRepository.ISLAND_LOCK_UNLOCKED -> keyguard?.isKeyguardLocked == true || asleep
            SettingsRepository.ISLAND_LOCK_UNLOCKED_KEYGUARD -> keyguard?.isDeviceLocked == true || asleep
            else -> false
        }
    }

    private fun concealed(): Boolean =
        settings.getBoolean(SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_LOCKED, false) &&
            (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true

    private fun onPosted(incoming: ActiveNotificationAlert) {
        var alert = incoming
        val c = ctx ?: return
        if (!settings.isIslandShowNotificationsEnabled()) return
        val existing = findExistingAlert(alert)
        val visible = alerts.getOrNull(existing)
        val pending = deferred.find(alert)
        val latest = pending ?: visible
        if (latest != null && alert.isOlderPostThan(latest)) return
        if (alert.editOnly || latest != null && alert.isConversationEditOf(latest)) {
            val eligible = passesFilters(alert, hub(), includeSilent = hub())
            if (visible?.key == alert.key && !eligible) {
                onRemoved(alert.key)
                return
            }
            deferred.updateEdit(alert) { quietUpdate(alert, it) }
            resumeDeferred()
            if (visible != null && alert.isSameConversation(visible) && eligible) {
                replaceQuietly(existing, quietUpdate(alert, visible))
                render()
            }
            return
        }
        if (alert.hubOnly) {
            if (hub()) addSilently(alert)
            return
        }
        val eligible = passesFilters(alert)
        val previewsAllowed = eligible && !c.isContentSuppressed() && !lockedOut()
        if (!previewsAllowed || !isVisible(alert)) {
            if (previewsAllowed && deferFor(alert)) {
                val previous = deferred.find(alert) ?: alerts.getOrNull(findExistingAlert(alert))
                if (previous == null || alert.shouldReopenAfter(previous, !deferred.contains(previous) && previous.key in seen, !settings.isIslandNotifSkipShownEnabled())) {
                    val updated = if (previous != null && conversationGrouping.combines(alert, previous)) alert.withConversationHistory(previous, append = true) else alert
                    deferred.put(updated)
                } else if (deferred.contains(previous) && previous.key == alert.key) {
                    deferred.put(quietUpdate(alert, previous), moveToEnd = false)
                }
                // Do not turn a waiting live notification into a seen hub entry.
                if (hub() && alerts.none { conversationGrouping.sameEntry(alert, it) }) {
                    addSilently(alert.copy(hubOnly = true))
                }
            } else {
                deferred.remove(alert.key)
                if (hub()) addSilently(alert.copy(hubOnly = true))
                else if (IslandShade.isOpen && eligible && panelVisible(alert)) {
                    // A manual panel is allowed to update without a new Island popup.
                    addSilently(alert)
                } else if (visible?.key == alert.key) {
                    // A hidden replacement invalidates the previously visible text and actions.
                    onRemoved(alert.key)
                }
            }
            return
        }
        deferred.removeMatching(alert)
        val previous = visible
        // A hub snapshot may already contain the new text before its live alert arrives.
        val shouldReopen = previous != null &&
            alert.shouldReopenAfter(
                previous,
                wasShown = previous.key in seen,
                allowRepeat = !settings.isIslandNotifSkipShownEnabled(),
            )
        if (copiedKey == alert.key && copiedAlert?.matchesCopiedOtp(alert.sourcePostTime ?: -1L, alert.otpCode) != true) {
            c.mainHandler.removeCallbacks(copiedRunnable)
            copiedAlert = null
            postedWhileCopied = false
        }
        if (previous != null && (!shouldReopen || copiedKey == alert.key)) {
            if (previous.key == alert.key) {
                replaceQuietly(existing, quietUpdate(alert, previous))
                render()
            }
            return
        }
        if (previous != null) {
            if (conversationGrouping.combines(alert, previous)) alert = alert.withConversationHistory(previous, append = true)
            val wasCurrent = existing == currentIndex
            val keepQueuePosition = !previous.hubOnly
            if ((showingHere() || pendingPopUp) && (wasCurrent || keepQueuePosition)) {
                alerts[existing] = alert
                seen.remove(previous.key)
                if (pinnedKey == previous.key) pinnedKey = alert.key
                if (wasCurrent && !pendingPopUp) {
                    markSeen()
                    scheduleTimeout()
                }
                render()
                if (wasCurrent && showingHere() && !reading) {
                    when (c.currentStage()) {
                        IslandStage.Line -> popUp()
                        IslandStage.Expanded -> c.request(PluginRequest.Expand(ITEM_KEY))
                        else -> Unit
                    }
                }
                return
            }
            removeQuietly(previous.key)
        }
        if (copiedKey != null) {
            alerts.addLast(alert)
            trimQueue(maxQueue(), preserveNewest = true)
            postedWhileCopied = true
            return
        }
        c.mainHandler.removeCallbacks(catchUpRunnable)
        catchingUp = false
        if (IslandShade.isOpen || (queueEnabled() || replying || reading) && alerts.isNotEmpty() && showingHere()) {
            alerts.addLast(alert)
            trimQueue(maxQueue(), preserveNewest = true)
            render()
            return
        }
        val waiting = pendingPopUp && queueEnabled()
        if (!waiting) pendingPopUp = false
        if (waiting) alerts.addLast(alert) else alerts.addFirst(alert)
        if (!waiting) currentIndex = 0
        manualPick = false
        if (!queueEnabled() && hub() && !waiting) archiveOtherAlerts()
        trimQueue(notificationQueueLimit(hub(), queueEnabled(), MAX_QUEUE, HUB_MAX_QUEUE), preserveNewest = waiting)
        if (minimal()) {
            if (showingHere()) {
                autoExpanded = false
                c.request(PluginRequest.Collapse(ITEM_KEY))
            }
            pendingPopUp = false
            holdMinimal()
            render()
            return
        }
        if (waiting || c.isRevealing() || busyElsewhere()) {
            pendingPopUp = true
            cancelTimers()
            render()
            resumePendingPopup()
            return
        }
        scheduleTimeout()
        render()
        popUp()
    }

    private fun alwaysExpands(alert: ActiveNotificationAlert) =
        settings.loadIslandNotifExpandApps().any { it.isEnabled && it.packageName == alert.packageName }

    private fun showingHere(): Boolean {
        val c = ctx ?: return false
        val stage = c.currentStage()
        return c.focusedKey() == ITEM_KEY && (stage == IslandStage.Line || stage == IslandStage.Expanded)
    }

    private fun automaticPopup(alert: ActiveNotificationAlert): PluginRequest {
        val style = presentationFor(alert)
        if (minimal() || style == Presentation.HIDDEN) return PluginRequest.Collapse(ITEM_KEY)
        val otpNeedsExpand = isOtp(alert) && !settings.isIslandOtpTapToCopyEnabled()
        val lineAvailable = style == Presentation.LINE ||
            settings.isIslandLineStageEnabled() && !otpNeedsExpand &&
            (peekStyle() != SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_EXPANDED ||
                style == Presentation.NORMAL && peeksForLandscape()) &&
            !alwaysExpands(alert)
        return if (lineAvailable) PluginRequest.Peek(ITEM_KEY, timeoutMs(), sticky = true)
        else PluginRequest.Expand(ITEM_KEY)
    }

    internal fun replacementPopup(): PluginRequest? {
        // Explicit reading, swiping, and the notification panel keep their own behavior.
        if (IslandShade.isOpen || manualPick || reading || replying || touchPaused || copiedKey != null) return null
        val alert = currentAlert() ?: return null
        val request = if (alert.hubOnly) PluginRequest.Collapse(ITEM_KEY) else automaticPopup(alert)
        if (request !is PluginRequest.Expand) autoExpanded = false
        return request
    }

    private fun popUp() {
        val c = ctx ?: return
        if (lockedOut() || c.isContentSuppressed()) return
        val requested = currentAlert() ?: return
        val request = automaticPopup(requested)
        if (request is PluginRequest.Collapse) return
        autoExpanded = request is PluginRequest.Expand
        c.request(request)
        // Requests run on the next main-loop turn. Rotation can suppress the window in between.
        c.mainHandler.post {
            if (ctx !== c || currentAlert()?.key != requested.key) return@post
            if (showingHere()) {
                markSeen()
            } else if (c.isRevealing() || c.isContentSuppressed() || busyElsewhere()) {
                autoExpanded = false
                pendingPopUp = true
                cancelTimeout()
            }
        }
    }

    private fun onRemoved(key: String) {
        arrivals.remove(key)
        deferred.remove(key)
        manualPanel.remove(key)
        val index = alerts.indexOfFirst { it.key == key }
        if (index < 0) {
            updateSummaries()
            syncShade()
            return
        }
        val wasCurrent = index == currentIndex && !alerts[index].hubOnly
        removeQuietly(key)
        if (alerts.isEmpty()) {
            clearAll()
            return
        }
        if (wasCurrent && copiedKey == null) {
            val next = alerts.nextUnseenIndex(currentIndex, seen, ::isVisible)
            if (next != null) {
                currentIndex = next
                if (!pendingPopUp && showingHere()) {
                    markSeen()
                    scheduleTimeout()
                }
            } else {
                pendingPopUp = false
                if (!manualPick && showingHere()) ctx?.request?.invoke(PluginRequest.Collapse(ITEM_KEY))
            }
        }
        render()
    }

    private fun onTimeout() {
        val c = ctx ?: return
        if (pendingPopUp || reading) return
        if (settings.isIslandTimeoutAfterMarqueeEnabled() && c.currentStage() == IslandStage.Line) {
            val remaining = MarqueeProgress.remainingMs()
            if (remaining > 0L) {
                scheduleTimeout(remaining + MARQUEE_SETTLE_MS)
                return
            }
        }
        if (showingHere() && alerts.size > 1 && !manualPick && advanceToUnseen()) {
            markSeen()
            scheduleTimeout()
            render()
            if (minimal()) {
                autoExpanded = false
                c.request(PluginRequest.Collapse(ITEM_KEY))
                holdMinimal()
            } else {
                popUp()
            }
            return
        }
        if (manualPick) {
            if (c.focusedKey() == ITEM_KEY) c.request(PluginRequest.Collapse(ITEM_KEY))
            endSession()
            return
        }
        if (c.focusedKey() == ITEM_KEY && c.currentStage() == IslandStage.Line) {
            c.request(PluginRequest.Collapse(ITEM_KEY))
        } else if (c.focusedKey() == ITEM_KEY && c.currentStage() == IslandStage.Expanded) {
            if (autoExpanded) {
                autoExpanded = false
                c.request(PluginRequest.Collapse(ITEM_KEY))
            }
            scheduleTimeout()
            return
        }
        if (settings.isIslandCatchUpEnabled() && alerts.isNotEmpty() && currentAlert()?.hubOnly == false) {
            if (!settings.isIslandCatchUpInfinite()) c.mainHandler.postDelayed(catchUpRunnable, settings.getIslandCatchUpTimeoutMs())
            pinLatest()
            catchingUp = true
            render()
            return
        }
        endSession()
    }

    private fun holdMinimal() {
        val c = ctx ?: return
        if (!settings.isIslandCatchUpEnabled()) {
            scheduleTimeout()
            return
        }
        cancelTimers()
        pinLatest()
        catchingUp = true
        if (!settings.isIslandCatchUpInfinite()) c.mainHandler.postDelayed(catchUpRunnable, settings.getIslandCatchUpTimeoutMs())
    }

    private val unpinRunnable = Runnable {
        pinnedKey = null
        render()
    }

    // The newest notification that just dropped into the catch-up bubble leads for the catch-up timeout
    private fun pinLatest() {
        val c = ctx ?: return
        if (!hub() || settings.getIslandNotifHubOrder() != SettingsRepository.ISLAND_NOTIF_HUB_ORDER_DYNAMIC) return
        c.mainHandler.removeCallbacks(unpinRunnable)
        pinnedKey = currentAlert()?.takeIf { !it.hubOnly }?.key
        if (pinnedKey == null) return
        val stay = settings.getIslandCatchUpStoredMs()
        if (stay > 0L) c.mainHandler.postDelayed(unpinRunnable, stay)
    }

    private fun bubbleCells(count: Int): Int {
        if (!hub()) return 1
        val cap = settings.getIslandNotifHubIcons().let { if (it == 0) AUTO_CELL_ICONS else it }
        val shown = count.coerceIn(1, cap)
        val overflow = if (count > cap && settings.getIslandNotifHubOverflow() != QueueOverflow.None) 0.3f else 0f
        return ceil(1f + 0.55f * (shown - 1) + overflow).toInt()
    }

    private fun priorityRank(alert: ActiveNotificationAlert) = when {
        alert.ongoing -> 0
        alert.isConversation -> 1
        alert.isSilent -> 3
        else -> 2
    }

    private class HubEntry(val key: String, val alerts: List<ActiveNotificationAlert>, val grouped: Boolean) {
        val lead = alerts.first()
        val timestamp = alerts.maxOf { it.timestamp }
    }

    private fun entryRank(entry: HubEntry) = if (entry.grouped) {
        if (entry.alerts.all { it.isSilent }) 3 else 2
    } else {
        priorityRank(entry.lead)
    }

    private fun groupsInAppBucket(alert: ActiveNotificationAlert): Boolean =
        !alert.ongoing && when (grouping(alert)) {
            NotificationGrouping.DEFAULT -> settings.isIslandNotifHubGroupByApps() &&
                !(alert.isConversation && settings.isIslandNotifHubPreferChatPictures())
            NotificationGrouping.GROUP -> true
            NotificationGrouping.SEPARATE -> false
        }

    // Collapsing icons into one app entry keeps the distinct notifications in its list.
    private fun hubEntries(visible: List<ActiveNotificationAlert>): List<HubEntry> {
        val shown = visible
            .filter { !it.isSilent || it.ongoing || !settings.isIslandNotifSkipSilentEnabled() || settings.isIslandNotifHubIncludeSilent() }
            .sortedByDescending { it.timestamp }
        val (toGroup, separate) = shown.partition(::groupsInAppBucket)
        val entries = separate.map { HubEntry(it.key, listOf(it), grouped = false) } +
            toGroup.groupBy { it.packageName }
                .map { (pkg, members) -> if (members.size == 1) HubEntry(members.first().key, members, grouped = false)
                    else HubEntry("group:$pkg", members, grouped = true) }
        val mode = settings.getIslandNotifHubOrder()
        val recent = entries.sortedByDescending { it.timestamp }
        if (mode == SettingsRepository.ISLAND_NOTIF_HUB_ORDER_RECENT) return recent
        val byPriority = recent.sortedBy(::entryRank)
        val pinned = pinnedKey
            ?.takeIf { mode == SettingsRepository.ISLAND_NOTIF_HUB_ORDER_DYNAMIC }
            ?.let { key -> byPriority.firstOrNull { entry -> entry.alerts.any { it.key == key } } }
        return if (pinned != null) listOf(pinned) + byPriority.filter { it !== pinned } else byPriority
    }

    private fun hubIdentity(entry: HubEntry): String {
        val lead = entry.lead
        if (groupsInAppBucket(lead)) {
            // An app with one notification and the same app with several are the same visual group.
            return "app:" + lead.packageName
        }
        return conversationGrouping.threadIdentity(lead) ?: "entry:" + entry.key
    }

    private fun panelAvailable() = manualPanelAvailable() && unlocked()

    private fun currentEntry(key: String): ActiveNotificationAlert? {
        if (!IslandShade.isOpen || !panelAvailable()) return null
        return panelAlerts().firstOrNull { it.key == key && panelVisible(it) && !isHeld(it) }
    }

    private fun requestManualExpansion() {
        val c = ctx ?: return
        // The coordinator posts expansion to the main queue. Freeze the last visible order
        // before publishing the new selection, including any queued updates before expansion.
        openingManually = true
        render()
        c.request(PluginRequest.Expand(ITEM_KEY, manual = true))
        c.mainHandler.post {
            if (ctx === c) openingManually = false
        }
    }

    private fun clearPanelRows(requested: List<ActiveNotificationAlert>, current: List<ActiveNotificationAlert>) {
        // Wait for Android removal callbacks so rejected dismissals stay visible.
        dismissPanelKeys(requested.panelClearKeys(current))
    }

    @Composable
    internal fun QuickPanel(scope: IslandExpandedScope) {
        // Preserve the exiting frame, not notification state. The window stops accepting input on close.
        val open = IslandShade.isOpen
        val live = quickSlots
        var lastFrame by remember { mutableStateOf(live) }
        if (open) SideEffect { lastFrame = live }
        NotificationPanel(scope, if (open) live else lastFrame, { requested ->
            if (IslandShade.isOpen && IslandShade.quick && panelAvailable()) {
                val displayed = quickSlots.flatMap { it.members }.mapTo(hashSetOf()) { it.key }
                clearPanelRows(requested, panelAlerts().filter { it.key in displayed && panelVisible(it) })
            }
        }, ::shadeEntry, { alert ->
            if (IslandShade.quick && currentEntry(alert.key) === alert) shadeHost.open(alert.key)
        }) { slot ->
            AlertIcon(slot.lead, stackBitmap(slot.lead), 26.dp, circle = true, members = slot.members, panel = true)
        }
    }

    private fun hubIconFor(entry: HubEntry, panelGesture: (() -> Unit)?): StackIcon {
        if (!entry.grouped) return stackIconFor(entry.lead, current = false, panelGesture)
        val icon = entry.lead.appIcon ?: entry.lead.icon
        return StackIcon(entry.key, onSelect = { select(entry.lead.key, GroupSource.Hub) }, animateVisibility = false, onLongPress = panelGesture, animateRemoval = true) { size ->
            AlertIcon(entry.lead, icon, size, circle = true, members = entry.alerts)
        }
    }

    private fun carouselIcon(
        slot: NotificationSlot, selected: ActiveNotificationAlert, panelGesture: (() -> Unit)?,
    ): StackIcon {
        if (!slot.grouped) return stackIconFor(slot.lead, slot.lead === selected, panelGesture)
        val current = selected in slot.members
        val face = if (current) selected else slot.lead
        return StackIcon(
            slot.key, current = current, groupSize = slot.members.size,
            onSelect = { select(slot.nextKey(currentAlert()?.key.takeIf { showingHere() })) },
            onGroupTap = {
                val currentKey = currentAlert()?.key?.takeIf { key -> slot.members.any { it.key == key } }
                select(currentKey ?: slot.lead.key, GroupSource.Carousel)
            },
            animateVisibility = false, onLongPress = panelGesture, animateRemoval = true,
        ) { size ->
            AlertIcon(face, face.appIcon ?: face.icon, size, circle = true, members = slot.members)
        }
    }

    private fun scheduleTimeout(duration: Long = timeoutMs()) {
        if (reading || IslandShade.isOpen) {
            cancelTimeout()
            return
        }
        val handler = ctx?.mainHandler ?: return
        handler.removeCallbacks(timeoutRunnable)
        countdown.start(SystemClock.uptimeMillis(), duration)?.let { handler.postDelayed(timeoutRunnable, it) }
    }

    private fun cancelTimeout() {
        countdown.cancel()
        ctx?.mainHandler?.removeCallbacks(timeoutRunnable)
    }

    private fun cancelTimers() {
        cancelTimeout()
        ctx?.mainHandler?.removeCallbacks(catchUpRunnable)
        ctx?.mainHandler?.removeCallbacks(copiedRunnable)
    }

    private fun endSession() {
        endReading()
        if (!hub()) {
            clearAll()
            return
        }
        cancelTimers()
        ctx?.mainHandler?.removeCallbacks(unpinRunnable)
        pinnedKey = null
        catchingUp = false
        catchUpPaused = false
        manualPick = false
        pendingPopUp = false
        for (i in alerts.indices) if (!alerts[i].hubOnly) alerts[i] = alerts[i].copy(hubOnly = true)
        render()
    }

    private fun clearAll() {
        endReading()
        browsedGroup = null
        openingManually = false
        invalidateSnapshot()
        ctx?.mainHandler?.removeCallbacks(unpinRunnable)
        pinnedKey = null
        catchingUp = false
        catchUpPaused = false
        copiedAlert = null
        postedWhileCopied = false
        autoExpanded = false
        cancelTimers()
        strip.clear()
        hubStrip.clear()
        renderedView = null
        renderedGrouping = emptyList()
        renderedOptions = emptyList()
        arrivals.clear()
        alerts.clear()
        seen.clear()
        currentIndex = 0
        manualPick = false
        pendingPopUp = false
        render()
    }

    private fun advanceQueue() {
        catchingUp = false
        advanceCurrent()
        scheduleTimeout()
        render()
    }

    private fun advanceDisplayed(key: String) {
        browsedGroup = null
        val index = alerts.indexOfFirst { it.key == key }
        if (index < 0 || !isVisible(alerts[index])) return
        catchingUp = false
        currentIndex = index
        markSeen()
        scheduleTimeout()
        render()
    }

    private fun popCurrent(reExpand: Boolean) {
        val simulated = currentAlert()?.takeIf { it.key.startsWith("simulated_") }
        if (simulated != null) {
            catchingUp = false
            onRemoved(simulated.key)
            if (reExpand && alerts.isNotEmpty()) ctx?.request?.invoke(PluginRequest.Expand(ITEM_KEY))
            return
        }
        advanceQueue()
        if (reExpand) ctx?.request?.invoke(PluginRequest.Expand(ITEM_KEY))
    }

    private fun updateSummaries() {
        if (concealed() || lockedOut()) {
            ShadeSummaries.clear()
            return
        }
        val grouped = (if (IslandShade.isOpen) panelAlerts() else alerts).filter {
            matchesPanelRules(it) && !isHeld(it) && !it.ongoing && !it.isConversation && !it.isSilent &&
                grouping(it) != NotificationGrouping.SEPARATE && otpCodeOf(it) == null
        }
            .groupBy { it.packageName }
            .filterValues { it.size >= SHADE_COLLAPSE_COUNT }
        val ai = settings.isIslandNotifSummariesEnabled()
        grouped.forEach { (pkg, members) ->
            val lines = members.sortedByDescending { it.timestamp }.map { senderAndMessage(context, it) }
            ShadeSummaries.update(context, "${ShadeSection.Normal}:$pkg", pkg, appNameFor(context, members.first()), lines, ai)
        }
        ShadeSummaries.retain(grouped.keys.mapTo(HashSet()) { "${ShadeSection.Normal}:$it" })
    }

    private fun render() {
        updateSummaries()
        syncShade()
        if (IslandShade.isOpen && hideListed) {
            renderUnlisted()
            return
        }
        val view = NotificationView.project(alerts, currentIndex, ::includeInStrip, presentationFor)
        renderedView = view
        renderedGrouping = view.visible.map(groupingFor)
        renderedOptions = view.visible.map(optionsFor)
        val visible = view.visible
        val stable = showingHere() || touchPaused || openingManually
        val useHub = hub()
        val entries = if (useHub) {
            strip.clear()
            hubStrip.update(hubEntries(visible), stable, ::hubIdentity)
        } else {
            hubStrip.clear()
            emptyList()
        }
        // Display order is shared; automatic popup delivery retains its own queue.
        val row = if (useHub) notificationDisplayRows(entries.map { it.alerts }, visible)
            else strip.update(visible.asReversed(), stable)
        val panelGesture: (() -> Unit)? = if (row.isNotEmpty() && panelAvailable()) {
            { IslandShade.dispatch(IslandShade.gestures.hold, 0f) }
        } else null
        if (lockedOut()) {
            if (reading) {
                endReading()
                manualPick = false
                cancelTimers()
            }
            publishAlert(null)
            return
        }
        if (copiedKey != null && visible.any { it.key == copiedKey }) {
            publishAlert(copiedItem())
            return
        }
        val alert = view.selected
        if (reading && (alert == null || alert.key != readingSession?.key || isOtp(alert) || !panelAvailable())) {
            endReading()
            scheduleTimeout()
        }
        if (alert == null) {
            publishAlert(null)
            return
        }
        currentIndex = alerts.indexOf(alert)
        val carousel = notificationSlots(row, groupingFor) { optionsFor(it).carousel }
        val browsable = carousel.flatMap { it.members }
        val next = if (queueEnabled()) browsable.nextDisplayedNotification(alert.key) else null
        val waitingKeys = waitingInOrder(alert, visible).filter { !it.hubOnly && it.key !in seen }.mapTo(hashSetOf()) { it.key }
        val queued = if (useHub) {
            entries.filter { entry -> entry.alerts.none { it === alert } }.map { hubIconFor(it, panelGesture) }
        } else {
            row.filter { it.key in waitingKeys }.map { stackIconFor(it, current = false) }
        }
        val minimal = minimal()
        val secondaryEnabled = settings.isIslandSecondaryBubbleEnabled()
        val bubbleOnly = view.style.useNotificationBubble(secondaryEnabled)
        // Archived hub entries still own icons even though they never trigger a popup.
        val waiting = if (!minimal || bubbleOnly) emptyList() else queued
        val inlineQueue = waiting.isNotEmpty() && (!secondaryEnabled || view.style == Presentation.COMPACT_INLINE)
        val bubble = when {
            minimal && waiting.isNotEmpty() && !inlineQueue -> SideBubble(
                priority = SideBubblePriority.NOTIFICATION,
                icons = waiting,
                onOpen = { waiting.first().onSelect?.invoke() },
                onDismiss = if (hub()) null else ({ clearWaiting() }),
            )
            minimal && !bubbleOnly -> null
            hub() && entries.isEmpty() -> null
            bubbleOnly || settings.isIslandCatchUpEnabled() -> SideBubble(
                priority = SideBubblePriority.NOTIFICATION,
                icons = if (hub()) {
                    entries.map { hubIconFor(it, panelGesture) }
                } else {
                    row.map { stackIconFor(it, current = false) }
                },
                onOpen = {
                    if (useHub) {
                        val first = entries.first()
                        select(first.lead.key, GroupSource.Hub.takeIf { first.grouped })
                    } else select(row.first().key)
                },
                onDismiss = if (hub()) null else ({ clearAll() }),
                maxIcons = if (hub()) settings.getIslandNotifHubIcons() else null,
                overflow = if (hub()) settings.getIslandNotifHubOverflow() else QueueOverflow.Number,
                cells = bubbleCells(entries.size),
            )
            else -> null
        }
        val showCurrentOnIsland = bubble == null || (minimal && !bubbleOnly)
        fun displayedGroupsOf(notification: ActiveNotificationAlert) = DisplayedGroups(
            hub = entries.firstOrNull { it.grouped && notification in it.alerts }?.alerts,
            carousel = carousel.firstOrNull { it.grouped && notification in it.members }?.members,
        )
        val current = itemFor(alert, displayedGroupsOf(alert))
        publishAlert(
            current.withStack(
                onClearAll = { dismissEverything(browsable) },
                onSnoozeAll = if (snoozeAvailable()) ({ minutes: Int -> snoozeCurrent(minutes) }) else null,
                sideBubble = bubble,
                compactVisible = showCurrentOnIsland,
                leadingCell = if (inlineQueue) queueCell(waiting) else null,
                queue = next?.let {
                    QueueInfo(
                        next = itemFor(it, displayedGroupsOf(it)).withStack(
                            null, carousel.map { slot -> carouselIcon(slot, it, panelGesture) },
                        ),
                        onAdvance = { advanceDisplayed(it.key) },
                    )
                },
                stack = carousel.map { carouselIcon(it, alert, panelGesture) },
                queued = queued,
            ),
            alert,
        )
    }

    private fun archiveOtherAlerts() {
        for (index in alerts.indices) {
            if (index == currentIndex) continue
            val alert = alerts[index]
            if (!alert.hubOnly) alerts[index] = alert.copy(hubOnly = true)
            seen.add(alert.key)
        }
    }

    private fun queueEnabled() = settings.isIslandNotifQueueEnabled()

    private fun queueCell(icons: List<StackIcon>): CompactCell = CompactCell("notif.queue") {
        IslandStackOverlap(icons, 22.dp)
    }

    private fun dismissEverything(requested: List<ActiveNotificationAlert>) {
        dismissPanelKeys(requested.panelClearKeys(alerts.filter(::isVisible)))
        ctx?.request?.invoke(PluginRequest.Collapse(ITEM_KEY))
    }

    private fun dismissPanelKeys(keys: Collection<String>) {
        val (simulated, native) = keys.partition { it.startsWith("simulated_") }
        simulated.forEach(::onRemoved)
        NotificationListener.dismissNotifications(native)
    }

    private fun dismissAlert(alert: ActiveNotificationAlert, fromShade: Boolean = false) {
        val visible = if (fromShade) panelAlerts().filter(::panelVisible) else alerts.filter(::isVisible)
        if (listOf(alert).panelClearKeys(visible).isEmpty()) return
        if (alert.key.startsWith("simulated_")) onRemoved(alert.key) else NotificationListener.dismissNotification(alert.key)
    }

    private fun snoozeAvailable(): Boolean =
        NotificationListener.instance != null &&
            runCatching { android.provider.Settings.Secure.getInt(context.contentResolver, "show_notification_snooze", 0) == 1 }.getOrDefault(false)

    private fun snoozeCurrent(minutes: Int) {
        val key = currentAlert()?.key ?: return
        val listener = NotificationListener.instance ?: return
        if (runCatching { listener.snoozeNotification(key, minutes * 60_000L) }.isFailure) return
        // Android's removal callback confirms the snooze.
    }

    private fun clearWaiting() {
        val current = currentAlert() ?: return
        alerts.filter { it !== current && isVisible(it) }.forEach { removeQuietly(it.key) }
        render()
    }

    private fun peekStyle(): String = when (presentation()) {
        Presentation.COMPACT, Presentation.COMPACT_INLINE -> SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_MINIMAL
        Presentation.EXPANDED -> SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_EXPANDED
        Presentation.LINE -> SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_FULL
        else -> if (settings.isIslandLineStageEnabled()) {
            settings.getIslandNotifPeekStyle()
        } else {
            SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_FULL
        }
    }

    private fun peeksForLandscape(): Boolean =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            settings.getBoolean(SettingsRepository.KEY_ISLAND_NOTIF_PEEK_ON_LANDSCAPE, false)

    private fun condensedLine() = peekStyle() == SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_COMPACT

    private fun minimal() = peekStyle() == SettingsRepository.ISLAND_NOTIF_PEEK_STYLE_MINIMAL

    private data class DisplayedGroups(
        val hub: List<ActiveNotificationAlert>?,
        val carousel: List<ActiveNotificationAlert>?,
    )

    @Composable
    private fun GroupBrowser(
        scope: IslandExpandedScope,
        groups: DisplayedGroups?,
        detail: @Composable () -> Unit,
    ) {
        val browsing = browsedGroup
        val members = when (browsing?.source) {
            GroupSource.Hub -> groups?.hub
            GroupSource.Carousel -> groups?.carousel
            null -> null
        }
        if (members == null || members.first().packageName != browsing?.packageName || !screenUnlocked) {
            detail()
            return
        }
        val textContext = context.islandTextContext()
        NotificationGroupList(
            scope = scope,
            appLabel = appNameFor(context, members.first()).ifBlank { members.first().packageName },
            rows = members.map { member ->
                if (isOtp(member)) {
                    GroupNotificationRow(member.key, textContext.getString(R.string.island_otp_label), "")
                } else {
                    val (sender, message) = senderAndMessage(context, member)
                    GroupNotificationRow(member.key, sender, message)
                }
            },
            onSelect = { key -> if (scope.current && unlocked()) select(key) },
        )
    }

    private fun itemFor(alert: ActiveNotificationAlert, groups: DisplayedGroups? = null): IslandItem {
        if (concealed()) return concealedItemFor(alert)
        val code = otpCodeOf(alert)
        if (code != null) return otpItemFor(alert, code, groups)
        val group = groups?.hub ?: groups?.carousel
        val (sender, message) = senderAndMessage(context, alert)
        val conversation = keepsConversationHistory(alert) && alert.isConversation
        val expandedMessage = alert.readableNotificationText(message, conversation)
        val showGlow = settings.isIslandShowGlowEnabled()
        val icon = alert.chatIcon ?: alert.appIcon ?: alert.icon
        val accent = alert.appColor?.let { Color(soften(it)) }
        return IslandItem(
            key = ITEM_KEY,
            priority = IslandPriority.NOTIFICATION,
            placement = CompactPlacement.Dynamic,
            compact = buildList {
                add(
                    CompactCell("notif.icon") {
                        AlertIcon(alert, icon, 22.dp, members = group)
                    },
                )
                val appIcon = alert.appIcon
                if (!minimal() && !themedBubble() && alert.chatIcon != null && appIcon != null &&
                    optionsFor(alert).iconForDisplayedCount(group?.size ?: 1) != GroupIcon.APP) {
                    add(CompactCell("notif.app", soloOnly = true) { NotificationBitmap(appIcon, 22.dp, circle = true) })
                }
            },
            line = LineContent(
                icon = { AlertIcon(alert, icon, 24.dp, members = group) },
                start = sender,
                end = message,
                condensed = condensedLine(),
            ),
            expanded = ExpandedContent { scope ->
                GroupBrowser(scope, groups) {
                    NotificationExpanded(
                        alert = alert,
                        sender = sender,
                        message = expandedMessage,
                        conversation = conversation,
                        showGlow = showGlow,
                        showTime = settings.isIslandNotifShowTimeEnabled(),
                        onAction = { runAction(alert, it) },
                        onReply = ::sendReply,
                        scope = scope,
                        groupSize = group?.size ?: 0,
                        onBrowseGroup = {
                            if (scope.current && unlocked()) {
                                select(alert.key, if (groups?.hub != null) GroupSource.Hub else GroupSource.Carousel)
                            }
                        },
                    )
                }
            },
            accent = accent,
            dismissible = alert.panelClearable,
            onDismiss = { dismissAlert(alert) },
            onOpen = {
                openAlert(alert)
            },
            sourcePackage = alert.packageName,
            contentId = alert.conversationId?.takeIf { conversation } ?: alert.key,
        )
    }

    private fun openAlert(alert: ActiveNotificationAlert, fromShade: Boolean = false) {
        val current = if (fromShade) currentEntry(alert.key) === alert else alerts.any { it === alert }
        if (!current || lockedOut() || concealed() || alert.privateOnLockScreen && !unlocked()) return
        val visible = if (fromShade) panelVisible(alert) else visibleOnIsland(alert)
        if (!visible || fromShade && !panelAvailable()) return
        if (!fromShade && !includeInStrip(alert)) return
        val openedContent = sendPendingIntent(context, alert.contentIntent)
        if (!openedContent && !tryLaunchPackage(context, alert.packageName)) return
        // Opening the app as a fallback does not prove that the conversation was opened.
        if (openedContent && alert.panelClearable && (alert.autoCancel || settings.isIslandNotifForceDismissOnOpen())) {
            dismissAlert(alert, fromShade)
        }
        if (!fromShade && currentAlert() === alert) popCurrent(reExpand = false)
    }

    private fun hidesChatPictures() = settings.getBoolean(SettingsRepository.KEY_ISLAND_NOTIF_CONCEAL_CHAT_PICTURES, false)

    private fun concealedItemFor(alert: ActiveNotificationAlert): IslandItem {
        val hideChat = hidesChatPictures()
        val icon = if (hideChat) alert.appIcon ?: alert.icon else alert.chatIcon ?: alert.appIcon ?: alert.icon
        val open = { openAlert(alert) }
        return IslandItem(
            key = ITEM_KEY,
            priority = IslandPriority.NOTIFICATION,
            placement = CompactPlacement.Dynamic,
            compact = buildList {
                add(
                    CompactCell("notif.icon") {
                        AlertIcon(alert, icon, 22.dp)
                    },
                )
                val appIcon = alert.appIcon
                if (!minimal() && !themedBubble() && !hideChat && alert.chatIcon != null && appIcon != null) {
                    add(CompactCell("notif.app", soloOnly = true) { NotificationBitmap(appIcon, 22.dp, circle = true) })
                }
            },
            line = if (isOtp(alert)) {
                LineContent(
                    icon = { AlertIcon(alert, alert.appIcon ?: alert.icon, 24.dp, fallbackRes = R.drawable.rounded_lock_24) },
                    start = "${appNameFor(context, alert)} · ${context.getString(R.string.island_otp_label)}",
                    end = alert.otpCode?.let(::maskOtp).orEmpty(),
                    endSlot = { IslandIcon(R.drawable.rounded_lock_24, size = 18.dp) },
                )
            } else {
                LineContent(
                    icon = { AlertIcon(alert, icon, 24.dp) },
                    start = appNameFor(context, alert),
                    end = "",
                    condensed = condensedLine(),
                )
            },
            accent = alert.appColor?.let { Color(soften(it)) },
            dismissible = alert.panelClearable,
            onDismiss = { dismissAlert(alert) },
            onOpen = open,
            interactions = InteractionOverrides(onTap = { open(); true }),
            sourcePackage = alert.packageName,
            contentId = alert.key,
        )
    }

    private fun otpItemFor(alert: ActiveNotificationAlert, code: String, groups: DisplayedGroups? = null): IslandItem {
        val (sender, message) = senderAndMessage(context, alert)
        val showGlow = settings.isIslandShowGlowEnabled()
        val icon = alert.appIcon ?: alert.icon
        val copy = { copyCode(alert, code) }
        val dismiss = { dismissAlert(alert) }
        return IslandItem(
            key = ITEM_KEY,
            priority = IslandPriority.NOTIFICATION,
            placement = CompactPlacement.Dynamic,
            compact = listOf(
                CompactCell("notif.icon") {
                    AlertIcon(alert, icon, 22.dp)
                },
            ),
            line = LineContent(
                icon = { AlertIcon(alert, icon, 24.dp) },
                start = sender,
                end = formatOtp(code),
                endSlot = { IslandIcon(R.drawable.rounded_content_copy_24, size = 18.dp) },
            ),
            expanded = ExpandedContent { scope ->
                GroupBrowser(scope, groups) {
                    OtpExpanded(
                        alert = alert,
                        code = code,
                        sender = sender,
                        message = message,
                        showGlow = showGlow,
                        onCopy = copy,
                        onDismiss = dismiss,
                        scope = scope,
                    )
                }
            },
            accent = alert.appColor?.let { Color(soften(it)) },
            dismissible = alert.panelClearable,
            onDismiss = dismiss,
            onOpen = {
                openAlert(alert)
            },
            interactions = if (settings.isIslandOtpTapToCopyEnabled()) {
                InteractionOverrides(onTap = { copy(); true }, onLineTap = { copy(); true })
            } else {
                InteractionOverrides.Default
            },
            sourcePackage = alert.packageName,
            contentId = alert.key,
        )
    }

    private fun copiedItem() = IslandItem(
        key = ITEM_KEY,
        priority = IslandPriority.NOTIFICATION,
        placement = CompactPlacement.Dynamic,
        compact = listOf(CompactCell("notif.copied") { IslandIcon(R.drawable.rounded_check_24, size = 20.dp) }),
        line = LineContent(
            icon = { IslandIcon(R.drawable.rounded_check_24, size = 22.dp) },
            start = context.getString(R.string.island_otp_copied),
            end = "",
        ),
        contentId = "otp.copied",
    )

    private fun copyCode(alert: ActiveNotificationAlert, code: String) {
        val c = ctx ?: return
        if (lockedOut() || concealed() || currentAlert()?.let(::otpCodeOf) != code || currentAlert()?.key != alert.key) return
        if (!OtpClipboard.copy(context, code)) return
        HapticUtil.performStrongTickHaptic(context)
        cancelTimers()
        copiedAlert = alert
        render()
        c.request(PluginRequest.Collapse(ITEM_KEY))
        c.request(PluginRequest.Peek(ITEM_KEY, COPIED_MS))
        c.mainHandler.postDelayed(copiedRunnable, COPIED_MS)
    }

    private fun finishCopy() {
        val copied = copiedAlert ?: return
        copiedAlert = null
        val index = alerts.indexOfFirst { it.key == copied.key }
        val current = alerts.getOrNull(index)
        // Quiet snapshots may recreate the same alert; a different post/code must survive.
        if (current != null && (current === copied || copied.matchesCopiedOtp(current.sourcePostTime ?: -1L, current.otpCode))) {
            if (settings.isIslandOtpDismissAfterCopyEnabled()) {
                NotificationListener.instance?.dismissCopiedOtp(copied)
            } else if (!hub()) {
                removeQuietly(copied.key)
            } else {
                alerts[index] = current.copy(hubOnly = true)
                seen.add(current.key)
            }
        }
        if (alerts.isEmpty()) {
            clearAll()
            return
        }
        if (postedWhileCopied) {
            postedWhileCopied = false
            currentIndex = alerts.lastIndex
            if (!queueEnabled() && hub()) archiveOtherAlerts()
            trimQueue(notificationQueueLimit(hub(), queueEnabled(), MAX_QUEUE, HUB_MAX_QUEUE))
            manualPick = false
            scheduleTimeout()
            render()
            popUp()
            return
        }
        scheduleTimeout()
        render()
    }

    private fun stackBitmap(alert: ActiveNotificationAlert): Bitmap? =
        if ((concealed() && hidesChatPictures()) || (hub() && !settings.isIslandNotifHubPreferChatPictures())) {
            alert.appIcon ?: alert.icon
        } else {
            alert.chatIcon ?: alert.appIcon ?: alert.icon
        }

    private fun stackIconFor(alert: ActiveNotificationAlert, current: Boolean, panelGesture: (() -> Unit)? = null): StackIcon {
        val icon = stackBitmap(alert)
        return StackIcon(alert.key, current = current, onSelect = { select(alert.key) }, animateVisibility = false, onLongPress = panelGesture, animateRemoval = true) { size ->
            AlertIcon(alert, icon, size, circle = true)
        }
    }

    private fun themedBubble() = settings.isIslandNotifThemedBubbleActive()

    @Composable
    private fun AlertIcon(
        alert: ActiveNotificationAlert,
        bitmap: Bitmap?,
        size: Dp,
        circle: Boolean = false,
        fallbackRes: Int = R.drawable.rounded_notifications_unread_24,
        members: List<ActiveNotificationAlert>? = null,
        panel: Boolean = false,
    ) {
        val options = if (panel) panelOptions ?: optionsFor else optionsFor
        val count = members?.size ?: 1
        val grouped = count > 1
        val icon = if (!concealed()) options(alert).iconForDisplayedCount(count) else GroupIcon.DEFAULT
        val arrival = if (grouped) {
            members?.mapNotNull { member ->
                arrivals[member.key]?.takeIf { options(member).pulse.matches(true) }
            }?.maxOrNull()
        } else arrivals[alert.key]?.takeIf { options(alert).pulse.matches(false) }
        ArrivalIndicator(arrival) {
            when {
                icon == GroupIcon.APP -> NotificationBitmap(alert.appIcon ?: alert.icon, size, circle, fallbackRes)
                icon == GroupIcon.NOTIFICATION -> NotificationBitmap(alert.chatIcon ?: alert.appIcon ?: alert.icon, size, circle, fallbackRes)
                themedBubble() -> NotificationGlyph(alert.themedIcon, alert.smallIcon, alert.appColor?.let { Color(soften(it)) }, size, fallbackRes = fallbackRes)
                else -> NotificationBitmap(bitmap, size, circle = circle, fallbackRes = fallbackRes)
            }
        }
    }

    private fun IslandItem.withStack(
        queue: QueueInfo?,
        stack: List<StackIcon>,
        onClearAll: (() -> Unit)? = this.onClearAll,
        onSnoozeAll: ((Int) -> Unit)? = this.onSnoozeAll,
        sideBubble: SideBubble? = null,
        compactVisible: Boolean = sideBubble == null,
        leadingCell: CompactCell? = null,
        queued: List<StackIcon>? = null,
    ) = IslandItem(
        key = key,
        priority = priority,
        placement = placement,
        compact = if (leadingCell != null) listOf(leadingCell) + compact.take(1) else compact,
        line = line,
        expanded = expanded,
        accent = accent,
        dismissible = dismissible,
        onDismiss = onDismiss,
        onClearAll = onClearAll,
        onSnoozeAll = onSnoozeAll,
        onOpen = onOpen,
        interactions = interactions,
        queue = queue,
        sourcePackage = sourcePackage,
        contentId = contentId,
        stack = stack,
        queued = queued,
        compactVisible = compactVisible,
        sideBubble = sideBubble,
    )

    private fun sendReply(action: NotificationActionItem, text: String) {
        if (lockedOut() || concealed()) return
        val canCarryText = !action.remoteInputs.isNullOrEmpty()
        val sent = canCarryText && NotificationListener.instance?.performNotificationAction(action, text) == true
        if (sent) {
            Toast.makeText(context, R.string.island_reply_sent, Toast.LENGTH_SHORT).show()
        } else {
            context.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        }
    }

    private fun runAction(alert: ActiveNotificationAlert, action: NotificationActionItem) {
        HapticUtil.performStrongTickHaptic(context)
        if (lockedOut() || concealed()) return
        if (action.isQuickReply) {
            popCurrent(reExpand = false)
            context.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            return
        }
        if (alerts.none { it === alert } || !isVisible(alert)) return
        if (action.pendingIntent != null && NotificationListener.instance?.performNotificationAction(action) == true && currentAlert() === alert) popCurrent(reExpand = true)
    }

    companion object {
        private const val MARQUEE_SETTLE_MS = 400L

        const val ITEM_KEY = "notifications"
        private const val MAX_QUEUE = 20
        private const val HUB_MAX_QUEUE = 200
        private const val AUTO_CELL_ICONS = 4
        private const val SHADE_COLLAPSE_COUNT = 3
        private const val SHADE_SNOOZE_MS = 60 * 60_000L
        private const val COPIED_MS = 1_500L

        private val GENERIC_TITLES = setOf(
            "you", "whatsapp", "messages", "telegram", "gmail", "instagram", "slack", "discord", "essentials",
        )

        fun appNameFor(context: Context, alert: ActiveNotificationAlert): String =
            alert.appName?.trim() ?: try {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(alert.packageName, 0)).toString().trim()
            } catch (_: Exception) {
                ""
            }

        fun senderAndMessage(context: Context, alert: ActiveNotificationAlert): Pair<String, String> {
            val appName = appNameFor(context, alert)
            var sender = alert.senderName?.trim().orEmpty()
            if (sender.isBlank() || sender.equals("You", true)) {
                val title = alert.title.trim()
                val clean = listOf(": ", " - ", " • ").firstNotNullOfOrNull { sep ->
                    if (appName.isNotBlank() && title.startsWith("$appName$sep", true)) title.substring(appName.length + sep.length).trim() else null
                } ?: title
                val isAppTitle = clean.isBlank() || clean.lowercase() in GENERIC_TITLES ||
                    (appName.isNotBlank() && clean.equals(appName, true)) || clean.equals(alert.packageName, true)
                sender = if (isAppTitle) appName.ifBlank { clean } else clean
            }
            if (sender.isBlank() || sender.equals("You", true)) sender = appName.ifBlank { context.islandTextContext().getString(R.string.island_notification_fallback) }

            var message = alert.text.trim()
            if (message.isBlank()) {
                val title = alert.title.trim()
                if (!title.equals(sender, true) && !title.equals(appName, true) && !title.equals("You", true)) message = title
            } else if (message.startsWith("$sender: ", true)) {
                message = message.substring(sender.length + 2).trim()
            }
            return sender to message
        }
    }
}
