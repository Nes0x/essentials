package com.sameerasw.essentials.island.service

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import com.sameerasw.essentials.island.model.IslandShade
import com.sameerasw.essentials.island.model.NotificationGestures
import kotlin.math.abs
import kotlin.math.roundToInt

/** A narrow opt-in strip. System gestures outside this window remain untouched. */
internal class NotificationEdge(private val context: Context, private val wm: WindowManager) {
    private var view: View? = null
    private data class Geometry(val width: Int, val height: Int, val right: Boolean, val below: Boolean)
    private var geometry: Geometry? = null

    fun update(settings: NotificationGestures, enabled: Boolean) {
        val metrics = context.resources.displayMetrics
        val width = (metrics.widthPixels * settings.edge / 100f).roundToInt()
        val height = (12 * metrics.density).roundToInt()
        val target = Geometry(width, height, settings.right, settings.belowStatusBar)
        if (!enabled || width == 0) return remove()
        if (geometry == target) return
        remove()
        val strip = View(context)
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var startX = 0f
        var startY = 0f
        var tracking = false
        strip.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    tracking = true
                }
                MotionEvent.ACTION_MOVE -> if (tracking) {
                    val dx = abs(event.rawX - startX)
                    val dy = event.rawY - startY
                    if (dx > slop && dx >= dy) tracking = false
                    else if (dy > maxOf(3 * slop.toFloat(), 32 * metrics.density)) {
                        tracking = false
                        IslandShade.dispatch(IslandShade.gestures.panel, startY)
                    }
                }
                else -> tracking = false
            }
            true
        }
        val params = WindowManager.LayoutParams(
            width, height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or (if (settings.right) Gravity.RIGHT else Gravity.LEFT)
            if (settings.belowStatusBar) return@apply
            flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (android.os.Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching { wm.addView(strip, params) }.onSuccess { view = strip; geometry = target }
    }

    fun remove() {
        view?.let { runCatching { wm.removeViewImmediate(it) } }
        view = null
        geometry = null
    }
}
