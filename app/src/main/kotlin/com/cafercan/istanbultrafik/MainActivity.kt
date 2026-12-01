package com.cafercan.istanbultrafik

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Phone screen: the car's information as cards on one scrolling page, refreshed every minute while visible. */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var image: ImageView
    private lateinit var forecast: ImageView
    private lateinit var stats: ImageView
    private lateinit var dayImage: ImageView
    private lateinit var status: TextView

    private val tick = object : Runnable {
        override fun run() {
            TrafficRepository.refresh(this@MainActivity) { show(it) }
            handler.postDelayed(this, 60_000)
        }
    }

    private fun imageView() = ImageView(this).apply { adjustViewBounds = true }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        image = imageView()
        forecast = imageView()
        stats = imageView()
        dayImage = imageView()
        // Tap a chart for the zoomable full-screen view.
        image.setOnClickListener {
            val now = TrafficRepository.state.current?.at ?: System.currentTimeMillis()
            ChartActivity.open(this, now - 4 * HOUR, now + FORECAST_HOURS * HOUR, "Son saatler + tahmin")
        }
        dayImage.setOnClickListener {
            val d0 = startOfDay(System.currentTimeMillis())
            ChartActivity.open(this, d0, d0 + DAY, "Bugün")
        }
        status = TextView(this).apply {
            setTextColor(Color.GRAY)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(48, 24, 48, 48)
            text = "Yükleniyor…"
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(image)
            addView(forecast)
            addView(stats)
            addView(dayImage)
            addView(status)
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
        if (s.checkedAt == 0L || isDestroyed) return
        val w = resources.displayMetrics.widthPixels.coerceIn(600, 1600)
        image.setImageBitmap(Dashboard.render(s))
        forecast.setImageBitmap(Cards.forecastBitmap(s, w))
        stats.setImageBitmap(Cards.statsBitmap(s, w))
        dayImage.setImageBitmap(Dashboard.renderDay(s))
        val r = s.current
        val weeks = s.insights?.weeks
        status.text = buildString {
            when {
                r == null -> append("Trafik verisi alınamadı. İnternet bağlantısını kontrol edin.")
                s.error != null -> append("Bağlantı yok, son veri ${hhmm(r.at)}")
                else -> append("İstanbul geneli %${r.total} · güncelleme ${hhmm(r.at)}")
            }
            append("\nKaynak: İBB trafik yoğunluk endeksi")
            if (weeks != null) append("\nNormal = son $weeks haftada aynı gün ve saatin ortancası")
        }
    }
}
