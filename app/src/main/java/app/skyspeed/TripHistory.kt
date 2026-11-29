package app.skyspeed

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal fun readTripHistory(json: String?): List<CompletedTrip> {
    if (json == null) return emptyList()
    val entries = try { JSONArray(json) } catch (_: JSONException) { return emptyList() }
    return (0 until entries.length()).mapNotNull { index ->
        val entry = entries.optJSONObject(index) ?: return@mapNotNull null
        val id = entry.optString("id")
        val date = entry.optLong("finishedAt")
        if (id.isBlank() || date <= 0) return@mapNotNull null
        CompletedTrip(
            id,
            date,
            TripSummary(
                elapsedMs = entry.optLong("elapsedMs"),
                distanceMeters = entry.optDouble("distanceMeters", 0.0),
                maxSpeedMps = entry.optDouble("maxSpeedMps").takeIf { it.isFinite() },
                maxAltitude = entry.optDouble("maxAltitudeMeters").takeIf { it.isFinite() }
                    ?.let { AltitudePeak(it, entry.optBoolean("altitudeAboveSeaLevel")) },
            ),
        )
    }
}

internal fun writeTripHistory(trips: List<CompletedTrip>): String {
    val entries = JSONArray()
    for (trip in trips) {
        val summary = trip.summary
        entries.put(JSONObject().apply {
            put("id", trip.id)
            put("finishedAt", trip.finishedAtMs)
            put("elapsedMs", summary.elapsedMs)
            put("distanceMeters", summary.distanceMeters)
            put("maxSpeedMps", summary.maxSpeedMps)
            put("maxAltitudeMeters", summary.maxAltitude?.meters)
            put("altitudeAboveSeaLevel", summary.maxAltitude?.aboveSeaLevel)
        })
    }
    return entries.toString()
}
