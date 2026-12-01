package com.cafercan.istanbultrafik

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

/**
 * Forecast table and "at this time of day" comparison, drawn into any box. Every size
 * derives from the base font [f] (px) and the box width, so the same cards serve the
 * phone page (wide, big) and the car surface (narrow strip beside the content panel).
 */
object Cards {
    private const val BG = 0xFF121212.toInt()
    private const val CARD = 0xFF1E1E1E.toInt()
    private const val TRACK = 0xFF2A2A2A.toInt()
    private const val MUTED = 0xFF9E9E9E.toInt()
    private const val HEADING = 0xFF90CAF9.toInt()
    private const val BUSIER = 0xFFEF9A9A.toInt()
    private const val CALMER = 0xFFA5D6A7.toInt()

    private fun paint(size: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun tint(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)

    private fun fit(p: Paint, s: String, maxW: Float): Paint {
        val w = p.measureText(s)
        if (w > maxW && w > 0) p.textSize *= maxW / w
        return p
    }

    // ---- Layout heights (shared by drawing and by callers that need to reserve space) ----

    private fun headingH(f: Float) = f * 1.9f
    private fun fRowH(f: Float) = f * 2.9f
    fun forecastHeight(f: Float, heading: Boolean) =
        (if (heading) headingH(f) else 0f) + f * 1.4f + 3 * fRowH(f) + f * 0.5f + f * 3.3f

    private fun sRowH(f: Float) = f * 2.3f
    fun statsHeight(f: Float, heading: Boolean) =
        (if (heading) headingH(f) else 0f) + f * 1.0f + 4 * sRowH(f) + f * 0.6f + f * 3.6f

    private fun drawHeading(c: Canvas, x: Float, top: Float, f: Float, text: String) =
        c.drawText(text, x, top + f * 1.35f, paint(f * 1.1f, HEADING))

    /** A rounded box in a level's colour: big percentage, level name below if it fits. */
    private fun chip(c: Canvas, box: RectF, v: Int, f: Float) {
        val level = Level.of(v)
        val r = minOf(box.height(), box.width()) * 0.2f
        c.drawRoundRect(box, r, r, fill(tint(level.color, 0x33)))
        c.drawRoundRect(box, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = level.color; style = Paint.Style.STROKE; strokeWidth = maxOf(2f, f * 0.07f)
        })
        val num = "%$v"
        val withLabel = box.height() > f * 2.1f
        val numY = box.top + box.height() * (if (withLabel) 0.56f else 0.68f)
        c.drawText(num, box.centerX(), numY, fit(paint(f * 1.2f, level.color, true, Paint.Align.CENTER), num, box.width() * 0.86f))
        if (withLabel) c.drawText(level.label, box.centerX(), box.top + box.height() * 0.85f,
            fit(paint(f * 0.55f, Color.WHITE, align = Paint.Align.CENTER), level.label, box.width() * 0.9f))
    }

    private fun loading(c: Canvas, box: RectF, f: Float, heading: String?) {
        var y = box.top
        if (heading != null) { drawHeading(c, box.left, y, f, heading); y += headingH(f) }
        c.drawText("Geçmiş veri yükleniyor…", box.left, y + f * 1.4f, paint(f * 0.85f, MUTED))
    }

    /** Forecast table (30 min, 1 h, 2 h × city, Anadolu, Avrupa) and the departure advice. */
    fun drawForecast(c: Canvas, box: RectF, s: TrafficState, f: Float, heading: String?) {
        val r = s.current
        val ins = s.insights
        if (r == null || ins == null) return loading(c, box, f, heading)
        val rows = listOf("30 dk" to 30, "1 saat" to 60, "2 saat" to 120)
            .mapNotNull { (label, m) -> ins.forecastAt(r.at + m * MINUTE)?.let { label to it } }
        var y = box.top
        if (heading != null) { drawHeading(c, box.left, y, f, heading); y += headingH(f) }

        val labelPaint = paint(f, Color.WHITE, true)
        val labelW = maxOf(labelPaint.measureText("2 saat"), paint(f * 0.78f, MUTED).measureText("22:30")) + f * 0.5f
        val colW = (box.width() - labelW) / 3
        fun col(i: Int) = box.left + labelW + colW * i
        val heads = listOf("Genel" to TOTAL_COLOR, "Anadolu" to ANADOLU_COLOR, "Avrupa" to AVRUPA_COLOR)
        for ((i, h) in heads.withIndex()) {
            c.drawText(h.first, col(i) + colW / 2, y + f * 1.0f,
                fit(paint(f * 0.8f, h.second, true, Paint.Align.CENTER), h.first, colW * 0.95f))
        }
        y += f * 1.4f
        val rowH = fRowH(f)
        for ((label, fc) in rows) {
            c.drawText(label, box.left, y + rowH * 0.48f, labelPaint)
            c.drawText(hhmm(fc.t), box.left, y + rowH * 0.48f + f * 1.0f, paint(f * 0.78f, MUTED))
            val gap = f * 0.18f
            for ((j, v) in listOf(fc.total, fc.anadolu, fc.avrupa).withIndex()) {
                chip(c, RectF(col(j) + gap, y + gap, col(j) + colW - gap, y + rowH - gap), v, f)
            }
            y += rowH
        }
        y += f * 0.5f
        // Advice banner with a stripe in the colour of the level it talks about.
        val adv = RectF(box.left, y, box.right, y + f * 3.3f)
        c.drawRoundRect(adv, f * 0.5f, f * 0.5f, fill(CARD))
        c.drawRoundRect(RectF(adv.left, adv.top, adv.left + f * 0.38f, adv.bottom), f * 0.2f, f * 0.2f,
            fill(ins.advice.level?.color ?: MUTED))
        val tx = adv.left + f * 1.0f
        val maxW = adv.right - tx - f * 0.4f
        c.drawText(ins.advice.title, tx, adv.top + f * 1.45f, fit(paint(f, Color.WHITE, true), ins.advice.title, maxW))
        c.drawText(ins.advice.text, tx, adv.top + f * 2.65f, fit(paint(f * 0.72f, MUTED), ins.advice.text, maxW))
    }

    /**
     * Today, normal, yesterday and last week at this time of day as bars on one 0–100
     * scale, with a dashed marker at today's value, then today's peak.
     */
    fun drawStats(c: Canvas, box: RectF, s: TrafficState, f: Float, heading: String?) {
        val r = s.current
        val ins = s.insights
        if (r == null || ins == null) return loading(c, box, f, heading)
        val rows = listOf(
            Triple("Bugün", r.total as Int?, true),
            Triple("Normal", ins.normalNow, false),
            Triple("Dün", ins.yesterday, false),
            Triple("Geçen hafta", ins.lastWeek, false),
        )
        var y = box.top
        if (heading != null) { drawHeading(c, box.left, y, f, heading); y += headingH(f) }
        c.drawText("bugünle fark", box.right, y + f * 0.7f, paint(f * 0.62f, MUTED, align = Paint.Align.RIGHT))
        y += f * 1.0f

        val labelPaint = paint(f * 0.9f, Color.WHITE)
        val labelW = labelPaint.measureText("Geçen hafta") + f * 0.5f
        val valuePaint = paint(f, Color.WHITE, true)
        val valueW = valuePaint.measureText("%88") + f * 0.4f
        val deltaW = paint(f * 0.86f, Color.WHITE, true).measureText("+88") + f * 0.2f
        val barL = box.left + labelW
        val barR = box.right - valueW - deltaW - f * 0.3f
        val barH = f * 0.95f
        fun bx(v: Int) = barL + (barR - barL) * v.coerceIn(0, 100) / 100f
        val rowH = sRowH(f)
        val barsTop = y
        for ((label, v, today) in rows) {
            val mid = y + rowH / 2
            c.drawText(label, box.left, mid + f * 0.32f,
                paint(f * 0.9f, if (today) Color.WHITE else 0xFFDDDDDD.toInt(), today))
            c.drawRoundRect(RectF(barL, mid - barH / 2, barR, mid + barH / 2), barH / 2, barH / 2, fill(TRACK))
            if (v == null) {
                c.drawText("veri yok", barL + f * 0.5f, mid + f * 0.27f, paint(f * 0.72f, MUTED))
            } else {
                val col = Level.of(v).color
                c.drawRoundRect(RectF(barL, mid - barH / 2, bx(v).coerceAtLeast(barL + barH), mid + barH / 2),
                    barH / 2, barH / 2, fill(if (today) col else tint(col, 0xAA)))
                c.drawText("%$v", barR + f * 0.3f, mid + f * 0.36f, paint(f, col, true))
                if (!today) {
                    val d = r.total - v
                    val (txt, dc) = when {
                        d >= 3 -> "+$d" to BUSIER
                        d <= -3 -> "$d" to CALMER
                        else -> "≈" to MUTED
                    }
                    c.drawText(txt, box.right, mid + f * 0.3f, paint(f * 0.86f, dc, true, Paint.Align.RIGHT))
                }
            }
            y += rowH
        }
        val mx = bx(r.total)
        c.drawLine(mx, barsTop + rowH * 0.15f, mx, y - rowH * 0.15f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; strokeWidth = maxOf(2f, f * 0.07f)
            pathEffect = DashPathEffect(floatArrayOf(f * 0.24f, f * 0.19f), 0f)
        })
        y += f * 0.6f

        val peak = ins.peakToday ?: return
        val card = RectF(box.left, y, box.right, y + f * 3.6f)
        c.drawRoundRect(card, f * 0.5f, f * 0.5f, fill(CARD))
        val chipW = minOf(f * 5.6f, card.width() * 0.36f)
        chip(c, RectF(card.left + f * 0.4f, card.top + f * 0.4f, card.left + f * 0.4f + chipW, card.bottom - f * 0.4f), peak.v, f)
        val tx = card.left + chipW + f * 1.0f
        val maxW = card.right - tx - f * 0.4f
        c.drawText("Bugünün zirvesi", tx, card.top + f * 1.55f, fit(paint(f, Color.WHITE, true), "Bugünün zirvesi", maxW))
        val sub = "Saat ${hhmm(peak.t)} · ${Level.of(peak.v).label}"
        c.drawText(sub, tx, card.top + f * 2.75f, fit(paint(f * 0.8f, MUTED), sub, maxW))
    }

    // ---- Phone bitmaps ----

    private fun phoneBitmap(w: Int, height: Float, draw: (Canvas, RectF, Float) -> Unit): Bitmap {
        val f = w * 0.035f
        val margin = w * 0.04f
        val bmp = Bitmap.createBitmap(w, (height + f * 0.8f).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        draw(c, RectF(margin, 0f, w - margin, bmp.height.toFloat()), f)
        return bmp
    }

    fun forecastBitmap(s: TrafficState, w: Int): Bitmap {
        val f = w * 0.035f
        val h = if (s.insights == null) f * 4f else forecastHeight(f, true)
        return phoneBitmap(w, h) { c, box, ff -> drawForecast(c, box, s, ff, "Tahmin") }
    }

    fun statsBitmap(s: TrafficState, w: Int): Bitmap {
        val f = w * 0.035f
        val h = if (s.insights == null) f * 4f else statsHeight(f, true)
        return phoneBitmap(w, h) { c, box, ff -> drawStats(c, box, s, ff, "Bu saatte") }
    }
}
