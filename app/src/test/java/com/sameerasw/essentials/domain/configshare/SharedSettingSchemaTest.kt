package com.sameerasw.essentials.domain.configshare

import com.google.gson.JsonParser
import com.sameerasw.essentials.data.repository.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedSettingSchemaTest {
    private val notShared =
        setOf(
            "duo_enabled",
            "duo_known_display_profiles",
            "island_enabled",
            // A shared preset must never activate a touch intercepting overlay.
            "island_notification_gestures_v1",
            // Package-specific settings are only exchanged via private files.
            "island_display_rules_v1",
            "island_notif_durations",
            "island_expanded_dark_notice_dismissed",
            "island_calendar_hidden_events",
            "island_calendar_icons",
            "island_devices_battery_order",
            "island_media_excluded_apps",
            "island_timers_selected_apps",
            "island_notif_filter_apps_list",
            "island_notif_expand_apps_list",
            "island_notif_skip_chat_picture_apps_list",
            "island_providers",
            "island_providers_hidden",
            "island_providers_launcher_only",
            "island_providers_hide_locked",
            "island_providers_chip",
            "island_providers_attachments_blocked",
            "island_providers_on_update",
            "island_launcher_mode_",
            "island_rotation_mode_",
            "island_lock_mode_",
            "island_chip_",
            "island_brief_only_",
            // Recently opened package names stay on this device.
            "island_brief_recent_apps",
            "island_bubble_",
            // Device addresses, provider IDs, local UI state, and a legacy carousel fallback.
            "island_devices_alerts_muted",
            "island_devices_alerts_known",
            "island_brief_card_shapes",
            "island_provider_card_shapes_",
            "island_apps_expanded",
            "island_apps_seen",
            "island_brief_carousel_last_hidden",
        )

    private fun clean(
        key: String,
        json: String,
    ) = SharedSettingSchema.clean(key, JsonParser.parseString(json))

    @Test
    fun sharedProfilesCannotActivateNotificationEdgeGestures() {
        val key = SettingsRepository.KEY_ISLAND_NOTIFICATION_GESTURES_V1
        val gestures = "\"QUICK,DEFAULT,SELECTED,DEFAULT,100,false\""
        assertNull(clean(key, gestures))
        assertNull(clean("$key@0", gestures))
    }

    @Test
    fun everySettingIsSharedOrExcluded() {
        val keys =
            SettingsRepository::class.java.declaredFields
                .filter { it.name.startsWith("KEY_ISLAND_") || it.name.startsWith("KEY_DUO_") }
                .map {
                    it.isAccessible = true
                    it.get(null) as String
                }
        assertTrue(keys.isNotEmpty())
        val unlisted = keys.filter { SharedSettingSchema.specOf(it) == null && it !in notShared }
        assertTrue("Add to SharedSettingSchema or notShared: $unlisted", unlisted.isEmpty())
        val leaked = notShared.filter { SharedSettingSchema.specOf(it) != null }
        assertTrue("Should not be shared: $leaked", leaked.isEmpty())
    }

    @Test
    fun timerAndDeviceAlertOptionsAreShareableButRecentAppPackagesAreNot() {
        assertTrue(SharedSettingSchema.specOf("island_timers_stack") != null)
        assertTrue(SharedSettingSchema.specOf("island_notif_peek_on_landscape") != null)
        assertTrue(SharedSettingSchema.specOf("island_devices_alerts_new") != null)
        assertTrue(SharedSettingSchema.specOf("island_brief_recent_apps") == null)
    }

    @Test
    fun forkSettingsSurviveFileSharingWithoutEnteringTheGallerySchema() {
        val rules = "ALWAYS|notifications|example.chat||COMPACT_INLINE|SHOW_OWNER|OFF"
        val times = """{"example.chat":3200,"example.invalid":1}"""
        fun fileValue(key: String, raw: String) =
            ConfigShareManager.cleanIslandFileSetting(key, com.google.gson.JsonPrimitive(raw))
        assertEquals(rules, fileValue("island_display_rules_v1", rules))
        assertEquals("""{"example.chat":3200}""", fileValue("island_notif_durations", times))
        assertNull(fileValue("island_notif_durations", "[]"))
        assertNull(fileValue("island_display_rules_v1", "unknown"))
        assertEquals(32f, clean("island_progressive_blur_reach", "99"))
        assertEquals(3, clean("island_live_updates_count", "8"))
        assertEquals(true, clean("island_notif_keep_reading", "true"))
    }

    @Test
    fun sharesPortableVisualAndAlertPreferencesWithoutDeviceState() {
        assertEquals(false, clean("island_glow_rim", "false"))
        assertEquals(true, clean("island_brief_two_line_header", "true"))
        assertEquals(false, clean("island_devices_alerts_new", "false"))
        assertNull(clean("island_devices_alerts_known", "\"00:11:22:33:44:55\""))
        assertNull(clean("island_devices_alerts_muted", "\"00:11:22:33:44:55\""))
        assertNull(clean("island_brief_card_shapes", "\"com.example.provider=wide\""))
        assertNull(clean("island_provider_card_shapes_com.example.provider", "\"wide\""))
    }

    @Test
    fun briefPersonalizationIsPortableAndRejectsUnknownPartNames() {
        assertEquals("clock,live_navigation,notifications", clean("island_brief_hidden_parts",
            "\"clock,live_navigation,unknown,notifications,clock\""))
        assertEquals("media,battery", clean("island_brief_section_order", "\"media,battery\""))
        assertEquals("media", clean("island_brief_hidden_sections", "\"media\""))
    }

    @Test
    fun clampsNumbers() {
        assertEquals(2f, clean("island_camera_size", "1000000"))
        assertEquals(2f, clean("island_camera_size@1080x2400@portrait", "1e300"))
        assertEquals(0f, clean("island_peek_width", "0"))
        assertEquals(150f, clean("island_peek_width", "5"))
        assertEquals(6, clean("island_max_items", "99"))
        assertEquals(60_000L, clean("island_timeout_ms", "999999"))
    }

    @Test
    fun rejectsWrongTypes() {
        assertNull(clean("island_show_media", "\"true\""))
        assertNull(clean("island_camera_size", "true"))
        assertNull(clean("island_time_format", "\"nope\""))
        assertNull(clean("island_glow_color", "\"red\""))
        assertNull(clean("selected_network_types", "\"NETWORK_5G\""))
    }

    @Test
    fun rejectsUnknownKeys() {
        listOf("island_made_up", "island_camera_size@evil", "hide_clock@1080x2400", "icon_x", "app_lock_enabled")
            .forEach { assertNull(clean(it, "true")) }
    }

    @Test
    fun dropsPackageNamesAndUnknownNames() {
        assertEquals("media,time", clean("island_priority_order", "\"media,provider:com.example,time\""))
        assertEquals(setOf("NETWORK_5G"), clean("selected_network_types", "[\"NETWORK_5G\",\"BOGUS\"]"))
    }
}
