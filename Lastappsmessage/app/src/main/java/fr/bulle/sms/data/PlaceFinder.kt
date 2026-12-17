package fr.bulle.sms.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import androidx.core.util.Consumer

/** Obtient la position actuelle (GPS ou réseau), sans Google Play Services, avec un délai maximum de 15 s. */
object PlaceFinder {
    fun hasPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** [onResult] est appelé sur le thread principal, avec null si la position est introuvable. */
    @SuppressLint("MissingPermission")
    fun current(ctx: Context, onResult: (Location?) -> Unit) {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) { onResult(null); return }

        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 60_000L) { onResult(last); return }

        val cancel = CancellationSignal()
        var done = false
        fun finish(l: Location?) {
            if (done) return
            done = true
            runCatching { cancel.cancel() }
            onResult(l ?: last)
        }
        Handler(Looper.getMainLooper()).postDelayed({ finish(null) }, 15_000L)
        try {
            LocationManagerCompat.getCurrentLocation(
                lm, providers.first(), cancel, ContextCompat.getMainExecutor(ctx),
                Consumer<Location?> { finish(it) },
            )
        } catch (e: SecurityException) {
            finish(null)
        }
    }
}
