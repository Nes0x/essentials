package com.sameerasw.essentials.island.state

import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.Presentation
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.model.PluginRequest
import com.sameerasw.essentials.island.model.QueueOverflow
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.ui.OVERLAP_MAX
import com.sameerasw.essentials.island.ui.inlineBubbleCell
import com.sameerasw.essentials.island.ui.overlapMinFactor
import com.sameerasw.essentials.island.ui.overlapSlots
import kotlin.math.ceil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IslandUiState(
    val stage: IslandStage = IslandStage.Hidden,
    val items: Map<String, IslandItem> = emptyMap(),
    val arrangement: CompactArrangement = CompactArrangement.Empty,
    val focusedKey: String? = null,
    val sideBubble: SideBubble? = null,
    val sideBubbleKey: String? = null,
) {
    val focused: IslandItem? get() = focusedKey?.let { items[it] }
}

fun interface Cancellable {
    fun cancel()
}

fun interface DelayScheduler {
    fun schedule(delayMs: Long, action: () -> Unit): Cancellable
}

class IslandController(
    private val scheduler: DelayScheduler,
    private val anchorProvider: () -> CameraAnchor = { CameraAnchor.Center },
) {
    private val _state = MutableStateFlow(IslandUiState())
    val state: StateFlow<IslandUiState> = _state.asStateFlow()

    var maxCells: Int = CompactLayoutEngine.MAX_CELLS
    var compactFits: ((before: List<String>, after: List<String>, leftExtra: Int, hubFactor: Float, growing: Boolean) -> Int?)? = null
    var compactCellWidth: (String) -> Float = { 1f }
    var compactBubbleWidth: (Int) -> Float = { it.toFloat() }
    var balanceCompact: Boolean = true
    var persistentOrder: Boolean = false
    var chipsEnabled: Boolean = false
    var secondaryBubbleEnabled: Boolean = true
    var secondaryBubbleMax: Int = 0
    var bubbleOnRight: Boolean = false
    private var feedbackActive = false

    fun setFeedbackActive(active: Boolean) {
        if (feedbackActive == active) return
        feedbackActive = active
        recompute()
    }
    var lineStageEnabled: Boolean = true
    var expandedTimeoutMs: Long = 0L
    var managesOwnTimeout: (String) -> Boolean = { false }
    var keepExpanded: (String) -> Boolean = { false }
    var holdFocus: Boolean = false
    var onStageChanged: ((IslandStage) -> Unit)? = null
    var onStateChanged: ((IslandUiState) -> Unit)? = null
    var onAutoExpand: (() -> Unit)? = null
    var isDismissed = false
        private set

    var collapseAnimator: ((commit: () -> Unit) -> Unit)? = null
    private var pendingCollapse: Any? = null

    private val itemsBySource = LinkedHashMap<String, List<IslandItem>>()
    private var suppressed = false
    private var expandedKey: String? = null
    private var peekKey: String? = null
    private var peekTimer: Cancellable? = null
    private var peekDurationMs: Long = 0L
    private var expandedTimer: Cancellable? = null
    private var stickyFocus = false

    private var hiddenPackage: String? = null
    private var hiddenSources: Set<String>? = null
    private var onLauncher = true
    private var landscape = false
    private var launcherModes: Map<String, String> = emptyMap()
    private var rotationModes: Map<String, String> = emptyMap()
    private var lockModes: Map<String, String> = emptyMap()
    private var locked = false
    private var deviceLocked = false
    private var chipOverrides: Map<String, Boolean> = emptyMap()
    private var updateOnlySources: Set<String> = emptySet()
    private var updateOnlyProviders: Set<String> = emptySet()
    private var updateRevealMs: Long = 0L
    private val seenUpdates = mutableMapOf<String, String?>()
    private val revealTimers = mutableMapOf<String, Cancellable>()

    fun setItems(sourceId: String, items: List<IslandItem>) {
        val previous = itemsBySource[sourceId].orEmpty()
        itemsBySource[sourceId] = items
        val updated = trackUpdates(sourceId, previous, items)
        recompute()
        updated.firstOrNull()?.let { handle(PluginRequest.Peek(it, updateRevealMs)) }
    }

    fun setUpdateOnly(sources: Set<String>, providers: Set<String>, revealMs: Long) {
        if (updateOnlySources == sources && updateOnlyProviders == providers && updateRevealMs == revealMs) return
        updateOnlySources = sources
        updateOnlyProviders = providers
        updateRevealMs = revealMs
        recompute()
    }

    private fun isUpdateOnly(sourceId: String, item: IslandItem): Boolean =
        sourceId in updateOnlySources || item.key.substringBefore(':') in updateOnlyProviders

    private fun trackUpdates(sourceId: String, previous: List<IslandItem>, items: List<IslandItem>): List<String> {
        val currentKeys = items.mapTo(mutableSetOf()) { it.key }
        previous.filter { it.key !in currentKeys }.forEach {
            seenUpdates.remove(it.key)
            revealTimers.remove(it.key)?.cancel()
        }
        return items.filter { isUpdateOnly(sourceId, it) }.mapNotNull { item ->
            val signature = item.updateKey ?: item.contentId
            if (item.key in seenUpdates && seenUpdates[item.key] == signature) return@mapNotNull null
            seenUpdates[item.key] = signature
            revealTimers.remove(item.key)?.cancel()
            revealTimers[item.key] = scheduler.schedule(updateRevealMs) {
                revealTimers.remove(item.key)
                recompute()
            }
            item.key
        }
    }

    fun setHiddenPackage(packageName: String?, onlySources: Set<String>? = null) {
        if (hiddenPackage == packageName && hiddenSources == onlySources) return
        hiddenPackage = packageName
        hiddenSources = onlySources
        recompute()
    }

    fun setVisibilityRules(
        onLauncher: Boolean,
        landscape: Boolean,
        launcherModes: Map<String, String>,
        rotationModes: Map<String, String>,
        chipOverrides: Map<String, Boolean>,
        locked: Boolean = false,
        lockModes: Map<String, String> = emptyMap(),
        deviceLocked: Boolean = locked,
    ) {
        if (this.onLauncher == onLauncher && this.landscape == landscape && this.launcherModes == launcherModes &&
            this.rotationModes == rotationModes && this.chipOverrides == chipOverrides &&
            this.locked == locked && this.lockModes == lockModes && this.deviceLocked == deviceLocked
        ) {
            return
        }
        this.locked = locked
        this.deviceLocked = deviceLocked
        this.lockModes = lockModes
        this.onLauncher = onLauncher
        this.landscape = landscape
        this.launcherModes = launcherModes
        this.rotationModes = rotationModes
        this.chipOverrides = chipOverrides
        recompute()
    }

    private fun allowedByVisibilityRules(group: String, item: IslandItem): Boolean {
        val launcherOk =
            item.bypassLauncherOnly ||
                when (launcherModes[group]) {
                    SettingsRepository.ISLAND_LAUNCHER_HIDE -> !onLauncher
                    SettingsRepository.ISLAND_LAUNCHER_ONLY -> onLauncher
                    else -> true
                }
        val rotationOk =
            when (rotationModes[group]) {
                SettingsRepository.ISLAND_ROTATION_PORTRAIT -> !landscape
                SettingsRepository.ISLAND_ROTATION_LANDSCAPE -> landscape
                else -> true
            }
        val lockOk =
            when (lockModes[group]) {
                SettingsRepository.ISLAND_LOCK_UNLOCKED -> !locked
                SettingsRepository.ISLAND_LOCK_UNLOCKED_KEYGUARD -> !deviceLocked
                SettingsRepository.ISLAND_LOCK_LOCKED -> locked
                else -> true
            }
        return launcherOk && rotationOk && lockOk
    }

    fun relayout() = recompute()

    fun dismissIsland() {
        if (isDismissed) return
        isDismissed = true
        clearFocus()
        recompute()
    }

    fun restoreIsland(): Boolean {
        if (!isDismissed) return false
        isDismissed = false
        recompute()
        return _state.value.stage != IslandStage.Hidden
    }

    fun setSuppressed(value: Boolean) {
        if (suppressed == value) return
        suppressed = value
        if (value) clearFocus()
        recompute()
    }

    internal var presentation: (String, IslandItem) -> Presentation = { _, _ -> Presentation.NORMAL }

    internal fun refreshPresentation() = recompute()

    fun handle(request: PluginRequest) {
        if (request is PluginRequest.Collapse) {
            if (expandedKey == request.itemKey || peekKey == request.itemKey) collapse()
            return
        }
        if (request is PluginRequest.Expand && request.manual) {
            expand(request.itemKey, request.sticky)
            return
        }
        val key = when (request) {
            is PluginRequest.Peek -> request.itemKey
            is PluginRequest.Expand -> request.itemKey
            else -> return
        }
        val item = allItems()[key] ?: return
        val source = itemsBySource.entries.firstOrNull { (_, items) -> items.any { it.key == key } }?.key ?: return
        val style = presentation(source, item)
        val sticky = when (request) {
            is PluginRequest.Peek -> request.sticky
            is PluginRequest.Expand -> request.sticky
            else -> false
        }
        when (style) {
            Presentation.HIDDEN, Presentation.COMPACT -> return
            Presentation.LINE -> {
                if (expandedKey == key) {
                    clearFocus()
                    if (item.line == null) {
                        recompute()
                        return
                    }
                }
                val duration = (request as? PluginRequest.Peek)?.durationMs
                    ?: expandedTimeoutMs.takeIf { it > 0 } ?: 3000L
                peek(key, duration, force = true, sticky = sticky)
                return
            }
            Presentation.NORMAL -> if (request is PluginRequest.Peek) {
                peek(key, request.durationMs, sticky = sticky)
                return
            }
            Presentation.EXPANDED -> Unit
        }
        expand(key, sticky)
        if (expandedKey == key) onAutoExpand?.invoke()
    }

    var fallbackTapKey: (() -> String?)? = null
    var opensOnExpandedTap: (IslandItem) -> Boolean = { false }

    fun onTap(itemKey: String?): Boolean {
        val current = _state.value
        return when (current.stage) {
            IslandStage.Hidden -> false
            IslandStage.Expanded -> {
                val focused = current.focused
                val handled = focused?.interactions?.onExpandedTap?.invoke() == true
                if (!handled && focused != null && opensOnExpandedTap(focused)) focused.onOpen?.invoke()
                collapse()
                true
            }
            IslandStage.Line -> current.focusedKey?.let {
                if (current.focused?.interactions?.onLineTap?.invoke() != true) expand(it)
                true
            } ?: false
            IslandStage.Compact -> {
                val tapped = itemKey?.let { current.items[it] }
                if (tapped?.expanded == null && tapped?.interactions?.onTap?.invoke() == true) return true
                val target = tapped?.takeIf { it.expanded != null }
                    ?: fallbackTapKey?.invoke()?.let { current.items[it] }?.takeIf { it.expanded != null }
                    ?: return false
                if (target.interactions.onTap?.invoke() != true) expand(target.key)
                true
            }
        }
    }

    fun onLongPress(itemKey: String?) {
        val current = _state.value
        val item = (if (current.stage == IslandStage.Compact) itemKey?.let { current.items[it] } else current.focused)
            ?: return
        val action = item.interactions.onLongPress ?: item.onOpen ?: return
        action()
        collapse()
    }

    fun dismissFocused(): Boolean {
        val item = _state.value.focused ?: return false
        if (!item.dismissible) return false
        if (item.queue != null) {
            item.onDismiss?.invoke()
            restartExpandedTimer()
            return true
        }
        clearFocus()
        item.onDismiss?.invoke()
        recompute()
        return true
    }

    fun advanceFocused(): Boolean {
        val queue = _state.value.focused?.queue ?: return false
        queue.onAdvance()
        restartExpandedTimer()
        return true
    }

    fun collapse() {
        val animator = collapseAnimator
        val stage = _state.value.stage
        if (animator == null || isDismissed || (stage != IslandStage.Expanded && stage != IslandStage.Line)) {
            collapseNow()
            return
        }
        if (pendingCollapse != null) return
        val collapse = Any()
        pendingCollapse = collapse
        animator { if (pendingCollapse === collapse) collapseNow() }
    }

    fun collapseImmediately() = collapseNow()

    private fun collapseNow() {
        clearFocus()
        recompute()
    }

    fun expand(itemKey: String, sticky: Boolean = false) {
        val item = allItems()[itemKey] ?: return
        if (item.expanded == null || suppressed) return
        pendingCollapse = null
        cancelPeek()
        expandedKey = itemKey
        stickyFocus = sticky
        restartExpandedTimer()
        recompute()
    }

    fun peek(itemKey: String, durationMs: Long, force: Boolean = false, sticky: Boolean = false) {
        if ((!lineStageEnabled && !force) || suppressed || expandedKey != null) return
        val item = allItems()[itemKey] ?: return
        if (item.line == null) return
        pendingCollapse = null
        cancelPeek()
        peekKey = itemKey
        stickyFocus = sticky
        peekDurationMs = durationMs
        schedulePeekEnd(itemKey)
        recompute()
    }

    private var userHold = false

    fun setUserHold(held: Boolean) {
        if (userHold == held) return
        userHold = held
        if (held) {
            expandedTimer?.cancel()
            expandedTimer = null
        } else {
            restartExpandedTimer()
        }
    }

    fun onUserInteraction() {
        if (expandedKey != null) restartExpandedTimer()
        peekKey?.let { key ->
            peekTimer?.cancel()
            schedulePeekEnd(key)
        }
    }

    private fun schedulePeekEnd(itemKey: String) {
        if (holdFocus || stickyFocus) return
        peekTimer = scheduler.schedule(peekDurationMs) {
            if (peekKey == itemKey) {
                peekKey = null
                recompute()
            }
        }
    }

    private fun restartExpandedTimer() {
        expandedTimer?.cancel()
        expandedTimer = null
        val key = expandedKey ?: return
        val item = allItems()[key] ?: return
        val timeout = item.expandedTimeoutMs ?: expandedTimeoutMs
        if (timeout <= 0L || holdFocus || stickyFocus || userHold || managesOwnTimeout(key) || keepExpanded(key)) return
        expandedTimer = scheduler.schedule(timeout) {
            if (expandedKey == key) {
                expandedTimer = null
                val current = allItems()[key]
                current?.onExpandedTimeout?.invoke() ?: collapse()
            }
        }
    }

    private fun cancelPeek() {
        peekTimer?.cancel()
        peekTimer = null
        peekKey = null
        stickyFocus = false
    }

    private fun clearFocus() {
        pendingCollapse = null
        cancelPeek()
        expandedTimer?.cancel()
        expandedTimer = null
        expandedKey = null
    }

    private fun allItems(): Map<String, IslandItem> =
        itemsBySource
            .flatMap { (source, items) ->
                val visible = items
                    .filter { presentation(source, it) != Presentation.HIDDEN }
                    .filter { allowedByVisibilityRules(it.priorityGroup ?: source, it) }
                    .map { item -> chipOverrides[item.priorityGroup ?: source]?.takeIf { it != item.chip }?.let(item::withChip) ?: item }
                    .filter { !isUpdateOnly(source, it) || it.key in revealTimers }
                val hideHere = hiddenPackage != null && hiddenSources?.contains(source) != false
                if (hideHere) visible.filter { it.sourcePackage != hiddenPackage } else visible
            }
            .map(::inlineBubbleIfDisabled)
            .associateBy { it.key }

    private fun inlineBubbleIfDisabled(item: IslandItem): IslandItem {
        val bubble = item.sideBubble
        if (secondaryBubbleEnabled || bubble == null || bubble.whenOccupiedOnly) return item
        return item.withInlineBubble(inlineBubbleCell(bubble, item.key), replace = !item.compactVisible || bubble.priority == SideBubblePriority.MEDIA)
    }

    private fun recompute() {
        val items = if (suppressed) emptyMap() else allItems()
        if (expandedKey != null && items[expandedKey]?.expanded == null) {
            pendingCollapse = null
            expandedTimer?.cancel()
            expandedKey = null
        }
        if (peekKey != null && items[peekKey]?.line == null) {
            pendingCollapse = null
            cancelPeek()
        }

        val liveProgress = items.values.any { item ->
            item.sideBubble?.let { it.priority == SideBubblePriority.PROGRESS && !it.whenOccupiedOnly && it.icons.isNotEmpty() } == true
        }
        val mediaItem = items.values.firstOrNull { it.sideBubble?.priority == SideBubblePriority.MEDIA }
        val mediaBubble = mediaItem?.sideBubble?.takeIf { secondaryBubbleEnabled && !liveProgress }
        val bubbleOwner = items.values
            .filter { secondaryBubbleEnabled && it.sideBubble != null && it.sideBubble.priority != SideBubblePriority.MEDIA }
            .sortedBy { it.sideBubble!!.priority }
            .firstOrNull { candidate ->
                !candidate.sideBubble!!.whenOccupiedOnly || items.values.any {
                    it.key != candidate.key &&
                        it.compactVisible &&
                        it.placement == CompactPlacement.Dynamic &&
                        it.sideBubble?.whenOccupiedOnly != true
                }
            }
        val merged = mergedBubble(items, bubbleOwner, mediaBubble)
        val usesBubbleOnly = merged == null && bubbleOwner?.sideBubble?.whenOccupiedOnly == true
        val anchor = anchorProvider()
        val mirrored = bubbleOnRight && anchor == CameraAnchor.Center
        fun CompactArrangement.flipped() = if (mirrored) CompactArrangement(after, before, visibleItems) else this
        val hub = merged ?: bubbleOwner?.sideBubble
        val hubFactor = hub?.let { overlapMinFactor(it.icons) } ?: 0f
        val hubCells = if (hub != null) ceil(hubFactor).toInt() else 0
        val arrangement = CompactLayoutEngine.arrange(
            items.values.filter {
                it.compactVisible && !(usesBubbleOnly && it.key == bubbleOwner?.key) && !(mediaBubble != null && it.key == mediaItem?.key)
            }.map { item ->
                CompactEntry(
                    item.key,
                    item.effectivePriority,
                    item.placement == CompactPlacement.Pinned,
                    item.compact.filterNot { it.soloOnly }.map { it.key },
                    item.compact.filter { it.soloOnly }.map { it.key },
                    item.needsCompanyAtCenter,
                    item.companionOnly,
                    chipsEnabled && item.chip,
                )
            },
            anchor,
            maxCells = if (hub != null) (maxCells - 1).coerceAtLeast(1) else maxCells,
            leftExtra = hubCells,
            balance = balanceCompact,
            persistentOrder = persistentOrder,
            highFirst = hub != null || mirrored,
            cellWidth = compactCellWidth,
            leftExtraWidth = hub?.cells?.coerceAtLeast(1)?.let(compactBubbleWidth) ?: 0f,
            previous = _state.value.arrangement.flipped(),
            fits = compactFits?.let { fits ->
                val extra = hubCells
                val shown = (_state.value.arrangement.before + _state.value.arrangement.after).toSet()
                val wrapped: (List<String>, List<String>) -> Int? = { before, after ->
                    val growing = (before + after).any { it !in shown }
                    if (mirrored) fits(after, before, extra, hubFactor, growing) else fits(before, after, extra, hubFactor, growing)
                }
                wrapped
            },
        ).flipped()
        val focusedKey = expandedKey ?: peekKey
        val stage = when {
            feedbackActive && !suppressed && expandedKey == null && peekKey == null -> IslandStage.Compact
            items.isEmpty() -> IslandStage.Hidden
            expandedKey != null -> IslandStage.Expanded
            peekKey != null -> IslandStage.Line
            isDismissed -> IslandStage.Hidden
            arrangement.visibleItems.isEmpty() && bubbleOwner == null && merged == null -> IslandStage.Hidden
            else -> IslandStage.Compact
        }
        val previous = _state.value.stage
        val shownArrangement = if (isDismissed) CompactArrangement.Empty else arrangement
        val bubble = (merged ?: bubbleOwner?.sideBubble).takeUnless { isDismissed }
        // Adding/removing media must not animate the entire notification stack out and back in.
        val bubbleKey = when {
            isDismissed -> null
            bubbleOwner?.sideBubble?.priority == SideBubblePriority.NOTIFICATION -> bubbleOwner.key
            merged != null -> MERGED_BUBBLE_KEY
            else -> bubbleOwner?.key
        }
        _state.value = IslandUiState(stage, items, shownArrangement, focusedKey, bubble, bubbleKey)
        val shownKeys = if (isDismissed) {
            listOfNotNull(focusedKey).toSet()
        } else {
            arrangement.visibleItems + listOfNotNull(bubbleOwner?.key, mediaItem?.key.takeIf { mediaBubble != null }, focusedKey)
        }
        IslandItemsState.publish(items, shownKeys)
        IslandItemsState.publishPresence(itemsBySource, shownKeys)
        if (previous != stage) onStageChanged?.invoke(stage)
        onStateChanged?.invoke(_state.value)
    }

    private fun mergedBubble(items: Map<String, IslandItem>, owner: IslandItem?, media: SideBubble?): SideBubble? {
        if (!secondaryBubbleEnabled) return null
        val progress = items.values
            .mapNotNull { it.sideBubble }
            .filter { it.priority == SideBubblePriority.PROGRESS && !it.whenOccupiedOnly && it.icons.isNotEmpty() }
        if (progress.isEmpty() && media == null) return null
        val notifications = owner?.sideBubble?.takeIf { it.priority != SideBubblePriority.PROGRESS }
        val lead = media?.let { it.soloIcons ?: it.icons }.orEmpty()
        val icons = lead + progress.flatMap { it.icons } + notifications?.icons.orEmpty()
        val cap = overlapSlots(icons, secondaryBubbleMax.takeIf { it > 0 } ?: OVERLAP_MAX)
        val shown = icons.size.coerceIn(1, cap)
        val overflow = if (icons.size > cap && notifications?.overflow != QueueOverflow.None) 0.3f else 0f
        val wide = icons.take(shown).sumOf { (it.widthFactor - 1f).coerceAtLeast(0f).toDouble() }.toFloat()
        val cells = maxOf(ceil(1f + 0.55f * (shown - 1) + overflow + wide).toInt(), notifications?.cells ?: 1)
        return SideBubble(
            priority = SideBubblePriority.PROGRESS,
            onOpen = notifications?.onOpen ?: progress.firstOrNull()?.onOpen ?: media?.onOpen ?: {},
            icons = icons,
            onDismiss = notifications?.onDismiss,
            maxIcons = secondaryBubbleMax,
            overflow = notifications?.overflow ?: QueueOverflow.Number,
            cells = cells,
        )
    }

    companion object {
        const val MERGED_BUBBLE_KEY = "bubbles.merged"
    }
}
