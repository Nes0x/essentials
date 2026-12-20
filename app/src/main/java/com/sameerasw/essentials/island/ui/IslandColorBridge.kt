package com.sameerasw.essentials.island.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object IslandColorBridge {
    private val _providerAccent = MutableStateFlow<Int?>(null)
    internal val providerAccent = _providerAccent.asStateFlow()

    // Providers follow the real Island accent even when the status-glance bridge is disabled.
    internal fun publishProviderAccent(value: Int?) {
        _providerAccent.value = value
    }

    @Volatile
    var enabled: Boolean = false

    @Volatile
    var color: Int? = null
        private set

    @Volatile
    var listener: ((Int?) -> Unit)? = null

    fun publish(value: Int?) {
        if (!enabled || color == value) return
        color = value
        runCatching { listener?.invoke(value) }
    }
}

object IslandSurfaceBridge {
    @Volatile
    var bounds: android.graphics.RectF? = null
        private set

    @Volatile
    var corner: Float = 0f
        private set

    @Volatile
    var expansion: Float = 0f
        private set

    @Volatile
    var outlineColor: Int? = null
        private set

    @Volatile
    var listener: (() -> Unit)? = null

    @Volatile
    var outlineFade: Float = 0f
        private set

    fun publishOutline(color: Int?, fade: Float, expandedAmount: Float) {
        if (outlineColor == color && outlineFade == fade && expansion == expandedAmount) return
        outlineColor = color
        outlineFade = fade
        expansion = expandedAmount
        runCatching { listener?.invoke() }
    }

    fun publish(left: Float, top: Float, right: Float, bottom: Float, cornerPx: Float) {
        val current = bounds
        if (current != null && current.left == left && current.top == top &&
            current.right == right && current.bottom == bottom && corner == cornerPx
        ) return
        bounds = android.graphics.RectF(left, top, right, bottom)
        corner = cornerPx
        runCatching { listener?.invoke() }
    }
}
