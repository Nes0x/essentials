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
    private const val PREFS = "optional_modules_prefs"
    private const val KEY = "disabled_tabs"
    private var prefs: SharedPreferences? = null
    private val _disabledTabs = MutableStateFlow<Set<DIYTabs>>(emptySet())
    val disabledTabs = _disabledTabs.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val names = prefs?.getStringSet(KEY, emptySet()).orEmpty()
        _disabledTabs.value = DIYTabs.MOVABLE.filter { it.name in names }.toSet()
    }

    fun setEnabled(context: Context, tab: DIYTabs, enabled: Boolean) {
        if (tab !in DIYTabs.MOVABLE) return
        init(context)
        val updated = if (enabled) _disabledTabs.value - tab else _disabledTabs.value + tab
        prefs?.edit()?.putStringSet(KEY, updated.map { it.name }.toSet())?.apply()
        _disabledTabs.value = updated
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
