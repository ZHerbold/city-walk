package edu.citywalk

import android.annotation.SuppressLint
import android.os.Looper
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.location.*

@SuppressLint("MissingPermission")
@Composable
fun LocationFeed(active: Boolean, onFix: (Fix) -> Unit, onError: () -> Unit) {
    val context = LocalContext.current
    val report by rememberUpdatedState(onFix)
    val fail by rememberUpdatedState(onError)
    DisposableEffect(active, context) {
        if (!active) return@DisposableEffect onDispose {}
        var listening = true
        val client = LocationServices.getFusedLocationProviderClient(context)
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                if (!listening) return
                result.lastLocation?.let {
                    report(Fix(it.latitude, it.longitude, if (it.hasAccuracy()) it.accuracy.toDouble() else Double.NaN, it.elapsedRealtimeNanos))
                }
            }
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2500L)
            .setMinUpdateIntervalMillis(1000).setMaxUpdateAgeMillis(0).build()
        try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper()).addOnFailureListener { if (listening) fail() }
        } catch (_: SecurityException) { fail() }
        onDispose {
            listening = false
            client.removeLocationUpdates(callback)
        }
    }
}
