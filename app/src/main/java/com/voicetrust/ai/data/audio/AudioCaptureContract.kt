package com.voicetrust.ai.data.audio

import com.voicetrust.ai.domain.model.AudioFormatSpec
import kotlinx.coroutines.flow.Flow

/**
 * Raw PCM frame chunk emitted by a concrete Android AudioRecord implementation
 * in the audio processing phase.
 */
data class AudioFrameChunk(
    val pcmBytes: ByteArray,
    val timestampMs: Long,
    val spec: AudioFormatSpec
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioFrameChunk) return false
        return pcmBytes.contentEquals(other.pcmBytes) &&
            timestampMs == other.timestampMs &&
            spec == other.spec
    }

    override fun hashCode(): Int {
        var result = pcmBytes.contentHashCode()
        result = 31 * result + timestampMs.hashCode()
        result = 31 * result + spec.hashCode()
        return result
    }
}

interface AudioCaptureSource {
    val formatSpec: AudioFormatSpec
    fun streamFrames(): Flow<AudioFrameChunk>
    fun stop()
}
