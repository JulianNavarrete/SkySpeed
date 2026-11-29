package app.skyspeed

import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val KMH_PER_MPS = 3.6
private const val SPEED_DECIMAL_LIMIT_KMH = 100
private const val METERS_PER_MILE = 1609.344

internal enum class Metric(val units: List<DisplayUnit>, val aviationUnitIndex: Int) {
    SPEED(listOf(DisplayUnit("km/h", KMH_PER_MPS), DisplayUnit("kt", 3600.0 / 1852), DisplayUnit("mph", 3600.0 / METERS_PER_MILE)), aviationUnitIndex = 1),
    DISTANCE(listOf(DisplayUnit("km", 0.001, 2), DisplayUnit("NM", 1.0 / 1852, 2), DisplayUnit("mi", 1.0 / METERS_PER_MILE, 2)), aviationUnitIndex = 1),
    ALTITUDE(listOf(DisplayUnit("m", 1.0), DisplayUnit("ft", 1.0 / 0.3048)), aviationUnitIndex = 1),
    VERTICAL_SPEED(listOf(DisplayUnit("m/min", 60.0), DisplayUnit("ft/min", 60.0 / 0.3048)), aviationUnitIndex = 1),
    PRESSURE(listOf(DisplayUnit("hPa", 1.0, 1), DisplayUnit("inHg", 1.0 / 33.8638867, 2), DisplayUnit("atm", 1.0 / 1013.25, 3)), aviationUnitIndex = 1);

    fun unitAt(index: Int) = units.getOrElse(index) { units[0] }
}

internal data class DisplayUnit(val symbol: String, val factor: Double, val decimals: Int = 0) {
    fun value(raw: Double?, locale: Locale, fractionDigits: Int = decimals): String = raw?.let {
        String.format(locale, "%,.${fractionDigits}f", it * factor)
    } ?: "—"
}

internal fun DisplayUnit.speedValue(metersPerSecond: Double?, locale: Locale): String {
    val kmhTenths = metersPerSecond?.let { (it * KMH_PER_MPS * 10).roundToInt() }
    val fractionDigits = if (kmhTenths != null && kmhTenths < SPEED_DECIMAL_LIMIT_KMH * 10) 1 else 0
    return value(metersPerSecond, locale, fractionDigits)
}

internal fun elapsedLabel(elapsedMs: Long): String {
    val totalSeconds = elapsedMs / 1000
    return String.format(Locale.ROOT, "%02d:%02d:%02d", totalSeconds / 3600, totalSeconds / 60 % 60, totalSeconds % 60)
}

internal fun bearingLabel(bearing: Float, sectors: Array<String>): String {
    val degrees = Math.floorMod(bearing.roundToInt(), 360)
    val sector = sectors[((degrees + 22.5) / 45).toInt() % sectors.size]
    return String.format(Locale.ROOT, "%03d° %s", degrees, sector)
}

internal enum class TripPhase { IDLE, STARTING, RUNNING, PAUSED }

internal enum class GnssStatus { PERMISSION_REQUIRED, UNAVAILABLE, DISABLED, SEARCHING, WEAK, FIXED }

internal data class Fix(
    val elapsedMs: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val speedMps: Double?,
    val altitudeMeters: Double?,
    val altitudeAboveSeaLevel: Boolean,
    val bearing: Float?,
    val altitudeAccuracyMeters: Double? = null,
)

internal data class TripSummary(
    val elapsedMs: Long = 0,
    val distanceMeters: Double = 0.0,
    val maxSpeedMps: Double? = null,
    val maxAltitude: AltitudePeak? = null,
)

internal data class AltitudePeak(val meters: Double, val aboveSeaLevel: Boolean)

internal data class CompletedTrip(val id: String, val finishedAtMs: Long, val summary: TripSummary)

internal data class SensorReading(val available: Boolean = false, val value: Double? = null)

internal data class EnvironmentalReadings(
    val pressureHpa: SensorReading = SensorReading(),
    val temperatureCelsius: SensorReading = SensorReading(),
    val relativeHumidityPercent: SensorReading = SensorReading(),
)

internal data class Telemetry(
    val gnss: GnssStatus = GnssStatus.PERMISSION_REQUIRED,
    val fix: Fix? = null,
    val environment: EnvironmentalReadings = EnvironmentalReadings(),
    val phase: TripPhase = TripPhase.IDLE,
    val trip: TripSummary = TripSummary(),
    val startError: Boolean = false,
    val verticalSpeedMps: Double? = null,
)

internal class TripRecorder(initial: TripSummary?) {
    var phase = if (initial == null) TripPhase.IDLE else TripPhase.PAUSED
        private set

    private var summary = initial ?: TripSummary()
    private var phaseBeforeStart = phase
    private var startedAt: Long? = null
    private var distanceAnchor: Fix? = null
    private var lastFixAt: Long? = null

    fun prepareStart() {
        if (phase == TripPhase.IDLE || phase == TripPhase.PAUSED) {
            phaseBeforeStart = phase
            phase = TripPhase.STARTING
        }
    }

    fun begin(nowMs: Long) {
        if (phase != TripPhase.STARTING) return
        startedAt = nowMs
        phase = TripPhase.RUNNING
    }

    fun snapshot(nowMs: Long): TripSummary {
        val activeMs = startedAt?.let { (nowMs - it).coerceAtLeast(0) } ?: 0
        return summary.copy(elapsedMs = summary.elapsedMs + activeMs)
    }

    fun pause(nowMs: Long) {
        when (phase) {
            TripPhase.STARTING -> phase = phaseBeforeStart
            TripPhase.RUNNING -> {
                summary = snapshot(nowMs)
                startedAt = null
                phase = TripPhase.PAUSED
                breakDistanceSegment()
            }
            TripPhase.IDLE, TripPhase.PAUSED -> Unit
        }
    }

    fun reset() {
        phase = TripPhase.IDLE
        summary = TripSummary()
        startedAt = null
        breakDistanceSegment()
    }

    fun breakDistanceSegment() {
        distanceAnchor = null
        lastFixAt = null
    }

    fun record(fix: Fix) {
        val start = startedAt ?: return
        val previousTime = lastFixAt
        if (fix.elapsedMs < start || previousTime != null && fix.elapsedMs <= previousTime) return

        fix.speedMps?.let { speed ->
            summary = summary.copy(maxSpeedMps = max(summary.maxSpeedMps ?: 0.0, speed))
        }
        fix.altitudeMeters?.let { meters ->
            val previous = summary.maxAltitude
            // Elevations using different reference surfaces cannot be compared.
            val useReading = previous == null ||
                (fix.altitudeAboveSeaLevel && !previous.aboveSeaLevel) ||
                (fix.altitudeAboveSeaLevel == previous.aboveSeaLevel && meters > previous.meters)
            if (useReading) summary = summary.copy(maxAltitude = AltitudePeak(meters, fix.altitudeAboveSeaLevel))
        }

        val anchor = distanceAnchor
        lastFixAt = fix.elapsedMs
        if (anchor == null || previousTime == null || fix.elapsedMs - previousTime > 8_000 ||
            fix.speedMps?.let { it < 0.5 } == true
        ) {
            distanceAnchor = fix
            return
        }

        val distance = distanceBetween(anchor, fix)
        val noiseFloor = max(4.0, max(anchor.accuracyMeters, fix.accuracyMeters) * 0.65)
        if (distance >= noiseFloor) {
            summary = summary.copy(distanceMeters = summary.distanceMeters + distance)
            distanceAnchor = fix
        }
    }
}

private fun distanceBetween(first: Fix, second: Fix): Double {
    val firstLat = Math.toRadians(first.latitude)
    val secondLat = Math.toRadians(second.latitude)
    val dLat = secondLat - firstLat
    val dLon = Math.toRadians(second.longitude - first.longitude)
    val haversine = sin(dLat / 2) * sin(dLat / 2) + cos(firstLat) * cos(secondLat) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * 6_371_008.8 * asin(sqrt(haversine.coerceIn(0.0, 1.0)))
}
