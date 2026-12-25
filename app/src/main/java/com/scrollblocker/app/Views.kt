package com.scrollblocker.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup

internal const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
internal const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

// Night mode flag (set by MainActivity before the screens are built)
internal var night = false

// Only white and grey. Light mode = white + greys. Night mode = dark greys + white text (no pure black).
internal val BG: Int get() = if (night) 0xFF212121.toInt() else 0xFFFFFFFF.toInt()
internal val CARD: Int get() = if (night) 0xFF2C2C2C.toInt() else 0xFFF1F1F1.toInt()
internal val CARD2: Int get() = if (night) 0xFF393939.toInt() else 0xFFE4E4E4.toInt()
internal val TEXT: Int get() = if (night) 0xFFF5F5F5.toInt() else 0xFF424242.toInt()
internal val LIGHT: Int get() = if (night) 0xFFBDBDBD.toInt() else 0xFF757575.toInt()
internal val GREY: Int get() = if (night) 0xFF9E9E9E.toInt() else 0xFF757575.toInt()
internal val DARK: Int get() = if (night) 0xFF3D3D3D.toInt() else 0xFFD9D9D9.toInt()
internal val BTN: Int get() = if (night) 0xFF4A4A4A.toInt() else 0xFFD0D0D0.toInt()
internal val TABBG: Int get() = if (night) 0xFF2A2A2A.toInt() else 0xFFE9E9E9.toInt()
internal val TABSEL: Int get() = if (night) 0xFF424242.toInt() else 0xFFFFFFFF.toInt()
internal val DIV: Int get() = if (night) 0xFF4A4A4A.toInt() else 0xFFD0D0D0.toInt()
internal val NAV: Int get() = if (night) 0xFF2A2A2A.toInt() else 0xFFF5F5F5.toInt()
internal val TRACK_ON: Int get() = if (night) 0xFF757575.toInt() else 0xFF9E9E9E.toInt()

enum class IconKind { CLOCK, GRID, HOME, GEAR, CHECK, BOLT, SHIELD, PHONE, CHEVRON, MOON, SUN }

/** Simple line icons drawn in code, so no image files are needed. */
class IconView(context: Context, private val kind: IconKind, private var tint: Int = TEXT) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun setTint(c: Int) {
        tint = c
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        if (s <= 0f) return
        canvas.save()
        canvas.translate((width - s) / 2f, (height - s) / 2f)
        p.color = tint
        p.strokeWidth = s * 0.08f
        p.style = Paint.Style.STROKE
        when (kind) {
            IconKind.CLOCK -> {
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.4f, p)
                canvas.drawLine(s * 0.5f, s * 0.5f, s * 0.5f, s * 0.26f, p)
                canvas.drawLine(s * 0.5f, s * 0.5f, s * 0.68f, s * 0.5f, p)
            }
            IconKind.GRID -> {
                p.style = Paint.Style.FILL
                val a = s * 0.14f
                val b = s * 0.54f
                val z = s * 0.32f
                val r = s * 0.07f
                canvas.drawRoundRect(RectF(a, a, a + z, a + z), r, r, p)
                canvas.drawRoundRect(RectF(b, a, b + z, a + z), r, r, p)
                canvas.drawRoundRect(RectF(a, b, a + z, b + z), r, r, p)
                canvas.drawRoundRect(RectF(b, b, b + z, b + z), r, r, p)
            }
            IconKind.HOME -> {
                p.style = Paint.Style.FILL
                val path = Path().apply {
                    moveTo(s * 0.5f, s * 0.1f)
                    lineTo(s * 0.92f, s * 0.48f)
                    lineTo(s * 0.8f, s * 0.48f)
                    lineTo(s * 0.8f, s * 0.88f)
                    lineTo(s * 0.6f, s * 0.88f)
                    lineTo(s * 0.6f, s * 0.62f)
                    lineTo(s * 0.4f, s * 0.62f)
                    lineTo(s * 0.4f, s * 0.88f)
                    lineTo(s * 0.2f, s * 0.88f)
                    lineTo(s * 0.2f, s * 0.48f)
                    lineTo(s * 0.08f, s * 0.48f)
                    close()
                }
                canvas.drawPath(path, p)
            }
            IconKind.GEAR -> {
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.26f, p)
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.09f, p)
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    val c = Math.cos(ang).toFloat()
                    val sn = Math.sin(ang).toFloat()
                    canvas.drawLine(
                        s * 0.5f + c * s * 0.3f, s * 0.5f + sn * s * 0.3f,
                        s * 0.5f + c * s * 0.44f, s * 0.5f + sn * s * 0.44f, p
                    )
                }
            }
            IconKind.CHECK -> {
                p.style = Paint.Style.FILL
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.42f, p)
                p.style = Paint.Style.STROKE
                p.color = BG
                p.strokeWidth = s * 0.09f
                val path = Path().apply {
                    moveTo(s * 0.3f, s * 0.52f)
                    lineTo(s * 0.45f, s * 0.66f)
                    lineTo(s * 0.71f, s * 0.36f)
                }
                canvas.drawPath(path, p)
            }
            IconKind.BOLT -> {
                p.style = Paint.Style.FILL
                val path = Path().apply {
                    moveTo(s * 0.6f, s * 0.06f)
                    lineTo(s * 0.22f, s * 0.56f)
                    lineTo(s * 0.46f, s * 0.56f)
                    lineTo(s * 0.38f, s * 0.94f)
                    lineTo(s * 0.78f, s * 0.42f)
                    lineTo(s * 0.54f, s * 0.42f)
                    close()
                }
                canvas.drawPath(path, p)
            }
            IconKind.SHIELD -> {
                p.style = Paint.Style.FILL
                val path = Path().apply {
                    moveTo(s * 0.5f, s * 0.08f)
                    lineTo(s * 0.86f, s * 0.22f)
                    lineTo(s * 0.86f, s * 0.5f)
                    cubicTo(s * 0.86f, s * 0.74f, s * 0.68f, s * 0.88f, s * 0.5f, s * 0.95f)
                    cubicTo(s * 0.32f, s * 0.88f, s * 0.14f, s * 0.74f, s * 0.14f, s * 0.5f)
                    lineTo(s * 0.14f, s * 0.22f)
                    close()
                }
                canvas.drawPath(path, p)
                p.style = Paint.Style.STROKE
                p.color = BG
                p.strokeWidth = s * 0.08f
                val tick = Path().apply {
                    moveTo(s * 0.32f, s * 0.5f)
                    lineTo(s * 0.45f, s * 0.63f)
                    lineTo(s * 0.68f, s * 0.36f)
                }
                canvas.drawPath(tick, p)
            }
            IconKind.PHONE -> {
                canvas.drawRoundRect(RectF(s * 0.27f, s * 0.07f, s * 0.73f, s * 0.93f), s * 0.09f, s * 0.09f, p)
                canvas.drawLine(s * 0.44f, s * 0.8f, s * 0.56f, s * 0.8f, p)
            }
            IconKind.MOON -> {
                p.style = Paint.Style.FILL
                val moon = Path().apply {
                    addCircle(s * 0.5f, s * 0.5f, s * 0.38f, Path.Direction.CW)
                }
                val cut = Path().apply {
                    addCircle(s * 0.68f, s * 0.38f, s * 0.32f, Path.Direction.CW)
                }
                moon.op(cut, Path.Op.DIFFERENCE)
                canvas.drawPath(moon, p)
            }
            IconKind.SUN -> {
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.2f, p)
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    val c = Math.cos(ang).toFloat()
                    val sn = Math.sin(ang).toFloat()
                    canvas.drawLine(
                        s * 0.5f + c * s * 0.32f, s * 0.5f + sn * s * 0.32f,
                        s * 0.5f + c * s * 0.45f, s * 0.5f + sn * s * 0.45f, p
                    )
                }
            }
            IconKind.CHEVRON -> {
                val path = Path().apply {
                    moveTo(s * 0.36f, s * 0.2f)
                    lineTo(s * 0.66f, s * 0.5f)
                    lineTo(s * 0.36f, s * 0.8f)
                }
                canvas.drawPath(path, p)
            }
        }
        canvas.restore()
    }
}

/** The big circle on the Home screen. */
class RingView(context: Context) : View(context) {
    private var fraction = 0f
    private var title = "OFF"
    private var subtitle = "Tap to Start"

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = DARK }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = LIGHT
        strokeCap = Paint.Cap.ROUND
    }
    private val t1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = TEXT
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val t2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = GREY
        textAlign = Paint.Align.CENTER
    }

    fun update(newTitle: String, newSubtitle: String, newFraction: Float) {
        title = newTitle
        subtitle = newSubtitle
        fraction = newFraction.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = minOf(width, height).toFloat()
        if (w <= 0f) return
        canvas.save()
        canvas.translate((width - w) / 2f, (height - w) / 2f)
        val sw = w * 0.06f
        track.strokeWidth = sw
        arc.strokeWidth = sw
        val r = RectF(sw, sw, w - sw, w - sw)
        canvas.drawArc(r, 0f, 360f, false, track)
        if (fraction > 0f) canvas.drawArc(r, -90f, 360f * fraction, false, arc)
        t1.textSize = w * 0.17f
        t2.textSize = w * 0.065f
        canvas.drawText(title, w / 2f, w / 2f + t1.textSize * 0.1f, t1)
        canvas.drawText(subtitle, w / 2f, w / 2f + w * 0.16f, t2)
        canvas.restore()
    }
}
