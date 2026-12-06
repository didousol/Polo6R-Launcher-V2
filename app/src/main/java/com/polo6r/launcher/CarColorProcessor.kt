package com.polo6r.launcher

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

enum class CarPaintColor(
    val id: String,
    val label: String,
    val swatchColor: Int,
    val targetHue: Float,
    val targetSat: Float,
    val lumScale: Float
) {
    ORIGINAL("ORIGINAL", "Origine", 0xFF64748B.toInt(), 0f, 0f, 1f),
    PEARL_WHITE("PEARL_WHITE", "Blanc Nacré", 0xFFF1F5F9.toInt(), 210f, 0.06f, 1.32f),
    NARDO_GREY("NARDO_GREY", "Gris Nardo", 0xFF6B7280.toInt(), 215f, 0.08f, 0.86f),
    MIDNIGHT_BLACK("MIDNIGHT_BLACK", "Noir Obsidienne", 0xFF111827.toInt(), 220f, 0.14f, 0.42f),
    LAPIZ_BLUE("LAPIZ_BLUE", "Bleu Lapiz", 0xFF1D4ED8.toInt(), 222f, 0.85f, 0.96f),
    ICE_BLUE("ICE_BLUE", "Bleu Glacier", 0xFF38BDF8.toInt(), 200f, 0.78f, 1.12f),
    TORNADO_RED("TORNADO_RED", "Rouge Tornado", 0xFFDC2626.toInt(), 2f, 0.86f, 0.95f),
    EMERALD_GREEN("EMERALD_GREEN", "Vert Émeraude", 0xFF059669.toInt(), 158f, 0.80f, 0.88f),
    SUNSET_ORANGE("SUNSET_ORANGE", "Orange Cuivre", 0xFFEA580C.toInt(), 22f, 0.88f, 0.98f),
    CHAMPAGNE_GOLD("CHAMPAGNE_GOLD", "Or Champagne", 0xFFD97706.toInt(), 40f, 0.65f, 1.04f);

    companion object {
        fun fromId(id: String?): CarPaintColor =
            entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

object CarColorProcessor {

    /**
     * Recolors the painted bodywork of a rear-view car bitmap while preserving:
     * - Alpha channel (smooth feathered background)
     * - Illuminated red LED taillights
     * - Dark tires, grille, and window glass
     * - Bright metallic/chrome specular highlights
     */
    fun applyPaintColor(source: Bitmap, paint: CarPaintColor): Bitmap {
        if (paint == CarPaintColor.ORIGINAL) return source

        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val hsv = FloatArray(3)
        val outColorHsv = floatArrayOf(paint.targetHue, paint.targetSat, 1f)

        // Car body zone heuristic: taillights sit roughly around y in 0.32..0.62
        val tailYMin = (h * 0.30f).toInt()
        val tailYMax = (h * 0.64f).toInt()
        val glassYMin = (h * 0.14f).toInt()
        val glassYMax = (h * 0.38f).toInt()
        val glassXMin = (w * 0.24f).toInt()
        val glassXMax = (w * 0.76f).toInt()
        val diffuserYMin = (h * 0.69f).toInt()

        for (y in 0 until h) {
            val rowOffset = y * w
            val inTailY = y in tailYMin..tailYMax
            val inGlassY = y in glassYMin..glassYMax
            val inDiffuserY = y >= diffuserYMin
            for (x in 0 until w) {
                val idx = rowOffset + x
                val c = pixels[idx]
                val a = (c ushr 24) and 0xFF
                if (a < 10) continue

                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF

                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))

                // Preserve true pitch-black shadows, tires, and rubber trim
                if (maxC < 22) continue

                // Preserve dark tinted rear windshield glass and lower plastic diffuser / tires
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                if (inGlassY && x in glassXMin..glassXMax && lum < 0.42f) continue
                if (inDiffuserY && lum < 0.24f) continue

                // Preserve glowing red taillights & brake lamps
                val isStrongRed = r > 102 && r > g * 1.48f && r > b * 1.48f
                if (isStrongRed && (inTailY || r > 170)) continue

                // Preserve license plate neutral zone (center lower hatch)
                val inPlateZone = y in (h * 0.52f).toInt()..(h * 0.68f).toInt() &&
                    x in (w * 0.36f).toInt()..(w * 0.64f).toInt() &&
                    (maxC - minC) < 28 && lum > 0.52f
                if (inPlateZone) continue

                // Preserve pure specular chrome glare
                if (minC > 246) continue

                Color.RGBToHSV(r, g, b, hsv)

                // Preserve neutral bright chrome badges in center emblem
                val isCenterBadge = y in (h * 0.34f).toInt()..(h * 0.48f).toInt() &&
                    x in (w * 0.44f).toInt()..(w * 0.56f).toInt() &&
                    hsv[1] < 0.25f && lum > 0.48f
                if (isCenterBadge) continue

                // Compute new value preserving metallic shading even on originally black or white paint
                val effectiveLum = if (paint.lumScale > 1.02f && lum < 0.25f) {
                    (lum * 1.65f + 0.12f)
                } else if (paint.targetSat > 0.45f && lum > 0.85f) {
                    0.78f
                } else {
                    lum
                }
                val adjustedV = (effectiveLum * paint.lumScale).coerceIn(0.08f, 0.96f)
                outColorHsv[0] = paint.targetHue
                outColorHsv[1] = if (lum > 0.86f) paint.targetSat * 0.62f else paint.targetSat
                outColorHsv[2] = adjustedV

                val recolored = Color.HSVToColor(a, outColorHsv)
                pixels[idx] = recolored
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    data class TaillightOverlay(
        val glowBitmap: Bitmap,
        val blinkerBitmap: Bitmap,
        val leftXNorm: Float,
        val leftYNorm: Float,
        val rightXNorm: Float,
        val rightYNorm: Float,
        val plateYNorm: Float
    )

    /**
     * Extracts exact red taillight lens pixels and left/right amber blinker lens pixels
     * from any rear-view car bitmap, plus exact left/right bloom coordinates.
     */
    fun extractTaillightOverlay(source: Bitmap): TaillightOverlay {
        val w = source.width
        val h = source.height
        val srcPixels = IntArray(w * h)
        val outPixels = IntArray(w * h)
        val blinkerPixels = IntArray(w * h)
        source.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val yMin = (h * 0.26f).toInt()
        val yMax = (h * 0.64f).toInt()
        val midX = w / 2

        var lSumX = 0L; var lSumY = 0L; var lCount = 0
        var rSumX = 0L; var rSumY = 0L; var rCount = 0

        for (y in yMin until yMax) {
            val rowOffset = y * w
            val inBarY = y in (h * 0.34f).toInt()..(h * 0.50f).toInt()
            for (x in 0 until w) {
                val idx = rowOffset + x
                val c = srcPixels[idx]
                val a = (c ushr 24) and 0xFF
                if (a < 35) continue

                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF

                val isWing = x < (w * 0.41f) || x > (w * 0.59f)
                val minR = if (isWing) 50 else 108
                val ratio = if (isWing) 1.24f else 1.48f
                val isRedLens = r > minR && r > g * ratio && r > b * ratio && (isWing || inBarY)

                if (isRedLens) {
                    val intensity = ((r - max(g, b)) / 120f).coerceIn(0.45f, 1f)
                    val outA = (a * (0.65f + 0.35f * intensity)).toInt().coerceIn(130, 255)
                    val outR = 255
                    val outG = (42 + 125 * intensity * intensity).toInt().coerceIn(38, 175)
                    val outB = (20 + 48 * intensity).toInt().coerceIn(16, 72)
                    outPixels[idx] = Color.argb(outA, outR, outG, outB)

                    if (x < (w * 0.44f)) {
                        lSumX += x; lSumY += y; lCount++
                    } else if (x > (w * 0.56f)) {
                        rSumX += x; rSumY += y; rCount++
                    }
                }

                // Capture outer lamp cluster (red outer edge or amber blinker lens) for crisp turn-signal glow
                val isOuterLampZone = x < (w * 0.34f) || x > (w * 0.66f)
                val isAmberLens = isOuterLampZone && r > 115 && g in 65..(r * 0.92f).toInt() && b < (g * 0.72f).toInt()
                if ((isRedLens && isOuterLampZone) || isAmberLens) {
                    val bIntensity = ((r - b) / 130f).coerceIn(0.55f, 1f)
                    val bA = (a * (0.72f + 0.28f * bIntensity)).toInt().coerceIn(160, 255)
                    blinkerPixels[idx] = Color.argb(bA, 255, (158 + 52 * bIntensity).toInt().coerceIn(150, 215), 14)
                }
            }
        }

        val leftX = if (lCount > 18) (lSumX.toFloat() / lCount) / w else 0.26f
        val leftY = if (lCount > 18) (lSumY.toFloat() / lCount) / h else 0.44f
        val rightX = if (rCount > 18) (rSumX.toFloat() / rCount) / w else 0.74f
        val rightY = if (rCount > 18) (rSumY.toFloat() / rCount) / h else leftY

        // Ensure blinker pixels exist even if a car uses very dark smoked outer tail clusters
        val avgY = (leftY + rightY) * 0.5f
        val glowBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, w, 0, 0, w, h)
        }
        val blinkBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(blinkerPixels, 0, w, 0, 0, w, h)
        }
        return TaillightOverlay(
            glowBitmap = glowBmp,
            blinkerBitmap = blinkBmp,
            leftXNorm = leftX.coerceAtLeast(0.12f),
            leftYNorm = avgY,
            rightXNorm = rightX.coerceAtMost(0.88f),
            rightYNorm = avgY,
            plateYNorm = (avgY + 0.12f).coerceIn(0.45f, 0.66f),
        )
    }
}
