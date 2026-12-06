package com.polo6r.launcher

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

enum class DashboardIconType {
    APPS,
    MAPS,
    PHONE,
    MUSIC,
    SYSTEM,
    SETTINGS,
    WIFI,
    BLUETOOTH,
    NIGHT,
    PREV,
    PLAY,
    PAUSE,
    NEXT
}

object DashboardIconRenderer {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val path = Path()
    private val rect = RectF()

    fun drawThemedIcon(
        c: Canvas,
        type: DashboardIconType,
        cx: Float,
        cy: Float,
        size: Float,
        theme: DashboardTheme,
        active: Boolean = false
    ) {
        val style = theme.iconStyle
        val r = size * 0.5f

        // 1. Draw Style-Specific Icon Container Frame (Dock & Quick Controls)
        val isTransport = type == DashboardIconType.PREV ||
            type == DashboardIconType.PLAY ||
            type == DashboardIconType.PAUSE ||
            type == DashboardIconType.NEXT

        val tileColor = tileAccentFor(type, theme)
        if (!isTransport) {
            when (style) {
                IconPackStyle.CLEAN_VECTOR -> {
                    fillPaint.color = Color.argb(if (active) 48 else 24, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
                    rect.set(cx - r, cy - r, cx + r, cy + r)
                    c.drawRoundRect(rect, r * 0.45f, r * 0.45f, fillPaint)
                }
                IconPackStyle.NEON_GLOW -> {
                    strokePaint.color = Color.argb(68, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
                    strokePaint.strokeWidth = size * 0.14f
                    c.drawCircle(cx, cy, r * 0.92f, strokePaint)
                    strokePaint.color = theme.accent
                    strokePaint.strokeWidth = 2.0f
                    c.drawCircle(cx, cy, r * 0.92f, strokePaint)
                }
                IconPackStyle.SPORT_SHARP -> {
                    val d = r * 0.94f
                    val cut = d * 0.28f
                    path.reset()
                    path.moveTo(cx - d + cut, cy - d)
                    path.lineTo(cx + d, cy - d)
                    path.lineTo(cx + d, cy + d - cut)
                    path.lineTo(cx + d - cut, cy + d)
                    path.lineTo(cx - d, cy + d)
                    path.lineTo(cx - d, cy - d + cut)
                    path.close()
                    fillPaint.color = Color.argb(46, Color.red(theme.secondaryAccent), Color.green(theme.secondaryAccent), Color.blue(theme.secondaryAccent))
                    c.drawPath(path, fillPaint)
                    strokePaint.color = theme.accent
                    strokePaint.strokeWidth = 2.2f
                    c.drawPath(path, strokePaint)
                }
                IconPackStyle.LUXURY_RING -> {
                    strokePaint.color = Color.argb(175, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
                    strokePaint.strokeWidth = 1.8f
                    c.drawCircle(cx, cy, r * 0.96f, strokePaint)
                    strokePaint.color = Color.argb(75, 255, 255, 255)
                    strokePaint.strokeWidth = 1.0f
                    c.drawCircle(cx, cy, r * 0.80f, strokePaint)
                }
                IconPackStyle.CYBER_HEX -> {
                    buildHexPath(cx, cy, r * 0.96f)
                    fillPaint.color = Color.argb(38, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
                    c.drawPath(path, fillPaint)
                    strokePaint.color = theme.accent
                    strokePaint.strokeWidth = 2.0f
                    c.drawPath(path, strokePaint)
                }
                IconPackStyle.SOLID_BOLD -> {
                    rect.set(cx - r * 0.94f, cy - r * 0.94f, cx + r * 0.94f, cy + r * 0.94f)
                    fillPaint.color = tileColor
                    c.drawRoundRect(rect, r * 0.44f, r * 0.44f, fillPaint)
                }
                IconPackStyle.GLASS_PILL -> {
                    rect.set(cx - r * 0.96f, cy - r * 0.96f, cx + r * 0.96f, cy + r * 0.96f)
                    fillPaint.color = Color.argb(if (active) 76 else 44, 255, 255, 255)
                    c.drawRoundRect(rect, r * 0.48f, r * 0.48f, fillPaint)
                    strokePaint.color = Color.argb(145, 255, 255, 255)
                    strokePaint.strokeWidth = 1.6f
                    c.drawRoundRect(rect, r * 0.48f, r * 0.48f, strokePaint)
                    // Specular upper glass glint
                    strokePaint.color = Color.argb(120, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent))
                    strokePaint.strokeWidth = 1.4f
                    c.drawLine(cx - r * 0.48f, cy - r * 0.78f, cx + r * 0.48f, cy - r * 0.78f, strokePaint)
                }
                IconPackStyle.MONO_CHROME -> {
                    rect.set(cx - r * 0.95f, cy - r * 0.95f, cx + r * 0.95f, cy + r * 0.95f)
                    fillPaint.color = Color.argb(56, 203, 213, 225)
                    c.drawRoundRect(rect, r * 0.34f, r * 0.34f, fillPaint)
                    strokePaint.color = Color.rgb(226, 232, 240)
                    strokePaint.strokeWidth = 2.0f
                    c.drawRoundRect(rect, r * 0.34f, r * 0.34f, strokePaint)
                    strokePaint.color = Color.argb(110, 100, 116, 139)
                    strokePaint.strokeWidth = 1.1f
                    c.drawCircle(cx, cy, r * 0.72f, strokePaint)
                }
            }
        }

        // 2. Determine Glyph Stroke / Fill Color
        val primaryColor = when {
            !isTransport && style == IconPackStyle.SOLID_BOLD -> Color.WHITE
            style == IconPackStyle.NEON_GLOW -> Color.rgb(241, 248, 255)
            style == IconPackStyle.LUXURY_RING -> Color.rgb(250, 240, 210)
            style == IconPackStyle.GLASS_PILL -> Color.WHITE
            style == IconPackStyle.MONO_CHROME -> Color.rgb(241, 245, 249)
            else -> theme.accent
        }
        val secondaryColor = when {
            !isTransport && style == IconPackStyle.SOLID_BOLD -> Color.argb(215, 255, 255, 255)
            style == IconPackStyle.MONO_CHROME -> theme.accent
            else -> theme.secondaryAccent
        }
        val glyphScale = if (isTransport) size * 0.72f else size * 0.50f
        val sw = (glyphScale * 0.12f).coerceIn(2.0f, 3.6f)

        // Neon glow under-pass for NEON_GLOW
        if (style == IconPackStyle.NEON_GLOW) {
            drawGlyph(c, type, cx, cy, glyphScale, Color.argb(85, Color.red(theme.accent), Color.green(theme.accent), Color.blue(theme.accent)), secondaryColor, sw * 2.3f, filled = false)
        }
        drawGlyph(
            c,
            type,
            cx,
            cy,
            glyphScale,
            primaryColor,
            secondaryColor,
            sw,
            filled = (style == IconPackStyle.SOLID_BOLD || style == IconPackStyle.SPORT_SHARP)
        )
    }

    private fun tileAccentFor(type: DashboardIconType, theme: DashboardTheme): Int = when (type) {
        DashboardIconType.APPS -> Color.rgb(59, 130, 246)
        DashboardIconType.MAPS -> Color.rgb(16, 185, 129)
        DashboardIconType.PHONE -> Color.rgb(34, 197, 94)
        DashboardIconType.MUSIC -> Color.rgb(236, 72, 153)
        DashboardIconType.SYSTEM -> Color.rgb(100, 116, 139)
        DashboardIconType.SETTINGS -> Color.rgb(245, 158, 11)
        DashboardIconType.WIFI -> Color.rgb(14, 165, 233)
        DashboardIconType.BLUETOOTH -> Color.rgb(59, 130, 246)
        DashboardIconType.NIGHT -> Color.rgb(139, 92, 246)
        else -> theme.accent
    }

    private fun buildHexPath(cx: Float, cy: Float, radius: Float) {
        path.reset()
        for (i in 0..5) {
            val rad = Math.toRadians(60.0 * i - 30.0)
            val x = cx + cos(rad).toFloat() * radius
            val y = cy + sin(rad).toFloat() * radius
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun drawGlyph(
        c: Canvas,
        type: DashboardIconType,
        cx: Float,
        cy: Float,
        s: Float,
        col: Int,
        secCol: Int,
        sw: Float,
        filled: Boolean
    ) {
        val h = s * 0.5f
        strokePaint.color = col
        strokePaint.strokeWidth = sw
        fillPaint.color = col

        when (type) {
            DashboardIconType.APPS -> {
                val cell = h * 0.56f
                val gap = h * 0.24f
                for (row in 0..1) {
                    for (colIdx in 0..1) {
                        val l = if (colIdx == 0) cx - gap * 0.5f - cell else cx + gap * 0.5f
                        val t = if (row == 0) cy - gap * 0.5f - cell else cy + gap * 0.5f
                        rect.set(l, t, l + cell, t + cell)
                        if (filled) {
                            c.drawRoundRect(rect, 3f, 3f, fillPaint)
                        } else {
                            c.drawRoundRect(rect, 3f, 3f, strokePaint)
                        }
                    }
                }
            }

            DashboardIconType.MAPS -> {
                if (!filled) {
                    c.drawCircle(cx, cy, h * 0.92f, strokePaint)
                } else {
                    strokePaint.strokeWidth = sw * 0.8f
                    c.drawCircle(cx, cy, h * 0.92f, strokePaint)
                }
                path.reset()
                path.moveTo(cx + h * 0.48f, cy - h * 0.48f)
                path.lineTo(cx + h * 0.14f, cy + h * 0.16f)
                path.lineTo(cx - h * 0.48f, cy + h * 0.48f)
                path.lineTo(cx - h * 0.16f, cy - h * 0.14f)
                path.close()
                c.drawPath(path, fillPaint)
                fillPaint.color = secCol
                c.drawCircle(cx, cy, sw * 0.7f, fillPaint)
            }

            DashboardIconType.PHONE -> {
                path.reset()
                path.moveTo(cx - h * 0.55f, cy - h * 0.55f)
                path.quadTo(cx - h * 0.75f, cy + h * 0.15f, cx + h * 0.55f, cy + h * 0.55f)
                if (filled) {
                    strokePaint.strokeWidth = sw * 1.9f
                    c.drawPath(path, strokePaint)
                } else {
                    strokePaint.strokeWidth = sw * 1.4f
                    c.drawPath(path, strokePaint)
                }
                c.drawCircle(cx - h * 0.45f, cy - h * 0.45f, sw * 1.15f, fillPaint)
                c.drawCircle(cx + h * 0.45f, cy + h * 0.45f, sw * 1.15f, fillPaint)
            }

            DashboardIconType.MUSIC -> {
                val noteX1 = cx - h * 0.38f
                val noteX2 = cx + h * 0.36f
                c.drawCircle(noteX1, cy + h * 0.46f, h * 0.24f, fillPaint)
                c.drawCircle(noteX2, cy + h * 0.32f, h * 0.24f, fillPaint)
                c.drawLine(noteX1 + h * 0.16f, cy + h * 0.44f, noteX1 + h * 0.16f, cy - h * 0.48f, strokePaint)
                c.drawLine(noteX2 + h * 0.16f, cy + h * 0.30f, noteX2 + h * 0.16f, cy - h * 0.62f, strokePaint)
                strokePaint.strokeWidth = sw * 1.4f
                c.drawLine(noteX1 + h * 0.16f, cy - h * 0.48f, noteX2 + h * 0.16f, cy - h * 0.62f, strokePaint)
            }

            DashboardIconType.SYSTEM -> {
                // Sleek car cockpit / sliders icon for Android System
                for (row in -1..1) {
                    val y = cy + row * (h * 0.52f)
                    c.drawLine(cx - h * 0.75f, y, cx + h * 0.75f, y, strokePaint)
                    val knobX = cx + when (row) {
                        -1 -> -h * 0.28f
                        0 -> h * 0.32f
                        else -> -h * 0.10f
                    }
                    c.drawCircle(knobX, y, sw * 1.15f, fillPaint)
                }
            }

            DashboardIconType.SETTINGS -> {
                c.drawCircle(cx, cy, h * 0.40f, strokePaint)
                val toothR1 = h * 0.56f
                val toothR2 = h * 0.88f
                for (i in 0..7) {
                    val rad = Math.toRadians(i * 45.0)
                    c.drawLine(
                        cx + cos(rad).toFloat() * toothR1,
                        cy + sin(rad).toFloat() * toothR1,
                        cx + cos(rad).toFloat() * toothR2,
                        cy + sin(rad).toFloat() * toothR2,
                        strokePaint
                    )
                }
            }

            DashboardIconType.WIFI -> {
                c.drawCircle(cx, cy + h * 0.52f, sw * 1.05f, fillPaint)
                for (ring in 1..3) {
                    val rr = h * (0.34f + ring * 0.25f)
                    rect.set(cx - rr, cy + h * 0.52f - rr, cx + rr, cy + h * 0.52f + rr)
                    c.drawArc(rect, 225f, 90f, false, strokePaint)
                }
            }

            DashboardIconType.BLUETOOTH -> {
                path.reset()
                path.moveTo(cx - h * 0.38f, cy - h * 0.34f)
                path.lineTo(cx + h * 0.40f, cy + h * 0.36f)
                path.lineTo(cx, cy + h * 0.78f)
                path.lineTo(cx, cy - h * 0.78f)
                path.lineTo(cx + h * 0.40f, cy - h * 0.36f)
                path.lineTo(cx - h * 0.38f, cy + h * 0.34f)
                c.drawPath(path, strokePaint)
            }

            DashboardIconType.NIGHT -> {
                path.reset()
                path.moveTo(cx + h * 0.26f, cy - h * 0.76f)
                path.cubicTo(
                    cx - h * 0.65f, cy - h * 0.65f,
                    cx - h * 0.65f, cy + h * 0.65f,
                    cx + h * 0.48f, cy + h * 0.64f
                )
                path.cubicTo(
                    cx - h * 0.08f, cy + h * 0.46f,
                    cx - h * 0.14f, cy - h * 0.36f,
                    cx + h * 0.26f, cy - h * 0.76f
                )
                path.close()
                if (filled) c.drawPath(path, fillPaint) else c.drawPath(path, strokePaint)
            }

            DashboardIconType.PREV -> {
                c.drawLine(cx - h * 0.52f, cy - h * 0.48f, cx - h * 0.52f, cy + h * 0.48f, strokePaint)
                path.reset()
                path.moveTo(cx + h * 0.52f, cy - h * 0.50f)
                path.lineTo(cx - h * 0.26f, cy)
                path.lineTo(cx + h * 0.52f, cy + h * 0.50f)
                path.close()
                c.drawPath(path, fillPaint)
            }

            DashboardIconType.NEXT -> {
                c.drawLine(cx + h * 0.52f, cy - h * 0.48f, cx + h * 0.52f, cy + h * 0.48f, strokePaint)
                path.reset()
                path.moveTo(cx - h * 0.52f, cy - h * 0.50f)
                path.lineTo(cx + h * 0.26f, cy)
                path.lineTo(cx - h * 0.52f, cy + h * 0.50f)
                path.close()
                c.drawPath(path, fillPaint)
            }

            DashboardIconType.PLAY -> {
                path.reset()
                path.moveTo(cx - h * 0.36f, cy - h * 0.56f)
                path.lineTo(cx + h * 0.58f, cy)
                path.lineTo(cx - h * 0.36f, cy + h * 0.56f)
                path.close()
                c.drawPath(path, fillPaint)
            }

            DashboardIconType.PAUSE -> {
                val barW = h * 0.32f
                rect.set(cx - h * 0.46f, cy - h * 0.52f, cx - h * 0.46f + barW, cy + h * 0.52f)
                c.drawRoundRect(rect, 3f, 3f, fillPaint)
                rect.set(cx + h * 0.46f - barW, cy - h * 0.52f, cx + h * 0.46f, cy + h * 0.52f)
                c.drawRoundRect(rect, 3f, 3f, fillPaint)
            }
        }
    }
}
