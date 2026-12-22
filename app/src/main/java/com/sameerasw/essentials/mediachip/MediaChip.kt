package com.sameerasw.essentials.mediachip

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.view.Display
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.service.CameraGeometryResolver
import com.sameerasw.essentials.island.service.OverlayLifecycleOwner
import com.sameerasw.essentials.island.ui.IslandColorBridge
import com.sameerasw.essentials.island.ui.components.MediaArtCue
import com.sameerasw.essentials.island.ui.components.islandSectionBackground
import kotlin.math.roundToInt

internal data class IndicatorArt(val image: Bitmap?, val accent: Color?)
internal data class IndicatorContent(
    val track: TrackIdentity,
    val art: IndicatorArt,
    val next: (() -> Unit)?,
    val pause: (() -> Unit)?,
)

internal class MediaChip(service: Context, private val settings: SettingsRepository) {
    private val context by lazy {
        val display = service.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        if (display == null) service
        else service.createDisplayContext(display).createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    }
    private val manager by lazy { context.getSystemService(WindowManager::class.java) }
    private var window: ComposeView? = null
    private var owner: OverlayLifecycleOwner? = null
    private var content by mutableStateOf<IndicatorContent?>(null)

    fun show(model: IndicatorContent) {
        try {
            val wm = manager ?: return
            content = model
            val params = layout(wm, model.next == null && model.pause == null)
            val attached = window
            if (attached != null) {
                wm.updateViewLayout(attached, params)
                return
            }
            val lifecycle = OverlayLifecycleOwner().also { owner = it; it.onCreate() }
            val view = ComposeView(context).apply {
                setViewTreeLifecycleOwner(lifecycle)
                setViewTreeSavedStateRegistryOwner(lifecycle)
                setViewTreeViewModelStoreOwner(lifecycle)
                setContent { content?.let { PlaybackBanner(it) } }
            }
            window = view
            wm.addView(view, params)
        } catch (error: RuntimeException) {
            dismiss()
            Log.w("MediaChip", "Could not display playback indicator", error)
        }
    }

    private fun layout(wm: WindowManager, passive: Boolean): LayoutParams {
        val camera = CameraGeometryResolver.resolve(context, wm, settings)
        val density = context.resources.displayMetrics.density
        val width = minOf(camera.screenWidth - 32 * density, 380 * density).roundToInt()
        return LayoutParams(
            width, LayoutParams.WRAP_CONTENT, LayoutParams.TYPE_APPLICATION_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            if (passive) flags = flags or LayoutParams.FLAG_NOT_TOUCHABLE
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setFitInsetsTypes(0)
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            y = (camera.surfaceTop + camera.compactHeight + 8 * density).roundToInt()
        }
    }

    fun dismiss() {
        window?.let {
            runCatching { manager?.removeViewImmediate(it) }
            it.disposeComposition()
        }
        owner?.onDestroy()
        owner = null
        window = null
        content = null
    }
}

@Composable
internal fun PlaybackBanner(model: IndicatorContent) {
    val tint by IslandColorBridge.providerAccent.collectAsState()
    val accent = model.art.accent ?: tint?.let { Color(it) } ?: Color.White
    val tap = model.next?.let {
        Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.media_chip_next), onClick = it)
    } ?: Modifier
    Surface(shape = CircleShape, color = islandSectionBackground(accent), contentColor = Color.White) {
        Row(
            Modifier.fillMaxWidth().then(tap).padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MediaArtCue(model.art.image, accent, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(model.track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (model.track.artist.isNotBlank()) {
                    Text(model.track.artist, color = accent, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            model.pause?.let { pause ->
                IconButton(onClick = pause) {
                    Icon(painterResource(R.drawable.rounded_pause_24), stringResource(R.string.media_chip_pause), tint = accent)
                }
            }
        }
    }
}
