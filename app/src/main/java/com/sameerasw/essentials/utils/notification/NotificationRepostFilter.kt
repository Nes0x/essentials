package com.sameerasw.essentials.utils.notification

import android.app.Notification
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification

object NotificationRepostFilter {
    private const val MAX_TRACKED = 500
    private val SEPARATOR = Char(0).toString()

    private val lastContent = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > MAX_TRACKED
    }

    private val lastMessageTime = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?) = size > MAX_TRACKED
    }

    fun isUnchangedRepost(sbn: StatusBarNotification): Boolean = classify(sbn) != Update.NEW

    enum class Update { NEW, REPOST, EDIT }

    internal fun classifyMessage(time: Long, previous: Long, sameContent: Boolean): Update = when {
        time > previous -> Update.NEW
        time == previous && !sameContent -> Update.EDIT
        else -> Update.REPOST
    }

    @Synchronized
    fun classify(sbn: StatusBarNotification): Update {
        if (sbn.isOngoing) return Update.NEW
        val content = contentOf(sbn.notification)
        val sameContent = lastContent.put(sbn.key, content) == content
        val fallback = if (sameContent) Update.REPOST else Update.NEW
        val actualMessageTime = latestMessageTimestamp(sbn.notification)
        val messageTime = actualMessageTime ?: sbn.notification
            .takeIf { it.category == Notification.CATEGORY_MESSAGE }
            ?.`when`?.takeIf { it > 0 } ?: return fallback
        val previous = lastMessageTime[sbn.key]
        if (previous == null || messageTime > previous) lastMessageTime[sbn.key] = messageTime
        if (previous != null) {
            // A real message timestamp can distinguish consecutive messages with identical text.
            if (actualMessageTime != null) return classifyMessage(messageTime, previous, sameContent)
            // Some apps keep Notification.when unchanged while replacing the conversation text.
            return if (messageTime < previous) Update.REPOST else fallback
        }
        // The system can deliver a new notification long after the sender’s timestamp.
        return fallback
    }

    @Synchronized
    fun forget(key: String) {
        lastContent.remove(key)
        lastMessageTime.remove(key)
    }

    internal fun latestMessageTimestamp(n: Notification): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
        val extras = n.extras
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        return messages?.mapNotNull { (it as? Bundle)?.getLong("time")?.takeIf { time -> time > 0 } }?.maxOrNull()
    }

    private fun contentOf(n: Notification): String {
        val extras = n.extras
        val lastMessage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.takeLast(12)?.joinToString(SEPARATOR) {
                (it as? Bundle)?.getCharSequence("text")?.toString().orEmpty()
            }
        } else {
            null
        }
        return listOf(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_TITLE_BIG),
            extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT),
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString(SEPARATOR),
            lastMessage,
        ).joinToString(SEPARATOR) { it?.toString().orEmpty() }
    }
}
