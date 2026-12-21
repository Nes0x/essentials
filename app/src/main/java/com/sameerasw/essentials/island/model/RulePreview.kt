package com.sameerasw.essentials.island.model

internal data class PreviewScreen(val landscape: Boolean, val fullscreen: Boolean)
internal data class PreviewSource(val group: String, val source: String?, val foreground: String?)

internal data class RulePreviewInput(
    val selection: PreviewSource,
    val screen: PreviewScreen,
    val title: String = "",
    val body: String = "",
) {
    val group get() = selection.group
    val source get() = selection.source
    val foreground get() = selection.foreground
}

internal data class RulePreviewResult(
    val style: Presentation,
    val name: String?,
    val grouping: NotificationGrouping = NotificationGrouping.DEFAULT,
    val options: NotificationOptions = NotificationOptions.Default,
)
