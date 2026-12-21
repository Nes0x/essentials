package com.sameerasw.essentials.services

internal data class NativeNotificationGroup(
    val key: String,
    val group: String,
    val summary: Boolean,
    val payload: List<String> = emptyList(),
)

/** A known group header is not a new alert when its last child leaves the list. */
internal class DismissedGroupSummaries {
    private val byKey = LinkedHashMap<String, NativeNotificationGroup>()

    @Synchronized
    fun remember(
        dismissed: Collection<NativeNotificationGroup>,
        active: List<NativeNotificationGroup>,
    ): List<String> {
        val affectedGroups = dismissed.filterNot { it.summary }.mapTo(hashSetOf()) { it.group }
        return active.filter { it.summary && it.group in affectedGroups }.map { summary ->
            byKey.remove(summary.key)
            byKey[summary.key] = summary
            if (byKey.size > 128) byKey.remove(byKey.keys.first())
            summary.key
        }
    }

    @Synchronized
    fun isSuppressed(summary: NativeNotificationGroup): Boolean {
        if (!summary.summary) return false
        val original = byKey[summary.key] ?: return false
        if (original.group != summary.group) return false
        // Do not suppress a new standalone message which reuses the same summary key.
        return summary.payload == original.payload ||
            summary.payload.any { countLabel.matches(it) } &&
            (summary.payload - original.payload.toSet()).all { countLabel.matches(it) }
    }

    private val countLabel = Regex(
        """\p{Nd}+(?:\s+(?:(?:new|nowe|nowych)\s+)?(?:notifications?|powiadomienia|powiadomienie|powiadomień))?""",
        RegexOption.IGNORE_CASE,
    )

    @Synchronized
    fun forget(key: String) {
        byKey.remove(key)
    }

    @Synchronized
    fun clear() {
        byKey.clear()
    }
}
