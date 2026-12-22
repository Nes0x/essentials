package com.sameerasw.essentials.mediachip

import android.app.KeyguardManager
import android.content.Context
import android.content.SharedPreferences
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.compose.ui.graphics.Color
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.island.plugins.accentFrom
import com.sameerasw.essentials.island.plugins.media.IslandMediaState
import com.sameerasw.essentials.island.plugins.media.MediaSessionSource
import com.sameerasw.essentials.island.plugins.media.MediaSnapshot
import com.sameerasw.essentials.island.plugins.media.nextTrack
import kotlinx.coroutines.*

object MediaChipController {
    private var indicator: IndicatorSession? = null
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            null, SettingsRepository.KEY_MEDIA_CHIP_ENABLED -> indicator?.sync()
            SettingsRepository.KEY_ISLAND_MEDIA_EXCLUDED_APPS,
            SettingsRepository.KEY_ISLAND_MEDIA_USE_ART_COLOR,
            SettingsRepository.KEY_MEDIA_CHIP_UNDO -> indicator?.refresh()
        }
    }

    fun attach(service: Context) {
        if (indicator != null || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val settings = SettingsRepository(service)
        indicator = IndicatorSession(service, settings)
        settings.registerOnSharedPreferenceChangeListener(listener)
        indicator?.sync()
    }

    fun hide() = indicator?.hide()

    fun detach() {
        indicator?.apply {
            settings.unregisterOnSharedPreferenceChangeListener(listener)
            close()
        }
        indicator = null
    }
}

private class IndicatorSession(private val context: Context, val settings: SettingsRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sessions = MediaSessionSource(context, Handler(Looper.getMainLooper()), ::evaluate)
    private val banner = MediaChip(context, settings)
    private var events = PlaybackIndicator()
    private var rendering: Job? = null
    private var timeout: Job? = null
    private var visible: TrackIdentity? = null

    fun sync() {
        if (settings.isMediaChipEnabled()) {
            sessions.start()
        } else {
            sessions.stop()
            events = PlaybackIndicator()
            hide()
        }
    }

    fun refresh() {
        if (visible != null) evaluate()
    }

    fun close() {
        sessions.stop()
        hide()
        scope.cancel()
    }

    fun hide() {
        visible = null
        timeout?.cancel()
        timeout = null
        rendering?.cancel()
        rendering = null
        banner.dismiss()
    }

    private fun player(): MediaController? {
        val excluded = settings.loadIslandMediaExcludedApps().filter { it.isEnabled }.mapTo(mutableSetOf()) { it.packageName }
        return sessions.all.firstOrNull {
            it.packageName !in excluded && it.playbackState?.state == PlaybackState.STATE_PLAYING
        }
    }

    private fun canDisplay() = settings.isMediaChipEnabled() && Settings.canDrawOverlays(context) &&
        context.getSystemService(PowerManager::class.java)?.isInteractive == true &&
        context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false

    private fun evaluate() {
        val controller = player()
        val metadata = controller?.metadata
        val track = controller?.let { metadata?.identity(it.packageName) }
        val options = settings.indicatorOptions()
        val change = events.observe(track, options)
        if (controller == null || track == null || change == PlaybackIndicator.Change.HIDE || !canDisplay()) {
            hide()
            return
        }
        if (change == PlaybackIndicator.Change.SHOW) {
            hide()
            visible = track
        }
        if (visible != track) return
        render(controller, track, options)
    }

    private fun render(controller: MediaController, track: TrackIdentity, options: IndicatorOptions) {
        val metadata = controller.metadata
        rendering?.cancel()
        rendering = scope.launch {
            val pill = IslandMediaState.current.value?.takeIf {
                it.sessionToken == controller.sessionToken && it.title == track.title && it.artist == track.artist
            }
            val art = withContext(Dispatchers.IO) {
                runCatching { artwork(track, metadata, pill) }.getOrElse {
                    Log.w("MediaChip", "Could not read artwork", it)
                    IndicatorArt(null, null)
                }
            }
            if (!current(controller, track)) return@launch
            val next = guardedNext(
                supported = controller.supportsNext(),
                stillAvailable = { current(controller, track) && controller.supportsNext() },
                next = {
                    runCatching(pill?.actions?.next ?: controller::nextTrack)
                        .onFailure { Log.w("MediaChip", "Next failed", it) }
                },
            )
            val pause: (() -> Unit)? = if (!options.pauseButton) null else ({
                if (current(controller, track)) {
                    runCatching { controller.transportControls.pause() }.onFailure { Log.w("MediaChip", "Pause failed", it) }
                    hide()
                }
            })
            banner.show(IndicatorContent(track, art, next, pause))
            if (timeout == null) {
                timeout = scope.launch {
                    delay(options.durationMs)
                    hide()
                }
            }
        }
    }

    private fun current(controller: MediaController, track: TrackIdentity) =
        visible == track && canDisplay() && player()?.sessionToken == controller.sessionToken &&
            controller.metadata?.identity(controller.packageName) == track

    private fun artwork(track: TrackIdentity, metadata: MediaMetadata?, pill: MediaSnapshot?): IndicatorArt {
        val bitmap = pill?.artwork ?: MediaSessionSource.artwork(context, metadata)
            ?: MediaSessionSource.appIcon(context, track.packageName)
        val accent = if (settings.isIslandMediaUseArtColorEnabled()) {
            pill?.accent ?: accentFrom(bitmap)?.let { Color(it) }
        } else null
        return IndicatorArt(bitmap, accent)
    }
}

private fun MediaMetadata.identity(packageName: String): TrackIdentity? {
    val title = getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf(String::isNotBlank)
        ?: getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf(String::isNotBlank) ?: return null
    val artist = getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf(String::isNotBlank)
        ?: getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
    return TrackIdentity(packageName, title, artist)
}

private fun MediaController.supportsNext() =
    (playbackState?.actions ?: 0L) and PlaybackState.ACTION_SKIP_TO_NEXT != 0L

private fun SettingsRepository.indicatorOptions() = IndicatorOptions(
    newTrack = getBoolean(SettingsRepository.KEY_MEDIA_CHIP_NEW_TRACK, true),
    resume = getBoolean(SettingsRepository.KEY_MEDIA_CHIP_RESUME, true),
    durationMs = getInt(SettingsRepository.KEY_MEDIA_CHIP_DURATION, SettingsRepository.MEDIA_CHIP_DEFAULT_DURATION)
        .coerceIn(2, 15) * 1000L,
    pauseButton = getBoolean(SettingsRepository.KEY_MEDIA_CHIP_UNDO, false),
)
