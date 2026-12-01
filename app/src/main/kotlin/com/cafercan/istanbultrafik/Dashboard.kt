package com.cafercan.istanbultrafik

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.time.Instant
import java.time.format.DateTimeFormatter

const val ANADOLU_COLOR = 0xFF4FC3F7.toInt()
const val AVRUPA_COLOR = 0xFFF48FB1.toInt()
const val TOTAL_COLOR = 0xFFB0BEC5.toInt()
const val NORMAL_COLOR = 0xCCFFFFFF.toInt()
private const val BG = 0xFF121212.toInt()
private const val MUTED = 0xFF9E9E9E.toInt()

val HHMM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(TrafficRepository.IST)

fun hhmm(t: Long): String = HHMM.format(Instant.ofEpochMilli(t))

/** Bitmaps for the phone screen and the car pane image. */
object Dashboard {

    private class Style(
        val font: Float, val legendFont: Float, val line: Float, val hourStep: Int,
        val legendRows: Int, val pad: RectF,
    )

    // Android Auto draws the pane image at roughly 200 px; 512 keeps it sharp on
    // high-density screens without sending a large bitmap to the host every minute.
    private const val CAR_SIZE = 512
    private const val CAR_LAYOUT = 640f

    private val PHONE = Style(26f, 28f, 6f, 1, 1, RectF(70f, 70f, 30f, 60f))
    private val PHONE_DAY = Style(26f, 28f, 5f, 3, 1, RectF(70f, 70f, 30f, 60f))
    // Car styles are laid out for 640 px and scaled down to CAR_SIZE.
    private val CAR = Style(38f, 34f, 12f, 1, 2, RectF(78f, 118f, 24f, 62f))
    private val CAR_DAY = Style(38f, 34f, 9f, 6, 2, RectF(78f, 118f, 24f, 62f))

    private fun nowOf(s: TrafficState) = s.current?.at ?: s.checkedAt.takeIf { it > 0 } ?: System.currentTimeMillis()

    /** Phone: big two-side readout with the near-term chart (past 4 h + forecast) below. */
    fun render(s: TrafficState, w: Int = 1200, h: Int = 900): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        val topH = h * 0.46f
        val r = s.current
        val now = nowOf(s)
        side(c, RectF(0f, 0f, w / 2f, topH), "ANADOLU", r?.anadolu,
            r?.let { trend(s.anadoluSeries(), now, it.anadolu) }, ANADOLU_COLOR)
        side(c, RectF(w / 2f, 0f, w.toFloat(), topH), "AVRUPA", r?.avrupa,
            r?.let { trend(s.avrupaSeries(), now, it.avrupa) }, AVRUPA_COLOR)
        val div = Paint().apply { color = 0xFF333333.toInt(); strokeWidth = 3f }
        c.drawLine(w / 2f, 30f, w / 2f, topH - 30f, div)
        chart(c, RectF(0f, topH, w.toFloat(), h.toFloat()), s, now - 4 * HOUR, now + FORECAST_HOURS * HOUR,
            PHONE, "Son 4 saat + tahmin")
        return bmp
    }

    /** Phone: today 00:00–24:00 against the typical day. */
    fun renderDay(s: TrafficState, w: Int = 1200, h: Int = 520): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        val d0 = startOfDay(nowOf(s))
        chart(c, RectF(0f, 0f, w.toFloat(), h.toFloat()), s, d0, d0 + DAY, PHONE_DAY, "Bugün")
        return bmp
    }

    /** Car: Android Auto shows the pane image small and cropped to a square. */
    fun renderCarChart(s: TrafficState, size: Int = CAR_SIZE): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        c.scale(size / CAR_LAYOUT, size / CAR_LAYOUT)
        val now = nowOf(s)
        chart(c, RectF(0f, 0f, CAR_LAYOUT, CAR_LAYOUT), s, now - 2 * HOUR, now + 2 * HOUR, CAR, null)
        return bmp
    }

    fun renderCarDay(s: TrafficState, size: Int = CAR_SIZE): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        c.scale(size / CAR_LAYOUT, size / CAR_LAYOUT)
        val d0 = startOfDay(nowOf(s))
        chart(c, RectF(0f, 0f, CAR_LAYOUT, CAR_LAYOUT), s, d0, d0 + DAY, CAR_DAY, null)
        return bmp
    }

    private fun text(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        textAlign = Paint.Align.CENTER
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun side(c: Canvas, box: RectF, name: String, v: Int?, d: Int?, nameColor: Int) {
        val cx = box.centerX()
        c.drawText(name, cx, box.top + box.height() * 0.20f, text(box.height() * 0.13f, nameColor, true))
        val level = v?.let { Level.of(it) }
        val num = if (v == null) "—" else "%$v"
        c.drawText(num, cx, box.top + box.height() * 0.66f,
            text(box.height() * 0.44f, level?.color ?: Color.GRAY, true))
        val sub = listOfNotNull(level?.label, trendText(d).ifEmpty { null }).joinToString("  ")
        c.drawText(sub, cx, box.top + box.height() * 0.88f, text(box.height() * 0.12f, Color.WHITE))
    }

    private fun chart(c: Canvas, box: RectF, s: TrafficState, start: Long, end: Long, st: Style, title: String?) {
        val area = RectF(box.left + st.pad.left, box.top + st.pad.top, box.right - st.pad.right, box.bottom - st.pad.bottom)
        val now = nowOf(s)
        fun x(t: Long) = area.left + (t - start).toFloat() / (end - start) * area.width()
        fun y(v: Int) = area.bottom - v.coerceIn(0, 100) / 100f * area.height()

        // Level bands: faint fills so a line's height reads as a colour.
        val band = Paint()
        val levels = Level.entries
        for ((i, level) in levels.withIndex()) {
            val hi = if (i + 1 < levels.size) levels[i + 1].floor else 100
            band.color = (level.color and 0x00FFFFFF) or 0x22000000
            c.drawRect(area.left, y(hi), area.right, y(level.floor), band)
        }
        val axis = text(st.font, MUTED).apply { textAlign = Paint.Align.RIGHT }
        for (v in listOf(30, 50, 70)) c.drawText("$v", area.left - 10f, y(v) + st.font * 0.35f, axis)

        val tick = text(st.font, MUTED)
        val grid = Paint().apply { color = 0xFF2A2A2A.toInt(); strokeWidth = 2f }
        val step = st.hourStep * HOUR
        val offset = java.util.TimeZone.getTimeZone(TrafficRepository.IST).getOffset(start).toLong()
        var tk = ((start + offset) / step + 1) * step - offset
        while (tk < end) {
            c.drawLine(x(tk), area.top, x(tk), area.bottom, grid)
            c.drawText(hhmm(tk), x(tk), area.bottom + st.font * 1.35f, tick)
            tk += step
        }

        c.save()
        c.clipRect(area)
        val ins = s.insights
        if (ins != null) line(c, ins.normalSeries, ::x, ::y, NORMAL_COLOR, st.line * 0.5f, dotted = true)
        line(c, s.totalSeries(), ::x, ::y, TOTAL_COLOR, st.line * 0.6f)
        line(c, s.anadoluSeries(), ::x, ::y, ANADOLU_COLOR, st.line)
        line(c, s.avrupaSeries(), ::x, ::y, AVRUPA_COLOR, st.line)
        val r = s.current
        if (ins != null && r != null && now < end) {
            val f = ins.forecasts
            line(c, listOf(Point(r.at, r.total)) + f.map { Point(it.t, it.total) }, ::x, ::y, TOTAL_COLOR, st.line * 0.6f, true)
            line(c, listOf(Point(r.at, r.anadolu)) + f.map { Point(it.t, it.anadolu) }, ::x, ::y, ANADOLU_COLOR, st.line, true)
            line(c, listOf(Point(r.at, r.avrupa)) + f.map { Point(it.t, it.avrupa) }, ::x, ::y, AVRUPA_COLOR, st.line, true)
        }
        c.restore()
        if (now in start..end) {
            val nowLine = Paint().apply { color = 0xCCFFFFFF.toInt(); strokeWidth = 2f }
            c.drawLine(x(now), area.top, x(now), area.bottom, nowLine)
            val label = text(st.font * 0.8f, Color.WHITE).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("şimdi", x(now) - 8f, area.top + st.font * 0.9f, label)
        }

        // Legend
        val lg = text(st.legendFont, Color.WHITE).apply { textAlign = Paint.Align.LEFT }
        val items = listOf("Anadolu" to ANADOLU_COLOR, "Avrupa" to AVRUPA_COLOR, "Genel" to TOTAL_COLOR, "Normal" to NORMAL_COLOR)
        val perRow = (items.size + st.legendRows - 1) / st.legendRows
        val sw = st.legendFont * 1.1f
        for ((row, chunk) in items.chunked(perRow).withIndex()) {
            var lx = box.left + 16f
            val ly = box.top + st.legendFont * (1.3f + row * 1.3f)
            if (row == 0 && title != null) {
                c.drawText(title, lx, ly, lg)
                lx += lg.measureText(title) + st.legendFont * 1.5f
            }
            for ((label, col) in chunk) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = col; strokeWidth = st.legendFont * 0.27f
                    if (col == NORMAL_COLOR) {
                        strokeCap = Paint.Cap.ROUND
                        pathEffect = DashPathEffect(floatArrayOf(0f, strokeWidth * 2f), 0f)
                    }
                }
                c.drawLine(lx, ly - st.legendFont * 0.33f, lx + sw, ly - st.legendFont * 0.33f, p)
                c.drawText(label, lx + sw + 10f, ly, lg)
                lx += sw + 10f + lg.measureText(label) + st.legendFont * 0.7f
            }
        }
    }

    private fun line(
        c: Canvas, pts: List<Point>, x: (Long) -> Float, y: (Int) -> Float,
        color: Int, width: Float, dashed: Boolean = false, dotted: Boolean = false,
    ) {
        if (pts.isEmpty()) return
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            strokeWidth = width
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = if (dashed) Paint.Cap.BUTT else Paint.Cap.ROUND
            if (dashed) pathEffect = DashPathEffect(floatArrayOf(width * 1.6f, width * 1.2f), 0f)
            if (dotted) pathEffect = DashPathEffect(floatArrayOf(0f, width * 2.5f), 0f)
        }
        val path = Path()
        var prev: Point? = null
        for (pt in pts) {
            // Break the line across gaps (phone off, no network).
            if (prev == null || pt.t - prev.t > 40 * MINUTE) path.moveTo(x(pt.t), y(pt.v))
            else path.lineTo(x(pt.t), y(pt.v))
            prev = pt
        }
        c.drawPath(path, p)
        if (pts.size == 1) {
            c.drawCircle(x(pts[0].t), y(pts[0].v), width, p.apply { style = Paint.Style.FILL })
        }
    }

    private val dots = HashMap<Int, Bitmap>()

    /** Small filled circle in the level colour, for list rows (one cached bitmap per colour). */
    fun dot(v: Int?): Bitmap {
        val color = v?.let { Level.of(it).color } ?: Color.GRAY
        return dots.getOrPut(color) {
            val size = 64
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            Canvas(bmp).drawCircle(size / 2f, size / 2f, size / 2f, p)
            bmp
        }
    }
}
