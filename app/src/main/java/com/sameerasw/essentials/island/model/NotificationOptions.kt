package com.sameerasw.essentials.island.model

internal const val DEFAULT_APP_ICON_MIN_COUNT = 2

internal enum class GroupIcon { DEFAULT, APP, NOTIFICATION }
internal enum class NotificationLayout { DEFAULT, INDIVIDUAL, GROUPED, GROUPS_ONLY }
internal enum class ArrivalPulse {
    DEFAULT, OFF, GROUPS, INDIVIDUAL, ALL;

    fun matches(grouped: Boolean) = this == ALL || this == if (grouped) GROUPS else INDIVIDUAL
}

/** Each explicit choice can override a broader rule without resetting the other choices. */
internal data class NotificationOptions(
    val icon: GroupIcon = GroupIcon.DEFAULT,
    val pulse: ArrivalPulse = ArrivalPulse.DEFAULT,
    val panel: NotificationLayout = NotificationLayout.DEFAULT,
    val carousel: NotificationLayout = NotificationLayout.DEFAULT,
    val appIconMinCount: Int = DEFAULT_APP_ICON_MIN_COUNT,
) {
    fun iconForDisplayedCount(count: Int): GroupIcon = when (icon) {
        GroupIcon.APP -> if (count >= appIconMinCount) GroupIcon.APP else GroupIcon.DEFAULT
        GroupIcon.NOTIFICATION -> if (count > 1) GroupIcon.NOTIFICATION else GroupIcon.DEFAULT
        GroupIcon.DEFAULT -> GroupIcon.DEFAULT
    }

    fun withFallback(other: NotificationOptions) = NotificationOptions(
        if (icon == GroupIcon.DEFAULT) other.icon else icon,
        if (pulse == ArrivalPulse.DEFAULT) other.pulse else pulse,
        if (panel == NotificationLayout.DEFAULT) other.panel else panel,
        if (carousel == NotificationLayout.DEFAULT) other.carousel else carousel,
        if (icon == GroupIcon.DEFAULT) other.appIconMinCount else appIconMinCount,
    )

    fun encode(): String? {
        if (this == Default) return null
        val threshold = if (icon == GroupIcon.APP && appIconMinCount != DEFAULT_APP_ICON_MIN_COUNT) ":$appIconMinCount" else ""
        return "VIEW:$icon:$pulse:$panel:$carousel$threshold"
    }

    companion object {
        val Default = NotificationOptions()

        fun read(flag: String): NotificationOptions? {
            val fields = flag.split(':')
            if (fields.size !in 5..6 || fields.first() != "VIEW") return null
            val icon = GroupIcon.entries.find { it.name == fields[1] } ?: return null
            val minCount = if (fields.size == 6) {
                if (icon != GroupIcon.APP) return null
                parseAppIconMinCount(fields[5]) ?: return null
            } else DEFAULT_APP_ICON_MIN_COUNT
            return NotificationOptions(
                icon,
                ArrivalPulse.entries.find { it.name == fields[2] } ?: return null,
                NotificationLayout.entries.find { it.name == fields[3] } ?: return null,
                NotificationLayout.entries.find { it.name == fields[4] } ?: return null,
                minCount,
            )
        }
    }
}

internal fun parseAppIconMinCount(value: String): Int? =
    value.takeIf { it.isNotEmpty() && it.all { digit -> digit in '0'..'9' } }
        ?.toIntOrNull()?.takeIf { it > 0 }
