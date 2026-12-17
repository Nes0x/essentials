package com.sameerasw.essentials.domain

object StatusBarIconBlacklistPolicy {
    fun isMotorolaManufacturer(manufacturer: String?): Boolean =
        manufacturer.equals("motorola", ignoreCase = true)

    fun shouldHideMotorolaIms(
        iconControlEnabled: Boolean,
        hideRequested: Boolean,
        wasPresentBeforeEssentials: Boolean,
        hideOverride: Boolean? = null,
    ): Boolean =
        when {
            !iconControlEnabled -> wasPresentBeforeEssentials
            else -> hideOverride ?: hideRequested
        }

    fun reconcile(
        currentBlacklist: String?,
        managedNames: Set<String>,
        desiredNames: Set<String>,
    ): String? {
        val retained =
            currentBlacklist
                .orEmpty()
                .split(',')
                .map(String::trim)
                .filter { it.isNotEmpty() && it !in managedNames }
        val retainedNames = retained.toSet()
        val desired =
            desiredNames
                .filter { it in managedNames && it !in retainedNames }
                .sorted()
        return (retained + desired).joinToString(",").takeIf { it.isNotEmpty() }
    }
}
