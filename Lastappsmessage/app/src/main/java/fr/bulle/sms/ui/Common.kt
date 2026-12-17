package fr.bulle.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.bulle.sms.data.Contacts
import fr.bulle.sms.data.ContactShare
import fr.bulle.sms.data.Drawing
import fr.bulle.sms.data.Msg
import fr.bulle.sms.data.Place
import fr.bulle.sms.data.St
import fr.bulle.sms.data.isVideo
import fr.bulle.sms.data.Wire
import fr.bulle.sms.data.isAudio
import fr.bulle.sms.data.isImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Nom du contact si connu, sinon le numéro. */
@Composable
fun rememberName(address: String): String {
    val ctx = LocalContext.current
    val n by produceState(initialValue = address, key1 = address) {
        value = withContext(Dispatchers.IO) { Contacts.name(ctx, address) } ?: address
    }
    return n
}

@Composable
fun Avatar(name: String, size: Dp = 48.dp) {
    val spec = LocalStyle.current
    val palette = spec.avatarPalette ?: listOf(
        Color(0xFF2D6A8F), Color(0xFFB4533C), Color(0xFF5B8C5A),
        Color(0xFF8A5BA8), Color(0xFFC2851D), Color(0xFF3F7F7B),
    )
    val c = palette[(name.hashCode() and 0x7FFFFFFF) % palette.size]
    if (spec.personIconForNumbers && name.none { it.isLetter() }) {
        // Samsung : numéro inconnu = rond gris avec une silhouette
        Box(
            Modifier.size(size).clip(spec.avatarShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                androidx.compose.material.icons.Icons.Default.Person, null,
                Modifier.size(size * 0.5f), MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    if (spec.avatarFrame) {
        // Windows 7 : photo de profil carrée, liseré blanc brillant et cadre gris-bleu
        Box(
            Modifier.size(size).background(Color.White)
                .border(1.dp, Color(0xFF7F9DB9)).padding(2.dp).background(c),
            contentAlignment = Alignment.Center,
        ) {
            val initial = name.firstOrNull { it.isLetter() }?.uppercase() ?: "#"
            Text(initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
        }
        return
    }
    Box(Modifier.size(size).clip(spec.avatarShape).background(c), contentAlignment = Alignment.Center) {
        val initial = name.firstOrNull { it.isLetter() }?.uppercase() ?: "#"
        Text(initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
    }
}

fun listTime(ts: Long): String {
    val z = ZoneId.systemDefault()
    val d = Instant.ofEpochMilli(ts).atZone(z)
    val today = LocalDate.now(z)
    return when {
        d.toLocalDate() == today -> d.format(DateTimeFormatter.ofPattern("HH:mm"))
        d.toLocalDate().isAfter(today.minusDays(7)) -> d.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        else -> d.format(DateTimeFormatter.ofPattern("dd/MM/yy"))
    }
}

fun dayLabel(ts: Long): String {
    val z = ZoneId.systemDefault()
    val d = Instant.ofEpochMilli(ts).atZone(z).toLocalDate()
    val today = LocalDate.now(z)
    return when (d) {
        today -> "Aujourd'hui"
        today.minusDays(1) -> "Hier"
        else -> d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()))
            .replaceFirstChar { it.uppercase() }
    }
}

fun hourMinute(ts: Long): String =
    Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

fun fmtDur(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(1)
    return "%d:%02d".format(s / 60, s % 60)
}

fun snippet(m: Msg): String {
    val who = if (m.status == St.SCHEDULED) "⏰ Programmé : " else if (m.outgoing) "Vous : " else ""
    val what = when {
        m.isAudio -> Wire.VOICE
        Drawing.decode(m.body) != null -> Drawing.LABEL
        Place.decode(m.body) != null -> Place.LABEL
        ContactShare.decode(m.body) != null -> ContactShare.LABEL
        m.isVideo -> "🎬 Vidéo"
        m.isImage -> if (m.body.isBlank()) Wire.PHOTO else "📷 ${m.body}"
        else -> m.body
    }
    return who + what
}
