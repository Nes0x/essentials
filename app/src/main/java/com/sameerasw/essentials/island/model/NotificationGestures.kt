package com.sameerasw.essentials.island.model

import com.sameerasw.essentials.data.repository.SettingsRepository

internal enum class PanelAction { DEFAULT, SELECTED, QUICK, ESSENTIALS, SYSTEM, OFF }

internal data class NotificationGestures(
    val panel: PanelAction = PanelAction.ESSENTIALS,
    val hold: PanelAction = PanelAction.SELECTED,
    val edge: Int = 0,
    val right: Boolean = false,
    val belowStatusBar: Boolean = false,
) {
    fun resolve(action: PanelAction) = if (action == PanelAction.SELECTED) panel else action

    fun interceptsEdge(fullscreen: Boolean, disableInFullscreen: Boolean) =
        edge > 0 && panel != PanelAction.SYSTEM && !(fullscreen && disableInFullscreen)

    // Keep the retired tap and swipe slots for readers of the v1 preference.
    fun encode(): String =
        listOf(panel, PanelAction.DEFAULT, hold, PanelAction.DEFAULT, edge, right, belowStatusBar).joinToString(",")

    fun save(settings: SettingsRepository) {
        settings.putString(KEY, encode())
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
                action(2)?.takeUnless { it == PanelAction.DEFAULT } ?: PanelAction.SELECTED,
                fields.getOrNull(4)?.toIntOrNull()?.coerceIn(0, 100) ?: 0,
                fields.getOrNull(5) == "true",
                fields.getOrNull(6) == "true",
            )
        }
    }
}
