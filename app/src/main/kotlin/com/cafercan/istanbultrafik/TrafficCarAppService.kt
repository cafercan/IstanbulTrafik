package com.cafercan.istanbultrafik

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.util.Log
import android.view.Surface
import androidx.car.app.AppManager
import android.os.Handler
import android.os.Looper
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class TrafficCarAppService : CarAppService() {
    // Personal sideloaded app: accept any Android Auto host.
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen {
            val renderer = SurfaceRenderer()
            if (renderer.supported(carContext)) {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(renderer)
            }
            Log.i("IstanbulTrafik", "car API level ${carContext.carAppApiLevel}")
            return NowScreen(carContext, renderer)
        }
    }
}

/**
 * Draws the big readout and chart on the car's map surface. Weather-category apps get
 * this surface from car API level 7 (MapWithContentTemplate); the pane image the other
 * templates offer is only about 200 px.
 */
class SurfaceRenderer : SurfaceCallback {
    private var surface: Surface? = null
    private var width = 0
    private var height = 0
    private var visible: Rect? = null
    private var state = TrafficRepository.state
    private var mode = Dashboard.SurfaceMode.NOW

    fun supported(ctx: CarContext) = ctx.carAppApiLevel >= 7

    fun show(s: TrafficState, m: Dashboard.SurfaceMode) {
        state = s
        mode = m
        render()
    }

    override fun onSurfaceAvailable(container: SurfaceContainer) {
        surface = container.surface
        width = container.width
        height = container.height
        render()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        visible = visibleArea
        render()
    }

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        surface = null
    }

    private fun render() {
        val sf = surface ?: return
        if (!sf.isValid) return
        val v = visible
        val area = if (v != null && !v.isEmpty) RectF(v) else RectF(0f, 0f, width.toFloat(), height.toFloat())
        val c = try {
            sf.lockCanvas(null)
        } catch (e: Exception) {
            Log.w("IstanbulTrafik", "lockCanvas failed", e); return
        }
        try {
            Dashboard.drawSurface(c, area, state, mode)
        } finally {
            sf.unlockCanvasAndPost(c)
        }
    }
}

/**
 * A pane that refreshes itself every minute while it is the visible screen.
 * Keeping the title and row count stable makes each update a "refresh", which
 * Android Auto does not count against the template step limit.
 */
abstract class LiveScreen(
    ctx: CarContext,
    private val title: String,
    protected val renderer: SurfaceRenderer,
    private val mode: Dashboard.SurfaceMode,
) : Screen(ctx), DefaultLifecycleObserver {
    /** Big chart on the map surface instead of the small pane image. */
    protected val onSurface = renderer.supported(ctx)

    private val handler = Handler(Looper.getMainLooper())
    protected var state: TrafficState = TrafficRepository.state

    // Aligned to the start of each minute so the clock on the surface never lags.
    private val tick = object : Runnable {
        override fun run() {
            if (onSurface) renderer.show(state, mode) // clock first; the fetch may be slow
            refresh()
            handler.postDelayed(this, 60_000 - System.currentTimeMillis() % 60_000 + 300)
        }
    }

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        if (onSurface) renderer.show(state, mode)
        handler.post(tick)
    }

    override fun onStop(owner: LifecycleOwner) {
        handler.removeCallbacks(tick)
    }

    protected fun refresh() {
        TrafficRepository.refresh(carContext) { s ->
            state = s
            if (onSurface && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
                renderer.show(s, mode)
            }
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
        if (!onSurface && carContext.carAppApiLevel >= 4) pane.setImage(icon(bmp()))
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
        val strip = ActionStrip.Builder().addAction(refresh).build()
        @Suppress("DEPRECATION")
        val paneTemplate = PaneTemplate.Builder(pane.build())
            .setTitle(title)
            .setHeaderAction(if (screenManager.stackSize > 1) Action.BACK else Action.APP_ICON)
        if (!onSurface) return paneTemplate.setActionStrip(strip).build()
        // No action strip on the surface: it would cover the clock, and data refreshes every minute.
        return MapWithContentTemplate.Builder()
            .setContentTemplate(paneTemplate.build())
            .build()
    }
}

/** Main screen: both sides now, with the near-term chart. */
class NowScreen(ctx: CarContext, r: SurfaceRenderer) : LiveScreen(ctx, "İstanbul Trafik", r, Dashboard.SurfaceMode.NOW) {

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
            .setOnClickListener { screenManager.push(ForecastScreen(carContext, renderer)) }.build())
        pane.addAction(Action.Builder().setTitle("İstatistik")
            .setOnClickListener { screenManager.push(StatsScreen(carContext, renderer)) }.build())
    }
}

/** 30 min, 1 h, 2 h ahead and the departure advice. */
class ForecastScreen(ctx: CarContext, r: SurfaceRenderer) : LiveScreen(ctx, "Tahmin", r, Dashboard.SurfaceMode.FORECAST) {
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
class StatsScreen(ctx: CarContext, r: SurfaceRenderer) : LiveScreen(ctx, "İstatistik", r, Dashboard.SurfaceMode.STATS) {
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
