package com.cafercan.istanbultrafik

import android.content.Intent
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class TrafficCarAppService : CarAppService() {
    // Personal sideloaded app: accept any Android Auto host.
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen {
            val renderer = SurfaceRenderer()
            carContext.getCarService(AppManager::class.java).setSurfaceCallback(renderer)
            return DashboardScreen(carContext, renderer)
        }
    }
}

/**
 * Draws the whole car screen on the map surface. The app is in the navigation category
 * only to get this surface without a text panel next to it: NavigationTemplate leaves
 * the full area to the app apart from a small button strip. It never starts guidance.
 */
class SurfaceRenderer : SurfaceCallback {
    private var surface: Surface? = null
    private var width = 0
    private var height = 0
    private var visible: Rect? = null
    private var stable: Rect? = null
    private var state = TrafficRepository.state
    private var mode = Dashboard.SurfaceMode.NOW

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

    // The area never covered by the button strip, whether it is showing or not. Laying
    // out in it keeps the dashboard from jumping when the strip hides and reappears.
    override fun onStableAreaChanged(stableArea: Rect) {
        stable = stableArea
        render()
    }

    override fun onSurfaceDestroyed(container: SurfaceContainer) {
        surface = null
    }

    private fun render() {
        val sf = surface ?: return
        if (!sf.isValid) return
        val v = stable?.takeIf { !it.isEmpty } ?: visible?.takeIf { !it.isEmpty }
        val area = if (v != null) RectF(v) else RectF(0f, 0f, width.toFloat(), height.toFloat())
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
 * The one car screen. The button strip switches between now, forecast and statistics
 * on the surface; data and clock refresh at the start of every minute.
 */
class DashboardScreen(ctx: CarContext, private val renderer: SurfaceRenderer) : Screen(ctx), DefaultLifecycleObserver {
    private val handler = Handler(Looper.getMainLooper())
    private var state: TrafficState = TrafficRepository.state
    private var mode = Dashboard.SurfaceMode.NOW

    private val tick = object : Runnable {
        override fun run() {
            renderer.show(state, mode) // clock first; the fetch may be slow
            refresh()
            handler.postDelayed(this, 60_000 - System.currentTimeMillis() % 60_000 + 300)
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

    private fun refresh() {
        TrafficRepository.refresh(carContext) { s ->
            state = s
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) renderer.show(s, mode)
        }
    }

    private fun select(m: Dashboard.SurfaceMode) {
        mode = m
        renderer.show(state, mode)
        invalidate()
    }

    override fun onGetTemplate(): Template {
        val strip = ActionStrip.Builder()
        for ((title, m) in listOf("Şimdi" to Dashboard.SurfaceMode.NOW,
            "Tahmin" to Dashboard.SurfaceMode.FORECAST, "İstatistik" to Dashboard.SurfaceMode.STATS)) {
            // The selected view's button is left out, so the strip shows where you can go.
            if (m != mode) strip.addAction(Action.Builder().setTitle(title).setOnClickListener { select(m) }.build())
        }
        return NavigationTemplate.Builder().setActionStrip(strip.build()).build()
    }
}
