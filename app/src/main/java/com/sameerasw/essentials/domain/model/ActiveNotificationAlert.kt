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
)

data class ConversationMessage(val text: String, val timestamp: Long? = null)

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
    if (!append) return copy(conversationMessages = previous.conversationMessages.ifEmpty { conversationMessages })

    val old = previous.messageHistory()
    val incoming = messageHistory()
    // MessagingStyle updates often repeat the previous window of messages.
    val lastTime = old.lastOrNull()?.timestamp
    if (lastTime != null && incoming.all { it.timestamp != null }) {
        val fresh = incoming.filter { requireNotNull(it.timestamp) > lastTime }
        return copy(conversationMessages = (old + fresh).takeLast(CONVERSATION_MESSAGE_LIMIT))
    }
    val overlap = (minOf(old.size, incoming.size) downTo 1).firstOrNull { count ->
        old.takeLast(count).zip(incoming.take(count)).all { (a, b) ->
            a.text == b.text && (a.timestamp == null || b.timestamp == null || a.timestamp == b.timestamp)
        }
    } ?: 0
    return copy(conversationMessages = (old + incoming.drop(overlap)).takeLast(CONVERSATION_MESSAGE_LIMIT))
}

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

internal fun ActiveNotificationAlert.isNewConversationMessageAfter(previous: ActiveNotificationAlert): Boolean {
    if (!isSameConversation(previous)) return false
    val currentTime = latestMessageTimestamp
    val previousTime = previous.latestMessageTimestamp
    if (currentTime != null && previousTime != null) return currentTime > previousTime
    return hasDifferentText(previous)
}
