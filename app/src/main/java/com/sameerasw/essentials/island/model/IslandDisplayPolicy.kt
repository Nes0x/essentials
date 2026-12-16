package com.sameerasw.essentials.island.model

internal enum class Presentation { NORMAL, EXPANDED, LINE, COMPACT, COMPACT_INLINE, HIDDEN }

internal fun Presentation.useNotificationBubble(enabled: Boolean) = enabled && this == Presentation.COMPACT
internal enum class ScreenMode(val specificity: Int) {
    ALWAYS(0), PORTRAIT(1), LANDSCAPE(1), WINDOWED(2), FULLSCREEN(2),
    BOTH(3), FULL_PORTRAIT(3), WINDOWED_PORTRAIT(3), WINDOWED_LANDSCAPE(3),
}

internal data class RuleTarget(
    val mode: ScreenMode,
    val group: String = "",
    val source: String = "",
    val foreground: String = "",
    val additionalModes: Set<ScreenMode> = emptySet(),
) {
    val screenModes = setOf(mode) + additionalModes
    val groups = group.ruleValues()
    val includesNotifications get() = groups.isEmpty() || "notifications" in groups
    val sources = source.ruleValues()
    val foregroundApps = foreground.ruleValues()

    fun withScreenModes(selected: Set<ScreenMode>): RuleTarget {
        val modes = selected.filterNot { it == ScreenMode.ALWAYS }.sortedBy { it.ordinal }
        return copy(
            mode = if (ScreenMode.ALWAYS in selected) ScreenMode.ALWAYS else modes.firstOrNull() ?: ScreenMode.ALWAYS,
            additionalModes = if (ScreenMode.ALWAYS in selected) emptySet() else modes.drop(1).toSet(),
        )
    }
}

// Empty means unrestricted; commas cannot occur in package names or built-in group IDs.
private fun String.ruleValues(): Set<String> = if (isEmpty()) emptySet() else split(',').toSet()
internal fun Set<String>.encodeRuleValues(): String = filter { it.isNotEmpty() }.sorted().joinToString(",")
private fun Set<String>.matchesRuleValue(value: String?) = isEmpty() || value in this

private fun parseRuleValues(value: String): String? {
    if (value.isEmpty()) return ""
    val tokens = value.split(',')
    if (tokens.any { it.isBlank() || it != it.trim() }) return null
    return tokens.toSet().encodeRuleValues()
}

internal enum class VisibilityException(val flag: String) {
    LANDSCAPE("SHOW_LANDSCAPE"),
    FULLSCREEN("SHOW_FULLSCREEN"),
    OWNER("SHOW_OWNER"),
}

internal val allVisibilityExceptions = VisibilityException.entries.toSet()

internal data class DisplayRule(
    val target: RuleTarget,
    val presentation: Presentation,
    val exceptions: Set<VisibilityException> = emptySet(),
    val enabled: Boolean = true,
) {
    fun encode(): String = with(target) {
        val flags = if (exceptions == allVisibilityExceptions) listOf("SHOW")
            else VisibilityException.entries.filter { it in exceptions }.map { it.flag }
        (listOf(
            screenModes.sortedBy { it.ordinal }.joinToString(",") { it.name },
            group, source, foreground, presentation.name,
        ) +
            flags + if (!enabled) listOf("OFF") else emptyList()).joinToString("|")
    }

    companion object {
        fun read(value: String?): List<DisplayRule> = value.orEmpty().lineSequence().mapNotNull { line ->
            val fields = line.split('|')
            if (fields.size < 5) return@mapNotNull null
            val flags = fields.drop(5)
            val validFlags = VisibilityException.entries.map { it.flag } + listOf("SHOW", "OFF")
            if (flags.any { it !in validFlags } || flags.distinct().size != flags.size) return@mapNotNull null
            val exceptions = if ("SHOW" in flags) allVisibilityExceptions
                else VisibilityException.entries.filter { it.flag in flags }.toSet()
            val modes = fields[0].split(',').map { token ->
                ScreenMode.entries.find { it.name == token } ?: return@mapNotNull null
            }.toSet()
            // Reject mixed wildcard selections instead of silently broadening imported rules.
            if (ScreenMode.ALWAYS in modes && modes.size > 1) return@mapNotNull null
            val group = parseRuleValues(fields[1]) ?: return@mapNotNull null
            val source = parseRuleValues(fields[2]) ?: return@mapNotNull null
            val foreground = parseRuleValues(fields[3]) ?: return@mapNotNull null
            val style = Presentation.entries.find { it.name == fields[4] } ?: return@mapNotNull null
            val target = RuleTarget(ScreenMode.ALWAYS, group, source, foreground).withScreenModes(modes)
            DisplayRule(target, style, exceptions, enabled = "OFF" !in flags)
        }.distinctBy { it.target }.toList()
    }
}

// The published application ID spells "integration" as "intergration".
private const val TASKER_ISLAND_PACKAGE = "pl.nes0x.taskerislandintergration"

internal data class IslandHiding(
    val landscape: Boolean = false,
    val fullscreen: Boolean = false,
    val owner: Boolean = false,
    val mediaOwner: Boolean = false,
    val navigationOwner: Boolean = false,
) {
    fun hidesScreen(inLandscape: Boolean, inFullscreen: Boolean) =
        (landscape && inLandscape) || (fullscreen && inFullscreen)

    fun allowing(exceptions: Set<VisibilityException>) = copy(
        landscape = landscape && VisibilityException.LANDSCAPE !in exceptions,
        fullscreen = fullscreen && VisibilityException.FULLSCREEN !in exceptions,
        owner = owner && VisibilityException.OWNER !in exceptions,
        mediaOwner = mediaOwner && VisibilityException.OWNER !in exceptions,
        navigationOwner = navigationOwner && VisibilityException.OWNER !in exceptions,
    )

    fun hidesOwner(group: String, source: String?, foreground: String?) =
        !source.isNullOrEmpty() && source == foreground &&
            !(group == "remote_providers" && source == TASKER_ISLAND_PACKAGE) &&
            (owner || (mediaOwner && group == "media") || (navigationOwner && group == "navigation"))
}

private fun ScreenMode.matchesScreen(landscape: Boolean, fullscreen: Boolean) = when (this) {
    ScreenMode.ALWAYS -> true
    ScreenMode.PORTRAIT -> !landscape
    ScreenMode.LANDSCAPE -> landscape
    ScreenMode.WINDOWED -> !fullscreen
    ScreenMode.FULLSCREEN -> fullscreen
    ScreenMode.BOTH -> landscape && fullscreen
    ScreenMode.FULL_PORTRAIT -> !landscape && fullscreen
    ScreenMode.WINDOWED_PORTRAIT -> !landscape && !fullscreen
    ScreenMode.WINDOWED_LANDSCAPE -> landscape && !fullscreen
}

private fun RuleTarget.matchingSpecificity(landscape: Boolean, fullscreen: Boolean): Int =
    screenModes.maxOf { if (it.matchesScreen(landscape, fullscreen)) it.specificity else -1 }

internal class IslandDisplayPolicy(rules: List<DisplayRule>) {
    private val priority = compareByDescending<DisplayRule> { it.target.source.isNotEmpty() }
        .thenByDescending { it.target.foreground.isNotEmpty() }
        .thenByDescending { it.target.group.isNotEmpty() }

    // Display order uses the most specific selected mode. Actual priority depends
    // on the matching mode, not unrelated alternatives in the same rule.
    val ordered = rules.sortedWith(priority.thenByDescending { rule ->
        rule.target.screenModes.maxOf { it.specificity }
    })

    // Precompute the four possible screen states. Stable sorting preserves the
    // original saved order for equal priorities, just as with single-value rules.
    private val screenOrders = Array(4) { index ->
        val landscape = index and 2 != 0
        val fullscreen = index and 1 != 0
        rules.filter { it.enabled && it.target.matchingSpecificity(landscape, fullscreen) >= 0 }
            .sortedWith(priority.thenByDescending { it.target.matchingSpecificity(landscape, fullscreen) })
    }

    private fun activeRules(landscape: Boolean, fullscreen: Boolean) =
        screenOrders[(if (landscape) 2 else 0) + (if (fullscreen) 1 else 0)]

    // Sources are known only after plugins start. Keep the host alive only when
    // one candidate covers every active screen restriction. Never combine exceptions
    // from different rules; the winning rule still filters each individual item.
    fun canShowException(foreground: String?, landscape: Boolean, fullscreen: Boolean, hiding: IslandHiding): Boolean =
        hiding.hidesScreen(landscape, fullscreen) && activeRules(landscape, fullscreen).any { rule ->
            rule.exceptions.isNotEmpty() && rule.presentation != Presentation.HIDDEN &&
                rule.target.foregroundApps.matchesRuleValue(foreground) &&
                !hiding.allowing(rule.exceptions).hidesScreen(landscape, fullscreen)
        }

    // Only postpone arrivals hidden by the source-app preference, never explicit Hide rules
    // or other screen/privacy restrictions.
    fun defersOwnerNotification(source: String, foreground: String?, landscape: Boolean, fullscreen: Boolean, hiding: IslandHiding): Boolean =
        hiding.hidesOwner("notifications", source, foreground) &&
            resolve("notifications", source, foreground, landscape, fullscreen, hiding) == Presentation.HIDDEN &&
            resolve("notifications", source, foreground, landscape, fullscreen, hiding.copy(owner = false)) != Presentation.HIDDEN

    fun resolve(
        group: String,
        source: String?,
        foreground: String?,
        landscape: Boolean,
        fullscreen: Boolean,
        hiding: IslandHiding = IslandHiding(),
    ): Presentation {
        val match = activeRules(landscape, fullscreen).firstOrNull {
            val target = it.target
            target.sources.matchesRuleValue(source) &&
                target.foregroundApps.matchesRuleValue(foreground) &&
                target.groups.matchesRuleValue(group)
        }
        val remaining = if (match == null || match.exceptions.isEmpty()) hiding else hiding.allowing(match.exceptions)
        if (remaining.hidesScreen(landscape, fullscreen) || remaining.hidesOwner(group, source, foreground)) {
            return Presentation.HIDDEN
        }
        return match?.presentation ?: Presentation.NORMAL
    }
}
