/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Domain Models
 * File: ActiveNotificationAlert.kt
 * Description: Data class representing an incoming notification alert for Duo notification island.
 */

package com.sameerasw.essentials.domain.model

import android.app.PendingIntent
import android.graphics.Bitmap

data class ActiveNotificationAlert(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val icon: Bitmap?,
    val contentIntent: PendingIntent?,
    val timestamp: Long = System.currentTimeMillis(),
    val appColor: Int? = null,
    val senderName: String? = null,
    val appName: String? = null,
    val appIcon: Bitmap? = null,
    val actions: List<NotificationActionItem> = emptyList(),
    val chatIcon: Bitmap? = null,
    val isSilent: Boolean = false,
    val blockedByDnd: Boolean = false,
    val otpCode: String? = null,
    val ongoing: Boolean = false,
    val autoCancel: Boolean = false,
    val isConversation: Boolean = false,
    val hubOnly: Boolean = false,
    val themedIcon: Bitmap? = null,
    val smallIcon: Bitmap? = null,
    val image: Bitmap? = null,
    val expandedText: String? = null,
    val latestMessageTimestamp: Long? = null,
    val conversationId: String? = null,
    val conversationMessages: List<ConversationMessage> = emptyList(),
    val clearable: Boolean = true,
    val editOnly: Boolean = false,
)

data class ConversationMessage(
    val text: String,
    val timestamp: Long? = null,
    val senderId: String? = null,
)

internal const val CONVERSATION_MESSAGE_LIMIT = 12

internal fun ActiveNotificationAlert.isSameConversation(other: ActiveNotificationAlert): Boolean =
    isConversation && other.isConversation && !ongoing && !other.ongoing &&
        packageName == other.packageName &&
        (if (conversationId != null && other.conversationId != null) conversationId == other.conversationId
        else key == other.key)

internal fun ActiveNotificationAlert.withConversationHistory(
    previous: ActiveNotificationAlert,
    append: Boolean,
): ActiveNotificationAlert {
    if (!isSameConversation(previous)) return this
    val history = previous.messageHistory()
    val incoming = messageHistory()
    // Never use the notification key alone as a message identifier.
    val updatedHistory = history.map { message ->
        if (message.timestamp == null) return@map message
        fun matches(other: ConversationMessage) =
            message.timestamp == other.timestamp && message.senderId == other.senderId
        if (history.count(::matches) != 1) message else incoming.singleOrNull(::matches) ?: message
    }
    // A native, timestamp-free snapshot can correct one slot if its neighbours still match.
    if (isWindowEdit(previous)) {
        return copy(conversationMessages = updatedHistory.dropLast(incoming.size) + incoming)
    }
    if (!append) return copy(conversationMessages = updatedHistory.ifEmpty { conversationMessages })
    // MessagingStyle updates often repeat the previous window of messages.
    val lastTime = updatedHistory.lastOrNull()?.timestamp
    if (lastTime != null && incoming.all { it.timestamp != null }) {
        // MessagingStyle may append several messages within one clock tick.
        var alreadyStored = updatedHistory.count { it.timestamp == lastTime }
        val fresh = incoming.filter {
            val time = requireNotNull(it.timestamp)
            time > lastTime || (time == lastTime && alreadyStored-- <= 0)
        }
        return copy(conversationMessages = (updatedHistory + fresh).takeLast(CONVERSATION_MESSAGE_LIMIT))
    }
    val overlap = updatedHistory.overlapWith(incoming)
    return copy(conversationMessages = (updatedHistory + incoming.drop(overlap)).takeLast(CONVERSATION_MESSAGE_LIMIT))
}

// Match the longest repeated suffix without copying either message window.
private fun List<ConversationMessage>.overlapWith(incoming: List<ConversationMessage>): Int {
    for (length in minOf(size, incoming.size) downTo 1) {
        val start = size - length
        val matches = (0 until length).all { offset ->
            this[start + offset].matchesHistoryEntry(incoming[offset])
        }
        if (matches) return length
    }
    return 0
}

private fun ConversationMessage.matchesHistoryEntry(other: ConversationMessage): Boolean =
    text == other.text && (timestamp == null || other.timestamp == null || timestamp == other.timestamp)

private fun ActiveNotificationAlert.messageHistory(): List<ConversationMessage> =
    conversationMessages.ifEmpty {
        text.takeIf { it.isNotBlank() }?.let { listOf(ConversationMessage(it, latestMessageTimestamp)) }.orEmpty()
    }

internal fun ActiveNotificationAlert.hasNewPopupContentAfter(previous: ActiveNotificationAlert): Boolean {
    if (ongoing || packageName != previous.packageName) return false
    if (isConversation && previous.isConversation && !isSameConversation(previous)) return key == previous.key
    if (isSameConversation(previous)) return isNewConversationMessageAfter(previous)
    return key == previous.key && hasDifferentText(previous)
}

internal fun ActiveNotificationAlert.shouldReopenAfter(
    previous: ActiveNotificationAlert,
    wasShown: Boolean,
    allowRepeat: Boolean,
): Boolean =
    (previous.hubOnly || hasNewPopupContentAfter(previous)) &&
        (
            previous.hubOnly || key != previous.key || !wasShown || allowRepeat ||
                isConversation && previous.isConversation
        )

private fun ActiveNotificationAlert.hasDifferentText(previous: ActiveNotificationAlert): Boolean =
    title != previous.title || text != previous.text ||
        senderName != previous.senderName || expandedText != previous.expandedText

private fun ActiveNotificationAlert.isWindowEdit(previous: ActiveNotificationAlert): Boolean {
    val window = conversationMessages
    if (window.size < 2 || window.size > previous.conversationMessages.size || key != previous.key) return false
    val before = previous.conversationMessages.takeLast(window.size)
    if (window.any { it.timestamp != null } || before.any { it.timestamp != null }) return false
    val changed = window.indices.singleOrNull { before[it] != window[it] } ?: return false
    if (before[changed].senderId != window[changed].senderId) return false
    // Prefer a sliding window over an edit when a repeated message makes both plausible.
    return before.drop(1) != window.dropLast(1)
}

internal fun ActiveNotificationAlert.isNewConversationMessageAfter(previous: ActiveNotificationAlert): Boolean {
    if (!isSameConversation(previous)) return false
    val currentTime = latestMessageTimestamp
    val previousTime = previous.latestMessageTimestamp
    if (currentTime != null && previousTime != null) {
        if (currentTime != previousTime) return currentTime > previousTime
        val stored = previous.conversationMessages.count { it.timestamp == previousTime }.coerceAtLeast(1)
        return conversationMessages.count { it.timestamp == currentTime } > stored
    }
    return !isWindowEdit(previous) && hasDifferentText(previous)
}
