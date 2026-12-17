package fr.bulle.sms.keyboard

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import fr.bulle.sms.ui.BulleTheme
import fr.bulle.sms.ui.LocalStyle
import fr.bulle.sms.ui.EmojiKeyboard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QUICK = listOf("😂", "❤️", "👍", "😊", "🙏", "🔥")

@Composable
fun KeyboardView(s: BulleImeService) {
    BulleTheme(s.style) {
        val dark = isSystemInDarkTheme()
        val kc = LocalStyle.current.keys(dark)
        Column(
            Modifier.fillMaxWidth()
                .background(kc.board)
                .padding(horizontal = 2.dp)
                .padding(top = 2.dp, bottom = 6.dp),
        ) {
            if (s.layer != Layer.EMOJI) Strip(s)
            when (s.layer) {
                Layer.LETTERS -> Letters(s)
                Layer.SYMBOLS -> Symbols(s)
                Layer.EMOJI -> Emojis(s)
            }
        }
    }
}

/** Bandeau du haut : propositions du glissement, variantes accentuées (appui long), sinon emojis rapides. */
@Composable
private fun Strip(s: BulleImeService) {
    val swipe = s.swipeAlts
    val alts = s.accents
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        (swipe ?: alts ?: QUICK).forEachIndexed { i, item ->
            Box(
                Modifier.weight(1f).fillMaxHeight().clickable {
                    when {
                        swipe != null -> s.replaceSwipe(item)
                        alts != null -> s.pickAccent(item)
                        else -> s.commit(item)
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    item,
                    fontSize = if (item.length <= 2) 22.sp else 15.sp,
                    fontWeight = if (swipe != null && i == 0) androidx.compose.ui.text.font.FontWeight.Bold else null,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun Letters(s: BulleImeService) {
    val up = s.shift != Shift.OFF
    val lay = s.layout
    SwipeArea(s) {
        lay.rows.forEachIndexed { r, row ->
            val pad = lay.pads[r]
            Row(Modifier.fillMaxWidth()) {
                if (r == 2) {
                    Key(
                        label = when (s.shift) { Shift.OFF -> "⇧"; Shift.ONCE -> "⬆"; Shift.CAPS -> "⇪" },
                        weight = pad, special = true, onLong = { s.cycleShift(doubleTap = true) },
                    ) { s.cycleShift() }
                } else if (pad > 0f) {
                    Spacer(Modifier.weight(pad))
                }
                row.forEach { LetterKey(s, it, up) }
                if (r == 2) {
                    Key("⌫", weight = 10f - pad - row.length, special = true, repeat = true) { s.backspace() }
                } else if (pad > 0f) {
                    Spacer(Modifier.weight(pad))
                }
            }
        }
    }
    BottomRow(s, left = "?123") { s.layer = Layer.SYMBOLS }
}

/**
 * Zone des lettres : repère un tracé du doigt (saisie par glissement) sans gêner les simples touches.
 * Un appui qui ne bouge pas reste une touche normale ; dès que le doigt s'éloigne, on suit le tracé
 * et, au relâchement, le mot le plus probable est inséré.
 */
@Composable
private fun SwipeArea(s: BulleImeService, content: @Composable ColumnScope.() -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val sz by rememberUpdatedState(size)
    val trail = remember { mutableStateListOf<Offset>() }
    val color = MaterialTheme.colorScheme.secondary

    Column(
        Modifier
            .onSizeChanged { size = it }
            .drawWithContent {
                drawContent()
                for (i in 1 until trail.size) {
                    drawLine(color.copy(alpha = 0.6f), trail[i - 1], trail[i], strokeWidth = 12f, cap = StrokeCap.Round)
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val unit = sz.width / 10f
                    if (unit <= 0f || sz.height <= 0) return@awaitEachGesture
                    val lay = s.layout
                    val rowH = sz.height / 3f
                    val row = (down.position.y / rowH).toInt().coerceIn(0, 2)
                    val xu = down.position.x / unit
                    // le geste doit démarrer sur une lettre (pas sur ⇧ ni ⌫)
                    if (xu < lay.pads[row] || xu > lay.pads[row] + lay.rows[row].length) return@awaitEachGesture

                    val path = arrayListOf(down.position)
                    var swiping = false
                    val slop = 22.dp.toPx()
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            if (swiping) {
                                ch.consume()
                                val pts = path.map { it / unit }
                                s.commitSwipe(s.decodeSwipe(pts, rowH / unit))
                            }
                            break
                        }
                        path += ch.position
                        if (!swiping && (ch.position - down.position).getDistance() > slop) {
                            swiping = true
                            trail.addAll(path)
                        }
                        if (swiping) {
                            ch.consume()
                            trail += ch.position
                            if (trail.size > 300) trail.removeAt(0)
                        }
                    }
                    trail.clear()
                }
            },
        content = content,
    )
}

@Composable
private fun RowScope.LetterKey(s: BulleImeService, c: Char, up: Boolean) {
    val alts = s.layout.accents[c]
    Key(
        label = if (up) c.uppercase() else c.toString(),
        onLong = alts?.let { list -> { s.accents = list } },
    ) { s.type(c.toString()) }
}

@Composable
private fun Symbols(s: BulleImeService) {
    Row(Modifier.fillMaxWidth()) { "1234567890".forEach { c -> Key(c.toString()) { s.commit(c.toString()) } } }
    Row(Modifier.fillMaxWidth()) { "@#€_&-+()/".forEach { c -> Key(c.toString()) { s.commit(c.toString()) } } }
    Row(Modifier.fillMaxWidth()) {
        Key("=", weight = 1.5f, special = true) { s.commit("=") }
        "*\"':;!?".forEach { c -> Key(c.toString()) { s.commit(c.toString()) } }
        Key("⌫", weight = 1.5f, special = true, repeat = true) { s.backspace() }
    }
    BottomRow(s, left = "ABC") { s.layer = Layer.LETTERS }
}

@Composable
private fun Emojis(s: BulleImeService) {
    EmojiKeyboard(onPick = { s.commit(it) }, onBackspace = { s.backspace() }, modifier = Modifier.height(240.dp))
    Row(Modifier.fillMaxWidth()) {
        Key("ABC", weight = 1.5f, special = true) { s.layer = Layer.LETTERS }
        Key("espace", weight = 5f, fontSize = 14.sp) { s.space() }
        Key(s.enterLabel, weight = 1.5f, accent = true) { s.enter() }
    }
}

@Composable
private fun BottomRow(s: BulleImeService, left: String, onLeft: () -> Unit) {
    Row(Modifier.fillMaxWidth()) {
        Key(left, weight = 1.5f, special = true, fontSize = 15.sp, onClick = onLeft)
        Key(",", onLong = { s.nextLayout() }) { s.commit(",") }
        Key("☺", special = true) { s.layer = Layer.EMOJI }
        Key(s.layout.label, weight = 4f, fontSize = 13.sp, onLong = { s.showPicker() }) { s.space() }
        Key(".") { s.commit(".") }
        Key(s.enterLabel, weight = 1.5f, accent = true) { s.enter() }
    }
}

@Composable
private fun RowScope.Key(
    label: String,
    weight: Float = 1f,
    special: Boolean = false,
    accent: Boolean = false,
    repeat: Boolean = false,
    fontSize: TextUnit = 21.sp,
    onLong: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLong)
    val dark = isSystemInDarkTheme()
    var pressed by remember { mutableStateOf(false) }

    val spec = LocalStyle.current
    val kc = spec.keys(dark)
    val shape = RoundedCornerShape(spec.keyRadius)
    val base = when {
        accent -> kc.accent
        special -> kc.special
        else -> kc.key
    }
    val fill = if (pressed) base.copy(alpha = 0.6f) else base
    val ink = if (accent) kc.accentInk else kc.ink
    val edge = spec.keyBorder(dark)

    Box(
        Modifier.weight(weight).padding(2.dp).height(48.dp)
            .then(
                if (spec.keyShadow) {
                    // iPhone : petit rebord sombre sous chaque touche
                    Modifier.drawBehind {
                        drawRoundRect(
                            Color.Black.copy(alpha = 0.28f),
                            topLeft = Offset(0f, 1.5.dp.toPx()), size = size,
                            cornerRadius = CornerRadius(spec.keyRadius.toPx()),
                        )
                    }
                } else Modifier,
            )
            .clip(shape)
            .background(
                if (spec.keyGloss) Brush.verticalGradient(listOf(fill, androidx.compose.ui.graphics.lerp(fill, Color.Black, 0.10f)))
                else SolidColor(fill),
            )
            .then(if (edge != null) Modifier.border(1.dp, edge, shape) else Modifier)
            .pointerInput(repeat) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (repeat) {
                            click()
                            val job = scope.launch {
                                delay(380)
                                while (true) { click(); delay(45) }
                            }
                            tryAwaitRelease()
                            job.cancel()
                        } else {
                            tryAwaitRelease()
                        }
                        pressed = false
                    },
                    onTap = { if (!repeat) click() },
                    onLongPress = { long?.invoke() },
                )
            },
        contentAlignment = Alignment.Center,
    ) { Text(label, color = ink, fontSize = fontSize) }
}
