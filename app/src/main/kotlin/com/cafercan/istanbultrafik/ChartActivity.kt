package com.cafercan.istanbultrafik

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View

/** Full-screen chart: pinch to zoom the time axis, drag to pan, double-tap to reset. */
class ChartActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var view: ChartView

    private val tick = object : Runnable {
        override fun run() {
            TrafficRepository.refresh(this@ChartActivity) { view.state = it; view.invalidate() }
            handler.postDelayed(this, 60_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val start = intent.getLongExtra(EXTRA_START, 0)
        val end = intent.getLongExtra(EXTRA_END, 0)
        view = ChartView(this, TrafficRepository.state, start, end, intent.getStringExtra(EXTRA_TITLE) ?: "")
        view.contentDescription = "Trafik grafiği"
        val dp = resources.displayMetrics.density
        // Close button: a round "✕" in the top-right corner (the back gesture works too).
        val close = android.widget.TextView(this).apply {
            text = "✕"
            textSize = 22f
            setTextColor(android.graphics.Color.WHITE)
            gravity = android.view.Gravity.CENTER
            contentDescription = "Kapat"
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(0xCC333333.toInt())
            }
            setOnClickListener { finish() }
        }
        val root = android.widget.FrameLayout(this).apply {
            fitsSystemWindows = true
            setBackgroundColor(0xFF121212.toInt())
            addView(view)
            addView(close, android.widget.FrameLayout.LayoutParams((48 * dp).toInt(), (48 * dp).toInt(),
                android.view.Gravity.TOP or android.view.Gravity.END).apply {
                setMargins(0, (8 * dp).toInt(), (12 * dp).toInt(), 0)
            })
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    companion object {
        private const val EXTRA_START = "start"
        private const val EXTRA_END = "end"
        private const val EXTRA_TITLE = "title"

        fun open(ctx: Context, start: Long, end: Long, title: String) {
            ctx.startActivity(Intent(ctx, ChartActivity::class.java)
                .putExtra(EXTRA_START, start).putExtra(EXTRA_END, end).putExtra(EXTRA_TITLE, title))
        }
    }
}

/**
 * Redraws the chart for the visible time window on every gesture, so lines and labels
 * stay sharp at any zoom. The window can move across yesterday, today and the forecast.
 */
class ChartView(
    ctx: Context, var state: TrafficState,
    private val initialStart: Long, private val initialEnd: Long, private val title: String,
) : View(ctx) {
    private var vs = initialStart
    private var ve = initialEnd
    private val font = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13f, resources.displayMetrics)

    private fun bounds(): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val d0 = startOfDay(now)
        return minOf(d0 - DAY, initialStart) to maxOf(d0 + DAY, now + FORECAST_HOURS * HOUR, initialEnd)
    }

    private fun clamp() {
        val (lo, hi) = bounds()
        val span = (ve - vs).coerceIn(HOUR, hi - lo)
        if (vs < lo) vs = lo
        if (vs + span > hi) vs = hi - span
        ve = vs + span
    }

    /** Time under screen position [px] (approximate: ignores the axis padding). */
    private fun timeAt(px: Float) = vs + ((px / width.coerceAtLeast(1)) * (ve - vs)).toLong()

    private val scale = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val focus = timeAt(d.focusX)
            val f = d.scaleFactor.toDouble()
            vs = focus - ((focus - vs) / f).toLong()
            ve = focus + ((ve - focus) / f).toLong()
            clamp()
            invalidate()
            return true
        }
    })

    private val gestures = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            val shift = (dx / width.coerceAtLeast(1) * (ve - vs)).toLong()
            vs += shift
            ve += shift
            clamp()
            invalidate()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            vs = initialStart
            ve = initialEnd
            invalidate()
            return true
        }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scale.onTouchEvent(e)
        if (!scale.isInProgress) gestures.onTouchEvent(e)
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val box = RectF(paddingLeft.toFloat(), paddingTop.toFloat(),
            (width - paddingRight).toFloat(), (height - paddingBottom).toFloat())
        Dashboard.drawChart(canvas, box, state, vs, ve, font, title)
        val hint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = font * 0.85f
            color = 0xFF9E9E9E.toInt()
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText("İki parmakla yakınlaştır · kaydır · çift dokun: sıfırla",
            box.centerX(), box.bottom - font * 0.3f, hint)
    }
}
