package com.cafercan.istanbultrafik

import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class TrafficCarAppService : CarAppService() {
    // Personal sideloaded app: accept any Android Auto host.
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = NowScreen(carContext)
    }
}

/**
 * A pane that refreshes itself every minute while it is the visible screen.
 * Keeping the title and row count stable makes each update a "refresh", which
 * Android Auto does not count against the template step limit.
 */
abstract class LiveScreen(ctx: CarContext, private val title: String) : Screen(ctx), DefaultLifecycleObserver {
    private val handler = Handler(Looper.getMainLooper())
    protected var state: TrafficState = TrafficRepository.state

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 60_000)
        }
    }

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        handler.post(tick)
    }

    override fun onStop(owner: LifecycleOwner) {
        handler.removeCallbacks(tick)
    }

    protected fun refresh() {
        TrafficRepository.refresh(carContext) { s ->
            state = s
            invalidate()
        }
    }

    protected fun icon(bmp: Bitmap) = CarIcon.Builder(IconCompat.createWithBitmap(bmp)).build()

    protected fun row(title: String, text: String, dotValue: Int? = null): Row {
        val b = Row.Builder().setTitle(title)
        if (text.isNotEmpty()) b.addText(text)
        if (dotValue != null) b.setImage(icon(Dashboard.dot(dotValue)), Row.IMAGE_TYPE_SMALL)
        return b.build()
    }

    protected fun image(pane: Pane.Builder, bmp: () -> Bitmap) {
        if (carContext.carAppApiLevel >= 4) pane.setImage(icon(bmp()))
    }

    /** Fill [pane] with rows, or return false to show the loading spinner. */
    abstract fun fill(pane: Pane.Builder): Boolean

    open fun actions(pane: Pane.Builder) {}

    override fun onGetTemplate(): Template {
        val pane = Pane.Builder()
        if (state.checkedAt == 0L) {
            pane.setLoading(true)
        } else if (state.current == null) {
            pane.addRow(row("Trafik verisi alınamadı",
                "İnternet bağlantısını kontrol edin; her dakika yeniden denenir"))
        } else if (!fill(pane)) {
            pane.setLoading(true)
        } else {
            actions(pane)
        }
        val refresh = Action.Builder().setTitle("Yenile").setOnClickListener { refresh() }.build()
        @Suppress("DEPRECATION")
        return PaneTemplate.Builder(pane.build())
            .setTitle(title)
            .setHeaderAction(if (screenManager.stackSize > 1) Action.BACK else Action.APP_ICON)
            .setActionStrip(ActionStrip.Builder().addAction(refresh).build())
            .build()
    }
}

/** Main screen: both sides now, with the near-term chart. */
class NowScreen(ctx: CarContext) : LiveScreen(ctx, "İstanbul Trafik") {

    private fun sideRow(name: String, v: Int, d: Int?, extra: String? = null): Row {
        val sub = listOfNotNull(Level.of(v).label, trendText(d).ifEmpty { null }, extra).joinToString(" · ")
        return row("$name: %$v", sub, v)
    }

    override fun fill(pane: Pane.Builder): Boolean {
        val s = state
        val r = s.current ?: return false
        val ins = s.insights
        pane.addRow(sideRow("Anadolu Yakası", r.anadolu, trend(s.anadoluSeries(), r.at, r.anadolu)))
        pane.addRow(sideRow("Avrupa Yakası", r.avrupa, trend(s.avrupaSeries(), r.at, r.avrupa)))
        val vsNormal = ins?.normalNow?.let { "normalden ${signed(r.total - it)}" }
        pane.addRow(sideRow("İstanbul geneli", r.total, trend(s.totalSeries(), r.at, r.total), vsNormal))
        val time = if (s.error != null) "Bağlantı yok, son veri ${hhmm(r.at)}" else "Güncelleme ${hhmm(r.at)}"
        if (ins != null) pane.addRow(row(ins.advice.title, "${ins.advice.text} · $time"))
        else pane.addRow(row(time, "Kaynak: İBB trafik yoğunluk endeksi"))
        image(pane) { Dashboard.renderCarChart(s) }
        return true
    }

    override fun actions(pane: Pane.Builder) {
        pane.addAction(Action.Builder().setTitle("Tahmin")
            .setOnClickListener { screenManager.push(ForecastScreen(carContext)) }.build())
        pane.addAction(Action.Builder().setTitle("İstatistik")
            .setOnClickListener { screenManager.push(StatsScreen(carContext)) }.build())
    }
}

/** 30 min, 1 h, 2 h ahead and the departure advice. */
class ForecastScreen(ctx: CarContext) : LiveScreen(ctx, "Tahmin") {
    override fun fill(pane: Pane.Builder): Boolean {
        val s = state
        val r = s.current ?: return false
        val ins = s.insights ?: return false
        for ((label, minutes) in listOf("30 dk" to 30, "1 saat" to 60, "2 saat" to 120)) {
            val f = ins.forecastAt(r.at + minutes * MINUTE)
            if (f == null) pane.addRow(row(label, "Tahmin yok"))
            else pane.addRow(row("${hhmm(f.t)} ($label): genel %${f.total}",
                "Anadolu %${f.anadolu} · Avrupa %${f.avrupa}", f.total))
        }
        pane.addRow(row(ins.advice.title, ins.advice.text))
        image(pane) { Dashboard.renderCarChart(s) }
        return true
    }
}

/** Today against the typical day, yesterday and last week. */
class StatsScreen(ctx: CarContext) : LiveScreen(ctx, "İstatistik") {
    override fun fill(pane: Pane.Builder): Boolean {
        val s = state
        val r = s.current ?: return false
        val ins = s.insights ?: return false
        val n = ins.normalNow
        pane.addRow(if (n == null) row("Normal değer yok", "")
        else row("Normalde bu saatte %$n", compare(r.total, n, "Bugün") +
            " · son ${ins.weeks} haftanın ortancası", n))
        pane.addRow(ins.yesterday?.let { row("Dün bu saatte %$it", compare(r.total, it, "Bugün"), it) }
            ?: row("Dün bu saatte", "Veri yok"))
        pane.addRow(ins.lastWeek?.let { row("Geçen hafta bu saatte %$it", compare(r.total, it, "Bugün"), it) }
            ?: row("Geçen hafta bu saatte", "Veri yok"))
        pane.addRow(ins.peakToday?.let { row("Bugünün zirvesi %${it.v}", "Saat ${hhmm(it.t)} · ${Level.of(it.v).label}", it.v) }
            ?: row("Bugünün zirvesi", "Veri yok"))
        image(pane) { Dashboard.renderCarDay(s) }
        return true
    }
}

fun compare(now: Int, ref: Int, subject: String): String {
    val d = now - ref
    return when {
        d >= 3 -> "$subject ${d} puan daha yoğun"
        d <= -3 -> "$subject ${-d} puan daha sakin"
        else -> "$subject aynı seviyede"
    }
}
