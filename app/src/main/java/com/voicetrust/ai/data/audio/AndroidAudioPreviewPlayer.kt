package com.voicetrust.ai.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlaybackState(
    val isLoaded: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

interface AudioPreviewPlayer {
    val playbackState: StateFlow<AudioPlaybackState>
    fun load(uriString: String, fallbackDurationMs: Long?)
    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun stop()
    fun release()
}

/**
 * Local MediaPlayer wrapper allowing users to listen to their selected SAF audio clip before analysis.
 */
class AndroidAudioPreviewPlayer(
    context: Context
) : AudioPreviewPlayer {

    private val appContext = context.applicationContext
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _playbackState = MutableStateFlow(AudioPlaybackState())
    override val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

    override fun load(uriString: String, fallbackDurationMs: Long?) {
        stopAndReleasePlayer()
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
        if (uri == null) {
            _playbackState.value = AudioPlaybackState(
                errorMessage = "Unable to open audio preview for this file."
            )
            return
        }

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(appContext, uri)
                setOnCompletionListener {
                    stopProgressTicker()
                    _playbackState.update { current ->
                        current.copy(isPlaying = false, positionMs = current.durationMs)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    stopProgressTicker()
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            errorMessage = "Playback failed for this audio clip."
                        )
                    }
                    true
                }
                prepare()
            }

            mediaPlayer = player
            val resolvedDuration = player.duration.toLong().takeIf { it > 0L }
                ?: fallbackDurationMs
                ?: 0L

            _playbackState.value = AudioPlaybackState(
                isLoaded = true,
                isPlaying = false,
                positionMs = 0L,
                durationMs = resolvedDuration,
                errorMessage = null
            )
        }.onFailure {
            stopAndReleasePlayer()
            _playbackState.value = AudioPlaybackState(
                isLoaded = false,
                errorMessage = "Preview playback is unavailable for this clip."
            )
        }
    }

    override fun togglePlayPause() {
        val player = mediaPlayer ?: return
        runCatching {
            if (player.isPlaying) {
                player.pause()
                stopProgressTicker()
                _playbackState.update {
                    it.copy(isPlaying = false, positionMs = player.currentPosition.toLong())
                }
            } else {
                if (
                    _playbackState.value.durationMs > 0L &&
                    _playbackState.value.positionMs >= _playbackState.value.durationMs
                ) {
                    player.seekTo(0)
                }
                player.start()
                _playbackState.update { it.copy(isPlaying = true, errorMessage = null) }
                startProgressTicker()
            }
        }.onFailure {
            stopProgressTicker()
            _playbackState.update {
                it.copy(isPlaying = false, errorMessage = "Unable to play this audio file.")
            }
        }
    }

    override fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _playbackState.value.durationMs.coerceAtLeast(0L))
        runCatching {
            player.seekTo(clamped.toInt())
            _playbackState.update { it.copy(positionMs = clamped) }
        }
    }

    override fun stop() {
        stopAndReleasePlayer()
        _playbackState.value = AudioPlaybackState()
    }

    override fun release() {
        stopAndReleasePlayer()
        playerScope.cancel()
    }

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = playerScope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                _playbackState.update { it.copy(isPlaying = playing, positionMs = pos) }
                if (!playing) break
                delay(150L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun stopAndReleasePlayer() {
        stopProgressTicker()
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }
}
