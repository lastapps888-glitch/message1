package fr.bulle.sms.data

/**
 * Format « sur le fil » des réponses et des réactions.
 *
 * Le SMS n'a ni réponse ni réaction natives. On les encode donc dans le texte :
 *  - réponse   :  ↩ «extrait du message cité»⏎ texte
 *  - réaction  :  A réagi par 👍 à «extrait du message»
 *
 * Entre deux téléphones avec Bulle, ces textes sont décodés et affichés proprement.
 * Avec n'importe quelle autre appli, ils restent lisibles tels quels.
 */
object Wire {
    const val VOICE = "🎤 Message vocal"
    const val PHOTO = "📷 Photo"
    private const val QUOTE_LEN = 40

    /** Clé de conversation : tolère +33 / 0033 / 0 devant le numéro. */
    fun key(address: String): String {
        if (address.any { it.isLetter() }) return address.trim().lowercase()
        val d = address.filter { it.isDigit() }
        return if (d.length > 9) d.takeLast(9) else d
    }

    fun quoteFor(m: Msg): String = when {
        Drawing.decode(m.body) != null -> Drawing.LABEL
        Place.decode(m.body) != null -> "📍 Position"
        ContactShare.decode(m.body) != null -> "👤 Contact"
        m.isVideo -> "🎬 Vidéo"
        m.body.isNotBlank() -> m.body.replace('\n', ' ').replace('»', '›').trim().take(QUOTE_LEN)
        m.isAudio -> VOICE
        m.isImage -> PHOTO
        else -> "…"
    }

    fun encodeReply(quote: String, body: String) = "↩ «$quote»\n$body"

    private val replyRe = Regex("^↩ «([^»\\n]{0,80})»\\n([\\s\\S]*)$")
    fun decodeReply(text: String): Pair<String, String>? =
        replyRe.find(text)?.let { it.groupValues[1] to it.groupValues[2] }

    fun encodeReaction(emoji: String, quote: String) = "A réagi par $emoji à «$quote»"
    fun encodeUnreact(emoji: String, quote: String) = "A retiré $emoji de «$quote»"

    data class Decoded(val emoji: String, val quote: String, val removed: Boolean)

    private val reactRe = Regex("^A réagi par (\\S+) à «([^»]*)»$")
    private val unreactRe = Regex("^A retiré (\\S+) de «([^»]*)»$")

    fun decodeReaction(text: String): Decoded? {
        val t = text.trim()
        reactRe.find(t)?.let { return Decoded(it.groupValues[1], it.groupValues[2], false) }
        unreactRe.find(t)?.let { return Decoded(it.groupValues[1], it.groupValues[2], true) }
        return null
    }

    /** Retrouve le message visé par une citation. */
    suspend fun findTarget(dao: BulleDao, threadKey: String, quote: String): Msg? = when (quote) {
        VOICE -> dao.lastByMime(threadKey, "audio/%")
        PHOTO -> dao.lastByMime(threadKey, "image/%")
        else -> if (quote.isEmpty()) null else dao.findByPrefix(threadKey, quote.length, quote)
    }
}
