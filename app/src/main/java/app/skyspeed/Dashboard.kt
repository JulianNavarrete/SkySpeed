package app.skyspeed

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private val Background = Color(0xFF080F1A)
private val Panel = Color(0xFF101C2B)
private val Border = Color(0xFF213347)
private val TextPrimary = Color(0xFFF0F6FB)
private val TextSecondary = Color(0xFF9AAFC5)
private val Cyan = Color(0xFF56D9F5)
private val SignalGreen = Color(0xFF62E3AA)
private val SignalAmber = Color(0xFFFFCA80)
private val TileShape = RoundedCornerShape(18.dp)
private val MaxDashboardWidth = 560.dp
private val Celsius = DisplayUnit("°C", 1.0, 1)
private val Percent = DisplayUnit("%", 1.0, 1)

@Composable
internal fun SkySpeedDashboard(
    telemetry: Telemetry,
    units: Map<Metric, Int>,
    history: List<CompletedTrip>,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onCycleUnit: (Metric) -> Unit,
    onAviationUnits: () -> Unit,
    onFixGnss: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onFinish: () -> CompletedTrip?,
    onReset: () -> Unit,
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var selectedTripId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedTrip = history.firstOrNull { it.id == selectedTripId }
    val canEndTrip = telemetry.phase == TripPhase.RUNNING || telemetry.phase == TripPhase.PAUSED
    val fix = telemetry.fix.takeIf { telemetry.gnss == GnssStatus.FIXED }
    val speedUnit = Metric.SPEED.unitAt(units.getValue(Metric.SPEED))
    val altitudeUnit = Metric.ALTITUDE.unitAt(units.getValue(Metric.ALTITUDE))
    val verticalSpeedUnit = Metric.VERTICAL_SPEED.unitAt(units.getValue(Metric.VERTICAL_SPEED))
    val environment = telemetry.environment
    val hasTemperatureOrHumidity = environment.temperatureCelsius.available || environment.relativeHumidityPercent.available
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            onPrimary = Background,
            background = Background,
            surface = Panel,
            onSurface = TextPrimary,
            onSurfaceVariant = TextSecondary,
            outline = Border,
        ),
    ) {
        Scaffold(
            containerColor = Background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                Controls(telemetry, onStart, onPause) { selectedTripId = onFinish()?.id }
            },
        ) { scaffoldPadding ->
            Box(Modifier.fillMaxSize().padding(scaffoldPadding), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = MaxDashboardWidth).fillMaxWidth()
                        .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Header(telemetry, language, onLanguageChange, onFixGnss)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onAviationUnits) { Text(stringResource(R.string.aviation_units)) }
                        if (canEndTrip) {
                            TextButton(onClick = { confirmReset = true }) { Text(stringResource(R.string.reset_trip)) }
                        }
                        TextButton(onClick = { showHistory = true }) { Text(stringResource(R.string.trip_history)) }
                    }
                    SpeedCard(fix?.speedMps, speedUnit) { onCycleUnit(Metric.SPEED) }

                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tile(stringResource(R.string.elapsed_time), Modifier.weight(1f).fillMaxHeight()) {
                            Reading(elapsedLabel(telemetry.trip.elapsedMs))
                        }
                        Tile(stringResource(R.string.maximum_speed), Modifier.weight(1f).fillMaxHeight()) {
                            Reading(speedUnit.speedValue(telemetry.trip.maxSpeedMps, language.locale), speedUnit.symbol)
                        }
                    }
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = stringResource(R.string.gnss_altitude),
                            metric = Metric.ALTITUDE,
                            raw = fix?.altitudeMeters,
                            unit = altitudeUnit,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            notes = listOfNotNull(
                                fix?.takeIf { it.altitudeMeters != null }?.let {
                                    stringResource(if (it.altitudeAboveSeaLevel) R.string.mean_sea_level else R.string.wgs84_ellipsoid)
                                },
                                fix?.altitudeAccuracyMeters?.let {
                                    stringResource(
                                        R.string.vertical_accuracy,
                                        altitudeUnit.value(it, language.locale, fractionDigits = 1),
                                        altitudeUnit.symbol,
                                    )
                                },
                            ),
                            onCycle = { onCycleUnit(Metric.ALTITUDE) },
                        )
                        MetricTile(
                            label = stringResource(R.string.vertical_speed),
                            metric = Metric.VERTICAL_SPEED,
                            raw = telemetry.verticalSpeedMps.takeIf { fix != null },
                            unit = verticalSpeedUnit,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            formatValue = DisplayUnit::verticalSpeedValue,
                            onCycle = { onCycleUnit(Metric.VERTICAL_SPEED) },
                        )
                    }
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = stringResource(R.string.distance_traveled),
                            metric = Metric.DISTANCE,
                            raw = telemetry.trip.distanceMeters,
                            unit = Metric.DISTANCE.unitAt(units.getValue(Metric.DISTANCE)),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onCycle = { onCycleUnit(Metric.DISTANCE) },
                        )
                        Tile(stringResource(R.string.gnss_course), Modifier.weight(1f).fillMaxHeight()) {
                            val bearing = fix?.bearing
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                bearing?.let { Compass(it, Modifier.size(30.dp)) }
                                Reading(bearing?.let { bearingLabel(it, stringArrayResource(R.array.bearing_sectors)) } ?: "—")
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = stringResource(R.string.ambient_pressure),
                            metric = Metric.PRESSURE,
                            raw = environment.pressureHpa.value,
                            unit = Metric.PRESSURE.unitAt(units.getValue(Metric.PRESSURE)),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            notes = if (environment.pressureHpa.available) emptyList() else listOf(stringResource(R.string.barometer_unavailable)),
                            onCycle = { onCycleUnit(Metric.PRESSURE) },
                        )
                        if (hasTemperatureOrHumidity) {
                            EnvironmentTile(
                                label = stringResource(R.string.ambient_temperature),
                                reading = environment.temperatureCelsius,
                                unit = Celsius,
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    if (hasTemperatureOrHumidity) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EnvironmentTile(
                                label = stringResource(R.string.relative_humidity),
                                reading = environment.relativeHumidityPercent,
                                unit = Percent,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.weight(1f))
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.temperature_and_humidity_unavailable),
                            modifier = Modifier.padding(horizontal = 12.dp),
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }

        if (confirmReset) {
            AlertDialog(
                onDismissRequest = { confirmReset = false },
                title = { Text(stringResource(R.string.reset_trip_question)) },
                text = { Text(stringResource(R.string.reset_trip_detail)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmReset = false
                        onReset()
                    }) { Text(stringResource(R.string.reset_trip)) }
                },
                dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }
        if (selectedTrip != null) {
            TripSummaryDialog(selectedTrip, units, onClose = { selectedTripId = null })
        } else if (showHistory) {
            TripHistoryDialog(history, onOpen = { selectedTripId = it.id }, onClose = { showHistory = false })
        }
    }
}

@Composable
private fun Header(telemetry: Telemetry, language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit, onFixGnss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).background(Panel, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
            Compass(0f, Modifier.size(24.dp), showRing = false)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), color = TextPrimary, fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
            val accuracy = telemetry.fix?.accuracyMeters?.roundToInt() ?: 0
            val (signal, tint) = when (telemetry.gnss) {
                GnssStatus.PERMISSION_REQUIRED -> stringResource(R.string.allow_precise_location) to SignalAmber
                GnssStatus.UNAVAILABLE -> stringResource(R.string.gnss_unavailable) to SignalAmber
                GnssStatus.DISABLED -> stringResource(R.string.enable_location) to SignalAmber
                GnssStatus.SEARCHING -> stringResource(R.string.gnss_searching) to TextSecondary
                GnssStatus.WEAK -> stringResource(R.string.gnss_weak, accuracy) to SignalAmber
                GnssStatus.FIXED -> stringResource(R.string.gnss_connected, accuracy) to SignalGreen
            }
            val action = telemetry.gnss in setOf(GnssStatus.PERMISSION_REQUIRED, GnssStatus.DISABLED)
            Row(
                Modifier.clip(RoundedCornerShape(5.dp))
                    .then(if (action) Modifier.clickable(role = Role.Button, onClick = onFixGnss).heightIn(min = 36.dp) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.size(6.dp).background(tint, CircleShape))
                Text(signal, color = if (action) tint else TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        LanguageMenu(language, onLanguageChange)
    }
}

@Composable
private fun LanguageMenu(language: AppLanguage, onLanguageChange: (AppLanguage) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val description = stringResource(R.string.language_selector, language.displayName)
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = description },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("${language.shortName} ▾", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AppLanguage.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.displayName) },
                    onClick = {
                        expanded = false
                        onLanguageChange(option)
                    },
                    modifier = Modifier.semantics { selected = option == language },
                    trailingIcon = { if (option == language) Text("✓", color = Cyan) },
                )
            }
        }
    }
}

@Composable
private fun SpeedCard(raw: Double?, unit: DisplayUnit, onCycle: () -> Unit) {
    val locale = LocalResources.current.configuration.locales[0]
    val changeUnitLabel = stringResource(R.string.change_speed_unit)
    val scaleMax = when (unit.symbol) {
        "kt" -> 500
        "mph" -> 600
        else -> 1000
    }
    val shape = RoundedCornerShape(25.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF102942), Color(0xFF0E1B2D))))
            .border(1.dp, Color(0xFF244761), shape)
            .clickable(role = Role.Button, onClickLabel = changeUnitLabel, onClick = onCycle)
            .padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 17.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(18.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.ground_speed), color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
            }
            SwapIcon(Modifier.size(18.dp))
        }
        Box(Modifier.widthIn(max = 286.dp).fillMaxWidth().heightIn(min = 147.dp), contentAlignment = Alignment.BottomCenter) {
            SpeedGauge(raw?.let { (it * unit.factor / scaleMax).toFloat().coerceIn(0f, 1f) }, Modifier.matchParentSize())
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("0", color = TextSecondary, fontSize = 10.sp, lineHeight = 13.sp)
                Text(scaleMax.toString(), color = TextSecondary, fontSize = 10.sp, lineHeight = 13.sp)
            }
            Column(Modifier.padding(top = 32.dp, bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(unit.speedValue(raw, locale), color = TextPrimary, fontSize = 68.sp, lineHeight = 72.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-3).sp)
                Text(unit.symbol, color = Cyan, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp)
                .background(Color(0xFF0A1727), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Metric.SPEED.units.filter { it != unit }.forEach { alternate ->
                Text("${alternate.speedValue(raw, locale)} ${alternate.symbol}", color = TextSecondary, fontSize = 14.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
private fun SpeedGauge(progress: Float?, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 4.dp.toPx()
        val radius = min(size.width / 2 - 17.dp.toPx(), size.height - 22.dp.toPx()).coerceAtLeast(0f)
        val center = Offset(size.width / 2, size.height - 18.dp.toPx())
        val arcTopLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2, radius * 2)
        val arcStroke = Stroke(stroke, cap = StrokeCap.Round)
        drawArc(Color(0xFF29465F), 180f, 180f, false, arcTopLeft, arcSize, style = arcStroke)
        if (progress != null && progress > 0f) {
            drawArc(Brush.horizontalGradient(listOf(Color(0xFF5F8CFF), Cyan)), 180f, 180f * progress, false, arcTopLeft, arcSize, style = arcStroke)
        }
        for (tick in 1..11) {
            rotate(tick * 15f, pivot = center) {
                val start = center.x - radius + 8.dp.toPx()
                val end = start + (if (tick % 3 == 0) 8.dp else 4.dp).toPx()
                drawLine(Color(0xFF3D5C76), Offset(start, center.y), Offset(end, center.y), 1.dp.toPx())
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    metric: Metric,
    raw: Double?,
    unit: DisplayUnit,
    modifier: Modifier,
    notes: List<String> = emptyList(),
    formatValue: (DisplayUnit, Double?, Locale) -> String = { displayUnit, value, locale -> displayUnit.value(value, locale) },
    onCycle: () -> Unit,
) {
    val locale = LocalResources.current.configuration.locales[0]
    Tile(label, modifier, onCycle) {
        Reading(formatValue(unit, raw, locale), unit.symbol)
        val alternatives = metric.units.filter { it != unit }
        Text(
            alternatives.joinToString("  ·  ") { "${formatValue(it, raw, locale)} ${it.symbol}" },
            color = TextSecondary,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
        for (note in notes) {
            Text(note, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun EnvironmentTile(label: String, reading: SensorReading, unit: DisplayUnit, modifier: Modifier) {
    val locale = LocalResources.current.configuration.locales[0]
    Tile(label, modifier) {
        when {
            reading.value != null -> Reading(unit.value(reading.value, locale), unit.symbol)
            reading.available -> Text(stringResource(R.string.waiting_for_sensor), color = TextSecondary, fontSize = 14.sp)
            else -> Text(stringResource(R.string.sensor_unavailable), color = TextSecondary, fontSize = 14.sp)
        }
    }
}

@Composable
private fun Tile(label: String, modifier: Modifier, onCycle: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val description = if (onCycle != null) stringResource(R.string.change_unit_for, label) else null
    Column(
        modifier.clip(TileShape).background(Panel).border(1.dp, Border, TileShape)
            .then(if (onCycle != null) Modifier.clickable(role = Role.Button, onClickLabel = description, onClick = onCycle) else Modifier)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
            if (onCycle != null) SwapIcon(Modifier.padding(start = 3.dp).size(15.dp))
        }
        content()
    }
}

@Composable
private fun Reading(value: String, unit: String? = null) {
    Text(
        buildAnnotatedString {
            append(value)
            if (unit != null) withStyle(SpanStyle(color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Medium)) {
                append(" $unit")
            }
        },
        color = TextPrimary,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        letterSpacing = (-0.6).sp,
    )
}

@Composable
private fun Controls(telemetry: Telemetry, onStart: () -> Unit, onPause: () -> Unit, onFinish: () -> Unit) {
    val phase = telemetry.phase
    val label = stringResource(when (phase) {
        TripPhase.IDLE -> R.string.start_trip
        TripPhase.STARTING -> R.string.starting_trip
        TripPhase.RUNNING -> R.string.pause_trip
        TripPhase.PAUSED -> R.string.resume_trip
    })
    Box(
        Modifier.fillMaxWidth().background(Background).navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = MaxDashboardWidth).fillMaxWidth().padding(horizontal = 18.dp)) {
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(Border))
            if (telemetry.startError) {
                Text(stringResource(R.string.start_trip_error), Modifier.padding(top = 8.dp), color = SignalAmber, fontSize = 13.sp)
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val shape = RoundedCornerShape(14.dp)
                Button(
                    onClick = if (phase == TripPhase.RUNNING) onPause else onStart,
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    enabled = phase != TripPhase.STARTING && (phase == TripPhase.RUNNING || telemetry.gnss != GnssStatus.UNAVAILABLE),
                    shape = shape,
                ) { Text(label, fontWeight = FontWeight.Bold) }
                if (phase == TripPhase.RUNNING || phase == TripPhase.PAUSED) {
                    OutlinedButton(
                        onClick = onFinish,
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                        shape = shape,
                    ) { Text(stringResource(R.string.finish_trip)) }
                }
            }
        }
    }
}

@Composable
private fun Compass(bearing: Float, modifier: Modifier, showRing: Boolean = true) {
    Canvas(modifier) {
        val radius = size.minDimension / 2
        if (showRing) drawCircle(Border, radius - 1.dp.toPx(), style = Stroke(1.dp.toPx()))
        rotate(bearing) {
            val arrow = Path().apply {
                moveTo(center.x, center.y - radius * 0.72f)
                lineTo(center.x + radius * 0.52f, center.y + radius * 0.55f)
                lineTo(center.x, center.y + radius * 0.32f)
                lineTo(center.x - radius * 0.52f, center.y + radius * 0.55f)
                close()
            }
            drawPath(arrow, Cyan)
        }
    }
}

@Composable
private fun SwapIcon(modifier: Modifier) {
    Canvas(modifier) {
        val start = size.width * 0.16f
        val end = size.width * 0.84f
        val upper = size.height * 0.34f
        val lower = size.height * 0.66f
        val tip = size.width * 0.17f
        val arrows = Path().apply {
            moveTo(start, upper)
            lineTo(end, upper)
            moveTo(end - tip, upper - tip)
            lineTo(end, upper)
            lineTo(end - tip, upper + tip)
            moveTo(end, lower)
            lineTo(start, lower)
            moveTo(start + tip, lower - tip)
            lineTo(start, lower)
            lineTo(start + tip, lower + tip)
        }
        drawPath(arrows, TextSecondary, style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Preview(widthDp = 390, heightDp = 820, showBackground = true, locale = "en")
@Composable
private fun DashboardPreview() {
    SkySpeedDashboard(
        telemetry = Telemetry(
            gnss = GnssStatus.FIXED,
            fix = Fix(0, -33.0, -68.0, 4.0, 230.0, 10_668.0, true, 45f, altitudeAccuracyMeters = 7.0),
            environment = EnvironmentalReadings(
                pressureHpa = SensorReading(available = true, value = 789.8),
                temperatureCelsius = SensorReading(available = true, value = 22.6),
                relativeHumidityPercent = SensorReading(available = true, value = 45.2),
            ),
            phase = TripPhase.RUNNING,
            verticalSpeedMps = 3.0,
            trip = TripSummary(758_000L, 153_100.0, 242.0),
        ),
        units = Metric.entries.associateWith { it.aviationUnitIndex },
        history = emptyList(),
        language = AppLanguage.ENGLISH,
        onLanguageChange = {},
        onAviationUnits = {},
        onCycleUnit = {}, onFixGnss = {}, onStart = {}, onPause = {}, onFinish = { null }, onReset = {},
    )
}
