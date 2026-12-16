package com.sameerasw.essentials.domain

import android.content.Context
import android.content.SharedPreferences
import com.sameerasw.essentials.domain.diy.Automation
import com.sameerasw.essentials.domain.diy.DIYRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Device-local section availability, independent of toolbar ordering.
 * DIY can be paused; other sections are menu-only until safe runtime suspension is supported.
 */
object ModulePreferences {
    internal const val PREFS = "optional_modules_prefs"
    private const val KEY = "disabled_tabs"
    private var prefs: SharedPreferences? = null
    private val _disabledTabs = MutableStateFlow<Set<DIYTabs>>(emptySet())
    val disabledTabs = _disabledTabs.asStateFlow()

    private fun knownTabs(names: Set<String>) = DIYTabs.MOVABLE.filterTo(mutableSetOf()) { it.name in names }

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val names = prefs?.getStringSet(KEY, emptySet()).orEmpty()
        _disabledTabs.value = knownTabs(names)
    }

    internal fun updateNames(saved: Set<String>, tab: DIYTabs, enabled: Boolean): Set<String> =
        when {
            tab !in DIYTabs.MOVABLE -> saved
            enabled -> saved - tab.name
            else -> saved + tab.name
        }

    fun setEnabled(context: Context, tab: DIYTabs, enabled: Boolean) {
        init(context)
        val store = checkNotNull(prefs)
        // Keep IDs added by newer versions when changing a single tab.
        val saved = store.getStringSet(KEY, emptySet()).orEmpty()
        val updated = updateNames(saved, tab, enabled)
        if (updated == saved) return
        store.edit().putStringSet(KEY, updated).apply()
        _disabledTabs.value = knownTabs(updated)
        if (tab == DIYTabs.FREEZE) {
            ModuleManager.refreshVisibility()
            ModuleManager.refreshFavorites(context.applicationContext)
        }
        if (tab == DIYTabs.DIY) {
            DIYRepository.init(context)
            DIYRepository.refreshModuleState()
            com.sameerasw.essentials.utils.ServiceUtils.refreshAppDetection(context.applicationContext)
        }
    }

    fun runtimeAutomations(saved: List<Automation>, disabled: Set<DIYTabs>): List<Automation> =
        if (DIYTabs.DIY in disabled) emptyList() else saved
}
