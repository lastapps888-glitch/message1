package fr.bulle.sms.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Smileys « maison » dessinés en vectoriel (aucune image, aucune police).
 * Chaque smiley Bulle correspond à un emoji Unicode : c'est cet emoji qui part dans le SMS,
 * pour que tous les téléphones le comprennent.
 */
/** Mouvement joué quand on touche un smiley Bulle. */
enum class Move { BOUNCE, SHAKE, WOBBLE, POP, SWAY }

enum class Face(val unicode: String, val top: Color, val bottom: Color, val move: Move) {
    HAPPY("😊", Color(0xFFFFE08A), Color(0xFFF5B73E), Move.BOUNCE),
    LAUGH("😂", Color(0xFFFFE08A), Color(0xFFF5B73E), Move.SHAKE),
    WINK("😉", Color(0xFFFFE08A), Color(0xFFF5B73E), Move.WOBBLE),
    LOVE("😍", Color(0xFFFFD1D9), Color(0xFFF58FA3), Move.POP),
    COOL("😎", Color(0xFFBFE6FF), Color(0xFF6DB6F0), Move.WOBBLE),
    KISS("😘", Color(0xFFFFD1D9), Color(0xFFF58FA3), Move.POP),
    SAD("😞", Color(0xFFD7DCF5), Color(0xFF9AA6DE), Move.SWAY),
    CRY("😢", Color(0xFFD7DCF5), Color(0xFF9AA6DE), Move.SHAKE),
    ANGRY("😠", Color(0xFFFFB199), Color(0xFFE5533D), Move.SHAKE),
    SURPRISED("😮", Color(0xFFFFE08A), Color(0xFFF5B73E), Move.POP),
    SLEEPY("😴", Color(0xFFD9D2F7), Color(0xFFA79BE0), Move.SWAY),
    THINK("🤔", Color(0xFFC9F0D2), Color(0xFF6CCB88), Move.WOBBLE),
}

private val Ink = Color(0xFF2A2230)

/**
 * Smiley Bulle animé : à chaque incrémentation de [play], il joue son mouvement
 * (rebond, tremblement, balancement, pop ou roulis selon [Face.move]).
 */
@Composable
fun AnimatedBulleFace(face: Face, size: Dp = 40.dp, modifier: Modifier = Modifier, play: Int = 0) {
    val dx = remember { Animatable(0f) }
    val dy = remember { Animatable(0f) }
    val rot = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }

    LaunchedEffect(play) {
        if (play == 0) return@LaunchedEffect
        val bouncy = spring<Float>(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium)
        when (face.move) {
            Move.BOUNCE -> {
                dy.animateTo(-0.4f, tween(150, easing = FastOutSlowInEasing))
                dy.animateTo(0f, bouncy)
            }
            Move.SHAKE -> {
                repeat(6) { dx.animateTo(if (it % 2 == 0) 0.09f else -0.09f, tween(45)) }
                dx.animateTo(0f, tween(45))
            }
            Move.WOBBLE -> {
                rot.animateTo(-16f, tween(110))
                rot.animateTo(0f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessLow))
            }
            Move.POP -> {
                pop.animateTo(1.4f, tween(110))
                pop.animateTo(1f, bouncy)
            }
            Move.SWAY -> {
                repeat(2) {
                    rot.animateTo(9f, tween(260, easing = FastOutSlowInEasing))
                    rot.animateTo(-9f, tween(260, easing = FastOutSlowInEasing))
                }
                rot.animateTo(0f, tween(200))
            }
        }
    }

    BulleFace(
        face, size,
        modifier.graphicsLayer {
            translationX = dx.value * this.size.width
            translationY = dy.value * this.size.height
            rotationZ = rot.value
            scaleX = pop.value
            scaleY = pop.value
        },
    )
}

@Composable
fun BulleFace(face: Face, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        val sw = s * 0.055f
        val line = Stroke(width = sw, cap = StrokeCap.Round)

        drawCircle(
            brush = Brush.verticalGradient(listOf(face.top, face.bottom)),
            radius = s / 2f, center = p(0.5f, 0.5f),
        )
        drawCircle(color = Ink.copy(alpha = 0.18f), radius = s / 2f - sw / 2f, center = p(0.5f, 0.5f), style = Stroke(sw * 0.6f))

        fun dotEyes(r: Float = 0.055f) {
            drawCircle(Ink, s * r, p(0.35f, 0.42f))
            drawCircle(Ink, s * r, p(0.65f, 0.42f))
        }
        fun happyEye(cx: Float) = drawArc(
            Ink, 200f, 140f, false, p(cx - 0.08f, 0.38f), Size(s * 0.16f, s * 0.16f), style = line,
        )
        fun smile(open: Boolean = false) {
            if (open) {
                drawArc(Ink, 0f, 180f, true, p(0.27f, 0.45f), Size(s * 0.46f, s * 0.38f))
            } else {
                drawArc(Ink, 25f, 130f, false, p(0.27f, 0.42f), Size(s * 0.46f, s * 0.34f), style = line)
            }
        }
        fun frown() = drawArc(Ink, 205f, 130f, false, p(0.3f, 0.6f), Size(s * 0.4f, s * 0.26f), style = line)
        fun heart(cx: Float, cy: Float, r: Float, c: Color) {
            val w = s * r
            val x = cx * s; val y = cy * s
            val path = Path().apply {
                moveTo(x, y + w * 0.9f)
                cubicTo(x - w * 1.6f, y - w * 0.2f, x - w * 0.6f, y - w * 1.3f, x, y - w * 0.4f)
                cubicTo(x + w * 0.6f, y - w * 1.3f, x + w * 1.6f, y - w * 0.2f, x, y + w * 0.9f)
                close()
            }
            drawPath(path, c)
        }

        when (face) {
            Face.HAPPY -> { happyEye(0.35f); happyEye(0.65f); smile() }
            Face.LAUGH -> { happyEye(0.35f); happyEye(0.65f); smile(open = true) }
            Face.WINK -> {
                drawCircle(Ink, s * 0.055f, p(0.35f, 0.42f))
                drawLine(Ink, p(0.57f, 0.42f), p(0.73f, 0.42f), sw, StrokeCap.Round)
                smile()
            }
            Face.LOVE -> {
                heart(0.35f, 0.42f, 0.11f, Color(0xFFD7263D)); heart(0.65f, 0.42f, 0.11f, Color(0xFFD7263D))
                smile(open = true)
            }
            Face.COOL -> {
                drawRoundRect(Ink, p(0.16f, 0.34f), Size(s * 0.30f, s * 0.17f), androidx.compose.ui.geometry.CornerRadius(s * 0.05f))
                drawRoundRect(Ink, p(0.54f, 0.34f), Size(s * 0.30f, s * 0.17f), androidx.compose.ui.geometry.CornerRadius(s * 0.05f))
                drawLine(Ink, p(0.46f, 0.38f), p(0.54f, 0.38f), sw, StrokeCap.Round)
                smile()
            }
            Face.KISS -> {
                happyEye(0.35f); happyEye(0.65f)
                drawCircle(Color(0xFFD7263D), s * 0.06f, p(0.5f, 0.7f))
                heart(0.76f, 0.62f, 0.06f, Color(0xFFD7263D))
            }
            Face.SAD -> { dotEyes(); frown() }
            Face.CRY -> {
                dotEyes(); frown()
                drawOval(Color(0xFF3A8DDE), p(0.31f, 0.52f), Size(s * 0.07f, s * 0.14f))
            }
            Face.ANGRY -> {
                dotEyes()
                drawLine(Ink, p(0.25f, 0.28f), p(0.42f, 0.35f), sw, StrokeCap.Round)
                drawLine(Ink, p(0.75f, 0.28f), p(0.58f, 0.35f), sw, StrokeCap.Round)
                frown()
            }
            Face.SURPRISED -> {
                dotEyes(0.065f)
                drawOval(Ink, p(0.43f, 0.6f), Size(s * 0.14f, s * 0.2f))
            }
            Face.SLEEPY -> {
                drawLine(Ink, p(0.27f, 0.43f), p(0.43f, 0.43f), sw, StrokeCap.Round)
                drawLine(Ink, p(0.57f, 0.43f), p(0.73f, 0.43f), sw, StrokeCap.Round)
                drawOval(Ink, p(0.44f, 0.65f), Size(s * 0.12f, s * 0.1f))
            }
            Face.THINK -> {
                dotEyes()
                drawLine(Ink, p(0.58f, 0.26f), p(0.76f, 0.22f), sw, StrokeCap.Round)
                drawLine(Ink, p(0.36f, 0.68f), p(0.64f, 0.64f), sw, StrokeCap.Round)
            }
        }
    }
}

private class Category(val label: String, val icon: String, val items: List<String>)

private fun list(s: String) = s.trim().split(Regex("\\s+"))

private val CATEGORIES = listOf(
    Category("Smileys", "😀", list("😀 😃 😄 😁 😆 😅 😂 🤣 🥲 ☺️ 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥸 🤩 🥳 😏 😒 😞 😔 😟 😕 🙁 ☹️ 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🫣 🤭 🫢 🤫 🫠 🤥 😶 😐 😑 😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤕")),
    Category("Gestes", "👍", list("👍 👎 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✋ 🤚 🖐️ 🖖 👋 🤝 🙏 ✍️ 💅 💪 🙌 👏 🫶 🤲 👐 🫰 🫵 🙋 🤷 🤦 🙆 🙅 💁 🙇")),
    Category("Cœurs", "❤️", list("❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ♥️ 😻 💋 💯 💢 💥 💫 💦 💤 ✨ ⭐ 🌟 🔥")),
    Category("Animaux", "🐶", list("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🦆 🦉 🦇 🐺 🐴 🦄 🐝 🦋 🐌 🐞 🐢 🐍 🐙 🦀 🐠 🐬 🐳 🦈 🐘 🦒 🐑 🐕 🐈 🌸 🌹 🌻 🌲 🍀")),
    Category("Nourriture", "🍕", list("🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍑 🥭 🍍 🥥 🥑 🍅 🥕 🌽 🥐 🥖 🧀 🥚 🥓 🍔 🍟 🍕 🌭 🥪 🌮 🌯 🍝 🍜 🍣 🍤 🍦 🍩 🍪 🎂 🍰 🍫 🍬 ☕ 🍵 🍷 🍺 🥂 🍾")),
    Category("Fête", "🎉", list("🎉 🎊 🎈 🎁 🎂 🥂 🍾 🎵 🎶 🎤 🎧 🎮 ⚽ 🏀 🏈 🎾 🏓 🥇 🏆 🚗 ✈️ 🚀 🏠 🌍 📷 📞 💻 📍 ⏰ 💡 🔑 🎯")),
)

private const val BULLE_TAB = -1

/** Clavier d'emojis intégré : onglet « Bulle » (smileys dessinés) puis catégories Unicode. */
@Composable
fun EmojiKeyboard(onPick: (String) -> Unit, onBackspace: () -> Unit, modifier: Modifier = Modifier) {
    var tab by remember { mutableIntStateOf(BULLE_TAB) }
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().height(290.dp).background(scheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f)) {
                TabChip(selected = tab == BULLE_TAB, onClick = { tab = BULLE_TAB }) { BulleFace(Face.HAPPY, 24.dp) }
                CATEGORIES.forEachIndexed { i, c ->
                    TabChip(selected = tab == i, onClick = { tab = i }) { Text(c.icon, fontSize = 20.sp) }
                }
            }
            IconButton(onClick = onBackspace) { Icon(Icons.AutoMirrored.Filled.Backspace, "Effacer") }
        }
        if (tab == BULLE_TAB) {
            LazyVerticalGrid(GridCells.Adaptive(64.dp), Modifier.fillMaxWidth().weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
                itemsIndexed(Face.entries) { i, f ->
                    var play by remember { mutableIntStateOf(0) }
                    // petite vague à l'ouverture : chaque smiley joue son mouvement l'un après l'autre
                    LaunchedEffect(Unit) { delay(i * 70L); play++ }
                    Box(
                        Modifier.padding(4.dp).clip(RoundedCornerShape(14.dp))
                            .clickable { play++; onPick(f.unicode) }.padding(6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedBulleFace(f, 46.dp, play = play)
                    }
                }
            }
        } else {
            LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxWidth().weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) {
                items(CATEGORIES[tab].items) { e ->
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable { onPick(e) }, contentAlignment = Alignment.Center) {
                        Text(e, fontSize = 26.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabChip(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier.padding(horizontal = 2.dp).size(36.dp).clip(CircleShape).clickable(onClick = onClick),
    ) { Box(contentAlignment = Alignment.Center) { content() } }
}
