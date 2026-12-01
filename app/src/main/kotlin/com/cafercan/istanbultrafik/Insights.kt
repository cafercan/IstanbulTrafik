package com.cafercan.istanbultrafik

import java.time.Instant
import java.time.ZonedDateTime
import kotlin.math.exp
import kotlin.math.roundToInt

private const val SLOT = 15 * MINUTE

/** How long today's deviation from normal is expected to persist (e-folding time). */
private const val DEVIATION_MINUTES = 90.0

const val FORECAST_HOURS = 3

/**
 * Typical city index per weekday and 15-minute slot: the median of the last weeks.
 * The median keeps a holiday or a one-off jam from bending the profile.
 */
class Profile(history: List<Point>) {
    private val table = HashMap<Int, Int>()
    val weeks: Int

    init {
        val buckets = HashMap<Int, MutableList<Int>>()
        for (p in history) buckets.getOrPut(key(p.t)) { ArrayList() }.add(p.v)
        for ((k, vs) in buckets) table[k] = vs.sorted()[vs.size / 2]
        weeks = if (history.isEmpty()) 0
        else ((history.last().t - history.first().t).toDouble() / (7 * DAY)).roundToInt()
    }

    private fun key(t: Long): Int {
        val z = ZonedDateTime.ofInstant(Instant.ofEpochMilli(t), TrafficRepository.IST)
        val slot = (z.hour * 60 + z.minute) / 15
        return z.dayOfWeek.value * 96 + slot
    }

    /** Typical value at [t], interpolated between the surrounding slots. */
    fun normal(t: Long): Int? {
        val t0 = t - Math.floorMod(t, SLOT)
        val a = table[key(t0)] ?: return null
        val b = table[key(t0 + SLOT)] ?: return a
        val f = (t - t0).toDouble() / SLOT
        return (a + (b - a) * f).roundToInt()
    }
}

data class Forecast(val t: Long, val total: Int, val anadolu: Int, val avrupa: Int)

/** [level] is the level the advice is about (for its colour on screen). */
data class Advice(val title: String, val text: String, val level: Level? = null)

data class Insights(
    /** Typical city index for this weekday and time. */
    val normalNow: Int?,
    val yesterday: Int?,
    val lastWeek: Int?,
    val peakToday: Point?,
    /** Every 15 minutes for the next [FORECAST_HOURS] hours. */
    val forecasts: List<Forecast>,
    /** Typical city index every 15 minutes, covering today and ±12 h around now. */
    val normalSeries: List<Point>,
    val advice: Advice,
    val weeks: Int,
) {
    fun forecastAt(t: Long): Forecast? = forecasts.minByOrNull { kotlin.math.abs(it.t - t) }
}

fun startOfDay(t: Long): Long =
    ZonedDateTime.ofInstant(Instant.ofEpochMilli(t), TrafficRepository.IST)
        .toLocalDate().atStartOfDay(TrafficRepository.IST).toInstant().toEpochMilli()

/**
 * Forecast = the typical curve for the coming hours, shifted by how far today is off
 * from typical right now; that shift fades out over a couple of hours. Each side keeps
 * its current share of the city index (İBB publishes no per-side history).
 */
fun analyze(
    now: Reading, profile: Profile, long: List<Point>, recent: List<Point>, samples: List<Reading>,
): Insights {
    val normalNow = profile.normal(now.at)
    val diff = normalNow?.let { now.total - it } ?: 0
    val shareA = (now.anadolu.toDouble() / now.total.coerceAtLeast(1)).coerceIn(0.5, 1.5)
    val shareV = (now.avrupa.toDouble() / now.total.coerceAtLeast(1)).coerceIn(0.5, 1.5)
    // Quarter-hour times (21:00, 21:15, …) read better than now + 15 min.
    val first = (now.at / SLOT + 1) * SLOT
    val forecasts = (0 until FORECAST_HOURS * 4).mapNotNull { k ->
        val t = first + k * SLOT
        val n = profile.normal(t) ?: return@mapNotNull null
        val ahead = (t - now.at).toDouble() / MINUTE
        val total = (n + diff * exp(-ahead / DEVIATION_MINUTES)).roundToInt().coerceIn(0, 100)
        Forecast(t, total,
            (total * shareA).roundToInt().coerceIn(0, 100),
            (total * shareV).roundToInt().coerceIn(0, 100))
    }

    val all = (long + recent).sortedBy { it.t }
    val day0 = startOfDay(now.at)
    val today = (recent + samples.map { Point(it.at, it.total) }).filter { it.t >= day0 }
    val from = minOf(day0, now.at - 12 * HOUR) / SLOT * SLOT
    val to = maxOf(day0 + DAY, now.at + 12 * HOUR)
    val normalSeries = generateSequence(from) { it + SLOT }.takeWhile { it <= to }
        .mapNotNull { t -> profile.normal(t)?.let { Point(t, it) } }.toList()
    return Insights(
        normalNow = normalNow,
        yesterday = nearest(all, now.at - DAY, 10 * MINUTE),
        lastWeek = nearest(all, now.at - 7 * DAY, 10 * MINUTE),
        peakToday = today.maxByOrNull { it.v },
        forecasts = forecasts,
        normalSeries = normalSeries,
        advice = advise(now, forecasts),
        weeks = profile.weeks,
    )
}

private fun advise(now: Reading, f: List<Forecast>): Advice {
    if (f.isEmpty()) return Advice("Tahmin yok", "Geçmiş veri yetersiz")
    val level = Level.of(now.total)
    val low = f.minBy { it.total }
    val lowText = "En düşük ${hhmm(low.t)} civarı (%${low.total}, ${Level.of(low.total).label})"
    if (level >= Level.YOGUN) {
        val better = f.firstOrNull { Level.of(it.total) < level }
        return if (better != null) Advice(
            "${hhmm(better.t)} sonrası ${Level.of(better.total).label}",
            "Beklenen %${better.total} · $lowText",
            Level.of(better.total),
        ) else Advice("$FORECAST_HOURS saat içinde rahatlama beklenmiyor", lowText, level)
    }
    val worse = f.firstOrNull { Level.of(it.total) > level }
    return if (worse != null) Advice(
        "${hhmm(worse.t)} sonrası ${Level.of(worse.total).label}",
        "Çıkacaksan şimdi çık · beklenen %${worse.total}",
        Level.of(worse.total),
    ) else Advice("$FORECAST_HOURS saat boyunca artış beklenmiyor", lowText, level)
}
