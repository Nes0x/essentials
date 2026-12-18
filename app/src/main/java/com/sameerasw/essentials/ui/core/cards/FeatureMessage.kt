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
)

internal fun featureSupportingText(
    description: String?,
    helpText: String?,
    status: FeatureMessage?,
    requiredAction: String?,
): String? =
    requiredAction
        ?: description?.takeUnless {
            status != null || (helpText != null && it.trim() == helpText.trim())
        }
