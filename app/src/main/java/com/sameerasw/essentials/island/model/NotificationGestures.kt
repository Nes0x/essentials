package com.sameerasw.essentials.island.model

import com.sameerasw.essentials.data.repository.SettingsRepository

internal enum class PanelAction { DEFAULT, SELECTED, QUICK, ESSENTIALS, SYSTEM, OFF }

internal data class NotificationGestures(
    val panel: PanelAction = PanelAction.ESSENTIALS,
    val tap: PanelAction = PanelAction.DEFAULT,
    val hold: PanelAction = PanelAction.SELECTED,
    val swipe: PanelAction = PanelAction.DEFAULT,
    val edge: Int = 0,
    val right: Boolean = false,
    val belowStatusBar: Boolean = false,
) {
    fun resolve(action: PanelAction) = if (action == PanelAction.SELECTED) panel else action

    fun save(settings: SettingsRepository) {
        settings.putString(KEY, listOf(panel, tap, hold, swipe, edge, right, belowStatusBar).joinToString(","))
    }

    companion object {
        const val KEY = SettingsRepository.KEY_ISLAND_NOTIFICATION_GESTURES_V1
        val panels = listOf(PanelAction.QUICK, PanelAction.ESSENTIALS, PanelAction.SYSTEM)

        fun load(settings: SettingsRepository) = parse(settings.getString(KEY), settings.isIslandNotifHubPanelEnabled())

        fun parse(value: String?, legacyPanel: Boolean): NotificationGestures {
            val fields = value.orEmpty().split(',')
            fun action(index: Int) = PanelAction.entries.find { it.name == fields.getOrNull(index) }
            return NotificationGestures(
                action(0)?.takeIf { it in panels } ?: if (legacyPanel) PanelAction.QUICK else PanelAction.ESSENTIALS,
                action(1) ?: PanelAction.DEFAULT,
                action(2)?.takeUnless { it == PanelAction.DEFAULT } ?: PanelAction.SELECTED,
                action(3) ?: PanelAction.DEFAULT,
                fields.getOrNull(4)?.toIntOrNull()?.coerceIn(0, 100) ?: 0,
                fields.getOrNull(5) == "true",
                fields.getOrNull(6) == "true",
            )
        }
    }
}
