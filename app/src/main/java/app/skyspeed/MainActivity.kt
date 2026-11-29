package app.skyspeed

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.edit

class MainActivity : ComponentActivity() {
    private val tracking get() = (application as SkySpeedApplication).tracking
    private val permissionHistory by lazy { getSharedPreferences("permissions", MODE_PRIVATE) }
    private var startAfterPermission = false

    private val requestLocation = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tracking.refreshInputs()
        val shouldStart = startAfterPermission && tracking.hasPreciseLocation()
        startAfterPermission = false
        if (shouldStart) startOrResumeTrip()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startAfterPermission = savedInstanceState?.getBoolean("start_after_permission") ?: false
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            val telemetry by tracking.telemetry.collectAsState()
            val units by tracking.units.collectAsState()
            val history by tracking.history.collectAsState()
            val language by tracking.language.collectAsState()
            val configuration = LocalConfiguration.current
            val translations = remember(language, configuration) { language.resources(this, configuration) }
            val recording = telemetry.phase == TripPhase.RUNNING

            DisposableEffect(recording) {
                if (recording) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }

            CompositionLocalProvider(LocalResources provides translations) {
                SkySpeedDashboard(
                    telemetry = telemetry,
                    units = units,
                    history = history,
                    language = language,
                    onLanguageChange = tracking::setLanguage,
                    onCycleUnit = tracking::cycleUnit,
                    onAviationUnits = tracking::applyAviationUnits,
                    onFixGnss = { resolveGnss(startTrip = false) },
                    onStart = ::startOrResumeTrip,
                    onPause = {
                        tracking.pause()
                        stopService(Intent(this, RecordingService::class.java))
                    },
                    onFinish = {
                        tracking.finish()?.also { stopService(Intent(this, RecordingService::class.java)) }
                    },
                    onReset = {
                        tracking.reset()
                        stopService(Intent(this, RecordingService::class.java))
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        tracking.setForeground(true)
    }

    override fun onResume() {
        super.onResume()
        tracking.refreshInputs()
    }

    override fun onStop() {
        tracking.setForeground(false)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("start_after_permission", startAfterPermission)
        super.onSaveInstanceState(outState)
    }

    private fun startOrResumeTrip() {
        when (tracking.telemetry.value.gnss) {
            GnssStatus.PERMISSION_REQUIRED, GnssStatus.DISABLED -> resolveGnss(startTrip = true)
            GnssStatus.UNAVAILABLE -> Unit
            GnssStatus.SEARCHING, GnssStatus.WEAK, GnssStatus.FIXED -> {
                if (tracking.telemetry.value.phase in setOf(TripPhase.STARTING, TripPhase.RUNNING)) return
                tracking.prepareStart()
                try {
                    startForegroundService(Intent(this, RecordingService::class.java))
                } catch (_: SecurityException) {
                    tracking.startFailed()
                } catch (_: IllegalStateException) {
                    tracking.startFailed()
                }
            }
        }
    }

    private fun resolveGnss(startTrip: Boolean) {
        when (tracking.telemetry.value.gnss) {
            GnssStatus.PERMISSION_REQUIRED -> {
                val fine = Manifest.permission.ACCESS_FINE_LOCATION
                val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
                if (permissionHistory.getBoolean("location_requested", false) &&
                    !shouldShowRequestPermissionRationale(fine)
                ) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                } else {
                    startAfterPermission = startTrip
                    permissionHistory.edit { putBoolean("location_requested", true) }
                    requestLocation.launch(arrayOf(fine, coarse))
                }
            }
            GnssStatus.DISABLED -> startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            else -> Unit
        }
    }
}
