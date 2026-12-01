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

/** Phone screen: the car's information on one scrolling page, refreshed every minute while visible. */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var image: ImageView
    private lateinit var dayImage: ImageView
    private lateinit var forecast: TextView
    private lateinit var stats: TextView
    private lateinit var status: TextView

    private val tick = object : Runnable {
        override fun run() {
            TrafficRepository.refresh(this@MainActivity) { show(it) }
            handler.postDelayed(this, 60_000)
        }
    }

    private fun label(size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        setTextColor(color)
        textSize = size
        setPadding(48, 24, 48, 24)
        setLineSpacing(0f, 1.25f)
    }

    private fun heading(text: String) = label(20f, 0xFF90CAF9.toInt()).apply {
        this.text = text
        setPadding(48, 40, 48, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        image = ImageView(this).apply { adjustViewBounds = true }
        dayImage = ImageView(this).apply { adjustViewBounds = true }
        forecast = label(17f)
        stats = label(17f)
        status = label(14f, Color.LTGRAY).apply { gravity = Gravity.CENTER; text = "Yükleniyor…" }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(image)
            addView(heading("Tahmin"))
            addView(forecast)
            addView(heading("İstatistik"))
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
        if (s.checkedAt == 0L) return
        image.setImageBitmap(Dashboard.render(s))
        dayImage.setImageBitmap(Dashboard.renderDay(s))
        val r = s.current
        val ins = s.insights
        if (r != null && ins != null) {
            forecast.text = buildString {
                for ((label, minutes) in listOf("30 dk sonra" to 30, "1 saat sonra" to 60, "2 saat sonra" to 120)) {
                    val f = ins.forecastAt(r.at + minutes * MINUTE) ?: continue
                    append("$label (${hhmm(f.t)}): genel %${f.total} · Anadolu %${f.anadolu} · Avrupa %${f.avrupa}\n")
                }
                append("\n${ins.advice.title}\n${ins.advice.text}")
            }
            stats.text = buildString {
                ins.normalNow?.let { append("Normalde bu saatte %$it: ${compare(r.total, it, "bugün")}\n") }
                ins.yesterday?.let { append("Dün bu saatte %$it: ${compare(r.total, it, "bugün")}\n") }
                ins.lastWeek?.let { append("Geçen hafta bu saatte %$it: ${compare(r.total, it, "bugün")}\n") }
                ins.peakToday?.let { append("Bugünün zirvesi %${it.v}, saat ${hhmm(it.t)}\n") }
                append("Normal = son ${ins.weeks} haftada aynı gün ve saatin ortancası")
            }
        } else {
            forecast.text = "Geçmiş veri yükleniyor…"
            stats.text = ""
        }
        status.text = when {
            r == null -> "Trafik verisi alınamadı. İnternet bağlantısını kontrol edin."
            s.error != null -> "Bağlantı yok, son veri ${hhmm(r.at)}"
            else -> "İstanbul geneli %${r.total} · güncelleme ${hhmm(r.at)}\nKaynak: İBB trafik yoğunluk endeksi"
        }
    }
}
