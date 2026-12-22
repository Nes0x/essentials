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
    val sourcePostTime: Long? = null,
    val privateOnLockScreen: Boolean = false,
)

data class ConversationMessage(
    val text: String,
    val timestamp: Long? = null,
    val senderId: String? = null,
)

internal const val CONVERSATION_MESSAGE_LIMIT = 12

/**
 * A shortcut may represent an app destination, not a chat thread. Only use it to
 * coalesce different Android notification keys when the notification actually
 * supplies native messaging evidence. Category MESSAGE alone is not sufficient.
 */
internal fun conversationShortcutIdentity(
    user: String,
    packageName: String,
    shortcutId: String?,
    hasNativeMessaging: Boolean,
): String? = shortcutId?.takeIf { hasNativeMessaging && it.isNotBlank() }?.let { "$user:$packageName:$it" }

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
    // Some apps re-stamp edited messages. Align the native window before appending.
    val alignment = editedWindow(previous)
    if (alignment != null) {
        val aligned = incoming.drop(alignment.incomingStart)
        val window = if (append) aligned else aligned.take(alignment.size)
        return copy(conversationMessages = (history.dropLast(alignment.size) + window).takeLast(CONVERSATION_MESSAGE_LIMIT))
    }
    // Never use the notification key alone as a message identifier.
    val updatedHistory = history.map { message ->
        if (message.timestamp == null) return@map message
        fun matches(other: ConversationMessage) =
            message.timestamp == other.timestamp && message.senderId == other.senderId
        if (history.count(::matches) != 1) message else incoming.singleOrNull(::matches) ?: message
    }
    if (!append) {
        // An explicitly classified edit may have no stable timestamp or a one-message window.
        // Replace only the matching final sender slot rather than appending a duplicate.
        if (editOnly && incoming.size == 1 && history.isNotEmpty() &&
            history.last().senderId == incoming.single().senderId && updatedHistory == history &&
            (history.last().timestamp == null || incoming.single().timestamp == null ||
                history.last().timestamp == incoming.single().timestamp)) {
            return copy(conversationMessages = history.dropLast(1) + incoming)
        }
        return copy(conversationMessages = updatedHistory.ifEmpty { conversationMessages })
    }
    // MessagingStyle updates often repeat the previous window of messages.
    if (updatedHistory.lastOrNull()?.timestamp != null && incoming.all { it.timestamp != null }) {
        // An earlier message can carry the newest timestamp after an edit.
        val lastTime = updatedHistory.maxOf { it.timestamp ?: Long.MIN_VALUE }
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
    senderId == other.senderId && text == other.text && (timestamp == null || other.timestamp == null || timestamp == other.timestamp)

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
    !editOnly && !isConversationEditOf(previous) && !isOlderPostThan(previous) &&
        (previous.hubOnly || hasNewPopupContentAfter(previous)) &&
        (
            previous.hubOnly || key != previous.key || !wasShown || allowRepeat ||
                isConversation && previous.isConversation
        )

private fun ActiveNotificationAlert.hasDifferentText(previous: ActiveNotificationAlert): Boolean =
    title != previous.title || text != previous.text ||
        senderName != previous.senderName || expandedText != previous.expandedText

private data class EditedWindow(val incomingStart: Int, val size: Int)

// A native update may contain both a correction and replies received during extraction.
// Only align a suffix with an unchanged anchor. Prefer a genuine sliding window.
private fun ActiveNotificationAlert.editedWindow(previous: ActiveNotificationAlert): EditedWindow? {
    val history = previous.conversationMessages
    // A native conversation snapshot can start earlier than our retained history, for
    // example when Messenger supplies extra context after a correction. That prefix
    // is not a new message or part of the window we are replacing. Only skip it if
    // all stored message times are known and it strictly precedes every stored message.
    val oldestStoredTime = history.minOfOrNull { it.timestamp ?: Long.MIN_VALUE }
    val start = if (oldestStoredTime == null) 0 else conversationMessages.takeWhile {
        it.timestamp?.let { time -> time < oldestStoredTime } == true
    }.size
    val window = conversationMessages.drop(start)
    val maximum = minOf(window.size, history.size)
    if (maximum < 2 || !editOnly && history.overlapWith(window) > 0) return null
    for (size in maximum downTo 2) {
        val before = history.takeLast(size)
        val changed = before.indices.filter { before[it] != window[it] }
        if (changed.isEmpty()) return null
        if (changed.size == size && (start > 0 || !editOnly || size != window.size)) continue
        if (changed.none { before[it].text != window[it].text }) continue
        if (changed.any { index ->
                val old = before[index]
                val replacement = window[index]
                old.senderId != replacement.senderId ||
                    (old.timestamp != null && replacement.timestamp != null && replacement.timestamp < old.timestamp)
            }) continue
        return EditedWindow(start, size)
    }
    return null
}

internal fun ActiveNotificationAlert.isConversationEditOf(previous: ActiveNotificationAlert): Boolean {
    if (!isSameConversation(previous)) return false
    if (editOnly) return true
    val single = conversationMessages.singleOrNull()
    if (single?.timestamp != null) {
        val original = previous.conversationMessages.singleOrNull {
            it.timestamp == single.timestamp && it.senderId == single.senderId
        }
        return original != null && original.text != single.text
    }
    val alignment = editedWindow(previous) ?: return false
    return alignment.incomingStart + alignment.size == conversationMessages.size
}

internal fun ActiveNotificationAlert.isOlderPostThan(previous: ActiveNotificationAlert): Boolean =
    sourcePostTime != null && previous.sourcePostTime != null && sourcePostTime < previous.sourcePostTime &&
        isSameConversation(previous)

internal fun ActiveNotificationAlert.quietReplacement(
    previous: ActiveNotificationAlert,
    grouped: Boolean,
): ActiveNotificationAlert {
    if (isOlderPostThan(previous)) return previous
    val append = !editOnly && hasNewPopupContentAfter(previous)
    val merged = if (grouped) withConversationHistory(previous, append) else this
    return merged.copy(
        hubOnly = previous.hubOnly,
        editOnly = false,
        timestamp = if (!append && isSameConversation(previous)) previous.timestamp else timestamp,
    )
}

internal fun ActiveNotificationAlert.isNewConversationMessageAfter(previous: ActiveNotificationAlert): Boolean {
    if (!isSameConversation(previous)) return false
    if (isConversationEditOf(previous) || isOlderPostThan(previous)) return false
    val currentTime = latestMessageTimestamp
    val previousTime = previous.latestMessageTimestamp
    if (currentTime != null && previousTime != null) {
        if (currentTime != previousTime) return currentTime > previousTime
        val stored = previous.conversationMessages.count { it.timestamp == previousTime }.coerceAtLeast(1)
        return conversationMessages.count { it.timestamp == currentTime } > stored
    }
    return hasDifferentText(previous)
}


/** A delayed OTP action must target the exact Android post and code. */
internal fun ActiveNotificationAlert.matchesCopiedOtp(postTime: Long, code: String?): Boolean =
    sourcePostTime != null && sourcePostTime == postTime && otpCode != null && otpCode == code

/** Use the longest compatible representation supplied by Android; never invent missing text. */
internal fun ActiveNotificationAlert.readableNotificationText(preview: String, grouped: Boolean): String {
    val native = conversationMessages.lastOrNull()?.text
    val full = expandedText?.takeIf { it.isNotBlank() } ?: preview
    fun String.prefixWithoutEllipsis() = trimEnd().trimEnd('…', '.').trimEnd()
    fun fuller(base: String, candidate: String?): String =
        if (!candidate.isNullOrBlank() && candidate.length > base.length &&
            (base.isBlank() || candidate.startsWith(base.prefixWithoutEllipsis()))) candidate else base
    if (grouped && conversationMessages.isNotEmpty()) {
        // Preserve the history and enrich only its last entry if it is an actual prefix.
        val entries = conversationMessages.map { it.text }.toMutableList()
        entries[entries.lastIndex] = fuller(entries.last(), full)
        return entries.joinToString("\n")
    }
    return fuller(full, native)
}
