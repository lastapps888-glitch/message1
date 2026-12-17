package fr.bulle.sms.data

import java.util.Locale

/**
 * Partage de position : un SMS tout simple avec un lien Google Maps, lisible et cliquable
 * sur n'importe quel téléphone. Lastappsmessage reconnaît ce lien et l'affiche en carte.
 */
object Place {
    const val LABEL = "📍 Position partagée"
    private val RX = Regex("""maps\.google\.com/\?q=(-?\d{1,3}\.\d+),(-?\d{1,3}\.\d+)""")

    fun encode(lat: Double, lon: Double): String {
        val la = String.format(Locale.US, "%.5f", lat)
        val lo = String.format(Locale.US, "%.5f", lon)
        return "$LABEL\nhttps://maps.google.com/?q=$la,$lo"
    }

    fun decode(body: String): Pair<Double, Double>? {
        val m = RX.find(body) ?: return null
        val lat = m.groupValues[1].toDoubleOrNull() ?: return null
        val lon = m.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return lat to lon
    }
}
