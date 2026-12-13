package com.sameerasw.essentials.island.model

internal const val DISPLAY_RULES_KEY = "island_display_rules_v1"

internal enum class Presentation { NORMAL, EXPANDED, LINE, COMPACT, HIDDEN }
internal enum class ScreenMode { ALWAYS, LANDSCAPE, FULLSCREEN, BOTH }

internal data class RuleTarget(
    val mode: ScreenMode,
    val group: String = "",
    val source: String = "",
    val foreground: String = "",
)

internal data class DisplayRule(val target: RuleTarget, val presentation: Presentation) {
    fun encode(): String = with(target) {
        listOf(mode.name, group, source, foreground, presentation.name).joinToString("|")
    }

    companion object {
        fun read(value: String?): List<DisplayRule> = value.orEmpty().lineSequence().mapNotNull { line ->
            val fields = line.split('|')
            if (fields.size != 5) return@mapNotNull null
            val mode = ScreenMode.entries.find { it.name == fields[0] } ?: return@mapNotNull null
            val style = Presentation.entries.find { it.name == fields[4] } ?: return@mapNotNull null
            DisplayRule(RuleTarget(mode, fields[1], fields[2], fields[3]), style)
        }.toList().distinctBy { it.target }
    }
}

/** More specific app matches win. Within a scope BOTH > FULLSCREEN > LANDSCAPE > ALWAYS. */
internal class IslandDisplayPolicy(rules: List<DisplayRule>) {
    private val ordered = rules.sortedByDescending {
        with(it.target) {
            (if (source.isEmpty()) 0 else 16) +
                (if (foreground.isEmpty()) 0 else 8) +
                (if (group.isEmpty()) 0 else 4) + mode.ordinal
        }
    }

    fun resolve(
        group: String,
        source: String?,
        foreground: String?,
        landscape: Boolean,
        fullscreen: Boolean,
    ): Presentation {
        for (rule in ordered) {
            val t = rule.target
            if (t.source.isNotEmpty() && t.source != source) continue
            if (t.foreground.isNotEmpty() && t.foreground != foreground) continue
            if (t.group.isNotEmpty() && t.group != group) continue
            val applies = when (t.mode) {
                ScreenMode.ALWAYS -> true
                ScreenMode.LANDSCAPE -> landscape
                ScreenMode.FULLSCREEN -> fullscreen
                ScreenMode.BOTH -> landscape && fullscreen
            }
            if (applies) return rule.presentation
        }
        return Presentation.NORMAL
    }
}
