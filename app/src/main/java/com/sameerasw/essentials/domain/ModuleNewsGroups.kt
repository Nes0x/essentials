package com.sameerasw.essentials.domain

/** One overview row per module, even when both release sources updated it. */
internal data class ModuleNewsGroup(val key: String, val changes: List<ModuleNewsEntry>) {
    val latest: ModuleNewsEntry get() = changes.first()

    fun unread(read: Set<String>): List<ModuleNewsEntry> = ModuleNews.unread(read, changes)

    fun summary(read: Set<String>): ModuleNewsEntry =
        changes.firstOrNull { it.id !in read } ?: latest
}

internal fun moduleNewsGroups(catalog: List<ModuleNewsEntry>, read: Set<String>): List<ModuleNewsGroup> =
    catalog.asReversed().groupBy { entry ->
        entry.tab?.let { "tab:${it.name}" } ?: "feature:${checkNotNull(entry.featureId)}"
    }.map { (key, changes) ->
        ModuleNewsGroup(key, changes)
    }.sortedByDescending { group -> group.changes.any { it.id !in read } }
