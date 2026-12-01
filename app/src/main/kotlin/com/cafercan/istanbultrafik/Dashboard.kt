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
        val level = v?.let { Level.of(it) }
        val sub = listOfNotNull(level?.label, trendText(d).ifEmpty { null }).joinToString("  ")
        column(c, box, name, nameColor, v, sub)
    }

    /** Text shrunk until it fits [maxWidth]. */
    private fun fit(p: Paint, s: String, maxWidth: Float): Paint {
        val w = p.measureText(s)
        if (w > maxWidth) p.textSize *= maxWidth / w
        return p
    }

    /** Label on top, big level-coloured percentage, one line below. */
    private fun column(c: Canvas, box: RectF, label: String, labelColor: Int, v: Int?, sub: String) =
        column(c, box, label, labelColor, if (v == null) "—" else "%$v",
            v?.let { Level.of(it).color } ?: Color.GRAY, sub)

    private fun column(c: Canvas, box: RectF, label: String, labelColor: Int, big: String, bigColor: Int, sub: String) {
        val cx = box.centerX()
        val maxW = box.width() * 0.92f
        val h = box.height()
        c.drawText(label, cx, box.top + h * 0.20f, fit(text(h * 0.13f, labelColor, true), label, maxW))
        c.drawText(big, cx, box.top + h * 0.66f, fit(text(h * 0.44f, bigColor, true), big, maxW))
        if (sub.isNotEmpty()) c.drawText(sub, cx, box.top + h * 0.88f, fit(text(h * 0.12f, Color.WHITE), sub, maxW))
    }

    private val DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale("tr")).withZone(TrafficRepository.IST)

    /** The wall clock, so the driver does not need a second glance elsewhere. */
    private fun clock(c: Canvas, box: RectF) {
        val t = Instant.ofEpochMilli(System.currentTimeMillis())
        column(c, box, "SAAT", MUTED, HHMM.format(t), Color.WHITE, DATE.format(t))
    }

    enum class SurfaceMode { NOW, FORECAST, STATS }

    /** Large clock at the top right of the chart, on screens whose top row has no room for it. */
    private fun cornerClock(c: Canvas, box: RectF, font: Float) {
        val p = text(font * 1.8f, Color.WHITE, true).apply { textAlign = Paint.Align.RIGHT }
        val bg = Paint().apply { color = BG }
        val t = HHMM.format(Instant.ofEpochMilli(System.currentTimeMillis()))
        val tw = p.measureText(t)
        c.drawRect(box.right - tw - font * 1.4f, box.top, box.right, box.top + font * 2.4f, bg)
        c.drawText(t, box.right - font * 0.8f, box.top + font * 1.9f, p)
    }

    /**
     * Car map surface (weather-category apps may draw here), laid out inside [area], the
     * part not covered by Android Auto's content panel. In split screen that part is
     * narrow and tall, so the layout stacks: clock, readout, then the chart.
     */
    fun drawSurface(c: Canvas, area: RectF, s: TrafficState, mode: SurfaceMode) {
        c.drawColor(BG)
        val w = area.width()
        val h = area.height()
        if (w < 50 || h < 50) return
        val now = nowOf(s)
        val r = s.current
        val ins = s.insights
        val narrow = w < h * 1.2f
        val font = (minOf(h * 0.036f, w * 0.05f)).coerceAtLeast(14f)
        val style = { step: Int -> Style(font, font, minOf(h, w) * 0.012f, step, 1,
            RectF(font * 2.2f, 0f, font * 0.8f, font * 1.9f)) }

        if (mode != SurfaceMode.NOW) {
            cardsSurface(c, area, s, mode, narrow, style(1))
            return
        }

        // Readout cells for this screen: label, value, line below, label colour.
        data class Cell(val label: String, val v: Int?, val sub: String, val color: Int = Color.WHITE)
        val cells = when (mode) {
            SurfaceMode.NOW -> listOf(
                Cell("ANADOLU", r?.anadolu, r?.let { short(it.anadolu, trend(s.anadoluSeries(), now, it.anadolu)) } ?: "", ANADOLU_COLOR),
                Cell("AVRUPA", r?.avrupa, r?.let { short(it.avrupa, trend(s.avrupaSeries(), now, it.avrupa)) } ?: "", AVRUPA_COLOR),
            )
            SurfaceMode.FORECAST -> listOf(30, 60, 120).mapNotNull { m -> r?.let { ins?.forecastAt(it.at + m * MINUTE) } }
                .map { Cell(hhmm(it.t), it.total, "A%${it.anadolu} Av%${it.avrupa}") }
                .ifEmpty { listOf(Cell("TAHMİN", null, "yükleniyor")) }
            SurfaceMode.STATS -> listOf(
                Cell("BUGÜN", r?.total, "şimdi"),
                Cell("NORMAL", ins?.normalNow, "bu saatte"),
                Cell("DÜN", ins?.yesterday, "bu saatte"),
                Cell("ZİRVE", ins?.peakToday?.v, ins?.peakToday?.let { hhmm(it.t) } ?: ""),
            )
        }
        val d0 = startOfDay(now)
        val (start, end, title) = when (mode) {
            SurfaceMode.NOW -> Triple(now - 3 * HOUR, now + FORECAST_HOURS * HOUR, "Son 3 saat + tahmin")
            SurfaceMode.FORECAST -> Triple(now - HOUR, now + FORECAST_HOURS * HOUR, "Tahmin")
            SurfaceMode.STATS -> Triple(d0, d0 + DAY, "Bugün ve normal gün")
        }

        if (narrow) {
            // Clock row, then the cells (two per row), then the chart.
            val clockH = h * 0.15f
            bigClock(c, RectF(area.left, area.top, area.right, area.top + clockH))
            val perRow = if (cells.size == 4 && w < h * 0.75f) 2 else cells.size
            val rows = (cells.size + perRow - 1) / perRow
            val cellH = minOf(h * 0.19f, w / perRow * 1.3f)
            var y = area.top + clockH
            for ((i, cell) in cells.withIndex()) {
                val col = i % perRow
                val rowTop = y + (i / perRow) * cellH
                val bx = RectF(area.left + w * col / perRow, rowTop, area.left + w * (col + 1) / perRow, rowTop + cellH)
                column(c, bx, cell.label, cell.color, cell.v, cell.sub)
            }
            y += rows * cellH + h * 0.01f
            chart(c, RectF(area.left, y, area.right, area.bottom), s, start, end, style(1), title)
        } else {
            val topH = h * 0.36f
            val n = cells.size + if (mode == SurfaceMode.NOW) 1 else 0
            fun cellBox(i: Int) = RectF(area.left + w * i / n, area.top, area.left + w * (i + 1) / n, area.top + topH)
            if (mode == SurfaceMode.NOW) {
                column(c, cellBox(0), cells[0].label, cells[0].color, cells[0].v, cells[0].sub)
                clock(c, cellBox(1))
                column(c, cellBox(2), cells[1].label, cells[1].color, cells[1].v, cells[1].sub)
            } else {
                for ((i, cell) in cells.withIndex()) column(c, cellBox(i), cell.label, cell.color, cell.v, cell.sub)
            }
            val bottom = RectF(area.left, area.top + topH, area.right, area.bottom)
            chart(c, bottom, s, start, end, style(1), title)
            if (mode != SurfaceMode.NOW) cornerClock(c, bottom, font)
        }
    }

    /**
     * Forecast and statistics screens on the car surface: the same table / bar cards as
     * the phone page, then the chart in whatever height is left. Narrow (split screen):
     * clock row, cards, chart stacked. Wide: cards on the left, chart on the right.
     */
    private fun cardsSurface(c: Canvas, area: RectF, s: TrafficState, mode: SurfaceMode, narrow: Boolean, st: Style) {
        val now = nowOf(s)
        val d0 = startOfDay(now)
        val forecast = mode == SurfaceMode.FORECAST
        val (start, end, title) = if (forecast) Triple(now - HOUR, now + FORECAST_HOURS * HOUR, "Tahmin")
        else Triple(d0, d0 + DAY, "Bugün ve normal gün")
        fun cardsHeight(f: Float) = if (forecast) Cards.forecastHeight(f, false) else Cards.statsHeight(f, false)
        fun drawCards(box: RectF, f: Float) =
            if (forecast) Cards.drawForecast(c, box, s, f, null) else Cards.drawStats(c, box, s, f, null)

        val w = area.width()
        val h = area.height()
        val margin = w * 0.04f
        if (narrow) {
            val clockH = h * 0.13f
            bigClock(c, RectF(area.left, area.top, area.right, area.top + clockH))
            val avail = h - clockH
            // Base font from the width, but leave at least a third of the height for the chart.
            val f = minOf(w * 0.058f, avail * 0.66f / cardsHeight(1f)).coerceAtLeast(10f)
            val top = area.top + clockH + f * 0.3f
            drawCards(RectF(area.left + margin, top, area.right - margin, top + cardsHeight(f)), f)
            val chartTop = top + cardsHeight(f) + f * 0.4f
            if (area.bottom - chartTop > f * 7f) {
                chart(c, RectF(area.left, chartTop, area.right, area.bottom), s, start, end, st, title)
            }
        } else {
            val cardsW = w * 0.46f
            val f = minOf(cardsW * 0.058f, (h - margin * 2) / cardsHeight(1f)).coerceAtLeast(10f)
            val top = area.top + (h - cardsHeight(f)) / 2
            drawCards(RectF(area.left + margin, top, area.left + cardsW - margin, top + cardsHeight(f)), f)
            val right = RectF(area.left + cardsW, area.top, area.right, area.bottom)
            chart(c, right, s, start, end, st, title)
            cornerClock(c, right, st.font)
        }
    }

    /** "Orta ↓5": level and 15-minute change, short enough for a narrow cell. */
    private fun short(v: Int, d: Int?): String = Level.of(v).label + when {
        d == null -> ""
        d >= 3 -> " ↑$d"
        d <= -3 -> " ↓${-d}"
        else -> " →"
    }

    /** Clock across a full-width row: time big, date small. */
    private fun bigClock(c: Canvas, box: RectF) {
        val t = Instant.ofEpochMilli(System.currentTimeMillis())
        val maxW = box.width() * 0.9f
        val time = HHMM.format(t)
        c.drawText(time, box.centerX(), box.top + box.height() * 0.68f,
            fit(text(box.height() * 0.62f, Color.WHITE, true), time, maxW))
        val date = DATE.format(t)
        c.drawText(date, box.centerX(), box.top + box.height() * 0.95f,
            fit(text(box.height() * 0.2f, MUTED), date, maxW))
    }

    /** Chart for the zoomable full-screen view: [font] in px, labels down to 15 minutes. */
    fun drawChart(c: Canvas, box: RectF, s: TrafficState, start: Long, end: Long, font: Float, title: String?) {
        c.drawColor(BG)
        chart(c, box, s, start, end, Style(font, font, font * 0.22f, 0, 1,
            RectF(font * 2.4f, 0f, font * 1.0f, font * 3.4f)), title)
    }

    private val LEGEND = listOf("Anadolu" to ANADOLU_COLOR, "Avrupa" to AVRUPA_COLOR, "Genel" to TOTAL_COLOR, "Normal" to NORMAL_COLOR)

    private fun chart(c: Canvas, box: RectF, s: TrafficState, start: Long, end: Long, st: Style, title: String?) {
        val legendRows = legend(c, box, st.legendFont, title)
        val padTop = maxOf(st.pad.top, st.legendFont * (1.3f * legendRows + 1.1f))
        val area = RectF(box.left + st.pad.left, box.top + padTop, box.right - st.pad.right, box.bottom - st.pad.bottom)
        if (area.width() < 20 || area.height() < 20) return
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
        val grid = Paint().apply { color = 0xFF2E2E2E.toInt(); strokeWidth = 2f }
        // Labels as often as they fit (never more often than st.hourStep hours, unless
        // hourStep is 0); grid lines every hour, or as often as the labels when zoomed in.
        val pxPerMin = area.width() / ((end - start).toFloat() / MINUTE)
        val labelMin = listOf(15, 30, 60, 120, 180, 240, 360, 720)
            .firstOrNull { it >= st.hourStep * 60 && it * pxPerMin >= st.font * 3.5f } ?: 720
        var gridMin = minOf(labelMin, 60)
        if (gridMin * pxPerMin < 6f) gridMin = labelMin
        val offset = java.util.TimeZone.getTimeZone(TrafficRepository.IST).getOffset(start).toLong()
        val gridStep = gridMin * MINUTE
        val labelStep = labelMin * MINUTE
        var tk = ((start + offset) / gridStep + 1) * gridStep - offset
        while (tk < end) {
            c.drawLine(x(tk), area.top, x(tk), area.bottom, grid)
            if ((tk + offset) % labelStep == 0L) c.drawText(hhmm(tk), x(tk), area.bottom + st.font * 1.35f, tick)
            tk += gridStep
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

    }

    /** Title and series keys, wrapped to the box width. Returns the number of rows used. */
    private fun legend(c: Canvas, box: RectF, font: Float, title: String?): Int {
        val lg = text(font, Color.WHITE).apply { textAlign = Paint.Align.LEFT }
        val sw = font * 1.1f
        val left = box.left + 16f
        val right = box.right - 8f
        var row = 0
        var lx = left
        fun baseline() = box.top + font * (1.3f + row * 1.3f)
        if (title != null) {
            c.drawText(title, lx, baseline(), fit(lg, title, right - left))
            lg.textSize = font
            lx += minOf(lg.measureText(title), right - left) + font * 1.2f
        }
        for ((label, col) in LEGEND) {
            val itemW = sw + 10f + lg.measureText(label)
            if (lx > left && lx + itemW > right) {
                row++; lx = left
            }
            val y = baseline()
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = col; strokeWidth = font * 0.27f
                if (col == NORMAL_COLOR) {
                    strokeCap = Paint.Cap.ROUND
                    pathEffect = DashPathEffect(floatArrayOf(0f, strokeWidth * 2f), 0f)
                }
            }
            c.drawLine(lx, y - font * 0.33f, lx + sw, y - font * 0.33f, p)
            c.drawText(label, lx + sw + 10f, y, lg)
            lx += itemW + font * 0.7f
        }
        return row + 1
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
