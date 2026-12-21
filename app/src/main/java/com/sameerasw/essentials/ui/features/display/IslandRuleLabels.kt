package com.sameerasw.essentials.ui.features.display

import android.content.res.Resources
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.model.*

internal class IslandRuleLabels(private val resources: Resources) {
    val groups = mapOf(
        "" to resources.getString(R.string.island_rule_whole),
        "brief" to resources.getString(R.string.island_brief_title),
        PROVIDER_RULE_GROUP to resources.getString(R.string.island_rule_remote),
        "calls" to resources.getString(R.string.island_show_calls_title),
        "live_updates" to resources.getString(R.string.island_progress_notifications_title),
        "notifications" to resources.getString(R.string.island_section_notifications),
        "time" to resources.getString(R.string.island_show_time_title),
        "battery" to resources.getString(R.string.island_show_battery_title),
        "flashlight" to resources.getString(R.string.feat_flashlight_title),
        "timer" to resources.getString(R.string.island_show_timers_title),
        "media" to resources.getString(R.string.duo_show_media_title),
        "conscious_gate" to resources.getString(R.string.feat_conscious_gate_title),
        "caffeinate" to resources.getString(R.string.feat_caffeinate_title),
        "travel" to resources.getString(R.string.feat_location_reached_title),
        "calendar" to resources.getString(R.string.status_glance_show_calendar_title),
        "sound_mode" to resources.getString(R.string.island_show_sound_mode_title),
        "network" to resources.getString(R.string.island_show_network_title),
        "alarm" to resources.getString(R.string.island_show_alarm_title),
        "navigation" to resources.getString(R.string.island_show_navigation_title),
        "hotspot" to resources.getString(R.string.island_show_hotspot_title),
        "starlink" to resources.getString(R.string.island_show_starlink_title),
        "device_state" to resources.getString(R.string.island_show_device_state_title),
        "devices" to resources.getString(R.string.island_show_devices_title),
    )
    val providerSurfaces = mapOf(
        ProviderSurface.PILL to resources.getString(R.string.island_rule_provider_pill),
        ProviderSurface.LINE to resources.getString(R.string.island_rule_line),
        ProviderSurface.EXPANDED to resources.getString(R.string.island_rule_provider_expanded),
        ProviderSurface.BRIEF to resources.getString(R.string.island_brief_title),
    )
    val modes = mapOf(
        ScreenMode.ALWAYS to resources.getString(R.string.island_rule_always),
        ScreenMode.PORTRAIT to resources.getString(R.string.island_rule_portrait),
        ScreenMode.LANDSCAPE to resources.getString(R.string.island_rule_landscape),
        ScreenMode.WINDOWED to resources.getString(R.string.island_rule_windowed),
        ScreenMode.FULLSCREEN to resources.getString(R.string.island_rule_fullscreen),
        ScreenMode.FULL_PORTRAIT to resources.getString(R.string.island_rule_full_portrait),
        ScreenMode.BOTH to resources.getString(R.string.island_rule_both),
        ScreenMode.WINDOWED_PORTRAIT to resources.getString(R.string.island_rule_windowed_portrait),
        ScreenMode.WINDOWED_LANDSCAPE to resources.getString(R.string.island_rule_windowed_landscape),
    )
    val styles = mapOf(
        Presentation.NORMAL to resources.getString(R.string.island_rule_normal),
        Presentation.EXPANDED to resources.getString(R.string.island_rule_expanded),
        Presentation.LINE to resources.getString(R.string.island_rule_line),
        Presentation.COMPACT to resources.getString(R.string.island_rule_compact),
        Presentation.HIDDEN to resources.getString(R.string.island_rule_hidden),
    )
    val locations = mapOf(
        Presentation.COMPACT to resources.getString(R.string.island_rule_auto_bubble),
        Presentation.COMPACT_INLINE to resources.getString(R.string.island_rule_inline),
    )
    fun styleLabel(style: Presentation, includesNotifications: Boolean): String {
        if (style !in locations) return styles.getValue(style)
        val label = styles.getValue(Presentation.COMPACT)
        return if (includesNotifications) "$label · ${locations[style]}" else label
    }
    val exceptionLabels = mapOf(
        VisibilityException.LANDSCAPE to resources.getString(R.string.island_rule_exception_landscape),
        VisibilityException.FULLSCREEN to resources.getString(R.string.island_rule_exception_fullscreen),
        VisibilityException.OWNER to resources.getString(R.string.island_rule_exception_owner),
    )
    val exceptionIcons = mapOf(
        VisibilityException.LANDSCAPE to R.drawable.rounded_landscape_24,
        VisibilityException.FULLSCREEN to R.drawable.rounded_fullscreen_portrait_24,
        VisibilityException.OWNER to R.drawable.rounded_smartphone_24,
    )
    val textFields = mapOf(
        NotificationTextField.TITLE to resources.getString(R.string.island_rule_text_title),
        NotificationTextField.BODY to resources.getString(R.string.island_rule_text_body),
        NotificationTextField.TITLE_OR_BODY to resources.getString(R.string.island_rule_text_either),
    )
    val textMatches = mapOf(
        NotificationTextMatch.CONTAINS to resources.getString(R.string.island_rule_text_contains),
        NotificationTextMatch.EXACT to resources.getString(R.string.island_rule_text_exact),
    )
    val inherit = resources.getString(R.string.island_rule_options_default)
    val groupingChoices = mapOf(
        NotificationGrouping.DEFAULT to inherit,
        NotificationGrouping.GROUP to resources.getString(R.string.island_rule_grouping_merge),
        NotificationGrouping.SEPARATE to resources.getString(R.string.island_rule_grouping_separate),
    )
    val icons = mapOf(
        GroupIcon.DEFAULT to inherit,
        GroupIcon.APP to resources.getString(R.string.island_rule_group_app),
        GroupIcon.NOTIFICATION to resources.getString(R.string.island_rule_group_original),
    )
    val pulses = mapOf(
        ArrivalPulse.DEFAULT to inherit,
        ArrivalPulse.OFF to resources.getString(R.string.island_rule_pulse_off),
        ArrivalPulse.ALL to resources.getString(R.string.island_rule_pulse_all),
        ArrivalPulse.GROUPS to resources.getString(R.string.island_rule_pulse_group),
        ArrivalPulse.INDIVIDUAL to resources.getString(R.string.island_rule_pulse_single),
    )
    val layouts = mapOf(
        NotificationLayout.DEFAULT to inherit,
        NotificationLayout.INDIVIDUAL to resources.getString(R.string.island_rule_layout_all),
        NotificationLayout.GROUPED to resources.getString(R.string.island_rule_layout_group),
        NotificationLayout.GROUPS_ONLY to resources.getString(R.string.island_rule_layout_groups_only),
    )
    val iconTitle = resources.getString(R.string.island_rule_group_icon)
    val pulseTitle = resources.getString(R.string.island_rule_pulse)
    val panelTitle = resources.getString(R.string.island_rule_panel_layout)
    val carouselTitle = resources.getString(R.string.island_rule_carousel_layout)
    fun summary(options: NotificationOptions) = with(options) {
        listOfNotNull(
            when (icon) {
                GroupIcon.DEFAULT -> null
                GroupIcon.APP -> "$iconTitle · ${resources.getQuantityString(R.plurals.island_rule_app_icon_from, appIconMinCount, appIconMinCount)}"
                GroupIcon.NOTIFICATION -> "$iconTitle · ${icons.getValue(icon)}"
            },
            if (pulse != ArrivalPulse.DEFAULT) "$pulseTitle · ${pulses.getValue(pulse)}" else null,
            if (panel != NotificationLayout.DEFAULT) "$panelTitle · ${layouts.getValue(panel)}" else null,
            if (carousel != NotificationLayout.DEFAULT) "$carouselTitle · ${layouts.getValue(carousel)}" else null,
        ).joinToString("\n").takeIf { it.isNotBlank() }
    }
    val groupingLabel = resources.getString(R.string.island_rule_grouping)
    val sourceLabel = resources.getString(R.string.island_rule_source)
    val foregroundLabel = resources.getString(R.string.island_rule_foreground)

    fun exceptions(selected: Set<VisibilityException>) =
        VisibilityException.entries.filter { it in selected }
            .joinToString(", ") { exceptionLabels.getValue(it) }
            .ifEmpty { resources.getString(R.string.island_rule_editor_no_exceptions) }

    fun inherited(rule: DisplayRule) = buildList {
        if (rule.grouping == NotificationGrouping.DEFAULT) add(groupingLabel)
        with(rule.options) {
            if (icon == GroupIcon.DEFAULT) add(iconTitle)
            if (pulse == ArrivalPulse.DEFAULT) add(pulseTitle)
            if (panel == NotificationLayout.DEFAULT) add(panelTitle)
            if (carousel == NotificationLayout.DEFAULT) add(carouselTitle)
        }
    }
}
