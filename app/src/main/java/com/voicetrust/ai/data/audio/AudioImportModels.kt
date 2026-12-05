package com.voicetrust.ai.data.audio

import com.voicetrust.ai.domain.model.AudioFormatSpec

/**
 * Audio container/codec formats supported by Android's MediaExtractor + MediaCodec pipeline.
 */
enum class SupportedAudioFormat(
    val displayLabel: String,
    val extensions: Set<String>,
    val mimeTypes: Set<String>
) {
    WAV(
        displayLabel = "WAV",
        extensions = setOf("wav"),
        mimeTypes = setOf("audio/wav", "audio/x-wav", "audio/vnd.wave")
    ),
    MP3(
        displayLabel = "MP3",
        extensions = setOf("mp3"),
        mimeTypes = setOf("audio/mpeg", "audio/mp3")
    ),
    M4A(
        displayLabel = "M4A",
        extensions = setOf("m4a"),
        mimeTypes = setOf("audio/mp4", "audio/x-m4a", "audio/m4a")
    ),
    AAC(
        displayLabel = "AAC",
        extensions = setOf("aac"),
        mimeTypes = setOf("audio/aac", "audio/aac-adts", "audio/x-aac")
    ),
    FLAC(
        displayLabel = "FLAC",
        extensions = setOf("flac"),
        mimeTypes = setOf("audio/flac", "audio/x-flac")
    );

    companion object {
        val supportedPickerMimeTypes: Array<String> = entries
            .flatMap { it.mimeTypes }
            .distinct()
            .toTypedArray()

        val supportedTrackMimePrefixes: Set<String> = setOf(
            "audio/raw",
            "audio/mpeg",
            "audio/mp4a-latm",
            "audio/flac",
            "audio/aac"
        )

        fun fromMimeOrExtension(mimeType: String?, fileName: String?): SupportedAudioFormat? {
            val normalizedMime = mimeType?.lowercase()?.trim()
            if (!normalizedMime.isNullOrBlank()) {
                entries.firstOrNull { normalizedMime in it.mimeTypes }?.let { return it }
            }
            val ext = fileName?.substringAfterLast('.', missingDelimiterValue = "")
                ?.lowercase()
                ?.trim()
            if (!ext.isNullOrBlank()) {
                entries.firstOrNull { ext in it.extensions }?.let { return it }
            }
            return null
        }
    }
}

/**
 * Guardrails for safe on-device audio validation and decoding.
 */
object AudioValidationLimits {
    const val MAX_FILE_SIZE_BYTES: Long = 25L * 1024L * 1024L // 25 MB
    const val MAX_DURATION_MS: Long = 10L * 60L * 1000L // 10 minutes
    const val MIN_DURATION_MS: Long = 500L // 0.5 seconds
    const val MAX_DECODED_PCM_BYTES: Int = 4 * 1024 * 1024 // Bounded in-memory PCM buffer
}

/**
 * Metadata for an audio document selected via Android Storage Access Framework (SAF).
 */
data class ImportedAudioFile(
    val uriString: String,
    val displayName: String,
    val format: SupportedAudioFormat,
    val mimeType: String?,
    val durationMs: Long?,
    val sizeBytes: Long?,
    val sampleRateHz: Int?,
    val channelCount: Int?,
    val hasMissingMetadata: Boolean
)

/**
 * Validated, decoded PCM payload ready for VoiceInferenceEngine evaluation.
 */
data class PreparedAudioPayload(
    val importedFile: ImportedAudioFile,
    val formatSpec: AudioFormatSpec,
    val decodedPcmBytes: ByteArray,
    val decodedDurationMs: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PreparedAudioPayload) return false
        return importedFile == other.importedFile &&
            formatSpec == other.formatSpec &&
            decodedPcmBytes.contentEquals(other.decodedPcmBytes) &&
            decodedDurationMs == other.decodedDurationMs
    }

    override fun hashCode(): Int {
        var result = importedFile.hashCode()
        result = 31 * result + formatSpec.hashCode()
        result = 31 * result + decodedPcmBytes.contentHashCode()
        result = 31 * result + decodedDurationMs.hashCode()
        return result
    }
}

/**
 * Specific, user-actionable validation failures during audio import or preparation.
 */
sealed interface AudioValidationFailure {
    val title: String
    val message: String

    data class UnsupportedFormat(val detectedLabel: String?) : AudioValidationFailure {
        override val title: String = "Unsupported Audio Format"
        override val message: String = buildString {
            append("This file")
            if (!detectedLabel.isNullOrBlank()) {
                append(" ($detectedLabel)")
            }
            append(" cannot be processed. Choose a WAV, MP3, M4A, AAC, or FLAC audio file.")
        }
    }

    data object EmptyFile : AudioValidationFailure {
        override val title: String = "Empty Audio File"
        override val message: String =
            "The selected file contains no audio data (0 bytes). Choose another recording."
    }

    data class FileTooLarge(val sizeBytes: Long, val maxBytes: Long) : AudioValidationFailure {
        override val title: String = "File Exceeds Size Limit"
        override val message: String =
            "This file is ${formatMegabytes(sizeBytes)}, which exceeds the ${formatMegabytes(maxBytes)} limit. Trim or compress the clip and try again."
    }

    data class RecordingTooLong(val durationMs: Long, val maxDurationMs: Long) : AudioValidationFailure {
        override val title: String = "Recording Too Long"
        override val message: String =
            "This recording is longer than ${maxDurationMs / 60_000L} minutes. Choose a shorter clip for voice verification."
    }

    data class RecordingTooShort(val durationMs: Long) : AudioValidationFailure {
        override val title: String = "Recording Too Short"
        override val message: String =
            "This clip is under half a second long. Choose a recording with at least a short spoken phrase."
    }

    data class CorruptedOrUnreadable(val detail: String) : AudioValidationFailure {
        override val title: String = "Unreadable or Corrupted Audio"
        override val message: String = detail
    }
}

sealed interface AudioImportResult {
    data class Valid(val audioFile: ImportedAudioFile) : AudioImportResult
    data class Invalid(val failure: AudioValidationFailure) : AudioImportResult
}

sealed interface AudioPreparationResult {
    data class Ready(val payload: PreparedAudioPayload) : AudioPreparationResult
    data class Failed(val failure: AudioValidationFailure) : AudioPreparationResult
}

interface AudioImportProcessor {
    suspend fun inspectAndValidate(uriString: String): AudioImportResult
    suspend fun decodeForAnalysis(audioFile: ImportedAudioFile): AudioPreparationResult
}

private fun formatMegabytes(bytes: Long): String {
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format("%.1f MB", mb)
}
