package fr.bulle.sms.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.bulle.sms.data.DStroke
import fr.bulle.sms.data.Drawing
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Trace [strokes] ; [budget] = nombre de points visibles (pour rejouer le dessin trait par trait). */
fun DrawScope.drawDrawing(strokes: List<DStroke>, budget: Int = Int.MAX_VALUE) {
    var left = budget
    val w = size.width
    val h = size.height
    for (s in strokes) {
        if (left <= 0) break
        val n = minOf(s.pts.size, left)
        left -= n
        val sw = Drawing.WIDTHS[s.width] * w
        val col = Color(Drawing.COLORS[s.color])
        if (n == 1) {
            drawCircle(col, sw / 2f, Offset(s.pts[0].first * w, s.pts[0].second * h))
            continue
        }
        val path = Path()
        path.moveTo(s.pts[0].first * w, s.pts[0].second * h)
        for (i in 1 until n - 1) {
            val mx = (s.pts[i].first + s.pts[i + 1].first) / 2f * w
            val my = (s.pts[i].second + s.pts[i + 1].second) / 2f * h
            path.quadTo(s.pts[i].first * w, s.pts[i].second * h, mx, my)
        }
        path.lineTo(s.pts[n - 1].first * w, s.pts[n - 1].second * h)
        drawPath(path, col, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Écran de dessin : on trace au doigt, on choisit la couleur et l'épaisseur, on envoie. */
@Composable
fun DrawScreen(onClose: () -> Unit, onSend: (List<DStroke>) -> Unit, background: android.graphics.Bitmap? = null) {
    val strokes = remember { mutableStateListOf<DStroke>() }
    val current = remember { mutableStateListOf<Pair<Float, Float>>() }
    var color by remember { mutableIntStateOf(0) }
    var width by remember { mutableIntStateOf(1) }
    val scheme = MaterialTheme.colorScheme
    val bgImage = remember(background) { background?.asImageBitmap() }

    Scaffold(
        topBar = {
            StyledTopAppBar(
                title = { Text(if (background != null) "Dessiner sur la photo" else "Dessin") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Fermer") } },
                actions = {
                    TextButton(onClick = { onSend(strokes.toList()) }, enabled = strokes.isNotEmpty()) { Text("Envoyer") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val cw = minOf(maxWidth, maxHeight * Drawing.RATIO)
                val shape = RoundedCornerShape(12.dp)
                Canvas(
                    Modifier.size(cw, cw / Drawing.RATIO).clip(shape).background(Color.White)
                        .border(1.dp, scheme.onSurfaceVariant.copy(alpha = 0.4f), shape)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                down.consume()
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                current.clear()
                                current.add((down.position.x / w).coerceIn(0f, 1f) to (down.position.y / h).coerceIn(0f, 1f))
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) break
                                    val p = (ch.position.x / w).coerceIn(0f, 1f) to (ch.position.y / h).coerceIn(0f, 1f)
                                    val last = current.last()
                                    if (abs(p.first - last.first) + abs(p.second - last.second) > 0.004f) current.add(p)
                                    ch.consume()
                                }
                                if (current.isNotEmpty()) strokes.add(DStroke(color, width, current.toList()))
                                current.clear()
                            }
                        },
                ) {
                    bgImage?.let {
                        drawImage(it, dstSize = androidx.compose.ui.unit.IntSize(size.width.roundToInt(), size.height.roundToInt()))
                    }
                    drawDrawing(strokes.toList())
                    if (current.isNotEmpty()) drawDrawing(listOf(DStroke(color, width, current.toList())))
                }
            }

            Spacer(Modifier.height(12.dp))
            // couleurs
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Drawing.COLORS.forEachIndexed { i, c ->
                    Box(
                        Modifier.size(if (i == color) 34.dp else 28.dp).clip(CircleShape).background(Color(c))
                            .border(if (i == color) 3.dp else 1.dp, if (i == color) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.5f), CircleShape)
                            .clickable { color = i },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            // épaisseurs, annuler, tout effacer
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Drawing.WIDTHS.forEachIndexed { i, wv ->
                        Box(
                            Modifier.padding(end = 8.dp).size(40.dp).clip(CircleShape)
                                .background(if (i == width) scheme.primaryContainer else Color.Transparent)
                                .clickable { width = i },
                            contentAlignment = Alignment.Center,
                        ) { Box(Modifier.size((wv * 320f).dp.coerceAtLeast(5.dp)).clip(CircleShape).background(scheme.onSurface)) }
                    }
                }
                Row {
                    IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }, enabled = strokes.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Undo, "Annuler le dernier trait")
                    }
                    IconButton(onClick = { strokes.clear() }, enabled = strokes.isNotEmpty()) {
                        Icon(Icons.Default.Delete, "Tout effacer")
                    }
                }
            }
        }
    }
}

// dessins déjà rejoués pendant cette session (pour ne pas les rejouer à chaque défilement)
private val played = HashSet<Long>()

/**
 * Dessin reçu ou envoyé, dans une bulle : il se redessine trait par trait la première fois
 * (si le message est récent), et un toucher le rejoue.
 */
@Composable
fun DrawingView(id: Long, timestamp: Long, strokes: List<DStroke>) {
    val total = remember(strokes) { strokes.sumOf { it.pts.size } }
    val recent = System.currentTimeMillis() - timestamp < 10 * 60_000L
    val progress = remember(id) { Animatable(if (id in played || !recent) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val millis = (total * 9L).coerceIn(1200L, 6000L).toInt()

    LaunchedEffect(id) {
        if (progress.value < 1f) {
            played.add(id)
            progress.animateTo(1f, tween(millis, easing = LinearEasing))
        }
    }
    Box(
        Modifier.width(220.dp).aspectRatio(Drawing.RATIO).clip(RoundedCornerShape(12.dp)).background(Color.White)
            .clickable {
                scope.launch {
                    progress.snapTo(0f)
                    progress.animateTo(1f, tween(millis, easing = LinearEasing))
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawDrawing(strokes, (progress.value * total).roundToInt()) }
        if (progress.value >= 1f) {
            Icon(
                Icons.Default.Replay, "Rejouer",
                Modifier.align(Alignment.BottomEnd).padding(6.dp).size(20.dp),
                Color(0xFF777777),
            )
        }
    }
}

/** Carte de position partagée : dessin de plan stylisé (pas de réseau) ; un toucher ouvre l'appli Cartes. */
@Composable
fun PlaceCard(lat: Double, lon: Double, ink: Color) {
    val ctx = LocalContext.current
    fun open() {
        val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon(Position)")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(geo) }.onFailure {
            runCatching {
                ctx.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$lat,$lon")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
    Column(Modifier.width(220.dp).clip(RoundedCornerShape(12.dp)).clickable { open() }) {
        Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Color(0xFFE6EDE3))
                drawCircle(Color(0xFFCFE5C4), size.width * 0.2f, Offset(size.width * 0.82f, size.height * 0.85f))
                drawLine(Color.White, Offset(0f, size.height * 0.7f), Offset(size.width, size.height * 0.35f), 16f)
                drawLine(Color.White, Offset(size.width * 0.3f, 0f), Offset(size.width * 0.56f, size.height), 11f)
                drawLine(Color.White, Offset(0f, size.height * 0.2f), Offset(size.width, size.height * 0.12f), 8f)
                drawLine(Color(0xFFD9DFD5), Offset(size.width * 0.7f, 0f), Offset(size.width * 0.74f, size.height), 4f)
            }
            Icon(Icons.Default.LocationOn, null, Modifier.size(44.dp), Color(0xFFE53935))
        }
        Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
            Text("Position partagée", color = ink, fontWeight = FontWeight.SemiBold)
            Text(
                String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon),
                color = ink.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall,
            )
            Text("Ouvrir dans Cartes", color = ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}
