package com.sameerasw.essentials.island.model

import java.util.Base64

internal enum class NotificationTextField { TITLE, BODY, TITLE_OR_BODY }
internal enum class NotificationTextMatch { CONTAINS, EXACT }
internal enum class NotificationGrouping(val flag: String?) {
    DEFAULT(null), GROUP("GROUP_NOTIFICATIONS"), SEPARATE("SEPARATE_NOTIFICATIONS"),
}
internal const val NOTIFICATION_RULE_TEXT_LIMIT = 256
internal const val NOTIFICATION_RULE_GROUP = "notifications"
internal const val PROVIDER_RULE_GROUP = "remote_providers"
internal const val PROVIDER_RULE_ITEM_ID_LIMIT = 64
internal const val RULE_NAME_LIMIT = 80

internal enum class ProviderSurface { PILL, LINE, EXPANDED, BRIEF }
internal data class ProviderRuleItem(val id: String, val surfaces: Set<ProviderSurface>)

// Treat the first snapshot as a baseline, including after a reconnect.
internal fun newProviderItemKeys(previous: Set<String>?, current: Set<String>): Set<String> =
    if (previous == null) emptySet() else current - previous

private fun encodeRuleText(value: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(value.encodeToByteArray())

private fun decodeRuleText(value: String, limit: Int): String? {
    if (value.length > limit * 4) return null
    return runCatching { Base64.getUrlDecoder().decode(value).decodeToString(throwOnInvalidSequence = true) }
        .getOrNull()?.takeIf { it.isNotBlank() && it.length <= limit && it.none(Char::isISOControl) }
}

internal class NotificationContent(val title: String, val body: String)

internal data class NotificationTextCondition(
    val field: NotificationTextField,
    val match: NotificationTextMatch,
    val query: String,
) {
    fun matches(content: NotificationContent): Boolean {
        fun matches(value: String) = when (match) {
            NotificationTextMatch.CONTAINS -> value.contains(query, ignoreCase = true)
            NotificationTextMatch.EXACT -> value.trim().equals(query, ignoreCase = true)
        }
        return when (field) {
            NotificationTextField.TITLE -> matches(content.title)
            NotificationTextField.BODY -> matches(content.body)
            NotificationTextField.TITLE_OR_BODY -> matches(content.title) || matches(content.body)
        }
    }

    fun encode(): String =
        "TEXT:${field.name}:${match.name}:" + Base64.getUrlEncoder().withoutPadding().encodeToString(query.toByteArray())

    companion object {
        fun read(flag: String): NotificationTextCondition? {
            val parts = flag.split(':')
            if (parts.size != 4 || parts[3].length > NOTIFICATION_RULE_TEXT_LIMIT * 4) return null
            val field = NotificationTextField.entries.firstOrNull { it.name == parts[1] } ?: return null
            val match = NotificationTextMatch.entries.firstOrNull { it.name == parts[2] } ?: return null
            val query = runCatching { Base64.getUrlDecoder().decode(parts[3]).decodeToString(throwOnInvalidSequence = true) }
                .getOrNull()?.trim()?.takeIf { it.isNotEmpty() && it.length <= NOTIFICATION_RULE_TEXT_LIMIT } ?: return null
            return NotificationTextCondition(field, match, query)
        }
    }
}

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
    val notificationText: NotificationTextCondition? = null,
    val providerItemId: String? = null,
    val providerSurface: ProviderSurface? = null,
) {
    val screenModes = setOf(mode) + additionalModes
    val groups = group.ruleValues()
    val includesNotifications get() = groups.isEmpty() || NOTIFICATION_RULE_GROUP in groups
    val sources = source.ruleValues()
    val foregroundApps = foreground.ruleValues()
    val targetsProviderItem get() = providerItemId != null || providerSurface != null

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
    val grouping: NotificationGrouping = NotificationGrouping.DEFAULT,
    val options: NotificationOptions = NotificationOptions.Default,
    val name: String? = null,
) {
    fun encode(): String = with(target) {
        val flags = if (exceptions == allVisibilityExceptions) listOf("SHOW")
            else VisibilityException.entries.filter { it in exceptions }.map { it.flag }
        (listOf(
            screenModes.sortedBy { it.ordinal }.joinToString(",") { it.name },
            group, source, foreground, presentation.name,
        ) +
            flags + (if (!enabled) listOf("OFF") else emptyList()) + listOfNotNull(
                notificationText?.encode(), grouping.flag, options.encode(),
                providerItemId?.let { "ID:" + encodeRuleText(it) },
                providerSurface?.let { "KIND:" + it.name },
                name?.let { "NAME:" + encodeRuleText(it) },
            )).joinToString("|")
    }

    companion object {
        fun read(value: String?): List<DisplayRule> = value.orEmpty().lineSequence().mapNotNull { line ->
            val fields = line.split('|')
            if (fields.size < 5) return@mapNotNull null
            val views = fields.drop(5).filter { it.startsWith("VIEW:") }
            if (views.size > 1) return@mapNotNull null
            val options = if (views.isEmpty()) NotificationOptions.Default
                else NotificationOptions.read(views.single()) ?: return@mapNotNull null
            val extra = fields.drop(5)
            val ids = extra.filter { it.startsWith("ID:") }
            val kinds = extra.filter { it.startsWith("KIND:") }
            val names = extra.filter { it.startsWith("NAME:") }
            if (ids.size > 1 || kinds.size > 1 || names.size > 1) return@mapNotNull null
            val providerItemId = ids.firstOrNull()?.let {
                decodeRuleText(it.removePrefix("ID:"), PROVIDER_RULE_ITEM_ID_LIMIT) ?: return@mapNotNull null
            }
            val providerSurface = kinds.firstOrNull()?.let { flag ->
                ProviderSurface.entries.firstOrNull { it.name == flag.removePrefix("KIND:") } ?: return@mapNotNull null
            }
            val name = names.firstOrNull()?.let {
                decodeRuleText(it.removePrefix("NAME:"), RULE_NAME_LIMIT) ?: return@mapNotNull null
            }
            val flags = extra.filterNot {
                it.startsWith("TEXT:") || it.startsWith("VIEW:") || it.startsWith("ID:") ||
                    it.startsWith("KIND:") || it.startsWith("NAME:")
            }
            val textFlags = fields.drop(5).filter { it.startsWith("TEXT:") }
            if (textFlags.size > 1) return@mapNotNull null
            val notificationText = textFlags.firstOrNull()?.let {
                NotificationTextCondition.read(it) ?: return@mapNotNull null
            }
            val groupingFlags = NotificationGrouping.entries.filter { it.flag != null && it.flag in flags }
            if (groupingFlags.size > 1) return@mapNotNull null
            val validFlags = VisibilityException.entries.map { it.flag } + listOf("SHOW", "OFF") +
                NotificationGrouping.entries.mapNotNull { it.flag }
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
            val target = RuleTarget(ScreenMode.ALWAYS, group, source, foreground, notificationText = notificationText,
                providerItemId = providerItemId, providerSurface = providerSurface).withScreenModes(modes)
            if (target.targetsProviderItem && target.groups != setOf(PROVIDER_RULE_GROUP)) return@mapNotNull null
            if (providerItemId != null && target.sources.size != 1) return@mapNotNull null
            if (notificationText != null && !target.includesNotifications) return@mapNotNull null
            val grouping = groupingFlags.singleOrNull() ?: NotificationGrouping.DEFAULT
            if ((grouping != NotificationGrouping.DEFAULT || views.isNotEmpty()) && !target.includesNotifications) return@mapNotNull null
            DisplayRule(target, style, exceptions, enabled = "OFF" !in flags, grouping = grouping, options = options, name = name)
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
        .thenByDescending { it.target.providerItemId != null }
        .thenByDescending { it.target.providerSurface != null }
        .thenByDescending { it.target.foreground.isNotEmpty() }
        .thenByDescending { it.target.notificationText != null }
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
    fun defersOwnerNotification(
        source: String, foreground: String?, landscape: Boolean, fullscreen: Boolean, hiding: IslandHiding,
        notification: NotificationContent? = null,
    ): Boolean =
        hiding.hidesOwner("notifications", source, foreground) &&
            resolve(NOTIFICATION_RULE_GROUP, source, foreground, landscape, fullscreen, hiding, notification) == Presentation.HIDDEN &&
            resolve(NOTIFICATION_RULE_GROUP, source, foreground, landscape, fullscreen, hiding.copy(owner = false), notification) != Presentation.HIDDEN

    // A user request bypasses automatic screen suppression only. Explicit Hide and owner rules still win.
    fun manualNotification(
        source: String, foreground: String?, landscape: Boolean, fullscreen: Boolean,
        hiding: IslandHiding, content: NotificationContent,
    ) = resolve(NOTIFICATION_RULE_GROUP, source, foreground, landscape, fullscreen,
        hiding.copy(landscape = false, fullscreen = false), content)

    fun notificationOptions(
        source: String?, foreground: String?, landscape: Boolean, fullscreen: Boolean, notification: NotificationContent,
    ): NotificationOptions {
        var result = NotificationOptions.Default
        for (rule in activeRules(landscape, fullscreen)) {
            if (rule.presentation == Presentation.HIDDEN || rule.options == NotificationOptions.Default) continue
            if (rule.target.matches(NOTIFICATION_RULE_GROUP, source, foreground, notification)) {
                result = result.withFallback(rule.options)
            }
        }
        return result
    }

    fun notificationGrouping(
        source: String?, foreground: String?, landscape: Boolean, fullscreen: Boolean, notification: NotificationContent,
    ): NotificationGrouping = activeRules(landscape, fullscreen).firstOrNull {
        it.presentation != Presentation.HIDDEN && it.grouping != NotificationGrouping.DEFAULT &&
            it.target.matches(NOTIFICATION_RULE_GROUP, source, foreground, notification)
    }?.grouping ?: NotificationGrouping.DEFAULT

    private fun RuleTarget.matches(
        group: String, source: String?, foreground: String?, notification: NotificationContent?,
        providerItem: ProviderRuleItem? = null,
    ): Boolean =
        sources.matchesRuleValue(source) &&
            foregroundApps.matchesRuleValue(foreground) &&
            groups.matchesRuleValue(group) &&
            (!targetsProviderItem || (group == PROVIDER_RULE_GROUP && providerItem != null &&
                (providerItemId == null || (sources.size == 1 && providerItem.id == providerItemId)) &&
                (providerSurface == null || providerSurface in providerItem.surfaces))) &&
            (notificationText == null ||
                (group == NOTIFICATION_RULE_GROUP && notification != null && notificationText.matches(notification)))

    // Brief cards are already inside a manually opened surface. Only explicit
    // item-level visibility rules may change their presence, never their layout.
    fun showsProviderBriefCard(source: String, foreground: String?, landscape: Boolean, fullscreen: Boolean, id: String): Boolean {
        val item = ProviderRuleItem(id, setOf(ProviderSurface.BRIEF))
        return activeRules(landscape, fullscreen).firstOrNull {
            it.target.targetsProviderItem && (it.presentation == Presentation.NORMAL || it.presentation == Presentation.HIDDEN) &&
                it.target.matches(PROVIDER_RULE_GROUP, source, foreground, null, item)
        }?.presentation != Presentation.HIDDEN
    }

    fun providerArrival(
        source: String, foreground: String?, landscape: Boolean, fullscreen: Boolean,
        hiding: IslandHiding, item: ProviderRuleItem,
    ): Presentation? {
        val rule = activeRules(landscape, fullscreen).firstOrNull {
            it.target.matches(PROVIDER_RULE_GROUP, source, foreground, null, item)
        } ?: return null
        if (!rule.target.targetsProviderItem) return null  // Preserve the request-only behavior of older rules.
        val style = resolvePresentation(rule, PROVIDER_RULE_GROUP, source, foreground, landscape, fullscreen, hiding)
        return style.takeIf {
            (it == Presentation.EXPANDED && ProviderSurface.EXPANDED in item.surfaces) ||
                (it == Presentation.LINE && ProviderSurface.LINE in item.surfaces)
        }
    }

    fun preview(input: RulePreviewInput, hiding: IslandHiding): RulePreviewResult = with(input) {
        val content = if (group == NOTIFICATION_RULE_GROUP) NotificationContent(title, body) else null
        val match = activeRules(screen.landscape, screen.fullscreen).firstOrNull {
            it.target.matches(group, source, foreground, content)
        }
        val style = resolvePresentation(match, group, source, foreground, screen.landscape, screen.fullscreen, hiding)
        if (content == null || style == Presentation.HIDDEN) return RulePreviewResult(style, match?.name)
        RulePreviewResult(
            style, match?.name,
            notificationGrouping(source, foreground, screen.landscape, screen.fullscreen, content),
            notificationOptions(source, foreground, screen.landscape, screen.fullscreen, content),
        )
    }

    fun resolve(
        group: String,
        source: String?,
        foreground: String?,
        landscape: Boolean,
        fullscreen: Boolean,
        hiding: IslandHiding = IslandHiding(),
        notification: NotificationContent? = null,
        providerItem: ProviderRuleItem? = null,
    ): Presentation {
        val match = activeRules(landscape, fullscreen).firstOrNull {
            it.target.matches(group, source, foreground, notification, providerItem)
        }
        return resolvePresentation(match, group, source, foreground, landscape, fullscreen, hiding)
    }

    private fun resolvePresentation(
        match: DisplayRule?, group: String, source: String?, foreground: String?,
        landscape: Boolean, fullscreen: Boolean, hiding: IslandHiding,
    ): Presentation {
        val remaining = if (match == null || match.exceptions.isEmpty()) hiding else hiding.allowing(match.exceptions)
        if (remaining.hidesScreen(landscape, fullscreen) || remaining.hidesOwner(group, source, foreground)) {
            return Presentation.HIDDEN
        }
        return match?.presentation ?: Presentation.NORMAL
    }
}
