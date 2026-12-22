package com.sameerasw.essentials.island.plugins.brief

import com.sameerasw.essentials.island.model.IslandPriorityEntries

object BriefSections {
    const val BATTERY = "battery"
    const val CALENDAR = "calendar"
    const val SQUARES = "squares"
    const val LIVE = "live"
    const val MEDIA = "media"

    // Saved by builds that kept every plugin card in one section
    private const val LEGACY_CARDS = "cards"

    val SHAREABLE = setOf(BATTERY, CALENDAR, LIVE, MEDIA, LEGACY_CARDS)

    fun ordered(saved: List<String>, packages: List<String>): List<String> {
        val providers = packages.map(IslandPriorityEntries::providerId)
        val defaults = listOf(BATTERY, LIVE) + providers + listOf(CALENDAR, MEDIA)
        val result = saved.flatMap { if (it == LEGACY_CARDS) providers else listOf(it) }
            .filter { it in defaults }
            .distinct()
            .toMutableList()
        if (result.isEmpty()) return defaults
        defaults.filterNot { it in result }.forEach { id ->
            when {
                id == BATTERY -> result.add(0, id)
                id == CALENDAR || id == MEDIA -> result.add(id)
                else -> result.add(result.indexOfLast { it == BATTERY || IslandPriorityEntries.isProvider(it) } + 1, id)
            }
        }
        return result
    }

    // Square cards share one block, so their sections stay together above the hide line
    fun grouped(order: List<String>, squares: Set<String>, line: String? = null, anchor: String? = null): List<String> {
        val members = order.takeWhile { it != line }.filter { it in squares }
        if (members.size < 2) return order
        val keep = anchor?.takeIf { it in members } ?: members.first()
        val rest = order.filterNot { it in members && it != keep }
        val at = rest.indexOf(keep)
        return rest.subList(0, at) + members + rest.subList(at + 1, rest.size)
    }

    /** A toggle in the reorder editor edits the draft rather than the saved preferences. */
    fun withDraftVisibility(order: List<String>, id: String, visible: Boolean, line: String, squares: Set<String>): List<String> {
        if (id == line || id !in order || line !in order) return order
        val alreadyVisible = order.indexOf(id) < order.indexOf(line)
        if (alreadyVisible == visible) return order
        val result = order.toMutableList().apply { remove(id) }
        val destination = result.indexOf(line) + if (visible) 0 else 1
        result.add(destination, id)
        return grouped(result, squares, line)
    }

    /** Settings are allowed to remember providers that are temporarily unavailable. */
    fun committedHidden(previous: Set<String>, draft: List<String>, line: String): Set<String> =
        if (line !in draft) previous else (previous - draft.toSet()) + draft.drop(draft.indexOf(line) + 1)

    /** A provider that is not currently available keeps its place in the saved order. */
    fun preserveUnavailableOrder(previous: List<String>, edited: List<String>): List<String> {
        val result = edited.distinct().toMutableList()
        previous.forEachIndexed { index, id ->
            if (id == LEGACY_CARDS || id in result) return@forEachIndexed
            val next = previous.drop(index + 1).firstOrNull { it in result }
            val at = next?.let(result::indexOf) ?: result.size
            result.add(at, id)
        }
        return result
    }

    fun hidden(saved: Set<String>, packages: List<String>): Set<String> =
        if (LEGACY_CARDS in saved) saved - LEGACY_CARDS + packages.map(IslandPriorityEntries::providerId) else saved
}

/** Stable keys for independently visible elements outside the reorderable section list. */
internal enum class BriefPart(val id: String, val liveSource: String? = null) {
    CLOCK("clock"),
    DATE("date"),
    HEADER_BATTERY("header_battery"),
    SIGNAL("signal"),
    SOUND("sound"),
    NOTIFICATIONS("notifications"),
    HIDDEN_ITEMS("hidden_items"),
    LIVE_TIMER("live_timer", "timer"),
    LIVE_PROGRESS("live_progress", "progress"),
    LIVE_NAVIGATION("live_navigation", "navigation"),
    LIVE_TRAVEL("live_travel", "travel"),
    LIVE_CALL("live_call", "call"),
    LIVE_CAFFEINATE("live_caffeinate", "caffeinate"),
    LIVE_FLASHLIGHT("live_flashlight", "flashlight"),
    LIVE_HOTSPOT("live_hotspot", "hotspot");

    companion object {
        private val byLiveSource = entries.mapNotNull { part -> part.liveSource?.let { it to part } }.toMap()
        fun forLiveItem(key: String) = byLiveSource[key.substringBefore(':')]
    }
}

internal data class BriefContentVisibility(val hidden: Set<String> = emptySet()) {
    fun shows(part: BriefPart): Boolean = part.id !in hidden
    fun with(part: BriefPart, shown: Boolean) =
        copy(hidden = if (shown) hidden - part.id else hidden + part.id)
    fun bothListsEnabled() = shows(BriefPart.NOTIFICATIONS) && shows(BriefPart.HIDDEN_ITEMS)
    fun showsLive(key: String) = BriefPart.forLiveItem(key)?.let(::shows) ?: true
}

internal data class BriefLayout(
    val order: List<String>,
    val hidden: Set<String>,
    val shapes: Map<String, String>,
    val translucentCards: Boolean,
    val visibility: BriefContentVisibility = BriefContentVisibility(),
)
