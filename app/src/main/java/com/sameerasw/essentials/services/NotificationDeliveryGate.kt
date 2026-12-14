package com.sameerasw.essentials.services

/** Main-looper guard for asynchronous notification extraction. Only pending work is retained. */
internal class NotificationDeliveryGate {
    private val pending = mutableMapOf<String, MutableSet<Any>>()

    fun begin(key: String): Any = Any().also { pending.getOrPut(key) { mutableSetOf() }.add(it) }

    fun clear() = pending.clear()

    fun invalidate(key: String) {
        pending.remove(key)
    }

    fun finish(key: String, ticket: Any): Boolean {
        val tickets = pending[key] ?: return false
        if (!tickets.remove(ticket)) return false
        if (tickets.isEmpty()) pending.remove(key)
        return true
    }
}
