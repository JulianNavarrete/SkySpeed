package app.skyspeed

import kotlin.math.abs
import java.util.Locale

private const val WINDOW_MS = 10_000L
private const val MIN_SPAN_MS = 4_000L
private const val MIN_SAMPLES = 3

internal class VerticalSpeedEstimator(private val maxGapMs: Long) {
    private val samples = ArrayDeque<Fix>()

    fun clear() = samples.clear()

    fun update(fix: Fix): Double? {
        if (fix.altitudeMeters == null) {
            clear()
            return null
        }
        samples.lastOrNull()?.let { previous ->
            if (fix.elapsedMs <= previous.elapsedMs) return null
            if (fix.elapsedMs - previous.elapsedMs > maxGapMs ||
                fix.altitudeAboveSeaLevel != previous.altitudeAboveSeaLevel
            ) clear()
        }
        samples.addLast(fix)
        while (fix.elapsedMs - samples.first().elapsedMs > WINDOW_MS) {
            samples.removeFirst()
        }
        val start = samples.first()
        if (samples.size < MIN_SAMPLES || fix.elapsedMs - start.elapsedMs < MIN_SPAN_MS) return null

        val meanTime = samples.map { (it.elapsedMs - start.elapsedMs) / 1000.0 }.average()
        val meanAltitude = samples.map { checkNotNull(it.altitudeMeters) }.average()
        var covariance = 0.0
        var timeVariance = 0.0
        for (sample in samples) {
            val timeOffset = (sample.elapsedMs - start.elapsedMs) / 1000.0 - meanTime
            covariance += timeOffset * (checkNotNull(sample.altitudeMeters) - meanAltitude)
            timeVariance += timeOffset * timeOffset
        }
        return (covariance / timeVariance).takeIf { it.isFinite() }
    }
}

internal fun DisplayUnit.verticalSpeedValue(metersPerSecond: Double?, locale: Locale): String {
    val perMinute = metersPerSecond?.times(factor) ?: return "—"
    if (abs(perMinute) < 0.5) return "0"
    return String.format(locale, "%+,.0f", perMinute)
}
