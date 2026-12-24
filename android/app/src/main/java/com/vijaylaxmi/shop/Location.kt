package com.vijaylaxmi.shop

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

private fun Context.has(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** The phone's position, or null if it cannot be found. Permission must already be given. */
@SuppressLint("MissingPermission")
suspend fun currentPosition(context: Context): Position? {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val fine = context.has(Manifest.permission.ACCESS_FINE_LOCATION)
    val provider = listOfNotNull(
        LocationManager.FUSED_PROVIDER.takeIf { Build.VERSION.SDK_INT >= 31 },
        LocationManager.GPS_PROVIDER.takeIf { fine },
        LocationManager.NETWORK_PROVIDER,
    ).firstOrNull { it in manager.allProviders && manager.isProviderEnabled(it) } ?: return null

    return withTimeoutOrNull(15_000) {
        suspendCancellableCoroutine { done ->
            val cancel = CancellationSignal()
            done.invokeOnCancellation { cancel.cancel() }
            LocationManagerCompat.getCurrentLocation(manager, provider, cancel, ContextCompat.getMainExecutor(context)) {
                done.resume(it?.let { found -> Position(found.latitude, found.longitude, found.accuracy.toDouble()) })
            }
        }
    }
}

/** Area and PIN code near a position, from OpenStreetMap.  Often approximate. */
suspend fun lookUpArea(position: Position, hindi: Boolean): Pair<String, String> = withContext(Dispatchers.IO) {
    val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${position.lat}&lon=${position.lng}" +
        "&accept-language=${if (hindi) "hi" else "en"}"
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    // The service asks each app to name itself.
    connection.setRequestProperty("User-Agent", "MillShop-Android/1.0")
    val text = try {
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
    val address = JSONObject(text).optJSONObject("address") ?: JSONObject()
    val road = address.optString("road").takeUnless { Regex("^(NH|SH|MDR|ODR)\\s*\\d", RegexOption.IGNORE_CASE).containsMatchIn(it) }
    val parts = listOf(road.orEmpty()) +
        listOf("neighbourhood", "suburb", "hamlet", "village", "town", "city").map { address.optString(it) }
    val pincode = address.optString("postcode").takeIf { Regex("\\d{6}").matches(it) }.orEmpty()
    parts.filter { it.isNotEmpty() }.distinct().take(3).joinToString(", ") to pincode
}
