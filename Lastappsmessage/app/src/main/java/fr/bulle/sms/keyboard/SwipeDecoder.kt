package fr.bulle.sms.keyboard

import androidx.compose.ui.geometry.Offset
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/** Un mot du dictionnaire : texte affiché, version sans accents, rang de fréquence (0 = très courant). */
class Word(val text: String, val norm: String, val rank: Int) {
    companion object {
        private val MARKS = Regex("\\p{Mn}+")
        fun of(text: String, rank: Int): Word? {
            val n = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
                .replace(MARKS, "").replace("œ", "oe").replace("æ", "ae").replace("ß", "ss")
            if (n.length < 2 || n.any { it !in 'a'..'z' }) return null
            return Word(text, n, rank)
        }
    }
}

/**
 * Décodage de la saisie par glissement (méthode « template matching ») :
 * pour chaque mot candidat, on trace le chemin idéal qui passe par ses lettres, puis on le compare
 * au tracé du doigt. Les mots les plus proches (et les plus courants) gagnent.
 * Tout est en « unités de touche » : une touche = 1 de large.
 */
class SwipeDecoder(private val words: List<Word>, private val layout: KbLayout) {

    fun decode(path: List<Offset>, rowUnits: Float, max: Int = 5): List<String> {
        if (path.size < 2 || words.isEmpty()) return emptyList()
        val pathLen = length(path)
        if (pathLen < 2.5f) return emptyList()

        val centers = HashMap<Char, Offset>()
        layout.rows.forEachIndexed { r, row ->
            row.forEachIndexed { j, c -> centers[c] = Offset(layout.pads[r] + j + 0.5f, (r + 0.5f) * rowUnits) }
        }

        val start = path.first()
        val end = path.last()
        val sampled = resample(path, N)
        val scored = ArrayList<Pair<Float, Word>>()

        for (w in words) {
            val a = centers[w.norm.first()] ?: continue
            val b = centers[w.norm.last()] ?: continue
            if ((a - start).getDistance() > REACH || (b - end).getDistance() > REACH) continue

            val ideal = ArrayList<Offset>()
            var ok = true
            var prev = ' '
            for (c in w.norm) {
                if (c == prev) continue
                prev = c
                val p = centers[c]
                if (p == null) { ok = false; break }
                ideal.add(p)
            }
            if (!ok || ideal.size < 2) continue

            val idealLen = length(ideal)
            if (idealLen < 0.5f) continue
            val s = resample(ideal, N)
            var d = 0f
            for (i in 0 until N) d += (s[i] - sampled[i]).getDistance()
            d /= N
            val score = d + 0.6f * abs(ln(pathLen / idealLen)) + 0.5f * w.rank / words.size
            scored += score to w
        }
        return scored.sortedBy { it.first }.take(max).map { it.second.text }
    }

    private fun length(p: List<Offset>): Float {
        var l = 0f
        for (i in 1 until p.size) l += (p[i] - p[i - 1]).getDistance()
        return l
    }

    private fun resample(p: List<Offset>, n: Int): List<Offset> {
        val total = length(p)
        if (total == 0f) return List(n) { p.first() }
        val step = total / (n - 1)
        val out = ArrayList<Offset>(n)
        out.add(p.first())
        var acc = 0f
        var prev = p.first()
        var i = 1
        var cur = p[1]
        while (out.size < n - 1 && i < p.size) {
            val seg = (cur - prev).getDistance()
            if (acc + seg >= step && seg > 0f) {
                val t = (step - acc) / seg
                val q = Offset(prev.x + t * (cur.x - prev.x), prev.y + t * (cur.y - prev.y))
                out.add(q)
                prev = q
                acc = 0f
            } else {
                acc += seg
                prev = cur
                i++
                if (i < p.size) cur = p[i]
            }
        }
        while (out.size < n) out.add(p.last())
        return out
    }

    companion object {
        private const val N = 40
        private const val REACH = 1.7f
    }
}
