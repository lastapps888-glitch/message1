package fr.bulle.sms.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import fr.bulle.sms.media.mediaDir
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Un trait : couleur et épaisseur (index dans [Drawing.COLORS] / [Drawing.WIDTHS]) et points normalisés entre 0 et 1. */
class DStroke(val color: Int, val width: Int, val pts: List<Pair<Float, Float>>)

/**
 * Dessin à la main envoyé par MMS : une image PNG (lisible par n'importe quelle appli) + un texte
 * « ✏️ Dessin⟦1:…⟧ » qui contient les traits. Lastappsmessage lit ce texte chez le destinataire
 * et REJOUE le dessin trait par trait.
 *
 * Codage : chaque trait = 1 caractère de couleur + 1 d'épaisseur + 4 caractères par point
 * (2 pour x, 2 pour y, 12 bits chacun, alphabet base64 « url »). Les traits sont séparés par « . ».
 */
object Drawing {
    const val LABEL = "✏️ Dessin"
    const val RATIO = 3f / 4f // largeur / hauteur

    val COLORS = intArrayOf(
        0xFF111111.toInt(), 0xFFE53935.toInt(), 0xFFFB8C00.toInt(), 0xFFFDD835.toInt(),
        0xFF43A047.toInt(), 0xFF1E88E5.toInt(), 0xFF8E24AA.toInt(), 0xFFFFFFFF.toInt(),
    )
    /** Épaisseurs en fraction de la largeur du dessin. */
    val WIDTHS = floatArrayOf(0.006f, 0.014f, 0.03f)

    private const val ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val RX = Regex("⟦1:([A-Za-z0-9_.\\-]*)⟧")
    private const val MAX_POINTS = 1500

    private fun q(v: Float): String {
        val n = (v.coerceIn(0f, 1f) * 4095f).roundToInt()
        return "" + ALPHA[n shr 6] + ALPHA[n and 63]
    }

    private fun idx(c: Char) = ALPHA.indexOf(c)

    /** Allège le dessin s'il a trop de points (pour que le message reste petit). */
    fun prepare(strokes: List<DStroke>): List<DStroke> {
        val total = strokes.sumOf { it.pts.size }
        if (total <= MAX_POINTS) return strokes
        val step = ceil(total / MAX_POINTS.toDouble()).toInt()
        return strokes.map { s ->
            if (s.pts.size <= 2) s
            else DStroke(
                s.color, s.width,
                s.pts.filterIndexed { i, _ -> i % step == 0 || i == s.pts.lastIndex },
            )
        }
    }

    fun encode(strokes: List<DStroke>): String {
        val sb = StringBuilder(LABEL).append("⟦1:")
        strokes.forEachIndexed { i, s ->
            if (i > 0) sb.append('.')
            sb.append(ALPHA[s.color.coerceIn(0, COLORS.lastIndex)]).append(ALPHA[s.width.coerceIn(0, WIDTHS.lastIndex)])
            for ((x, y) in s.pts) sb.append(q(x)).append(q(y))
        }
        return sb.append("⟧").toString()
    }

    /** Renvoie les traits si [body] contient un dessin valide, sinon null. */
    fun decode(body: String): List<DStroke>? {
        val m = RX.find(body) ?: return null
        val out = ArrayList<DStroke>()
        var total = 0
        for (part in m.groupValues[1].split('.')) {
            if (part.length < 6 || (part.length - 2) % 4 != 0) return null
            val c = idx(part[0]); val w = idx(part[1])
            if (c < 0 || w < 0) return null
            val pts = ArrayList<Pair<Float, Float>>((part.length - 2) / 4)
            var i = 2
            while (i < part.length) {
                val a = idx(part[i]); val b = idx(part[i + 1]); val d = idx(part[i + 2]); val e = idx(part[i + 3])
                if (a < 0 || b < 0 || d < 0 || e < 0) return null
                pts.add(((a * 64 + b) / 4095f) to ((d * 64 + e) / 4095f))
                i += 4
            }
            total += pts.size
            if (total > 6000 || out.size >= 400) return null
            out.add(DStroke(c.coerceIn(0, COLORS.lastIndex), w.coerceIn(0, WIDTHS.lastIndex), pts))
        }
        return out.ifEmpty { null }
    }

    /** Image PNG du dessin (fond blanc), envoyée en pièce jointe pour les destinataires sans Lastappsmessage. */
    fun render(strokes: List<DStroke>, w: Int = 720, base: Bitmap? = null): Bitmap {
        val h = (w / RATIO).roundToInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (base != null) canvas.drawBitmap(base, null, android.graphics.Rect(0, 0, w, h), null)
        else canvas.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        for (s in strokes) {
            p.color = COLORS[s.color]
            p.strokeWidth = WIDTHS[s.width] * w
            val pts = s.pts
            if (pts.size == 1) {
                p.style = Paint.Style.FILL
                canvas.drawCircle(pts[0].first * w, pts[0].second * h, p.strokeWidth / 2f, p)
                p.style = Paint.Style.STROKE
                continue
            }
            val path = Path()
            path.moveTo(pts[0].first * w, pts[0].second * h)
            for (i in 1 until pts.size - 1) {
                val mx = (pts[i].first + pts[i + 1].first) / 2f * w
                val my = (pts[i].second + pts[i + 1].second) / 2f * h
                path.quadTo(pts[i].first * w, pts[i].second * h, mx, my)
            }
            path.lineTo(pts.last().first * w, pts.last().second * h)
            canvas.drawPath(path, p)
        }
        return bmp
    }

    fun savePng(ctx: Context, strokes: List<DStroke>): File {
        val f = File(mediaDir(ctx), "dessin-${System.currentTimeMillis()}.png")
        FileOutputStream(f).use { render(strokes).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f
    }

    /** Recadre une photo au format du dessin (3:4, centré) pour pouvoir dessiner dessus. */
    fun cropToCanvas(src: Bitmap, w: Int = 720): Bitmap {
        val h = (w / RATIO).roundToInt()
        val srcRatio = src.width.toFloat() / src.height
        val cw: Int
        val ch: Int
        if (srcRatio > RATIO) { ch = src.height; cw = (src.height * RATIO).roundToInt() }
        else { cw = src.width; ch = (src.width / RATIO).roundToInt() }
        val x = (src.width - cw) / 2
        val y = (src.height - ch) / 2
        val cropped = Bitmap.createBitmap(src, x, y, cw.coerceAtMost(src.width), ch.coerceAtMost(src.height))
        return Bitmap.createScaledBitmap(cropped, w, h, true)
    }

    /** Photo + traits aplatis dans un seul JPEG (envoyé comme une photo ; les traits ne se rejouent pas). */
    fun saveOnPhoto(ctx: Context, strokes: List<DStroke>, base: Bitmap): File {
        val f = File(mediaDir(ctx), "photo-dessin-${System.currentTimeMillis()}.jpg")
        FileOutputStream(f).use { render(strokes, base.width, base).compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return f
    }
}
