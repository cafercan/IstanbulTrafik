package com.cafercan.istanbultrafik

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** One reading of the İBB traffic index (0–100) for the whole city and each side. */
data class Reading(val total: Int, val anadolu: Int, val avrupa: Int, val at: Long)

data class Point(val t: Long, val v: Int)

data class TrafficState(
    val current: Reading? = null,
    /** City-wide index for the last 24 h, 5-minute steps (İBB only publishes the total). */
    val history: List<Point> = emptyList(),
    /** Our own samples (app open: every minute; background: every 15 min). The only per-side history. */
    val samples: List<Reading> = emptyList(),
    val insights: Insights? = null,
    val error: String? = null,
    val checkedAt: Long = 0,
    /** City-wide index for the last 8 weeks, 15-minute steps (cached, refreshed every 6 h). */
    val long: List<Point> = emptyList(),
    val profile: Profile? = null,
) {
    val anadoluSeries: List<Point> by lazy { samples.map { Point(it.at, it.anadolu) } }
    val avrupaSeries: List<Point> by lazy { samples.map { Point(it.at, it.avrupa) } }

    /** City index over the whole stored range: 8-week history, then the finer 24-hour one, then our samples. */
    val totalSeries: List<Point> by lazy {
        val firstRecent = history.firstOrNull()?.t ?: Long.MAX_VALUE
        (long.filter { it.t < firstRecent } + history + samples.map { Point(it.at, it.total) }).sortedBy { it.t }
    }
}

enum class Level(val label: String, val color: Int, val floor: Int) {
    AKICI("Akıcı", 0xFF43A047.toInt(), 0),
    ORTA("Orta", 0xFFFDD835.toInt(), 30),
    YOGUN("Yoğun", 0xFFFB8C00.toInt(), 50),
    COK_YOGUN("Çok yoğun", 0xFFE53935.toInt(), 70);

    companion object {
        fun of(v: Int) = entries.last { v >= it.floor }
    }
}

const val MINUTE = 60_000L
const val HOUR = 60 * MINUTE
const val DAY = 24 * HOUR
const val TREND_MINUTES = 15

/** Value of the point closest to [t], if one lies within [tolerance]. */
fun nearest(series: List<Point>, t: Long, tolerance: Long): Int? =
    series.filter { abs(it.t - t) <= tolerance }.minByOrNull { abs(it.t - t) }?.v

/** Change of the index over the last [TREND_MINUTES] minutes, or null without a nearby sample. */
fun trend(series: List<Point>, now: Long, value: Int): Int? =
    nearest(series, now - TREND_MINUTES * MINUTE, 8 * MINUTE)?.let { value - it }

fun trendText(d: Int?): String = when {
    d == null -> ""
    d >= 3 -> "↑ artıyor (+$d)"
    d <= -3 -> "↓ azalıyor ($d)"
    else -> "→ sabit"
}

fun signed(d: Int) = if (d > 0) "+$d" else "$d"

object TrafficRepository {
    private const val BASE = "https://api.ibb.gov.tr/tkmservices/api/TrafficData/v1"
    private const val NOW_URL = "$BASE/TrafficIndex_Sc1_Cont"
    private const val HISTORY_URL = "$BASE/TrafficIndexHistory/1/5M"
    private const val PROFILE_DAYS = 56
    private const val LONG_URL = "$BASE/TrafficIndexHistory/$PROFILE_DAYS/15M"
    // Side samples older than the 15-day chart page are dropped (the file stays around 110 KB).
    private const val KEEP_SAMPLES = 15 * DAY
    private const val TAG = "IstanbulTrafik"
    val IST: ZoneId = ZoneId.of("Europe/Istanbul")

    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    var state = TrafficState()
        private set

    // Everything below is touched only on the executor thread.
    private val samples = ArrayList<Reading>()
    private var loaded = false
    private var historyFetchedAt = 0L
    private var longHistory: List<Point> = emptyList()
    private var longFetchedAt = 0L
    private var profile: Profile? = null

    /**
     * Full refresh for a visible screen: current values, chart history, profile, insights.
     * [done] may be called twice on a cold start: first without insights, so the screen
     * does not wait for the 8-week history download.
     */
    fun refresh(context: Context, done: (TrafficState) -> Unit) {
        val app = context.applicationContext
        executor.execute {
            val s = update(app, full = true) { early -> main.post { done(early) } }
            main.post { done(s) }
        }
    }

    /** Background sample only; blocks the calling (worker) thread. */
    fun sampleNow(context: Context) {
        val app = context.applicationContext
        try {
            executor.submit { update(app, full = false) }.get(60, TimeUnit.SECONDS)
        } catch (e: Exception) {
            Log.w(TAG, "background sample failed", e)
        }
    }

    private fun update(app: Context, full: Boolean, early: ((TrafficState) -> Unit)? = null): TrafficState {
        val samplesFile = File(app.filesDir, "samples.csv")
        val longFile = File(app.filesDir, "long.csv")
        val now = System.currentTimeMillis()
        if (!loaded) {
            samples.addAll(loadSamples(samplesFile, now))
            loadLong(longFile)
            loaded = true
        }
        var current = state.current
        var error: String? = null
        try {
            val o = JSONObject(get(NOW_URL))
            val r = Reading(o.getInt("TI"), o.getInt("TI_An"), o.getInt("TI_Av"), now)
            current = r
            if (samples.isEmpty() || now - samples.last().at >= 55_000) {
                samples.add(r)
                appendSample(samplesFile, r)
            }
            // Rewrite the file only when a full extra day has expired: once a day, not every minute.
            if (now - samples.first().at > KEEP_SAMPLES + DAY) {
                samples.removeAll { now - it.at > KEEP_SAMPLES }
                saveSamples(samplesFile)
            }
        } catch (e: Exception) {
            Log.w(TAG, "current fetch failed", e)
            error = "Veri alınamadı"
        }
        if (!full) {
            state = state.copy(current = current, samples = samples.toList())
            return state
        }

        var history = state.history
        if (now - historyFetchedAt > 4 * MINUTE) {
            try {
                history = parseHistory(get(HISTORY_URL)); historyFetchedAt = now
            } catch (e: Exception) {
                Log.w(TAG, "history fetch failed", e)
            }
        }
        if (now - longFetchedAt > 6 * HOUR) {
            if (profile == null && early != null) {
                early(TrafficState(current, history, samples.toList(), null, error, now, longHistory))
            }
            try {
                longHistory = parseHistory(get(LONG_URL)); longFetchedAt = now
                profile = null
                saveLong(longFile)
            } catch (e: Exception) {
                Log.w(TAG, "long history fetch failed", e)
            }
        }
        if (profile == null && longHistory.isNotEmpty()) profile = Profile(longHistory)
        val insights = current?.let { c ->
            profile?.let { analyze(c, it, longHistory, history, samples) }
        }
        val s = TrafficState(current, history, samples.toList(), insights, error, now, longHistory, profile)
        state = s
        return s
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 30_000
        // Without this the İBB server answers in XML.
        c.setRequestProperty("Accept", "application/json")
        try {
            if (c.responseCode != 200) throw RuntimeException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun parseHistory(text: String): List<Point> {
        val a = JSONArray(text)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            val t = LocalDateTime.parse(o.getString("TrafficIndexDate"))
                .atZone(IST).toInstant().toEpochMilli()
            Point(t, o.getInt("TrafficIndex"))
        }.sortedBy { it.t }
    }

    private fun loadSamples(file: File, now: Long): List<Reading> = try {
        file.readLines().mapNotNull { line ->
            val p = line.split(',')
            if (p.size != 4) null
            else Reading(p[1].toInt(), p[2].toInt(), p[3].toInt(), p[0].toLong())
        }.filter { now - it.at <= KEEP_SAMPLES }
    } catch (_: Exception) {
        emptyList()
    }

    private fun appendSample(file: File, r: Reading) {
        try {
            file.appendText("${r.at},${r.total},${r.anadolu},${r.avrupa}\n")
        } catch (e: Exception) {
            Log.w(TAG, "saving sample failed", e)
        }
    }

    private fun saveSamples(file: File) {
        try {
            file.writeText(samples.joinToString("") { "${it.at},${it.total},${it.anadolu},${it.avrupa}\n" })
        } catch (e: Exception) {
            Log.w(TAG, "saving samples failed", e)
        }
    }

    /** First line: fetch time; then "t,v" rows. */
    private fun loadLong(file: File) {
        try {
            val lines = file.readLines()
            longFetchedAt = lines.first().toLong()
            longHistory = lines.drop(1).map { val p = it.split(','); Point(p[0].toLong(), p[1].toInt()) }
        } catch (_: Exception) {
        }
    }

    private fun saveLong(file: File) {
        try {
            file.writeText("$longFetchedAt\n" + longHistory.joinToString("") { "${it.t},${it.v}\n" })
        } catch (e: Exception) {
            Log.w(TAG, "saving long history failed", e)
        }
    }
}
