package fr.bulle.sms.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Bulle façon iMessage : coins très arrondis et, sur la dernière bulle d'une série,
 * une petite « queue » courbe en bas du côté de l'expéditeur.
 * La queue est dessinée DANS les limites de la bulle (le corps est raccourci de [tailWidth]).
 */
class IosBubbleShape(
    private val out: Boolean,
    private val radius: Dp,
    private val tail: Boolean,
    private val tailWidth: Dp = 7.dp,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { radius.toPx() }.coerceAtMost(size.height / 2f)
        val tw = if (tail) with(density) { tailWidth.toPx() } else 0f
        val w = size.width
        val h = size.height
        val right = w - tw

        val p = Path()
        p.moveTo(r, 0f)
        p.lineTo(right - r, 0f)
        p.arcTo(Rect(right - 2 * r, 0f, right, 2 * r), -90f, 90f, false)
        if (tail) {
            p.lineTo(right, h - r * 0.9f)
            // la queue : on descend le long du bord puis on s'évase jusqu'à la pointe
            p.cubicTo(right, h - r * 0.25f, right + tw * 0.35f, h - 0.5f, w, h)
            p.cubicTo(w - tw * 0.6f, h, right - tw * 0.4f, h, right - tw * 1.8f, h)
        } else {
            p.lineTo(right, h - r)
            p.arcTo(Rect(right - 2 * r, h - 2 * r, right, h), 0f, 90f, false)
        }
        p.lineTo(r, h)
        p.arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false)
        p.lineTo(0f, r)
        p.arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
        p.close()

        if (!out) {
            // symétrie gauche/droite pour les messages reçus
            val m = Matrix()
            m.translate(w, 0f)
            m.scale(-1f, 1f)
            p.transform(m)
        }
        return Outline.Generic(p)
    }
}
