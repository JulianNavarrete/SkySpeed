package app.skyspeed

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@Composable
internal fun SkySpeedDashboard(
    telemetry: Telemetry,
    units: Map<Metric, Int>,
    onCycleUnit: (Metric) -> Unit,
    onFixGnss: () -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val fix = telemetry.fix.takeIf { telemetry.gnss == GnssStatus.FIXED }
    val speedUnit = Metric.SPEED.unitAt(units.getValue(Metric.SPEED))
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
                Controls(telemetry, onStart, onPause) { confirmReset = true }
            },
        ) { scaffoldPadding ->
            Box(Modifier.fillMaxSize().padding(scaffoldPadding), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = MaxDashboardWidth).fillMaxWidth()
                        .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Header(telemetry, onFixGnss)
                    SpeedCard(fix?.speedMps, speedUnit) { onCycleUnit(Metric.SPEED) }

                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tile("Tiempo transcurrido", Modifier.weight(1f).fillMaxHeight()) {
                            Reading(elapsedLabel(telemetry.trip.elapsedMs))
                        }
                        Tile("Velocidad máxima", Modifier.weight(1f).fillMaxHeight()) {
                            Reading(speedUnit.speedValue(telemetry.trip.maxSpeedMps), speedUnit.symbol)
                        }
                    }
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            metric = Metric.DISTANCE,
                            raw = telemetry.trip.distanceMeters,
                            unit = Metric.DISTANCE.unitAt(units.getValue(Metric.DISTANCE)),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onCycle = { onCycleUnit(Metric.DISTANCE) },
                        )
                        MetricTile(
                            metric = Metric.ALTITUDE,
                            raw = fix?.altitudeMeters,
                            unit = Metric.ALTITUDE.unitAt(units.getValue(Metric.ALTITUDE)),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            note = fix?.takeIf { it.altitudeMeters != null }?.let {
                                if (it.altitudeAboveSeaLevel) "Nivel del mar" else "Elipsoide WGS84"
                            },
                            onCycle = { onCycleUnit(Metric.ALTITUDE) },
                        )
                    }
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            metric = Metric.PRESSURE,
                            raw = telemetry.pressureHpa,
                            unit = Metric.PRESSURE.unitAt(units.getValue(Metric.PRESSURE)),
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            note = if (telemetry.hasBarometer) null else "Barómetro no disponible",
                            onCycle = { onCycleUnit(Metric.PRESSURE) },
                        )
                        Tile("Rumbo GNSS", Modifier.weight(1f).fillMaxHeight()) {
                            val bearing = fix?.bearing
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                bearing?.let { Compass(it, Modifier.size(30.dp)) }
                                Reading(bearing?.let(::bearingLabel) ?: "—")
                            }
                        }
                    }
                }
            }
        }

        if (confirmReset) {
            AlertDialog(
                onDismissRequest = { confirmReset = false },
                title = { Text("¿Reiniciar el recorrido?") },
                text = { Text("Se borrarán el tiempo, la distancia y la velocidad máxima del recorrido actual.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmReset = false
                        onReset()
                    }) { Text("Reiniciar") }
                },
                dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } },
            )
        }
    }
}

@Composable
private fun Header(telemetry: Telemetry, onFixGnss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).background(Panel, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
            Compass(0f, Modifier.size(24.dp), showRing = false)
        }
        Column(Modifier.weight(1f)) {
            Text("SkySpeed", color = TextPrimary, fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
            val (signal, tint) = when (telemetry.gnss) {
                GnssStatus.PERMISSION_REQUIRED -> "Permitir ubicación precisa" to SignalAmber
                GnssStatus.UNAVAILABLE -> "GNSS no disponible" to SignalAmber
                GnssStatus.DISABLED -> "Activar ubicación" to SignalAmber
                GnssStatus.SEARCHING -> "Buscando señal GNSS" to TextSecondary
                GnssStatus.WEAK -> "Señal débil · ± ${telemetry.fix?.accuracyMeters?.roundToInt()} m" to SignalAmber
                GnssStatus.FIXED -> "GNSS conectado · ± ${telemetry.fix?.accuracyMeters?.roundToInt()} m" to SignalGreen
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
    }
}

@Composable
private fun SpeedCard(raw: Double?, unit: DisplayUnit, onCycle: () -> Unit) {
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
            .clickable(role = Role.Button, onClickLabel = "Cambiar unidad de velocidad", onClick = onCycle)
            .padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 17.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(18.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text("VELOCIDAD TERRESTRE", color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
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
                Text(unit.speedValue(raw), color = TextPrimary, fontSize = 68.sp, lineHeight = 72.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-3).sp)
                Text(unit.symbol, color = Cyan, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp)
                .background(Color(0xFF0A1727), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Metric.SPEED.units.filter { it != unit }.forEach { alternate ->
                Text("${alternate.speedValue(raw)} ${alternate.symbol}", color = TextSecondary, fontSize = 14.sp, lineHeight = 18.sp)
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
private fun MetricTile(metric: Metric, raw: Double?, unit: DisplayUnit, modifier: Modifier, note: String? = null, onCycle: () -> Unit) {
    Tile(metric.label, modifier, onCycle) {
        Reading(unit.value(raw), unit.symbol)
        val alternatives = metric.units.filter { it != unit }
        Text(
            alternatives.joinToString("  ·  ") { "${it.value(raw)} ${it.symbol}" },
            color = TextSecondary,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
        note?.let { Text(it, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp) }
    }
}

@Composable
private fun Tile(label: String, modifier: Modifier, onCycle: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column(
        modifier.clip(TileShape).background(Panel).border(1.dp, Border, TileShape)
            .then(if (onCycle != null) Modifier.clickable(role = Role.Button, onClickLabel = "Cambiar unidad de ${label.lowercase()}", onClick = onCycle) else Modifier)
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
private fun Controls(telemetry: Telemetry, onStart: () -> Unit, onPause: () -> Unit, onReset: () -> Unit) {
    val phase = telemetry.phase
    val label = when (phase) {
        TripPhase.IDLE -> "Iniciar recorrido"
        TripPhase.STARTING -> "Iniciando…"
        TripPhase.RUNNING -> "Pausar"
        TripPhase.PAUSED -> "Reanudar"
    }
    Box(
        Modifier.fillMaxWidth().background(Background).navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = MaxDashboardWidth).fillMaxWidth().padding(horizontal = 18.dp)) {
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(Border))
            telemetry.error?.let { Text(it, Modifier.padding(top = 8.dp), color = SignalAmber, fontSize = 13.sp) }
            Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val shape = RoundedCornerShape(14.dp)
                Button(
                    onClick = if (phase == TripPhase.RUNNING) onPause else onStart,
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    enabled = phase != TripPhase.STARTING && (phase == TripPhase.RUNNING || telemetry.gnss != GnssStatus.UNAVAILABLE),
                    shape = shape,
                ) { Text(label, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.heightIn(min = 50.dp),
                    enabled = phase == TripPhase.RUNNING || phase == TripPhase.PAUSED,
                    shape = shape,
                ) { Text("Reiniciar") }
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

@Preview(widthDp = 390, heightDp = 820, showBackground = true)
@Composable
private fun DashboardPreview() {
    SkySpeedDashboard(
        telemetry = Telemetry(
            gnss = GnssStatus.FIXED,
            fix = Fix(0, -33.0, -68.0, 4.0, 230.0, 10_668.0, true, 45f),
            hasBarometer = true,
            pressureHpa = 789.8,
            phase = TripPhase.RUNNING,
            trip = TripSummary(758_000L, 153_100.0, 242.0),
        ),
        units = Metric.entries.associateWith { 0 },
        onCycleUnit = {}, onFixGnss = {}, onStart = {}, onPause = {}, onReset = {},
    )
}
