package com.hardysaint.webclaw.core.util

import android.graphics.Bitmap
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ColorSwatch(
    val argb: Int,
    val hex: String,
    val label: String,
    val searchKeyword: String,
    val prominence: Float
)

/**
 * Lightweight, zero-dependency dominant color palette extractor using quantized RGB histogram
 * bucketing with a slight saturation boost so accent tones stand out over neutral backgrounds.
 */
object ColorPaletteExtractor {

    fun extractFromBitmap(bitmap: Bitmap, maxColors: Int = 5): List<ColorSwatch> {
        val targetMax = 48
        val scale = max(bitmap.width, bitmap.height).coerceAtLeast(1)
        val w = ((bitmap.width * targetMax) / scale).coerceAtLeast(1)
        val h = ((bitmap.height * targetMax) / scale).coerceAtLeast(1)
        val scaled = if (bitmap.width > targetMax || bitmap.height > targetMax) {
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        } else {
            bitmap
        }
        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        if (scaled !== bitmap) {
            scaled.recycle()
        }
        return extractFromPixels(pixels, maxColors)
    }

    /**
     * Pure JVM entry point operating directly on ARGB_8888 pixels.
     */
    fun extractFromPixels(pixels: IntArray, maxColors: Int = 5): List<ColorSwatch> {
        if (pixels.isEmpty() || maxColors <= 0) return emptyList()

        // 5-bit per channel quantization (32 levels -> 32,768 buckets max, tiny sparse map)
        class Bucket(var count: Int = 0, var score: Double = 0.0, var sumR: Long = 0, var sumG: Long = 0, var sumB: Long = 0)

        val buckets = HashMap<Int, Bucket>(256)
        var validPixels = 0

        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 160) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            validPixels++

            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC == 0) 0.0 else (maxC - minC).toDouble() / maxC.toDouble()
            // Boost vivid colors moderately so subtle accents appear alongside neutral backdrops.
            val weight = 1.0 + (sat * 1.4)

            val bucket = buckets.getOrPut(key) { Bucket() }
            bucket.count++
            bucket.score += weight
            bucket.sumR += r
            bucket.sumG += g
            bucket.sumB += b
        }

        if (validPixels == 0) return emptyList()

        val ranked = buckets.values.sortedByDescending { it.score }
        val chosen = mutableListOf<Triple<Int, Int, Int>>()
        val results = mutableListOf<ColorSwatch>()

        for (b in ranked) {
            val r = (b.sumR / b.count).toInt().coerceIn(0, 255)
            val g = (b.sumG / b.count).toInt().coerceIn(0, 255)
            val bl = (b.sumB / b.count).toInt().coerceIn(0, 255)

            // Skip visually near-duplicate colors so the returned palette is diverse.
            val tooClose = chosen.any { (cr, cg, cb) ->
                abs(r - cr) + abs(g - cg) + abs(bl - cb) < 92
            }
            if (tooClose) continue

            chosen.add(Triple(r, g, bl))
            val argb = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
            val hex = String.format(Locale.US, "#%02X%02X%02X", r, g, bl)
            val (label, keyword) = classifyColorName(r, g, bl)
            results.add(
                ColorSwatch(
                    argb = argb,
                    hex = hex,
                    label = label,
                    searchKeyword = keyword,
                    prominence = (b.count.toFloat() / validPixels.toFloat()).coerceIn(0f, 1f)
                )
            )
            if (results.size >= maxColors) break
        }
        return results
    }

    internal fun classifyColorName(r: Int, g: Int, b: Int): Pair<String, String> {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC
        val lum = (maxC + minC) / 2f
        val sat = if (delta == 0f) 0f else delta / (1f - abs(2f * lum - 1f))

        if (lum <= 0.14f) return "Obsidian" to "dark"
        if (lum >= 0.90f && sat < 0.25f) return "Ivory" to "white"
        if (sat < 0.16f) {
            return when {
                lum < 0.35f -> "Charcoal" to "dark monochrome"
                lum < 0.70f -> "Slate Gray" to "monochrome"
                else -> "Silver" to "minimal white"
            }
        }

        val hue = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        return when {
            hue < 16f || hue >= 342f -> if (lum < 0.4f) "Crimson" to "red" else "Coral Red" to "red"
            hue < 42f -> if (lum < 0.42f) "Terracotta" to "brown" else "Amber Orange" to "orange"
            hue < 66f -> if (lum < 0.45f) "Ochre" to "gold" else "Golden Yellow" to "golden"
            hue < 152f -> if (lum < 0.38f) "Forest Green" to "green" else "Emerald" to "green"
            hue < 194f -> "Cyan Teal" to "teal"
            hue < 248f -> if (lum < 0.38f) "Deep Blue" to "blue" else "Sky Blue" to "blue"
            hue < 288f -> "Indigo Violet" to "purple"
            else -> "Magenta Rose" to "pink"
        }
    }
}
