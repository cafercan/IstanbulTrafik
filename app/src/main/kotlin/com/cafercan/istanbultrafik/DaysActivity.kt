package com.cafercan.istanbultrafik

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

const val DAYS_SHOWN = 15

/** The last [DAYS_SHOWN] days, one 24-hour chart per day, newest first. Tap a day for the zoomable view. */
class DaysActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val days = ArrayList<DayView>()

    private val tick = object : Runnable {
        override fun run() {
            TrafficRepository.refresh(this@DaysActivity) { show(it) }
            handler.postDelayed(this, 60_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(TextView(this).apply {
            text = "Son $DAYS_SHOWN gün"
            textSize = 22f
            setTextColor(Color.WHITE)
            setPadding((16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt(), (4 * dp).toInt())
        })
        column.addView(TextView(this).apply {
            text = "Genel endeks İBB'den gelir ve eksiksizdir. Yaka çizgileri uygulamanın kendi kayıtlarıdır: " +
                "kurulumdan önceki günlerde ve telefon kayıt alamadığında boş kalır. Ayrıntı için bir güne dokunun."
            textSize = 13f
            setTextColor(Color.GRAY)
            setPadding((16 * dp).toInt(), 0, (16 * dp).toInt(), (8 * dp).toInt())
        })
        for (i in 0 until DAYS_SHOWN) {
            val v = DayView(this, i)
            v.setOnClickListener { ChartActivity.open(this, v.day0, v.day0 + DAY, v.title) }
            days.add(v)
            column.addView(v)
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(0xFF121212.toInt())
            fitsSystemWindows = true
            addView(column)
        })
        show(TrafficRepository.state)
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun show(s: TrafficState) {
        if (isDestroyed) return
        for (d in days) {
            d.state = s
            d.invalidate()
        }
    }
}

private val DAY_NAME: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMMM EEEE", Locale.forLanguageTag("tr")).withZone(TrafficRepository.IST)

/** One day's chart, drawn straight onto the view (no bitmap), so fifteen of them stay light. */
class DayView(ctx: Context, private val daysAgo: Int) : View(ctx) {
    var state: TrafficState = TrafficRepository.state
    private val font = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f, resources.displayMetrics)

    init {
        contentDescription = "Gün grafiği"
    }

    val day0: Long
        get() = ZonedDateTime.now(TrafficRepository.IST).toLocalDate().minusDays(daysAgo.toLong())
            .atStartOfDay(TrafficRepository.IST).toInstant().toEpochMilli()

    val title: String
        get() {
            val name = DAY_NAME.format(Instant.ofEpochMilli(day0))
            return when (daysAgo) {
                0 -> "Bugün · $name"
                1 -> "Dün · $name"
                else -> name
            }
        }

    /** Title plus the day's city-wide peak, e.g. "Dün · 14 Aralık Pazartesi · zirve %71 (17:45)". */
    private fun heading(d0: Long): String {
        val peak = state.totalSeries.filter { it.t >= d0 && it.t < d0 + DAY }.maxByOrNull { it.v }
            ?: return title
        return "$title · zirve %${peak.v} (${hhmm(peak.t)})"
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        setMeasuredDimension(w, maxOf((w * 0.5f).toInt(), (font * 14).toInt()))
    }

    override fun onDraw(canvas: Canvas) {
        val d0 = day0
        val box = RectF(0f, 0f, width.toFloat(), height.toFloat())
        // Series keys once, on the first chart; the rest show only the date.
        Dashboard.drawDay(canvas, box, state, d0, font, heading(d0), keys = daysAgo == 0)
    }
}
