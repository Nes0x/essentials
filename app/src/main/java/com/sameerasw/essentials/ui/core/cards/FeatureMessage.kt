package com.sameerasw.essentials.ui.core.cards

enum class MessageSeverity {
    Information,
    Warning,
    Error,
}

/** A temporary feature annotation, not a permanent description or an action. */
data class FeatureMessage(
    val text: String,
    val severity: MessageSeverity = MessageSeverity.Information,
    val replacesDescription: Boolean = false,
)

internal fun featureSupportingText(
    description: String?,
    iconText: String?,
    status: FeatureMessage?,
): String? =
    description?.takeUnless {
        status?.replacesDescription == true || it.trim() == (status?.text ?: iconText)?.trim()
    }
