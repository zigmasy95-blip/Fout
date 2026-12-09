package com.example.data.voice

import android.util.Base64
import kotlin.math.abs

/**
 * Lightweight 4-bit IMA-ADPCM codec for ultra-low-latency voice streaming (~4 KB/s at 8 kHz).
 * Header format (4 bytes):
 *   [0..1] initial predictor (little-endian Short)
 *   [2]    initial stepIndex (0..88)
 *   [3]    reserved (0)
 */
object AdpcmCodec {

    private val indexTable = intArrayOf(
        -1, -1, -1, -1, 2, 4, 6, 8,
        -1, -1, -1, -1, 2, 4, 6, 8
    )

    private val stepTable = intArrayOf(
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17,
        19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
        50, 55, 60, 66, 73, 80, 88, 97, 107, 118,
        130, 143, 157, 173, 190, 209, 230, 253, 279, 307,
        337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
        876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
        2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358,
        5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
        15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767
    )

    fun encodeToBase64(pcm: ShortArray, length: Int = pcm.size): String {
        if (length <= 0) return ""
        val outSize = 4 + (length + 1) / 2
        val out = ByteArray(outSize)

        var predictor = pcm[0].toInt()
        var stepIndex = 0

        out[0] = (predictor and 0xFF).toByte()
        out[1] = ((predictor shr 8) and 0xFF).toByte()
        out[2] = stepIndex.toByte()
        out[3] = (length and 0x01).toByte() // odd sample flag

        var outPos = 4
        var lowNibble = 0
        var hasLow = false

        for (i in 1 until length) {
            val sample = pcm[i].toInt()
            var diff = sample - predictor
            var sign = 0
            if (diff < 0) {
                sign = 8
                diff = -diff
            }

            var step = stepTable[stepIndex]
            var delta = 0
            var vpdiff = step shr 3

            if (diff >= step) {
                delta = delta or 4
                diff -= step
                vpdiff += step
            }
            step = step shr 1
            if (diff >= step) {
                delta = delta or 2
                diff -= step
                vpdiff += step
            }
            step = step shr 1
            if (diff >= step) {
                delta = delta or 1
                vpdiff += step
            }

            if (sign != 0) predictor -= vpdiff else predictor += vpdiff
            predictor = predictor.coerceIn(-32768, 32767)

            val code = delta or sign
            stepIndex = (stepIndex + indexTable[code]).coerceIn(0, 88)

            if (!hasLow) {
                lowNibble = code and 0x0F
                hasLow = true
            } else {
                out[outPos++] = (lowNibble or ((code and 0x0F) shl 4)).toByte()
                hasLow = false
            }
        }
        if (hasLow && outPos < out.size) {
            out[outPos++] = lowNibble.toByte()
        }

        return Base64.encodeToString(out, 0, outPos, Base64.NO_WRAP)
    }

    fun decodeFromBase64(b64: String): ShortArray {
        val bytes = try {
            Base64.decode(b64, Base64.NO_WRAP)
        } catch (_: Exception) {
            return ShortArray(0)
        }
        if (bytes.size < 4) return ShortArray(0)

        var predictor = ((bytes[1].toInt() shl 8) or (bytes[0].toInt() and 0xFF)).toShort().toInt()
        var stepIndex = (bytes[2].toInt() and 0xFF).coerceIn(0, 88)

        val payloadBytes = bytes.size - 4
        val out = ShortArray(1 + payloadBytes * 2)
        out[0] = predictor.toShort()
        var outIdx = 1

        for (i in 4 until bytes.size) {
            val packed = bytes[i].toInt() and 0xFF
            val n1 = packed and 0x0F
            val n2 = (packed shr 4) and 0x0F

            val s1 = decodeNibble(n1, predictor, stepIndex)
            predictor = s1.first
            stepIndex = s1.second
            if (outIdx < out.size) out[outIdx++] = predictor.toShort()

            val s2 = decodeNibble(n2, predictor, stepIndex)
            predictor = s2.first
            stepIndex = s2.second
            if (outIdx < out.size) out[outIdx++] = predictor.toShort()
        }
        return out.copyOf(outIdx)
    }

    private fun decodeNibble(code: Int, prevPredictor: Int, prevStepIndex: Int): Pair<Int, Int> {
        val step = stepTable[prevStepIndex]
        var vpdiff = step shr 3
        if ((code and 4) != 0) vpdiff += step
        if ((code and 2) != 0) vpdiff += step shr 1
        if ((code and 1) != 0) vpdiff += step shr 2

        val predictor = if ((code and 8) != 0) {
            (prevPredictor - vpdiff).coerceIn(-32768, 32767)
        } else {
            (prevPredictor + vpdiff).coerceIn(-32768, 32767)
        }
        val stepIndex = (prevStepIndex + indexTable[code and 0x0F]).coerceIn(0, 88)
        return predictor to stepIndex
    }

    fun computeRmsLevel(pcm: ShortArray, length: Int): Float {
        if (length <= 0) return 0f
        var sumSq = 0.0
        for (i in 0 until length) {
            val v = abs(pcm[i].toDouble())
            sumSq += v * v
        }
        val rms = kotlin.math.sqrt(sumSq / length)
        return (rms / 8000.0).toFloat().coerceIn(0f, 1f)
    }
}
