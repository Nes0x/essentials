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

    private data class MessageStamp(val time: Long, val count: Int)

    private val lastMessageTime = object : LinkedHashMap<String, MessageStamp>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MessageStamp>?) = size > MAX_TRACKED
    }

    fun isUnchangedRepost(sbn: StatusBarNotification): Boolean = classify(sbn) != Update.NEW

    enum class Update { NEW, REPOST, EDIT }

    internal fun classifyMessage(
        time: Long, previous: Long, sameContent: Boolean, count: Int = 1, previousCount: Int = 1,
    ): Update = when {
        time == previous && count > previousCount -> Update.NEW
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
        val actualMessageTime = latestMessageTime(sbn.notification)
        val messageTime = actualMessageTime?.time ?: sbn.notification
            .takeIf { it.category == Notification.CATEGORY_MESSAGE }
            ?.`when`?.takeIf { it > 0 } ?: return fallback
        val previous = lastMessageTime[sbn.key]
        val stamp = actualMessageTime ?: MessageStamp(messageTime, 1)
        if (previous == null || messageTime > previous.time ||
            (messageTime == previous.time && stamp.count > previous.count)
        ) lastMessageTime[sbn.key] = stamp
        if (previous != null) {
            // A real message timestamp can distinguish consecutive messages with identical text.
            if (actualMessageTime != null) return classifyMessage(
                messageTime, previous.time, sameContent, stamp.count, previous.count,
            )
            // Some apps keep Notification.when unchanged while replacing the conversation text.
            return if (messageTime < previous.time) Update.REPOST else fallback
        }
        // The system can deliver a new notification long after the sender’s timestamp.
        return fallback
    }

    @Synchronized
    fun forget(key: String) {
        lastContent.remove(key)
        lastMessageTime.remove(key)
    }

    internal fun latestMessageTimestamp(n: Notification): Long? = latestMessageTime(n)?.time

    private fun latestMessageTime(n: Notification): MessageStamp? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
        val messages = n.extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return null
        var latest = 0L
        var count = 0
        for (entry in messages) {
            val time = (entry as? Bundle)?.getLong("time") ?: continue
            if (time > latest) {
                latest = time
                count = 1
            } else if (time == latest) count++
        }
        return if (latest > 0) MessageStamp(latest, count) else null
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
