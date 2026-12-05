package com.voicetrust.ai.data.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.voicetrust.ai.utils.DispatcherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * Memory-bounded Android MediaExtractor + MediaCodec streaming decoder.
 *
 * - Reads selected SAF document incrementally without loading large uncompressed files wholly into RAM.
 * - Converts each decoded 16-bit PCM buffer into a temporary float chunk and forwards it to [onChunk].
 * - Checks coroutine cancellation on every decode iteration and releases native codec/extractor handles
 *   deterministically inside finally.
 */
class AndroidMediaCodecStreamingDecoder(
    context: Context,
    private val dispatchers: DispatcherProvider
) : StreamingAudioDecoder {

    private val appContext = context.applicationContext

    override suspend fun decodeStreaming(
        audioFile: ImportedAudioFile,
        maxSourceDurationMs: Long,
        onMetadata: (DecodedAudioMetadata) -> Unit,
        onChunk: suspend (interleavedSamples: FloatArray, validLength: Int) -> Unit
    ) = withContext(dispatchers.io) {
        currentCoroutineContext().ensureActive()

        val uri = runCatching { Uri.parse(audioFile.uriString) }.getOrNull()
            ?: throw IllegalArgumentException("Invalid audio document URI.")

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null

        try {
            extractor.setDataSource(appContext, uri, null)
            val audioTrackIndex = findAudioTrackIndex(extractor)
            if (audioTrackIndex < 0) {
                throw IllegalStateException("No playable audio track was found inside this file.")
            }

            extractor.selectTrack(audioTrackIndex)
            val format = extractor.getTrackFormat(audioTrackIndex)
            val trackMime = format.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Missing audio track codec metadata.")

            val sampleRate = format.getIntegerOrNull(MediaFormat.KEY_SAMPLE_RATE)
                ?: audioFile.sampleRateHz
                ?: throw IllegalStateException("Unable to determine source sample rate from audio track.")
            val channelCount = format.getIntegerOrNull(MediaFormat.KEY_CHANNEL_COUNT)
                ?: audioFile.channelCount
                ?: 1

            onMetadata(
                DecodedAudioMetadata(
                    sampleRateHz = sampleRate,
                    channelCount = channelCount,
                    estimatedDurationMs = audioFile.durationMs
                )
            )

            val maxSourceFrames = ((maxSourceDurationMs.toDouble() / 1_000.0) * sampleRate.toDouble())
                .toLong()
                .coerceAtLeast(sampleRate.toLong())
            var decodedFramesTotal = 0L

            if (trackMime == MediaFormat.MIMETYPE_AUDIO_RAW) {
                val readBuffer = ByteBuffer.allocate(RAW_READ_CHUNK_BYTES)
                val scratchBytes = ByteArray(RAW_READ_CHUNK_BYTES)

                while (decodedFramesTotal < maxSourceFrames) {
                    currentCoroutineContext().ensureActive()
                    readBuffer.clear()
                    val readSize = extractor.readSampleData(readBuffer, 0)
                    if (readSize < 0) break

                    val alignedBytes = readSize - (readSize % (channelCount * 2))
                    if (alignedBytes > 0) {
                        readBuffer.get(scratchBytes, 0, alignedBytes)
                        val floatChunk = AudioDspPipeline.pcm16LeBytesToFloat(scratchBytes, alignedBytes)
                        val framesInChunk = floatChunk.size / channelCount
                        onChunk(floatChunk, floatChunk.size)
                        floatChunk.fill(0f) // Zero temporary chunk buffer immediately
                        decodedFramesTotal += framesInChunk
                    }
                    extractor.advance()
                }
                scratchBytes.fill(0)
            } else {
                codec = MediaCodec.createDecoderByType(trackMime)
                codec.configure(format, null, null, 0)
                codec.start()

                val bufferInfo = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var currentSampleRate = sampleRate
                var currentChannels = channelCount

                while (!outputDone && decodedFramesTotal < maxSourceFrames) {
                    currentCoroutineContext().ensureActive()

                    if (!inputDone) {
                        val inputIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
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
                                val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inputIndex, 0, sampleSize, ptsUs, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outputIndex = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                    when {
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFormat = codec.outputFormat
                            currentSampleRate = outFormat.getIntegerOrNull(MediaFormat.KEY_SAMPLE_RATE)
                                ?: currentSampleRate
                            currentChannels = outFormat.getIntegerOrNull(MediaFormat.KEY_CHANNEL_COUNT)
                                ?: currentChannels
                            onMetadata(
                                DecodedAudioMetadata(
                                    sampleRateHz = currentSampleRate,
                                    channelCount = currentChannels,
                                    estimatedDurationMs = audioFile.durationMs
                                )
                            )
                        }
                        outputIndex >= 0 -> {
                            val outputBuffer = codec.getOutputBuffer(outputIndex)
                            if (outputBuffer != null && bufferInfo.size > 0) {
                                outputBuffer.position(bufferInfo.offset)
                                outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                val alignedBytes = bufferInfo.size - (bufferInfo.size % (currentChannels * 2))
                                if (alignedBytes > 0) {
                                    val tempBytes = ByteArray(alignedBytes)
                                    outputBuffer.get(tempBytes, 0, alignedBytes)
                                    val floatChunk = AudioDspPipeline.pcm16LeBytesToFloat(tempBytes, alignedBytes)
                                    tempBytes.fill(0)
                                    val framesInChunk = floatChunk.size / currentChannels
                                    onChunk(floatChunk, floatChunk.size)
                                    floatChunk.fill(0f) // Zero temporary chunk buffer immediately
                                    decodedFramesTotal += framesInChunk
                                }
                            }
                            codec.releaseOutputBuffer(outputIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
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

    companion object {
        private const val RAW_READ_CHUNK_BYTES = 16 * 1024
        private const val CODEC_TIMEOUT_US = 10_000L
    }
}
