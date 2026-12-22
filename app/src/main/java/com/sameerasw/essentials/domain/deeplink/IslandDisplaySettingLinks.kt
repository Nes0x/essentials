package com.sameerasw.essentials.domain.deeplink

/** Canonical ownership of Island settings moved into display defaults. */
internal object IslandDisplaySettingLinks {
    val notifications = setOf(
        "island_line_stage_enabled",
        "island_notif_peek_style",
        "island_notif_condensed_info_title_picker",
        "island_inline_peek",
        "island_suppress_system_heads_up",
        "island_notif_filter_apps",
        "action_select_apps",
        "island_notif_skip_silent",
        "island_notif_show_time",
        "island_notif_follow_dnd",
        "island_bubbles",
        "island_notif_peek_on_landscape",
        "island_notif_expand_apps",
        "island_notif_skip_chat_pictures",
        "island_notif_conversations",
        "island_notif_skip_shown",
        "island_notif_queue",
        "island_otp_enabled",
        "island_otp_tap_to_copy",
        "island_otp_dismiss_after_copy",
        "island_otp_timeout_ms",
        "island_otp_timeout_title",
        "island_otp_bypass_filter",
        "island_notif_conceal_locked",
        "island_notif_conceal_chat_pictures",
    )
    val bubbles = setOf(
        "island_secondary_bubble",
        "island_secondary_bubble_side",
        "island_secondary_bubble_side_title_picker",
        "island_secondary_bubbles_count",
        "island_secondary_bubble_split",
        "island_expanded_bubbles",
        "island_live_order_picker",
        "island_attachments",
    )

    private val fromIsland = setOf("island_max_items", "island_max_items_title_picker", "island_brief_enabled")
    private val fromPlacement = bubbles + setOf("foldable_hide_current_orientation_title_2", "island_keep_on_landscape")
    private val timing = setOf("island_catch_up", "island_catch_up_timeout")

    fun ownerFor(featureId: String, key: String?): String? = when {
        featureId == "Island" && key in fromIsland -> "Island behavior"
        featureId == "Island placement" && key in fromPlacement -> "Island behavior"
        featureId == "Island notifications" && key in timing -> "Island duration"
        featureId == "Island notifications" && key in notifications -> "Island behavior"
        else -> null
    }
}
