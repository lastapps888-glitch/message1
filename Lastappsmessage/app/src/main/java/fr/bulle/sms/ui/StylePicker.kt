package fr.bulle.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Choix du style. Affiché au premier lancement ([firstRun]) puis depuis le menu ⋮.
 * Un toucher applique tout de suite le style : l'écran lui-même change pour servir d'aperçu.
 */
@Composable
fun StylePickerScreen(current: AppStyle, firstRun: Boolean, onPick: (AppStyle) -> Unit, onDone: () -> Unit) {
    Scaffold(
        topBar = {
            StyledTopAppBar(
                title = { Text(if (firstRun) "Bienvenue" else "Style de l'application") },
                navigationIcon = {
                    if (!firstRun) IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                },
            )
        },
        bottomBar = {
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding()) {
                Text(if (firstRun) "Continuer" else "Terminé")
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Text(
                "Choisissez l'apparence de vos messages.",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
            Text(
                "Vous pourrez la changer à tout moment : menu ⋮ → Style de l'application. Le clavier Lastappsmessage suit le même style.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(10.dp))
            AppStyle.entries.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { StyleCard(it, it == current, { onPick(it) }, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun StyleCard(style: AppStyle, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val spec = remember(style) { styleSpec(style) }
    val dark = isSystemInDarkTheme()
    val sc = spec.scheme(dark)
    val cur = MaterialTheme.colorScheme
    val frame = RoundedCornerShape(16.dp)

    Column(
        modifier.clip(frame)
            .border(if (selected) 3.dp else 1.dp, if (selected) cur.primary else cur.onSurfaceVariant.copy(alpha = 0.35f), frame)
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        // mini-écran de conversation dans le style concerné
        Column(Modifier.fillMaxWidth().height(172.dp).clip(RoundedCornerShape(10.dp)).background(sc.background)) {
            val grad = spec.barGradient(dark)
            Box(
                Modifier.fillMaxWidth().height(26.dp)
                    .background(if (grad != null) glassBrush(grad) else SolidColor(if (spec.bar == BarKind.LARGE) sc.background else sc.surface)),
                contentAlignment = if (spec.bar == BarKind.CENTER) Alignment.Center else Alignment.CenterStart,
            ) {
                Text(
                    "Léa", fontSize = if (spec.bar == BarKind.LARGE) 13.sp else 11.sp, fontWeight = FontWeight.Bold,
                    color = sc.onSurface, modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            Column(Modifier.weight(1f).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniBubble(style, "Tu viens ce soir ?", out = false)
                MiniBubble(style, "Oui, à 20h !", out = true)
                MiniBubble(style, "Super 😊", out = false)
            }
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp).height(18.dp)
                    .clip(RoundedCornerShape((spec.inputRadius * 0.6f).coerceAtMost(9.dp)))
                    .background(sc.surfaceVariant),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(style.label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Default.CheckCircle, "Choisi", tint = cur.primary, modifier = Modifier.size(20.dp))
        }
        Text(style.blurb, style = MaterialTheme.typography.bodySmall, color = cur.onSurfaceVariant)
    }
}

@Composable
private fun MiniBubble(style: AppStyle, text: String, out: Boolean) {
    val spec = remember(style) { styleSpec(style) }
    val dark = isSystemInDarkTheme()
    val sc = spec.scheme(dark)
    val bg = if (out) spec.outBubble(dark) ?: sc.primaryContainer else sc.surfaceVariant
    val fg = if (out) spec.outText(dark) ?: sc.onPrimaryContainer else sc.onSurface
    val r = (spec.bubbleRadius * 0.6f).coerceAtLeast(2.dp)
    val t = (spec.tailRadius * 0.6f).coerceAtLeast(1.dp)
    val shape = RoundedCornerShape(r, r, if (out) t else r, if (out) r else t)
    val border = spec.bubbleBorder(dark)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (out) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier.clip(shape).background(bg)
                .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
                .padding(horizontal = 7.dp, vertical = 3.dp),
        ) { Text(text, fontSize = 9.sp, color = fg) }
    }
}
