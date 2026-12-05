package com.voicetrust.ai.data.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.voicetrust.ai.domain.model.AudioFormatSpec
import com.voicetrust.ai.utils.DispatcherProvider
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Android Storage Access Framework (SAF) audio validator and MediaExtractor/MediaCodec decoder.
 *
 * - Reads selected documents exclusively through ContentResolver without broad storage permissions.
 * - Validates format compatibility, empty files, size limits, duration limits, missing metadata,
 *   and corrupted streams.
 * - Decodes validated audio into bounded 16-bit PCM frames for VoiceInferenceEngine handoff.
 */
class AndroidAudioImportProcessor(
    context: Context,
    private val dispatchers: DispatcherProvider
) : AudioImportProcessor {

    private val appContext = context.applicationContext

    override suspend fun inspectAndValidate(uriString: String): AudioImportResult =
        withContext(dispatchers.io) {
            val uri = runCatching { Uri.parse(uriString) }.getOrNull()
                ?: return@withContext AudioImportResult.Invalid(
                    AudioValidationFailure.CorruptedOrUnreadable(
                        "The selected document reference is invalid. Choose another audio file."
                    )
                )

            val contentResolver = appContext.contentResolver
            val resolvedMime = runCatching { contentResolver.getType(uri) }.getOrNull()

            var displayName: String? = null
            var sizeBytes: Long? = null

            runCatching {
                contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            val rawSize = cursor.getLong(sizeIdx)
                            if (rawSize >= 0L) sizeBytes = rawSize
                        }
                    }
                }
            }

            // Fallback size probe via AssetFileDescriptor when provider omits OpenableColumns.SIZE
            if (sizeBytes == null) {
                runCatching {
                    contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length >= 0L) {
                            sizeBytes = afd.length
                        }
                    }
                }
            }

            // Verify stream readability and guard against 0-byte empty files
            val firstByteCheck = runCatching {
                contentResolver.openInputStream(uri)?.use { stream ->
                    stream.read()
                }
            }.getOrElse {
                return@withContext AudioImportResult.Invalid(
                    AudioValidationFailure.CorruptedOrUnreadable(
                        "VoiceTrust AI could not read this file. It may have been moved or revoked by its storage provider."
                    )
                )
            }

            if (sizeBytes == 0L || firstByteCheck == null || firstByteCheck == -1) {
                return@withContext AudioImportResult.Invalid(AudioValidationFailure.EmptyFile)
            }

            val knownSize = sizeBytes
            if (knownSize != null && knownSize > AudioValidationLimits.MAX_FILE_SIZE_BYTES) {
                return@withContext AudioImportResult.Invalid(
                    AudioValidationFailure.FileTooLarge(
                        sizeBytes = knownSize,
                        maxBytes = AudioValidationLimits.MAX_FILE_SIZE_BYTES
                    )
                )
            }

            val detectedFormat = SupportedAudioFormat.fromMimeOrExtension(resolvedMime, displayName)
                ?: return@withContext AudioImportResult.Invalid(
                    AudioValidationFailure.UnsupportedFormat(resolvedMime ?: displayName?.substringAfterLast('.', ""))
                )

            // Probe actual container & audio track using MediaExtractor + MediaMetadataRetriever
            val trackProbe = probeAudioTrack(uri)
                ?: return@withContext AudioImportResult.Invalid(
                    AudioValidationFailure.CorruptedOrUnreadable(
                        "This file appears corrupted or does not contain a decodable audio track."
                    )
                )

            val trackMime = trackProbe.trackMime?.lowercase()
            if (
                trackMime != null &&
                SupportedAudioFormat.supportedTrackMimePrefixes.none { trackMime.startsWith(it) }
            ) {
                return@withContext AudioImportResult.Invalid(
                    AudioValidationFailure.UnsupportedFormat(trackMime)
                )
            }

            val durationMs = trackProbe.durationMs
            if (durationMs != null) {
                if (durationMs > AudioValidationLimits.MAX_DURATION_MS) {
                    return@withContext AudioImportResult.Invalid(
                        AudioValidationFailure.RecordingTooLong(
                            durationMs = durationMs,
                            maxDurationMs = AudioValidationLimits.MAX_DURATION_MS
                        )
                    )
                }
                if (durationMs in 1L until AudioValidationLimits.MIN_DURATION_MS) {
                    return@withContext AudioImportResult.Invalid(
                        AudioValidationFailure.RecordingTooShort(durationMs)
                    )
                }
            }

            val safeName = displayName?.takeIf { it.isNotBlank() } ?: "Selected Audio"
            val missingMetadata =
                displayName.isNullOrBlank() || durationMs == null || sizeBytes == null

            AudioImportResult.Valid(
                ImportedAudioFile(
                    uriString = uriString,
                    displayName = safeName,
                    format = detectedFormat,
                    mimeType = resolvedMime ?: trackProbe.trackMime,
                    durationMs = durationMs,
                    sizeBytes = sizeBytes,
                    sampleRateHz = trackProbe.sampleRateHz,
                    channelCount = trackProbe.channelCount,
                    hasMissingMetadata = missingMetadata
                )
            )
        }

    override suspend fun decodeForAnalysis(audioFile: ImportedAudioFile): AudioPreparationResult =
        withContext(dispatchers.io) {
            val uri = runCatching { Uri.parse(audioFile.uriString) }.getOrNull()
                ?: return@withContext AudioPreparationResult.Failed(
                    AudioValidationFailure.CorruptedOrUnreadable("Invalid audio document URI.")
                )

            val extractor = MediaExtractor()
            var codec: MediaCodec? = null

            try {
                extractor.setDataSource(appContext, uri, null)
                val audioTrackIndex = findAudioTrackIndex(extractor)
                if (audioTrackIndex < 0) {
                    return@withContext AudioPreparationResult.Failed(
                        AudioValidationFailure.CorruptedOrUnreadable(
                            "No playable audio track was found inside this file."
                        )
                    )
                }

                extractor.selectTrack(audioTrackIndex)
                val format = extractor.getTrackFormat(audioTrackIndex)
                val trackMime = format.getString(MediaFormat.KEY_MIME)
                    ?: return@withContext AudioPreparationResult.Failed(
                        AudioValidationFailure.CorruptedOrUnreadable("Missing audio track codec metadata.")
                    )

                val sampleRate = format.getIntegerOrNull(MediaFormat.KEY_SAMPLE_RATE)
                    ?: audioFile.sampleRateHz
                    ?: 16_000
                val channelCount = format.getIntegerOrNull(MediaFormat.KEY_CHANNEL_COUNT)
                    ?: audioFile.channelCount
                    ?: 1

                val pcmOutput = ByteArrayOutputStream()
                var decodedDurationUs = 0L

                if (trackMime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                    val sampleBuffer = java.nio.ByteBuffer.allocate(16 * 1024)
                    while (pcmOutput.size() < AudioValidationLimits.MAX_DECODED_PCM_BYTES) {
                        val readSize = extractor.readSampleData(sampleBuffer, 0)
                        if (readSize < 0) break
                        val bytesToCopy = minOf(
                            readSize,
                            AudioValidationLimits.MAX_DECODED_PCM_BYTES - pcmOutput.size()
                        )
                        val chunk = ByteArray(bytesToCopy)
                        sampleBuffer.get(chunk, 0, bytesToCopy)
                        pcmOutput.write(chunk)
                        sampleBuffer.clear()
                        decodedDurationUs = extractor.sampleTime.coerceAtLeast(decodedDurationUs)
                        extractor.advance()
                    }
                } else {
                    codec = MediaCodec.createDecoderByType(trackMime)
                    codec.configure(format, null, null, 0)
                    codec.start()

                    val bufferInfo = MediaCodec.BufferInfo()
                    var inputDone = false
                    var outputDone = false

                    while (!outputDone && pcmOutput.size() < AudioValidationLimits.MAX_DECODED_PCM_BYTES) {
                        if (!inputDone) {
                            val inputIndex = codec.dequeueInputBuffer(10_000L)
                            if (inputIndex >= 0) {
                                val inputBuffer = codec.getInputBuffer(inputIndex)
                                val sampleSize = if (inputBuffer != null) {
                                    extractor.readSampleData(inputBuffer, 0)
                                } else {
                                    -1
                                }
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        0,
                                        0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    inputDone = true
                                } else {
                                    val presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                                    codec.queueInputBuffer(
                                        inputIndex,
                                        0,
                                        sampleSize,
                                        presentationTimeUs,
                                        0
                                    )
                                    extractor.advance()
                                }
                            }
                        }

                        val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                        if (outputIndex >= 0) {
                            val outputBuffer = codec.getOutputBuffer(outputIndex)
                            if (outputBuffer != null && bufferInfo.size > 0) {
                                outputBuffer.position(bufferInfo.offset)
                                outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                val copyLen = minOf(
                                    bufferInfo.size,
                                    AudioValidationLimits.MAX_DECODED_PCM_BYTES - pcmOutput.size()
                                )
                                if (copyLen > 0) {
                                    val chunk = ByteArray(copyLen)
                                    outputBuffer.get(chunk, 0, copyLen)
                                    pcmOutput.write(chunk)
                                }
                                decodedDurationUs = bufferInfo.presentationTimeUs.coerceAtLeast(decodedDurationUs)
                            }
                            codec.releaseOutputBuffer(outputIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }

                val pcmBytes = pcmOutput.toByteArray()
                if (pcmBytes.isEmpty()) {
                    return@withContext AudioPreparationResult.Failed(
                        AudioValidationFailure.EmptyFile
                    )
                }

                val durationMs = audioFile.durationMs
                    ?: (decodedDurationUs / 1_000L).takeIf { it > 0L }
                    ?: estimatePcmDurationMs(pcmBytes.size, sampleRate, channelCount)

                if (durationMs > AudioValidationLimits.MAX_DURATION_MS) {
                    return@withContext AudioPreparationResult.Failed(
                        AudioValidationFailure.RecordingTooLong(
                            durationMs = durationMs,
                            maxDurationMs = AudioValidationLimits.MAX_DURATION_MS
                        )
                    )
                }

                AudioPreparationResult.Ready(
                    PreparedAudioPayload(
                        importedFile = audioFile.copy(
                            durationMs = audioFile.durationMs ?: durationMs,
                            sampleRateHz = sampleRate,
                            channelCount = channelCount
                        ),
                        formatSpec = AudioFormatSpec(
                            sampleRateHz = sampleRate,
                            channelCount = channelCount,
                            encodingBitDepth = 16
                        ),
                        decodedPcmBytes = pcmBytes,
                        decodedDurationMs = durationMs
                    )
                )
            } catch (_: Exception) {
                AudioPreparationResult.Failed(
                    AudioValidationFailure.CorruptedOrUnreadable(
                        "Decoding failed because the audio file is corrupted or uses an incompatible codec."
                    )
                )
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }

    private data class TrackProbeResult(
        val trackMime: String?,
        val durationMs: Long?,
        val sampleRateHz: Int?,
        val channelCount: Int?
    )

    private fun probeAudioTrack(uri: Uri): TrackProbeResult? {
        val extractor = MediaExtractor()
        val retriever = MediaMetadataRetriever()
        return try {
            extractor.setDataSource(appContext, uri, null)
            val trackIndex = findAudioTrackIndex(extractor)
            if (trackIndex < 0) return null

            val format = extractor.getTrackFormat(trackIndex)
            val trackMime = format.getString(MediaFormat.KEY_MIME)
            val sampleRate = format.getIntegerOrNull(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = format.getIntegerOrNull(MediaFormat.KEY_CHANNEL_COUNT)
            val extractorDurationMs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                runCatching { format.getLong(MediaFormat.KEY_DURATION) / 1_000L }.getOrNull()
            } else {
                null
            }

            val retrieverDurationMs = runCatching {
                retriever.setDataSource(appContext, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            }.getOrNull()

            val resolvedDuration = (retrieverDurationMs ?: extractorDurationMs)?.takeIf { it > 0L }

            TrackProbeResult(
                trackMime = trackMime,
                durationMs = resolvedDuration,
                sampleRateHz = sampleRate,
                channelCount = channelCount
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { extractor.release() }
            runCatching { retriever.release() }
        }
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int {
        for (index in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME)
            if (mime != null && mime.startsWith("audio/")) {
                return index
            }
        }
        return -1
    }

    private fun MediaFormat.getIntegerOrNull(key: String): Int? {
        return if (containsKey(key)) runCatching { getInteger(key) }.getOrNull() else null
    }

    private fun estimatePcmDurationMs(byteCount: Int, sampleRate: Int, channels: Int): Long {
        val bytesPerSecond = sampleRate.coerceAtLeast(8_000) * channels.coerceAtLeast(1) * 2
        return (byteCount.toLong() * 1_000L) / bytesPerSecond.toLong()
    }
}
