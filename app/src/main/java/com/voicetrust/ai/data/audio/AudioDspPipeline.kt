package com.voicetrust.ai.data.audio

import com.voicetrust.ai.ai.AntiSpoofingModelInputSpec
import com.voicetrust.ai.ai.SegmentPaddingStrategy
import com.voicetrust.ai.ai.WaveformNormalizationMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure, deterministic audio DSP utilities separated from Android framework APIs for strict unit testing.
 *
 * - Channel conversion (downmix multi-channel to mono or pass-through exact match).
 * - Anti-aliased resampling (windowed-sinc when downsampling, linear interpolation when upsampling).
 * - Model-directed waveform normalization (no assumptions; obeys AntiSpoofingModelInputSpec).
 * - Fixed-window segmentation with documented padding (REPEAT_PAD or ZERO_PAD).
 * - Strict tensor dimension and numerical validity checks (rejects NaN/Infinity/shape mismatches).
 */
object AudioDspPipeline {

    private const val NORM_EPSILON = 1e-7f
    private const val SINC_KERNEL_HALF_WIDTH = 8

    /**
     * Converts little-endian 16-bit signed PCM bytes into float32 samples in [-1.0, 1.0].
     */
    fun pcm16LeBytesToFloat(
        pcmBytes: ByteArray,
        byteLength: Int = pcmBytes.size
    ): FloatArray {
        val sampleCount = (byteLength.coerceAtMost(pcmBytes.size)) / 2
        val output = FloatArray(sampleCount)
        var byteIdx = 0
        for (i in 0 until sampleCount) {
            val lo = pcmBytes[byteIdx].toInt() and 0xFF
            val hi = pcmBytes[byteIdx + 1].toInt()
            val sample16 = (hi shl 8) or lo
            output[i] = (sample16.toFloat() / 32768.0f).coerceIn(-1.0f, 1.0f)
            byteIdx += 2
        }
        return output
    }

    /**
     * Converts interleaved PCM float samples from [sourceChannels] to [targetChannels].
     * Supports mono downmix (averaging channels cleanly) and 1->2 dual-mono expansion if a model ever requires stereo.
     */
    fun convertChannels(
        interleavedSamples: FloatArray,
        validLength: Int = interleavedSamples.size,
        sourceChannels: Int,
        targetChannels: Int
    ): FloatArray {
        require(sourceChannels >= 1) { "sourceChannels must be >= 1" }
        require(targetChannels in 1..2) { "targetChannels must be 1 or 2" }

        val frameCount = validLength.coerceAtMost(interleavedSamples.size) / sourceChannels
        if (frameCount <= 0) return FloatArray(0)

        if (sourceChannels == targetChannels) {
            return interleavedSamples.copyOf(frameCount * sourceChannels)
        }

        if (targetChannels == 1) {
            val mono = FloatArray(frameCount)
            val invChannels = 1.0f / sourceChannels.toFloat()
            var srcIdx = 0
            for (frame in 0 until frameCount) {
                var sum = 0.0f
                for (ch in 0 until sourceChannels) {
                    sum += interleavedSamples[srcIdx + ch]
                }
                mono[frame] = sum * invChannels
                srcIdx += sourceChannels
            }
            return mono
        }

        // targetChannels == 2
        val stereo = FloatArray(frameCount * 2)
        if (sourceChannels == 1) {
            for (frame in 0 until frameCount) {
                val sample = interleavedSamples[frame]
                stereo[frame * 2] = sample
                stereo[frame * 2 + 1] = sample
            }
        } else {
            // Take first two channels for >2ch surround input targeting stereo
            for (frame in 0 until frameCount) {
                val base = frame * sourceChannels
                stereo[frame * 2] = interleavedSamples[base]
                stereo[frame * 2 + 1] = interleavedSamples[base + 1]
            }
        }
        return stereo
    }

    /**
     * Resamples a single-channel waveform from [sourceRateHz] to [targetRateHz].
     * Uses Hann-windowed sinc low-pass resampling when downsampling to attenuate aliasing,
     * and linear interpolation when upsampling.
     */
    fun resampleMono(
        input: FloatArray,
        sourceRateHz: Int,
        targetRateHz: Int
    ): FloatArray {
        require(sourceRateHz > 0 && targetRateHz > 0) {
            "Sample rates must be positive (got $sourceRateHz -> $targetRateHz)"
        }
        if (input.isEmpty()) return FloatArray(0)
        if (sourceRateHz == targetRateHz) return input.copyOf()

        val ratio = sourceRateHz.toDouble() / targetRateHz.toDouble()
        val outputLength = max(1, (input.size.toDouble() / ratio).roundToInt())
        val output = FloatArray(outputLength)

        if (targetRateHz < sourceRateHz) {
            // Downsampling: Hann-windowed low-pass sinc filter with cutoff at Nyquist of targetRateHz
            val cutoff = targetRateHz.toDouble() / sourceRateHz.toDouble()
            val halfWindow = max(SINC_KERNEL_HALF_WIDTH, (SINC_KERNEL_HALF_WIDTH / cutoff).roundToInt())

            for (outIdx in 0 until outputLength) {
                val center = outIdx * ratio
                val start = max(0, floor(center).toInt() - halfWindow)
                val end = min(input.size - 1, floor(center).toInt() + halfWindow)

                var accum = 0.0
                var weightSum = 0.0
                for (srcIdx in start..end) {
                    val delta = srcIdx - center
                    val normalizedWindowPos = (delta / halfWindow.toDouble()).coerceIn(-1.0, 1.0)
                    val hann = 0.5 * (1.0 + cos(PI * normalizedWindowPos))
                    val x = PI * cutoff * delta
                    val sinc = if (abs(x) < 1e-8) 1.0 else sin(x) / x
                    val weight = sinc * hann
                    accum += input[srcIdx] * weight
                    weightSum += weight
                }
                output[outIdx] = if (abs(weightSum) > 1e-12) {
                    (accum / weightSum).toFloat().coerceIn(-1.0f, 1.0f)
                } else {
                    0f
                }
            }
        } else {
            // Upsampling: accurate linear interpolation
            for (outIdx in 0 until outputLength) {
                val pos = outIdx * ratio
                val i0 = floor(pos).toInt().coerceIn(0, input.size - 1)
                val i1 = min(i0 + 1, input.size - 1)
                val frac = (pos - i0).toFloat()
                output[outIdx] = input[i0] + (input[i1] - input[i0]) * frac
            }
        }
        return output
    }

    /**
     * Resamples an interleaved multi-channel buffer channel-by-channel.
     */
    fun resampleInterleaved(
        interleaved: FloatArray,
        channelCount: Int,
        sourceRateHz: Int,
        targetRateHz: Int
    ): FloatArray {
        if (channelCount == 1) {
            return resampleMono(interleaved, sourceRateHz, targetRateHz)
        }
        val frames = interleaved.size / channelCount
        if (frames == 0) return FloatArray(0)
        if (sourceRateHz == targetRateHz) return interleaved.copyOf()

        val perChannel = Array(channelCount) { ch ->
            FloatArray(frames) { f -> interleaved[f * channelCount + ch] }
        }
        val resampledChannels = perChannel.map { resampleMono(it, sourceRateHz, targetRateHz) }
        val outFrames = resampledChannels.first().size
        val output = FloatArray(outFrames * channelCount)
        for (f in 0 until outFrames) {
            for (ch in 0 until channelCount) {
                output[f * channelCount + ch] = resampledChannels[ch][f]
            }
        }
        return output
    }

    /**
     * Applies only the normalization policy explicitly documented by the selected model.
     */
    fun applyNormalization(
        samples: FloatArray,
        mode: WaveformNormalizationMode
    ): FloatArray {
        if (samples.isEmpty()) return FloatArray(0)
        return when (mode) {
            WaveformNormalizationMode.PCM16_UNIT_RANGE -> {
                FloatArray(samples.size) { i -> samples[i].coerceIn(-1.0f, 1.0f) }
            }
            WaveformNormalizationMode.PEAK_NORMALIZE -> {
                var peak = 0f
                for (sample in samples) {
                    val absVal = abs(sample)
                    if (absVal > peak) peak = absVal
                }
                if (peak <= NORM_EPSILON) {
                    FloatArray(samples.size) // Preserve silence without dividing by zero
                } else {
                    val scale = 1.0f / peak
                    FloatArray(samples.size) { i -> (samples[i] * scale).coerceIn(-1.0f, 1.0f) }
                }
            }
            WaveformNormalizationMode.ZERO_MEAN_UNIT_VARIANCE -> {
                var meanAccum = 0.0
                for (sample in samples) meanAccum += sample.toDouble()
                val mean = meanAccum / samples.size.toDouble()

                var varAccum = 0.0
                for (sample in samples) {
                    val diff = sample.toDouble() - mean
                    varAccum += diff * diff
                }
                val std = sqrt((varAccum / samples.size.toDouble()) + NORM_EPSILON.toDouble())
                FloatArray(samples.size) { i -> ((samples[i].toDouble() - mean) / std).toFloat() }
            }
        }
    }

    /**
     * Segments normalized waveform into fixed-size windows obeying [spec].
     * Returns pair of (segments, wasTruncatedByCap).
     */
    fun segmentWaveform(
        samples: FloatArray,
        spec: AntiSpoofingModelInputSpec
    ): Pair<List<AudioTensorSegment>, Boolean> {
        val windowElements = spec.expectedElementsPerSegment
        val hopElements = spec.segmentHopSampleCount * spec.requiredChannels
        if (samples.isEmpty()) return emptyList<AudioTensorSegment>() to false

        val segments = mutableListOf<AudioTensorSegment>()
        val framesTotal = samples.size / spec.requiredChannels
        var wasTruncated = false

        if (samples.size <= windowElements) {
            val padded = padSegment(samples, windowElements, spec.paddingStrategy)
            val normalized = applyNormalization(padded, spec.normalizationMode)
            val endMs = ((framesTotal.toLong() * 1_000L) / spec.requiredSampleRateHz.toLong())
                .coerceAtLeast(1L)
            segments.add(
                AudioTensorSegment(
                    segmentIndex = 0,
                    startTimeMs = 0L,
                    endTimeMs = endMs,
                    shape = spec.expectedSegmentShape,
                    values = normalized,
                    wasPadded = samples.size < windowElements
                )
            )
            return segments to false
        }

        var offset = 0
        var index = 0
        while (offset < samples.size) {
            if (index >= spec.maxSegments) {
                wasTruncated = true
                break
            }
            val remaining = samples.size - offset
            val isPartialTail = remaining < windowElements
            val rawWindow = if (isPartialTail) {
                val slice = samples.copyOfRange(offset, samples.size)
                padSegment(slice, windowElements, spec.paddingStrategy)
            } else {
                samples.copyOfRange(offset, offset + windowElements)
            }
            val normalized = applyNormalization(rawWindow, spec.normalizationMode)

            val startFrame = offset / spec.requiredChannels
            val actualEndFrame = min(framesTotal, startFrame + spec.segmentSampleCount)
            val startMs = (startFrame.toLong() * 1_000L) / spec.requiredSampleRateHz.toLong()
            val endMs = (actualEndFrame.toLong() * 1_000L) / spec.requiredSampleRateHz.toLong()

            segments.add(
                AudioTensorSegment(
                    segmentIndex = index,
                    startTimeMs = startMs,
                    endTimeMs = endMs,
                    shape = spec.expectedSegmentShape,
                    values = normalized,
                    wasPadded = isPartialTail
                )
            )

            if (offset + windowElements >= samples.size) break
            offset += hopElements
            index++
        }

        return segments to wasTruncated
    }

    /**
     * Pads a short segment strictly using the documented strategy (never random noise).
     */
    fun padSegment(
        source: FloatArray,
        targetLength: Int,
        strategy: SegmentPaddingStrategy
    ): FloatArray {
        if (source.size >= targetLength) return source.copyOf(targetLength)
        val out = FloatArray(targetLength)
        if (source.isEmpty()) return out

        when (strategy) {
            SegmentPaddingStrategy.ZERO_PAD -> {
                source.copyInto(out, destinationOffset = 0)
            }
            SegmentPaddingStrategy.REPEAT_PAD -> {
                var written = 0
                while (written < targetLength) {
                    val copyCount = min(source.size, targetLength - written)
                    source.copyInto(out, destinationOffset = written, startIndex = 0, endIndex = copyCount)
                    written += copyCount
                }
            }
        }
        return out
    }

    /**
     * Strictly validates every prepared tensor segment against [spec].
     * Returns null when valid, or an explicit error message when invalid.
     */
    fun validateSegments(
        segments: List<AudioTensorSegment>,
        spec: AntiSpoofingModelInputSpec
    ): String? {
        if (segments.isEmpty()) {
            return "No audio tensor segments were produced from the selected file."
        }
        val expectedShape = spec.expectedSegmentShape
        val expectedSize = spec.expectedElementsPerSegment

        for (segment in segments) {
            if (!segment.shape.contentEquals(expectedShape)) {
                return "Segment ${segment.segmentIndex} shape ${segment.shape.contentToString()} does not match expected ${expectedShape.contentToString()}."
            }
            if (segment.values.size != expectedSize) {
                return "Segment ${segment.segmentIndex} sample count ${segment.values.size} does not match expected $expectedSize."
            }
            for (v in segment.values) {
                if (v.isNaN() || v.isInfinite()) {
                    return "Segment ${segment.segmentIndex} contains non-finite numerical values (NaN/Infinity)."
                }
            }
        }
        return null
    }
}
