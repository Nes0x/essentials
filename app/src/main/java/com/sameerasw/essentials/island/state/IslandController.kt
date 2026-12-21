package com.sameerasw.essentials.island.state

import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.model.Presentation
import com.sameerasw.essentials.island.model.CompactPlacement
import com.sameerasw.essentials.island.model.IslandChips
import com.sameerasw.essentials.island.model.IslandItem
import com.sameerasw.essentials.island.model.IslandPriority
import com.sameerasw.essentials.island.model.IslandStage
import com.sameerasw.essentials.island.model.PluginRequest
import com.sameerasw.essentials.island.model.QueueOverflow
import com.sameerasw.essentials.island.model.QueueRotation
import com.sameerasw.essentials.island.model.SideBubble
import com.sameerasw.essentials.island.model.SideBubblePriority
import com.sameerasw.essentials.island.model.StackIcon
import com.sameerasw.essentials.island.ui.activityBubbleIcons
import com.sameerasw.essentials.island.ui.OVERLAP_MAX
import com.sameerasw.essentials.island.ui.inlineBubbleCell
import com.sameerasw.essentials.island.ui.inlinePeekCells
import com.sameerasw.essentials.island.ui.overlapMinFactor
import com.sameerasw.essentials.island.ui.overlapSlots
import kotlin.math.abs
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
    val splitBubble: SideBubble? = null,
    val splitBubbleKey: String? = null,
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
    var compactFits: ((before: List<String>, after: List<String>, leftHub: Float, rightHub: Float, growing: Boolean) -> Int?)? = null
    var compactCellWidth: (String) -> Float = { 1f }
    var compactBubbleWidth: (cells: Int, split: Boolean) -> Float = { cells, _ -> cells.toFloat() }
    var balanceCompact: Boolean = true
    var persistentOrder: Boolean = false
    var chipsEnabled: Boolean = false
    var secondaryBubbleEnabled: Boolean = true
    var secondaryBubbleMax: Int = 0
    var wideMediaBubble: Boolean = false
    var expandedBubbles: Boolean = false
    var bubbleOnRight: Boolean = false
    var splitBubbles: Boolean = false
    var liveByPriority: Boolean = false
    var swipeSwitch: Boolean = true
    private var bubbledSources: Set<String> = emptySet()
    private val liveOrder = mutableListOf<String>()
    private val liveUrgent = mutableSetOf<String>()
    private var liveSortedByPriority = false
    private var rotation: QueueRotation? = null

    fun setBubbledSources(sources: Set<String>) {
        if (bubbledSources == sources) return
        bubbledSources = sources
        recompute()
    }

    private var briefOnlySources: Set<String> = emptySet()

    fun setBriefOnlySources(sources: Set<String>) {
        if (briefOnlySources == sources) return
        briefOnlySources = sources
        recompute()
    }

    fun cycleLive(step: Int) {
        if (liveOrder.size < 2) return
        val moved = liveOrder.removeAt(if (step > 0) 0 else liveOrder.lastIndex)
        if (step > 0) liveOrder.add(moved) else liveOrder.add(0, moved)
        rotation = QueueRotation((rotation?.id ?: 0) + 1, moved, step)
        recompute()
    }
    private var feedbackActive = false

    fun setFeedbackActive(active: Boolean) {
        if (feedbackActive == active) return
        feedbackActive = active
        recompute()
    }
    var lineStageEnabled: Boolean = true
    var inlinePeekEnabled: Boolean = true
    var expandedTimeoutMs: Long = 0L
    var managesOwnTimeout: (String) -> Boolean = { false }
    var keepExpanded: (String) -> Boolean = { false }
    var holdFocus: Boolean = false
    var onStageChanged: ((IslandStage) -> Unit)? = null
    var onStateChanged: ((IslandUiState) -> Unit)? = null
    var onAutoExpand: (() -> Unit)? = null
    var onManualExpand: ((String) -> Unit)? = null
    var isDismissed = false
        private set

    var collapseAnimator: ((commit: () -> Unit) -> Unit)? = null
    private var pendingCollapse: Any? = null

    private val itemsBySource = LinkedHashMap<String, List<IslandItem>>()
    private var suppressed = false
    private var automaticFocus = false
    private var expandedKey: String? = null
    private var peekKey: String? = null
    private var peekTimer: Cancellable? = null
    private var peekDurationMs: Long = 0L
    private var expandedTimer: Cancellable? = null
    private var stickyFocus = false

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
        reconcileAutomaticReplacement(sourceId, previous, items)
        recompute()
        updated.firstOrNull()?.let { handle(PluginRequest.Peek(it, updateRevealMs)) }
    }

    // A plugin can reuse one Island key for multiple entries. Never publish a new
    // entry in the old automatic card before checking how the replacement may appear.
    internal var replacementPopup: (String, IslandItem) -> PluginRequest? = { _, _ -> null }

    private fun reconcileAutomaticReplacement(sourceId: String, previous: List<IslandItem>, items: List<IslandItem>) {
        if (!automaticFocus) return
        val focused = expandedKey ?: peekKey ?: return
        val old = previous.firstOrNull { it.key == focused } ?: return
        val next = items.firstOrNull { it.key == focused } ?: return
        if (old.contentId == next.contentId && old.sourcePackage == next.sourcePackage) return
        when (val request = replacementPopup(sourceId, next)) {
            is PluginRequest.Collapse -> clearFocus()
            is PluginRequest.Peek -> {
                if (expandedKey == null) return
                clearFocus()
                if (next.line != null) {
                    startPeek(next, request.durationMs, request.sticky, automatic = true)
                }
            }
            else -> Unit
        }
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
                item.key == expandedKey ||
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
            expand(request.itemKey, request.sticky, manual = true)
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
            Presentation.HIDDEN, Presentation.COMPACT, Presentation.COMPACT_INLINE -> return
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
                peek(key, duration, force = true, sticky = sticky, automatic = true)
                return
            }
            Presentation.NORMAL -> if (request is PluginRequest.Peek) {
                peek(key, request.durationMs, sticky = sticky, automatic = true)
                return
            }
            Presentation.EXPANDED -> Unit
        }
        if (expandedKey?.let { it != key && holdsExpanded(it) } == true) return
        expand(key, sticky, automatic = true)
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
                val interactions = current.focused?.interactions
                if (interactions?.lineTapEnabled == false) return false
                if (interactions?.onLineTap?.invoke() != true) expand(it, manual = true)
                true
            } ?: false
            IslandStage.Compact -> {
                val tapped = itemKey?.let { current.items[it] }
                if (tapped?.expanded == null && tapped?.interactions?.onTap?.invoke() == true) return true
                val target = tapped?.takeIf { it.expanded != null }
                    ?: fallbackTapKey?.invoke()?.let { current.items[it] }?.takeIf { it.expanded != null }
                    ?: return false
                if (target.interactions.onTap?.invoke() != true) expand(target.key, manual = true)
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
        // An explicit gesture may open an entry even when its automatic mode is icons-only.
        automaticFocus = false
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

    fun holdsExpanded(itemKey: String): Boolean = allItems(includeBriefOnly = true)[itemKey]?.holdsExpanded == true

    fun canExpand(itemKey: String): Boolean = !suppressed && allItems(includeBriefOnly = true)[itemKey]?.expanded != null

    fun expand(itemKey: String, sticky: Boolean = false, manual: Boolean = false, automatic: Boolean = false) {
        val item = allItems(includeBriefOnly = true)[itemKey] ?: return
        if (item.expanded == null || suppressed) return
        if (manual) onManualExpand?.invoke(itemKey)
        pendingCollapse = null
        cancelPeek()
        expandedKey = itemKey
        automaticFocus = automatic
        stickyFocus = sticky
        restartExpandedTimer()
        recompute()
    }

    fun peek(itemKey: String, durationMs: Long, force: Boolean = false, sticky: Boolean = false, automatic: Boolean = false) {
        if ((!lineStageEnabled && !force) || suppressed || expandedKey != null) return
        val item = allItems()[itemKey] ?: return
        if (item.line == null) return
        startPeek(item, durationMs, sticky, automatic)
        recompute()
    }

    private fun startPeek(item: IslandItem, durationMs: Long, sticky: Boolean, automatic: Boolean) {
        val itemKey = item.key
        pendingCollapse = null
        cancelPeek()
        if (item.inlinePeek && inlinePeekEnabled) {
            inlineKey = itemKey
            inlineTimer = scheduler.schedule(durationMs) {
                if (inlineKey == itemKey) {
                    inlineKey = null
                    recompute()
                }
            }
            recompute()
            return
        }
        peekKey = itemKey
        automaticFocus = automatic
        stickyFocus = sticky
        peekDurationMs = durationMs
        schedulePeekEnd(itemKey)
    }

    private var userHold = false

    private var inlineKey: String? = null
    private var inlineTimer: Cancellable? = null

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
        inlineTimer?.cancel()
        inlineTimer = null
        inlineKey = null
        peekTimer?.cancel()
        peekTimer = null
        peekKey = null
        stickyFocus = false
    }

    private fun clearFocus() {
        automaticFocus = false
        pendingCollapse = null
        cancelPeek()
        expandedTimer?.cancel()
        expandedTimer = null
        expandedKey = null
    }

    private fun allItems(includeBriefOnly: Boolean = false): Map<String, IslandItem> =
        itemsBySource
            .flatMap { (source, items) ->
                items
                    .filter { presentation(source, it) != Presentation.HIDDEN }
                    .filter { allowedByVisibilityRules(it.priorityGroup ?: source, it) }
                    .map { item ->
                        val group = item.priorityGroup ?: source
                        val chip = chipOverrides[group] ?: (item.chip || group in IslandChips.items)
                        if (chip != item.chip) item.withChip(chip) else item
                    }
                    .filter { !isUpdateOnly(source, it) || it.key in revealTimers || it.key == expandedKey }
                    .filter { includeBriefOnly || it.key == expandedKey || (it.priorityGroup ?: source) !in briefOnlySources }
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
        val inline = inlineKey?.let { items[it] }?.takeIf { it.line != null }?.let { it.asInlinePeek(inlinePeekCells(it)) }

        val liveProgress = items.values.any { item ->
            item.sideBubble?.let { it.priority == SideBubblePriority.PROGRESS && !it.whenOccupiedOnly && it.icons.isNotEmpty() } == true
        }
        val anchor = anchorProvider()
        val center = anchor == CameraAnchor.Center
        val mediaItem = items.values.firstOrNull { it.sideBubble?.priority == SideBubblePriority.MEDIA }
        val chips = if (secondaryBubbleEnabled) {
            bubbledSources.flatMap { itemsBySource[it].orEmpty() }
                .mapNotNull { items[it.key] }
                .filter { it.compactVisible && it.compact.isNotEmpty() && it.sideBubble == null }
                .filterNot { inline != null && it.key.substringBefore('.') == inline.key.substringBefore('.') }
                .sortedBy { it.effectivePriority }
        } else {
            emptyList()
        }
        fun ownerFor(split: Boolean): IslandItem? = items.values
            .filter { secondaryBubbleEnabled && it.sideBubble != null && it.sideBubble.priority != SideBubblePriority.MEDIA }
            .filter { !split || it.sideBubble!!.priority != SideBubblePriority.PROGRESS }
            .sortedBy { it.sideBubble!!.priority }
            .firstOrNull { candidate ->
                !candidate.sideBubble!!.whenOccupiedOnly || items.values.any {
                    it.key != candidate.key &&
                        it.compactVisible &&
                        it.placement == CompactPlacement.Dynamic &&
                        it.sideBubble?.whenOccupiedOnly != true
                }
            }
        val hasLive = liveProgress || mediaItem?.sideBubble?.icons?.isNotEmpty() == true || chips.isNotEmpty()
        val split = splitBubbles && secondaryBubbleEnabled && center && hasLive
        val notificationOwner = if (split) ownerFor(true) else null
        val mediaBubble = mediaItem?.sideBubble?.takeIf { secondaryBubbleEnabled && (split || !liveProgress) }
        val bubbleOwner = if (split) notificationOwner else ownerFor(false)
        val chipKeys = chips.mapTo(HashSet()) { it.key }
        val roomyMerged = mergedBubble(items, bubbleOwner.takeUnless { split }, mediaBubble, chips, single = false)
        val shrink = inline != null && !inlineFits(
            inline,
            hub = if (split) bubbleOwner?.sideBubble else roomyMerged ?: bubbleOwner?.sideBubble,
            activities = roomyMerged.takeIf { split },
            hubOnRight = bubbleOnRight && center,
        )
        val merged = if (shrink) mergedBubble(items, bubbleOwner.takeUnless { split }, mediaBubble, chips, single = true) else roomyMerged
        val usesBubbleOnly = (split || merged == null) && bubbleOwner?.sideBubble?.whenOccupiedOnly == true
        fun SideBubble?.fitted() = if (shrink) this?.singleIcon() else this
        val hub = (if (split) bubbleOwner?.sideBubble else merged ?: bubbleOwner?.sideBubble).fitted()
        val activities = merged.takeIf { split }.fitted()
        val hubFactor = hub?.let { overlapMinFactor(it.icons) } ?: 0f
        val activityFactor = activities?.let { overlapMinFactor(it.icons) } ?: 0f
        val hubCells = if (hub != null) ceil(hubFactor).toInt() else 0
        val activityCells = if (activities != null) ceil(activityFactor).toInt() else 0
        val hubWidth = hub?.let { compactBubbleWidth(it.cells.coerceAtLeast(1), false) } ?: 0f
        val activityWidth = activities?.let { compactBubbleWidth(it.cells.coerceAtLeast(1), true) } ?: 0f
        val hubOnRight = bubbleOnRight && center
        val leftWidth = if (hubOnRight) activityWidth else hubWidth
        val rightWidth = if (hubOnRight) hubWidth else activityWidth
        // A lone split bubble is weighed like any single bubble, on its own side
        val paired = split && hub != null && activities != null
        val mirrored = center && if (!paired && leftWidth != rightWidth) rightWidth > leftWidth else bubbleOnRight
        fun CompactArrangement.flipped() = if (mirrored) CompactArrangement(after, before, visibleItems) else this
        val bubbleCount = listOfNotNull(hub, activities).size
        val pool = inline?.let(::listOf) ?: items.values.filter {
            it.compactVisible && !(usesBubbleOnly && it.key == bubbleOwner?.key) && !(mediaBubble != null && it.key == mediaItem?.key) && it.key !in chipKeys
        }
        val arrangement = CompactLayoutEngine.arrange(
            pool.map { item ->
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
            maxCells = maxCells,
            leftExtra = if (paired) 0 else abs(hubCells - activityCells),
            balance = balanceCompact || paired,
            persistentOrder = persistentOrder,
            highFirst = bubbleCount > 0 || mirrored,
            cellWidth = compactCellWidth,
            leftExtraWidth = if (paired) 0f else abs(leftWidth - rightWidth),
            previous = _state.value.arrangement.flipped(),
            fits = compactFits?.let { fits ->
                val leftHub = if (hubOnRight) activityFactor else hubFactor
                val rightHub = if (hubOnRight) hubFactor else activityFactor
                val shown = (_state.value.arrangement.before + _state.value.arrangement.after).toSet()
                val wrapped: (List<String>, List<String>) -> Int? = { before, after ->
                    val growing = (before + after).any { it !in shown }
                    if (mirrored) fits(after, before, leftHub, rightHub, growing) else fits(before, after, leftHub, rightHub, growing)
                }
                wrapped
            },
        ).flipped().let { if (paired) it.keepingSide(_state.value.arrangement) else it }
        val focusedKey = expandedKey ?: peekKey
        val stage = when {
            feedbackActive && !suppressed && expandedKey == null && peekKey == null -> IslandStage.Compact
            items.isEmpty() -> IslandStage.Hidden
            inline != null && expandedKey == null -> IslandStage.Compact
            expandedKey != null -> IslandStage.Expanded
            peekKey != null -> IslandStage.Line
            isDismissed -> IslandStage.Hidden
            arrangement.visibleItems.isEmpty() && bubbleOwner == null && merged == null -> IslandStage.Hidden
            else -> IslandStage.Compact
        }
        val previous = _state.value.stage
        val shownArrangement = if (isDismissed && inline == null) CompactArrangement.Empty else arrangement
        val shownItems = if (inline != null) items + (inline.key to inline) else items
        val bubble = hub.takeUnless { isDismissed }
        // Adding/removing media must not animate the entire notification stack out and back in.
        val bubbleKey = when {
            isDismissed -> null
            bubbleOwner?.sideBubble?.priority == SideBubblePriority.NOTIFICATION -> bubbleOwner.key
            merged != null && !split -> MERGED_BUBBLE_KEY
            else -> bubbleOwner?.key
        }
        val splitBubble = activities.takeUnless { isDismissed }
        _state.value = IslandUiState(
            stage, shownItems, shownArrangement, focusedKey, bubble, bubbleKey,
            splitBubble, ACTIVITY_BUBBLE_KEY.takeIf { splitBubble != null },
        )
        val shownKeys = if (isDismissed) {
            listOfNotNull(focusedKey).toSet()
        } else {
            arrangement.visibleItems + listOfNotNull(bubbleOwner?.key, mediaItem?.key.takeIf { mediaBubble != null }, focusedKey) + chipKeys
        }
        val briefOnly = if (suppressed || briefOnlySources.isEmpty()) emptyMap() else allItems(includeBriefOnly = true) - items.keys
        IslandItemsState.publish(items + briefOnly, shownKeys, briefOnly.keys)
        IslandItemsState.publishPresence(itemsBySource, shownKeys)
        if (previous != stage) onStageChanged?.invoke(stage)
        onStateChanged?.invoke(_state.value)
    }

    // With a bubble on each side either side is balanced, so a lone cell stays put
    private fun CompactArrangement.keepingSide(previous: CompactArrangement): CompactArrangement {
        val lone = visibleItems.size == 1 && (before.isEmpty() || after.isEmpty())
        val moved = before == previous.after && after == previous.before
        return if (lone && moved) CompactArrangement(after, before, visibleItems) else this
    }

    private class LiveEntry(val key: String, val narrow: StackIcon, val wide: StackIcon?, val urgent: Boolean = false, val priority: Int = IslandPriority.DEFAULT)

    private fun ordered(live: List<LiveEntry>): List<LiveEntry> {
        val byKey = live.associateBy { it.key }
        liveOrder.retainAll(byKey.keys)
        val added = byKey.keys.filter { it !in liveOrder }
        if (liveByPriority) {
            if (!liveSortedByPriority) liveOrder.sortBy { byKey.getValue(it).priority }
            added.sortedBy { byKey.getValue(it).priority }.forEach { key ->
                val priority = byKey.getValue(key).priority
                val at = liveOrder.indexOfFirst { byKey.getValue(it).priority > priority }
                liveOrder.add(if (at < 0) liveOrder.size else at, key)
            }
        } else {
            liveOrder.addAll(0, added)
        }
        liveSortedByPriority = liveByPriority
        liveUrgent.retainAll(live.filter { it.urgent }.mapTo(HashSet()) { it.key })
        live.asReversed().forEach {
            if (it.urgent && liveUrgent.add(it.key)) {
                liveOrder.remove(it.key)
                liveOrder.add(0, it.key)
            }
        }
        return liveOrder.mapNotNull(byKey::get)
    }

    private fun inlineFits(
        inline: IslandItem,
        hub: SideBubble?,
        activities: SideBubble?,
        hubOnRight: Boolean,
    ): Boolean {
        val fits = compactFits ?: return true
        val hubFactor = hub?.let { overlapMinFactor(it.icons) } ?: 0f
        val activityFactor = activities?.let { overlapMinFactor(it.icons) } ?: 0f
        val left = if (hubOnRight) activityFactor else hubFactor
        val right = if (hubOnRight) hubFactor else activityFactor
        val first = inline.compact.take(1).map { it.key }
        val rest = inline.compact.drop(1).map { it.key }
        return fits(first, rest, left, right, false) != null || fits(rest, first, left, right, false) != null
    }

    private fun SideBubble.singleIcon(): SideBubble =
        if (icons.isEmpty()) {
            this
        } else {
            SideBubble(
                priority = priority,
                onOpen = onOpen,
                icons = icons.take(1),
                content = content,
                whenOccupiedOnly = whenOccupiedOnly,
                onDismiss = onDismiss,
                maxIcons = 1,
                overflow = QueueOverflow.None,
                liveCount = minOf(liveCount, 1),
                onCycle = onCycle,
                rotation = rotation,
            )
        }

    private fun mergedBubble(
        items: Map<String, IslandItem>,
        owner: IslandItem?,
        media: SideBubble?,
        chips: List<IslandItem>,
        single: Boolean,
    ): SideBubble? {
        if (!secondaryBubbleEnabled) return null
        val progress = items.values
            .filter { item -> item.sideBubble?.let { it.priority == SideBubblePriority.PROGRESS && !it.whenOccupiedOnly && it.icons.isNotEmpty() } == true }
        val entries = buildList {
            progress.forEach { item ->
                val bubble = item.sideBubble ?: return@forEach
                bubble.icons.forEachIndexed { index, icon ->
                    add(LiveEntry(icon.key, icon, bubble.soloIcons?.getOrNull(index), priority = item.effectivePriority))
                }
            }
            media?.icons?.firstOrNull()?.let { add(LiveEntry(it.key, it, media.soloIcons?.firstOrNull(), priority = items.values.firstOrNull { item -> item.sideBubble === media }?.effectivePriority ?: IslandPriority.MEDIA)) }
            chips.forEach { item ->
                val (narrow, wide) = activityBubbleIcons(item, chipsEnabled && item.chip) { onTap(item.key) }
                add(LiveEntry(item.key, narrow, wide, item.priorityOverride != null || item.priority < 0, item.effectivePriority))
            }
        }
        if (entries.isEmpty()) return null
        val live = ordered(entries)
        val notifications = owner?.sideBubble?.takeIf { it.priority != SideBubblePriority.PROGRESS }
        val front = live.first()
        val expandFront = if (front.key == media?.icons?.firstOrNull()?.key) wideMediaBubble else expandedBubbles
        val liveIcons = listOf(front.wide?.takeIf { expandFront && !single } ?: front.narrow) +
            live.drop(1).take(OVERLAP_MAX - 1).map { it.narrow }
        val icons = liveIcons + notifications?.icons.orEmpty()
        val notificationCount = notifications?.icons?.size ?: 0
        val liveSlots = liveIcons.size + liveIcons.count { it.widthFactor > 1f }
        val maxIcons = when {
            notificationCount == 0 -> liveSlots
            secondaryBubbleMax > 0 -> liveSlots + minOf(notificationCount, secondaryBubbleMax)
            else -> 0
        }
        val cap = overlapSlots(icons, maxIcons.takeIf { it > 0 } ?: (liveSlots + OVERLAP_MAX))
        val shown = icons.size.coerceIn(1, cap)
        val overflow = if (icons.size > cap && notifications?.overflow != QueueOverflow.None) 0.3f else 0f
        val wide = icons.take(shown).sumOf { (it.widthFactor - 1f).coerceAtLeast(0f).toDouble() }.toFloat()
        val cells = maxOf(ceil(1f + 0.55f * (shown - 1) + overflow + wide).toInt(), notifications?.cells ?: 1)
        return SideBubble(
            priority = SideBubblePriority.PROGRESS,
            onOpen = notifications?.onOpen ?: front.narrow.onSelect ?: {},
            icons = icons,
            onDismiss = notifications?.onDismiss,
            maxIcons = maxIcons,
            overflow = notifications?.overflow ?: QueueOverflow.Number,
            cells = cells,
            liveCount = liveIcons.size,
            onCycle = if (swipeSwitch && live.size > 1) ::cycleLive else null,
            rotation = rotation,
        )
    }

    companion object {
        const val MERGED_BUBBLE_KEY = "bubbles.merged"
        const val ACTIVITY_BUBBLE_KEY = "bubbles.activities"
    }
}
