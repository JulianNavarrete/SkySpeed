package app.skyspeed

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class SkySpeedApplication : Application() {
    internal val tracking by lazy { SensorTracking(this) }
}

internal class SensorTracking(private val context: Context) : LocationListener, SensorEventListener {
    private val locations = checkNotNull(context.getSystemService(LocationManager::class.java))
    private val sensors = checkNotNull(context.getSystemService(SensorManager::class.java))
    private val barometer = sensors.getDefaultSensor(Sensor.TYPE_PRESSURE)
    private val hasGnss = LocationManager.GPS_PROVIDER in locations.allProviders
    private val handler = Handler(Looper.getMainLooper())
    private val preferences = context.getSharedPreferences("skyspeed", Context.MODE_PRIVATE)
    private val recorder = TripRecorder(restoreTrip())
    private var foreground = false
    private var serviceActive = false
    private var locationSubscribed = false
    private var barometerSubscribed = false
    private var fix: Fix? = null
    private var pressureHpa: Double? = null
    private var error: String? = null
    private var lastSaveAt = 0L

    private val _telemetry = MutableStateFlow(Telemetry(hasBarometer = barometer != null))
    val telemetry: StateFlow<Telemetry> = _telemetry

    private val _units = MutableStateFlow(Metric.entries.associateWith { metric ->
        preferences.getInt("unit_${metric.name}", 0).coerceIn(metric.units.indices)
    })
    val units: StateFlow<Map<Metric, Int>> = _units

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            if (recorder.phase == TripPhase.RUNNING && now - lastSaveAt >= 5_000) saveTrip(now)
            publish(now)
            handler.postDelayed(this, 500)
        }
    }

    fun setForeground(visible: Boolean) {
        foreground = visible
        refreshInputs()
    }

    fun refreshInputs() {
        val interested = foreground || serviceActive
        updateLocationSubscription(interested && hasGnss && hasPreciseLocation())

        if (interested && !barometerSubscribed && barometer != null) {
            barometerSubscribed = sensors.registerListener(this, barometer, SensorManager.SENSOR_DELAY_NORMAL, handler)
        } else if (!interested && barometerSubscribed) {
            sensors.unregisterListener(this)
            barometerSubscribed = false
            pressureHpa = null
        }

        handler.removeCallbacks(tick)
        if (interested) handler.postDelayed(tick, 500)
        publish()
    }

    fun hasPreciseLocation(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun cycleUnit(metric: Metric) {
        val index = (_units.value.getValue(metric) + 1) % metric.units.size
        _units.value = _units.value + (metric to index)
        preferences.edit { putInt("unit_${metric.name}", index) }
    }

    fun prepareStart() {
        error = null
        recorder.prepareStart()
        publish()
    }

    fun beginFromService(): Boolean {
        if (recorder.phase != TripPhase.STARTING) return recorder.phase == TripPhase.RUNNING
        serviceActive = true
        val now = SystemClock.elapsedRealtime()
        recorder.begin(now)
        saveTrip(now)
        refreshInputs()
        return true
    }

    fun pause() {
        val now = SystemClock.elapsedRealtime()
        recorder.pause(now)
        if (recorder.phase == TripPhase.PAUSED) saveTrip(now)
        publish(now)
    }

    fun serviceStopped() {
        if (!serviceActive) return
        serviceActive = false
        if (recorder.phase == TripPhase.RUNNING) pause()
        refreshInputs()
    }

    fun startFailed() {
        if (recorder.phase != TripPhase.STARTING) return
        recorder.pause(SystemClock.elapsedRealtime())
        error = "No se pudo iniciar el recorrido. Revisá la ubicación y volvé a intentar."
        publish()
    }

    fun reset() {
        recorder.reset()
        preferences.edit {
            remove("trip_elapsed")
            remove("trip_distance")
            remove("trip_max_speed")
        }
        error = null
        publish()
    }

    @SuppressLint("MissingPermission")
    private fun updateLocationSubscription(shouldSubscribe: Boolean) {
        if (shouldSubscribe == locationSubscribed) return
        if (shouldSubscribe) {
            locationSubscribed = try {
                locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this, Looper.getMainLooper())
                true
            } catch (_: SecurityException) {
                false
            }
        } else {
            locations.removeUpdates(this)
            locationSubscribed = false
            clearFix()
        }
    }

    override fun onLocationChanged(location: Location) {
        if (!locationSubscribed || location.provider != LocationManager.GPS_PROVIDER || !location.hasAccuracy()) return
        val now = SystemClock.elapsedRealtime()
        val fixTime = location.elapsedRealtimeNanos / 1_000_000
        val accuracy = location.accuracy.toDouble()
        if (accuracy <= 0.0 || !accuracy.isFinite() || now - fixTime !in 0L..FIX_TIMEOUT_MS ||
            fixTime <= (fix?.elapsedMs ?: -1L)
        ) return

        val speed = location.speed.toDouble().takeIf {
            location.hasSpeed() && it.isFinite() && it >= 0 &&
                (!location.hasSpeedAccuracy() || location.speedAccuracyMetersPerSecond <= 8)
        }
        val aboveSeaLevel = Build.VERSION.SDK_INT >= 34 && location.hasMslAltitude()
        val altitude = when {
            aboveSeaLevel -> location.mslAltitudeMeters
            location.hasAltitude() -> location.altitude
            else -> null
        }
        val newFix = Fix(
            elapsedMs = fixTime,
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = accuracy,
            speedMps = speed,
            altitudeMeters = altitude?.takeIf { it.isFinite() },
            altitudeAboveSeaLevel = aboveSeaLevel,
            bearing = location.bearing.takeIf {
                location.hasBearing() && it.isFinite() && (speed ?: 0.0) >= 1.5 &&
                    (!location.hasBearingAccuracy() || location.bearingAccuracyDegrees <= 45)
            },
        )
        fix = newFix
        if (accuracy <= MAX_ACCURACY_METERS) recorder.record(newFix)
        else recorder.breakDistanceSegment()
        publish(now)
    }

    override fun onProviderEnabled(provider: String) = publish()

    override fun onProviderDisabled(provider: String) {
        clearFix()
        publish()
    }

    @Deprecated("Required by LocationListener on older Android versions")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    override fun onSensorChanged(event: SensorEvent) {
        val pressure = event.values[0].toDouble()
        if (!pressure.isFinite() || pressure <= 0) return
        pressureHpa = pressure
        publish()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun clearFix() {
        fix = null
        recorder.breakDistanceSegment()
    }

    private fun publish(nowMs: Long = SystemClock.elapsedRealtime()) {
        if (fix?.let { nowMs - it.elapsedMs > FIX_TIMEOUT_MS } == true) clearFix()
        val reading = fix
        val status = when {
            !hasGnss -> GnssStatus.UNAVAILABLE
            !hasPreciseLocation() -> GnssStatus.PERMISSION_REQUIRED
            !locations.isProviderEnabled(LocationManager.GPS_PROVIDER) -> GnssStatus.DISABLED
            reading == null -> GnssStatus.SEARCHING
            reading.accuracyMeters > MAX_ACCURACY_METERS -> GnssStatus.WEAK
            else -> GnssStatus.FIXED
        }
        _telemetry.value = Telemetry(status, reading, barometer != null, pressureHpa, recorder.phase, recorder.snapshot(nowMs), error)
    }

    private fun restoreTrip(): TripSummary? {
        if (!preferences.contains("trip_elapsed")) return null
        return TripSummary(
            elapsedMs = preferences.getLong("trip_elapsed", 0L),
            distanceMeters = Double.fromBits(preferences.getLong("trip_distance", 0L)),
            maxSpeedMps = preferences.getLong("trip_max_speed", Double.NaN.toBits())
                .let(Double::fromBits).takeIf { it.isFinite() },
        )
    }

    private fun saveTrip(nowMs: Long) {
        lastSaveAt = nowMs
        val trip = recorder.snapshot(nowMs)
        preferences.edit {
            putLong("trip_elapsed", trip.elapsedMs)
            putLong("trip_distance", trip.distanceMeters.toBits())
            putLong("trip_max_speed", (trip.maxSpeedMps ?: Double.NaN).toBits())
        }
    }

    private companion object {
        const val FIX_TIMEOUT_MS = 8_000L
        const val MAX_ACCURACY_METERS = 50.0
    }
}
