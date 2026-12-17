package fr.bulle.sms.keyboard

/**
 * Disposition des lettres : trois rangées, chacune sur 10 « unités de touche » de large.
 * [pads] = espace laissé à gauche de chaque rangée (pour la 3e : largeur de la touche ⇧).
 * Le même schéma sert à dessiner le clavier ET à retrouver la position des lettres pour la saisie par glissement.
 */
class KbLayout(
    val id: String,
    val label: String,
    val rows: List<String>,
    val pads: List<Float>,
    val lang: String,
    val accents: Map<Char, List<String>>,
)

private val FR_ACCENTS = mapOf(
    'a' to listOf("à", "â", "ä", "æ"),
    'e' to listOf("é", "è", "ê", "ë"),
    'u' to listOf("ù", "û", "ü"),
    'i' to listOf("î", "ï"),
    'o' to listOf("ô", "ö", "œ"),
    'c' to listOf("ç"),
    'y' to listOf("ÿ"),
    'n' to listOf("ñ"),
)

private val DE_ACCENTS = mapOf(
    'a' to listOf("ä", "à", "â"),
    'o' to listOf("ö", "ô"),
    'u' to listOf("ü", "ù", "û"),
    's' to listOf("ß"),
    'e' to listOf("é", "è", "ê", "ë"),
)

object Layouts {
    val AZERTY = KbLayout("azerty", "AZERTY", listOf("azertyuiop", "qsdfghjklm", "wxcvbn"), listOf(0f, 0f, 2f), "fr", FR_ACCENTS)
    val QWERTY = KbLayout("qwerty", "QWERTY", listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"), listOf(0f, 0.5f, 1.5f), "en", FR_ACCENTS)
    val QWERTZ = KbLayout("qwertz", "QWERTZ", listOf("qwertzuiop", "asdfghjkl", "yxcvbnm"), listOf(0f, 0.5f, 1.5f), "de", DE_ACCENTS)

    val ALL = listOf(AZERTY, QWERTY, QWERTZ)
    fun byId(id: String?) = ALL.firstOrNull { it.id == id } ?: AZERTY
    fun next(cur: KbLayout) = ALL[(ALL.indexOf(cur) + 1) % ALL.size]
}
