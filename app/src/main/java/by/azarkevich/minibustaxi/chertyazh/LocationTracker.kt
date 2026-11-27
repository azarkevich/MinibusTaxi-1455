package by.azarkevich.minibustaxi.chertyazh

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.core.content.ContextCompat
import by.azarkevich.minibustaxi.chertyazh.data.GeoPoint

/**
 * Координаты без Google Play Services: хватает LocationManager.
 * Берём последнее известное положение и подписываемся на обновления,
 * пока экран открыт.
 */
class LocationTracker(
    private val context: Context,
    private val onUpdate: (GeoPoint) -> Unit,
) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            onUpdate(GeoPoint(location.latitude, location.longitude))
        }
    }

    fun hasPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @Suppress("MissingPermission")
    fun start() {
        if (!hasPermission()) return
        refresh()
        runCatching { manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 30_000L, 25f, listener) }
        runCatching { manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 60_000L, 50f, listener) }
    }

    @Suppress("MissingPermission")
    fun refresh() {
        if (!hasPermission()) return
        val last = PROVIDERS
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null) onUpdate(GeoPoint(last.latitude, last.longitude))
    }

    fun stop() {
        runCatching { manager.removeUpdates(listener) }
    }

    private companion object {
        val PROVIDERS = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    }
}
