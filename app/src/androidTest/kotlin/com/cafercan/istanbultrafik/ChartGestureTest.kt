package com.cafercan.istanbultrafik

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Drives the full-screen chart with real multi-touch gestures and saves a screenshot
 * after each one (in the app's external files dir), for checking by eye.
 */
@RunWith(AndroidJUnit4::class)
class ChartGestureTest {
    @Test
    fun pinchPanAndReset() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(inst)
        val ctx = inst.targetContext
        val out = ctx.getExternalFilesDir(null)!!
        val d0 = startOfDay(System.currentTimeMillis())
        ctx.startActivity(Intent(ctx, ChartActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("start", d0).putExtra("end", d0 + DAY).putExtra("title", "Bugün"))
        val chart = device.wait(Until.findObject(By.desc("Trafik grafiği")), 5000)!!
        Thread.sleep(1500)
        device.takeScreenshot(File(out, "g0-initial.png"))
        chart.pinchOpen(0.8f, 1500)
        Thread.sleep(800)
        device.takeScreenshot(File(out, "g1-pinch-open.png"))
        chart.pinchOpen(0.8f, 1500)
        Thread.sleep(800)
        device.takeScreenshot(File(out, "g2-pinch-open-more.png"))
        chart.swipe(Direction.RIGHT, 0.6f, 1500)
        Thread.sleep(800)
        device.takeScreenshot(File(out, "g3-pan.png"))
        chart.pinchClose(0.8f, 1500)
        Thread.sleep(800)
        device.takeScreenshot(File(out, "g4-pinch-close.png"))
        val b = chart.visibleBounds
        device.click(b.centerX(), b.centerY()); Thread.sleep(60); device.click(b.centerX(), b.centerY())
        Thread.sleep(800)
        device.takeScreenshot(File(out, "g5-double-tap.png"))
    }
}
