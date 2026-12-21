package com.sameerasw.essentials.island.model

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
) {
    fun withFallback(other: NotificationOptions) = NotificationOptions(
        if (icon == GroupIcon.DEFAULT) other.icon else icon,
        if (pulse == ArrivalPulse.DEFAULT) other.pulse else pulse,
        if (panel == NotificationLayout.DEFAULT) other.panel else panel,
        if (carousel == NotificationLayout.DEFAULT) other.carousel else carousel,
    )

    fun encode(): String? = if (this == Default) null else "VIEW:$icon:$pulse:$panel:$carousel"

    companion object {
        val Default = NotificationOptions()

        fun read(flag: String): NotificationOptions? {
            val fields = flag.split(':')
            if (fields.size != 5 || fields.first() != "VIEW") return null
            return NotificationOptions(
                GroupIcon.entries.find { it.name == fields[1] } ?: return null,
                ArrivalPulse.entries.find { it.name == fields[2] } ?: return null,
                NotificationLayout.entries.find { it.name == fields[3] } ?: return null,
                NotificationLayout.entries.find { it.name == fields[4] } ?: return null,
            )
        }
    }
}
