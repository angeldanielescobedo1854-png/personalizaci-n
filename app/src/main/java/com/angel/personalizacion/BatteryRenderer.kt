package com.angel.personalizacion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

object BatteryRenderer {

    private val BG = Color.parseColor("#0E0E0E")
    private val TRACK = Color.parseColor("#262626")
    private val GREEN = Color.parseColor("#6EDC8C")
    private val RED = Color.parseColor("#E57373")

    fun render(items: List<BatteryItem>, width: Int, height: Int): Bitmap {
        val w = max(width, 50)
        val h = max(height, 50)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val minSide = min(w, h).toFloat()
        paint.color = BG
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), minSide * 0.13f, minSide * 0.13f, paint)

        val pad = minSide * 0.07f
        val gap = pad * 0.5f
        val slots = if (items.size == 1) 1 else max(items.size, 4)
        val rowH = (h - 2 * pad - gap * (slots - 1)) / slots
        val totalH = items.size * rowH + (items.size - 1) * gap
        var y = (h - totalH) / 2f

        for (item in items) {
            drawRow(c, item, pad, y, w - pad, y + rowH)
            y += rowH + gap
        }
        return bmp
    }

    private fun drawRow(c: Canvas, item: BatteryItem, l: Float, t: Float, r: Float, b: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rowH = b - t
        val track = RectF(l, t, r, b)
        // Cuando la fila es muy alta (un solo dispositivo) se vuelve un cuadro redondeado
        val radius = min(rowH / 2f, track.width() * 0.16f)
        val unit = min(rowH, track.width() * 0.3f)

        p.color = TRACK
        c.drawRoundRect(track, radius, radius, p)

        val fillColor = if (item.level <= 20) RED else GREEN
        val fillW = 2 * radius + (track.width() - 2 * radius) * item.level / 100f
        val clip = Path().apply { addRoundRect(track, radius, radius, Path.Direction.CW) }
        c.save()
        c.clipPath(clip)
        p.color = fillColor
        c.drawRect(l, t, l + fillW, b, p)
        c.restore()

        drawIcon(c, item.type, l + unit * 0.6f, (t + b) / 2f, unit * 0.62f, fillColor)

        // Texto del porcentaje
        val text = "${item.level}%"
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = unit * 0.46f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val textRight = r - unit * 0.38f
        val baseline = (t + b) / 2f - (tp.descent() + tp.ascent()) / 2f
        c.drawText(text, textRight, baseline, tp)

        if (item.charging) {
            val textW = tp.measureText(text)
            val boltH = tp.textSize * 0.95f
            val boltW = boltH * 0.6f
            val bx = textRight - textW - boltW - unit * 0.05f
            val by = (t + b) / 2f - boltH / 2f
            drawBolt(c, bx, by, boltW, boltH)
        }
    }

    private fun drawBolt(c: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val path = Path().apply {
            moveTo(x + w * 0.62f, y)
            lineTo(x, y + h * 0.58f)
            lineTo(x + w * 0.45f, y + h * 0.58f)
            lineTo(x + w * 0.35f, y + h)
            lineTo(x + w, y + h * 0.40f)
            lineTo(x + w * 0.55f, y + h * 0.40f)
            close()
        }
        c.drawPath(path, p)
    }

    private fun drawIcon(c: Canvas, type: DeviceType, cx: Float, cy: Float, s: Float, bg: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = s * 0.1f
            strokeCap = Paint.Cap.ROUND
        }
        when (type) {
            DeviceType.PHONE -> {
                val pw = s * 0.52f
                val ph = s * 0.9f
                c.drawRoundRect(
                    RectF(cx - pw / 2, cy - ph / 2, cx + pw / 2, cy + ph / 2),
                    s * 0.1f, s * 0.1f, fill
                )
            }
            DeviceType.WATCH -> {
                val sw = s * 0.36f
                c.drawRoundRect(RectF(cx - sw / 2, cy - s * 0.5f, cx + sw / 2, cy - s * 0.2f), s * 0.05f, s * 0.05f, fill)
                c.drawRoundRect(RectF(cx - sw / 2, cy + s * 0.2f, cx + sw / 2, cy + s * 0.5f), s * 0.05f, s * 0.05f, fill)
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
                c.drawCircle(cx, cy, s * 0.32f, bgPaint)
                c.drawCircle(cx, cy, s * 0.32f, stroke)
            }
            DeviceType.RING -> {
                stroke.strokeWidth = s * 0.14f
                c.drawOval(RectF(cx - s * 0.36f, cy - s * 0.3f, cx + s * 0.36f, cy + s * 0.36f), stroke)
                c.drawRoundRect(RectF(cx - s * 0.14f, cy - s * 0.48f, cx + s * 0.14f, cy - s * 0.24f), s * 0.05f, s * 0.05f, fill)
            }
            DeviceType.EARBUDS -> {
                for (dir in listOf(-1f, 1f)) {
                    val ex = cx + dir * s * 0.24f
                    c.drawCircle(ex, cy - s * 0.18f, s * 0.17f, fill)
                    val stemX = ex - dir * s * 0.07f
                    c.drawRoundRect(
                        RectF(stemX - s * 0.055f, cy - s * 0.12f, stemX + s * 0.055f, cy + s * 0.42f),
                        s * 0.05f, s * 0.05f, fill
                    )
                }
            }
            DeviceType.OTHER -> {
                stroke.strokeWidth = s * 0.09f
                stroke.strokeJoin = Paint.Join.ROUND
                val path = Path().apply {
                    moveTo(cx - s * 0.25f, cy - s * 0.22f)
                    lineTo(cx + s * 0.22f, cy + s * 0.2f)
                    lineTo(cx, cy + s * 0.42f)
                    lineTo(cx, cy - s * 0.42f)
                    lineTo(cx + s * 0.22f, cy - s * 0.2f)
                    lineTo(cx - s * 0.25f, cy + s * 0.22f)
                }
                c.drawPath(path, stroke)
            }
        }
    }
}
