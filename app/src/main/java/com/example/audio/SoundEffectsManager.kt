package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.example.model.SoundAssetState
import com.example.model.SoundCategory
import com.example.model.SoundSettings
import java.util.concurrent.ConcurrentHashMap

/**
 * Real SoundPool audio cue manager (`USAGE_ASSISTANCE_SONIFICATION`).
 * Loads real MP3 assets from `assets/sfx/<key>.mp3` or `res/raw/<key>` when supplied.
 * Never fabricates or synthesizes placeholder audio; reports honest readiness state per cue.
 */
class SoundEffectsManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val loadedSoundIds = ConcurrentHashMap<String, Int>()
    private val lastPlayedByCategory = ConcurrentHashMap<SoundCategory, Long>()
    private val assetStates = mutableListOf<SoundAssetState>()

    @Volatile
    private var released = false

    init {
        registerAllCues()
    }

    private fun registerAllCues() {
        val descriptors = listOf(
            CueSpec("sfx_tap_glass", "Glass Control Tap", SoundCategory.UI_TAP),
            CueSpec("sfx_tab_switch", "Navigation Tab Morph", SoundCategory.NAVIGATION),
            CueSpec("sfx_refresh_pulse", "Telemetry Refresh Pulse", SoundCategory.TELEMETRY_ACTION),
            CueSpec("sfx_boost_complete", "RAM Boost Complete", SoundCategory.TELEMETRY_ACTION),
            CueSpec("sfx_alert_warning", "Diagnostic Alert Warning", SoundCategory.ALERT),
            CueSpec("sfx_shizuku_connected", "Privilege Connected", SoundCategory.TELEMETRY_ACTION),
        )

        val assetFiles = runCatching { context.assets.list("sfx")?.toSet().orEmpty() }.getOrDefault(emptySet())
        descriptors.forEach { spec ->
            val assetFileName = "${spec.key}.mp3"
            var loaded = false
            var sourceNote = "Awaiting MP3 in assets/sfx/$assetFileName"

            if (assetFiles.contains(assetFileName)) {
                runCatching {
                    context.assets.openFd("sfx/$assetFileName").use { afd ->
                        val id = soundPool.load(afd, 1)
                        if (id > 0) {
                            loadedSoundIds[spec.key] = id
                            loaded = true
                            sourceNote = "Loaded from assets/sfx/$assetFileName"
                        }
                    }
                }
            }

            if (!loaded) {
                val rawResId = context.resources.getIdentifier(spec.key, "raw", context.packageName)
                if (rawResId != 0) {
                    val id = soundPool.load(context, rawResId, 1)
                    if (id > 0) {
                        loadedSoundIds[spec.key] = id
                        loaded = true
                        sourceNote = "Loaded from res/raw/${spec.key}"
                    }
                }
            }

            assetStates += SoundAssetState(
                key = spec.key,
                label = spec.label,
                category = spec.category,
                isLoaded = loaded,
                sourceNote = sourceNote,
            )
        }
    }

    fun getAssetStates(): List<SoundAssetState> = assetStates.toList()

    fun loadedCount(): Int = assetStates.count { it.isLoaded }

    fun play(
        key: String,
        category: SoundCategory,
        settings: SoundSettings,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (released) return false
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (!shouldPlaySound(
                settings = settings,
                category = category,
                isNormalRinger = ringerMode == AudioManager.RINGER_MODE_NORMAL,
                lastPlayedMs = lastPlayedByCategory[category] ?: 0L,
                nowMs = nowMs,
            )
        ) {
            return false
        }
        val soundId = loadedSoundIds[key] ?: return false
        val vol = settings.masterVolume.coerceIn(0f, 1f)
        soundPool.play(soundId, vol, vol, 1, 0, 1.0f)
        lastPlayedByCategory[category] = nowMs
        return true
    }

    fun release() {
        if (released) return
        released = true
        runCatching { soundPool.release() }
    }

    private data class CueSpec(
        val key: String,
        val label: String,
        val category: SoundCategory,
    )

    companion object {
        const val CUE_TAP = "sfx_tap_glass"
        const val CUE_TAB = "sfx_tab_switch"
        const val CUE_REFRESH = "sfx_refresh_pulse"
        const val CUE_BOOST = "sfx_boost_complete"
        const val CUE_ALERT = "sfx_alert_warning"
        const val CUE_PRIVILEGE = "sfx_shizuku_connected"

        fun cooldownMsFor(category: SoundCategory): Long = when (category) {
            SoundCategory.UI_TAP -> 120L
            SoundCategory.NAVIGATION -> 180L
            SoundCategory.TELEMETRY_ACTION -> 450L
            SoundCategory.ALERT -> 900L
        }

        fun shouldPlaySound(
            settings: SoundSettings,
            category: SoundCategory,
            isNormalRinger: Boolean,
            lastPlayedMs: Long,
            nowMs: Long,
        ): Boolean {
            if (!settings.enabled || !isNormalRinger || settings.masterVolume <= 0.01f) return false
            val categoryEnabled = when (category) {
                SoundCategory.UI_TAP -> settings.uiTapsEnabled
                SoundCategory.NAVIGATION -> settings.navigationEnabled
                SoundCategory.TELEMETRY_ACTION -> settings.telemetryActionsEnabled
                SoundCategory.ALERT -> settings.alertsEnabled
            }
            if (!categoryEnabled) return false
            return (nowMs - lastPlayedMs) >= cooldownMsFor(category)
        }
    }
}
