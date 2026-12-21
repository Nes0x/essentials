package com.sameerasw.essentials.island.service

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

object IslandPreviewRequests {
    private val _queue = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val queue: SharedFlow<Unit> = _queue
    private val _notificationEdge = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val notificationEdge: SharedFlow<Unit> = _notificationEdge

    fun showNotificationEdge() {
        _notificationEdge.tryEmit(Unit)
    }

    fun showQueue() {
        _queue.tryEmit(Unit)
    }
}
