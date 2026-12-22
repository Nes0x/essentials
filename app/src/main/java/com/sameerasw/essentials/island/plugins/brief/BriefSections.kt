package com.sameerasw.essentials.island.plugins.brief

import com.sameerasw.essentials.island.model.IslandPriorityEntries

object BriefSections {
    const val BATTERY = "battery"
    const val CALENDAR = "calendar"
    const val SQUARES = "squares"
    const val LIVE = "live"

    // Saved by builds that kept every plugin card in one section
    private const val LEGACY_CARDS = "cards"

    val SHAREABLE = setOf(BATTERY, CALENDAR, LIVE, LEGACY_CARDS)

    fun ordered(saved: List<String>, packages: List<String>): List<String> {
        val providers = packages.map(IslandPriorityEntries::providerId)
        val defaults = listOf(BATTERY, LIVE) + providers + CALENDAR
        val result = saved.flatMap { if (it == LEGACY_CARDS) providers else listOf(it) }
            .filter { it in defaults }
            .distinct()
            .toMutableList()
        if (result.isEmpty()) return defaults
        defaults.filterNot { it in result }.forEach { id ->
            when {
                id == BATTERY -> result.add(0, id)
                id == CALENDAR -> result.add(id)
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

    fun hidden(saved: Set<String>, packages: List<String>): Set<String> =
        if (LEGACY_CARDS in saved) saved - LEGACY_CARDS + packages.map(IslandPriorityEntries::providerId) else saved
}

internal data class BriefLayout(
    val order: List<String>,
    val hidden: Set<String>,
    val shapes: Map<String, String>,
    val translucentCards: Boolean,
)
