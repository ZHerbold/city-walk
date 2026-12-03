package edu.citywalk

import android.content.Context
import org.json.JSONArray
import kotlin.math.*

data class Point(val x: Float, val y: Float, val z: Float)
data class Stop(val id: String, val order: Int, val title: String, val description: String, val address: String,
                val eye: Point, val target: Point, val lat: Double, val lng: Double, val radius: Double, val audio: String?)

fun loadStops(context: Context): List<Stop> {
    val rows = JSONArray(context.assets.open("waypoints.json").bufferedReader().use { it.readText() })
    fun point(row: JSONArray) = Point(row.getDouble(0).toFloat(), row.getDouble(1).toFloat(), row.getDouble(2).toFloat())
    return (0 until rows.length()).map { i ->
        val s = rows.getJSONObject(i)
        val scene = s.getJSONObject("scene")
        val geo = s.getJSONObject("geo")
        Stop(s.getString("id"), s.getInt("order"), s.getString("title"), s.getString("description"),
            s.getString("address"), point(scene.getJSONArray("position")), point(scene.getJSONArray("lookAt")),
            geo.getDouble("lat"), geo.getDouble("lng"), geo.getDouble("radiusM"), s.optString("audio").takeIf { it.isNotBlank() && it != "null" })
    }.sortedBy { it.order }
}

data class Fix(val lat: Double, val lng: Double, val accuracy: Double, val timeNanos: Long) {
    fun usable(now: Long) = accuracy in 0.0..40.0 && now - timeNanos in 0L..15_000_000_000L
    fun distance(stop: Stop): Double {
        val dLat = Math.toRadians(stop.lat - lat)
        val dLng = Math.toRadians(stop.lng - lng)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat)) * cos(Math.toRadians(stop.lat)) * sin(dLng / 2).pow(2)
        return 12_742_000 * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
    fun arrives(stop: Stop, now: Long) = usable(now) && distance(stop) <= min(stop.radius, 40.0)
}
