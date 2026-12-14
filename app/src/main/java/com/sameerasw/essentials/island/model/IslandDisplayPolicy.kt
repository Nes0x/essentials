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
)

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
        (listOf(mode.name, group, source, foreground, presentation.name) +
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
            val mode = ScreenMode.entries.find { it.name == fields[0] } ?: return@mapNotNull null
            val style = Presentation.entries.find { it.name == fields[4] } ?: return@mapNotNull null
            DisplayRule(RuleTarget(mode, fields[1], fields[2], fields[3]), style, exceptions, enabled = "OFF" !in flags)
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

private fun RuleTarget.matchesScreen(landscape: Boolean, fullscreen: Boolean) = when (mode) {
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

internal class IslandDisplayPolicy(rules: List<DisplayRule>) {
    // The editor displays this same order. First match wins, including NORMAL.
    val ordered = rules.sortedWith(
        compareByDescending<DisplayRule> { it.target.source.isNotEmpty() }
            .thenByDescending { it.target.foreground.isNotEmpty() }
            .thenByDescending { it.target.group.isNotEmpty() }
            .thenByDescending { it.target.mode.specificity },
    )

    private val showingExceptions = ordered.filter { it.enabled && it.exceptions.isNotEmpty() && it.presentation != Presentation.HIDDEN }

    // Sources are known only after plugins start. Keep the host alive only when
    // one candidate covers every active screen restriction. Never combine exceptions
    // from different rules; the winning rule still filters each individual item.
    fun canShowException(foreground: String?, landscape: Boolean, fullscreen: Boolean, hiding: IslandHiding): Boolean =
        hiding.hidesScreen(landscape, fullscreen) && showingExceptions.any { rule ->
            (rule.target.foreground.isEmpty() || rule.target.foreground == foreground) &&
                rule.target.matchesScreen(landscape, fullscreen) &&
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
        val match = ordered.firstOrNull {
            val target = it.target
            it.enabled && (target.source.isEmpty() || target.source == source) &&
                (target.foreground.isEmpty() || target.foreground == foreground) &&
                (target.group.isEmpty() || target.group == group) &&
                target.matchesScreen(landscape, fullscreen)
        }
        val remaining = hiding.allowing(match?.exceptions.orEmpty())
        if (remaining.hidesScreen(landscape, fullscreen) || remaining.hidesOwner(group, source, foreground)) {
            return Presentation.HIDDEN
        }
        return match?.presentation ?: Presentation.NORMAL
    }
}
