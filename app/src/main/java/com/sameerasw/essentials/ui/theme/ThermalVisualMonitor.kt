package com.sameerasw.essentials.ui.theme

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Event driven and opt-in. No polling, persistent preference changes or new permissions. */
internal object ThermalVisualMonitor {
    fun observe(context: Context, onReduced: (Boolean) -> Unit): () -> Unit =
        if (Build.VERSION.SDK_INT >= 29) Api29.observe(context, onReduced) else { {} }

    @RequiresApi(29)
    private object Api29 {
        fun observe(context: Context, onReduced: (Boolean) -> Unit): () -> Unit {
            val power = context.getSystemService(PowerManager::class.java) ?: return {}
            var active = true
            var reduced = false
            val listener = PowerManager.OnThermalStatusChangedListener { status ->
                if (active) {
                    val next = ThermalVisualPolicy.reduced(reduced, status)
                    if (next != reduced) {
                        reduced = next
                        onReduced(next)
                    }
                }
            }
            val registered = runCatching {
                power.addThermalStatusListener(listener)
                true
            }.getOrDefault(false)
            if (!registered) return {}
            runCatching { listener.onThermalStatusChanged(power.currentThermalStatus) }
            return {
                active = false
                runCatching { power.removeThermalStatusListener(listener) }
            }
        }
    }
}

@Composable
internal fun rememberThermalVisualReduction(enabled: Boolean): Boolean {
    val context = LocalContext.current
    var reduced by remember(context, enabled) { mutableStateOf(false) }
    DisposableEffect(context, enabled) {
        val stop = if (enabled) ThermalVisualMonitor.observe(context) { reduced = it } else ({})
        onDispose { stop() }
    }
    return enabled && reduced
}
