package app.skyspeed

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TripHistoryDialog(
    history: List<CompletedTrip>,
    onOpen: (CompletedTrip) -> Unit,
    onClose: () -> Unit,
) {
    val locale = LocalResources.current.configuration.locales[0]
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.trip_history)) },
        text = {
            if (history.isEmpty()) {
                Text(stringResource(R.string.no_completed_trips))
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(history, key = { it.id }) { trip ->
                        ListItem(
                            headlineContent = { Text(tripDate(trip, locale)) },
                            supportingContent = { Text(elapsedLabel(trip.summary.elapsedMs)) },
                            modifier = Modifier.clickable(role = Role.Button) { onOpen(trip) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
internal fun TripSummaryDialog(trip: CompletedTrip, units: Map<Metric, Int>, onClose: () -> Unit) {
    val locale = LocalResources.current.configuration.locales[0]
    val speed = Metric.SPEED.unitAt(units.getValue(Metric.SPEED))
    val distance = Metric.DISTANCE.unitAt(units.getValue(Metric.DISTANCE))
    val altitude = Metric.ALTITUDE.unitAt(units.getValue(Metric.ALTITUDE))
    val summary = trip.summary
    val peak = summary.maxAltitude

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.trip_summary)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tripDate(trip, locale))
                SummaryReading(stringResource(R.string.elapsed_time), elapsedLabel(summary.elapsedMs))
                SummaryReading(stringResource(R.string.distance_traveled), "${distance.value(summary.distanceMeters, locale)} ${distance.symbol}")
                SummaryReading(stringResource(R.string.maximum_speed), "${speed.speedValue(summary.maxSpeedMps, locale)} ${speed.symbol}")
                SummaryReading(stringResource(R.string.max_altitude), "${altitude.value(peak?.meters, locale)} ${altitude.symbol}")
                if (peak != null) {
                    Text(
                        stringResource(if (peak.aboveSeaLevel) R.string.mean_sea_level else R.string.wgs84_ellipsoid),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun SummaryReading(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun tripDate(trip: CompletedTrip, locale: Locale): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(trip.finishedAtMs))
