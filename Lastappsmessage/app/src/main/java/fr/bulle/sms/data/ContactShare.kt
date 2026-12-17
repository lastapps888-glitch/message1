package fr.bulle.sms.data

/**
 * Partage de contact : un SMS lisible par tous (nom + numéro). Lastappsmessage le reconnaît
 * et l'affiche en carte avec « Ajouter » et « Appeler ».
 */
object ContactShare {
    const val LABEL = "👤 Contact partagé"
    private val RX = Regex("""^$LABEL\nNom : (.+)\nTél : (.+)$""")

    fun encode(name: String, phone: String) = "$LABEL\nNom : ${name.trim().replace('\n', ' ')}\nTél : ${phone.trim()}"

    fun decode(body: String): Pair<String, String>? =
        RX.find(body.trim())?.let { it.groupValues[1].trim() to it.groupValues[2].trim() }
}
