package fr.bulle.sms.ui

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale

/** « jeu. 18 déc. 20:00 » : date d'envoi d'un message programmé. */
fun schedLabel(ts: Long): String = SimpleDateFormat("EEE d MMM HH:mm", Locale.FRANCE).format(Date(ts))

/** Surligne [q] dans [text] (recherche dans la conversation). */
fun highlighted(text: String, q: String): AnnotatedString {
    if (q.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        var i = 0
        while (true) {
            val j = text.indexOf(q, i, ignoreCase = true)
            if (j < 0) { append(text.substring(i)); break }
            append(text.substring(i, j))
            withStyle(SpanStyle(background = Color(0xFFFFE082), color = Color.Black)) { append(text.substring(j, j + q.length)) }
            i = j + q.length
        }
    }
}

/** Champ de recherche affiché à la place du titre de la conversation. */
@Composable
fun SearchField(query: String, onQuery: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TextField(
        value = query, onValueChange = onQuery, singleLine = true,
        placeholder = { Text("Rechercher dans la conversation") },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}

/** Carte d'un contact partagé : « Ajouter aux contacts » et « Appeler ». */
@Composable
fun ContactCard(name: String, phone: String, ink: Color) {
    val ctx = LocalContext.current
    Column(Modifier.width(220.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(name, 44.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(name, color = ink, fontWeight = FontWeight.SemiBold)
                Text(phone, color = ink.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
            }
        }
        Row {
            TextButton(onClick = {
                val i = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
                    .putExtra(ContactsContract.Intents.Insert.NAME, name)
                    .putExtra(ContactsContract.Intents.Insert.PHONE, phone)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { ctx.startActivity(i) }
            }) { Text("Ajouter", color = ink) }
            TextButton(onClick = {
                runCatching {
                    ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }) { Text("Appeler", color = ink) }
        }
    }
}

/** Vignette d'une mini-vidéo : image + bouton lecture ; un toucher ouvre le lecteur vidéo du téléphone. */
@Composable
fun VideoThumb(path: String, durationMs: Long) {
    val ctx = LocalContext.current
    val thumb by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val r = MediaMetadataRetriever()
                r.setDataSource(path)
                val b = r.getFrameAtTime(0)
                r.release()
                b?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        Modifier.width(220.dp).aspectRatio(4f / 3f).clip(RoundedCornerShape(12.dp)).background(Color.Black)
            .clickable {
                runCatching {
                    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", File(path))
                    ctx.startActivity(
                        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Icon(Icons.Default.PlayCircle, "Lire la vidéo", Modifier.size(52.dp), Color.White)
        if (durationMs > 0) {
            val s = (durationMs / 1000).toInt()
            Text(
                "%d:%02d".format(s / 60, s % 60), color = Color.White, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
            )
        }
    }
}

/** Choix de l'heure d'envoi : raccourcis (1 h, ce soir, demain) ou date + heure au choix. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleDialog(onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val ctx = LocalContext.current
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val today = LocalDate.now(zone)
    fun at(d: LocalDate, h: Int, m: Int = 0) = LocalDateTime.of(d, LocalTime.of(h, m)).atZone(zone).toInstant().toEpochMilli()

    var stage by remember { mutableIntStateOf(0) }
    var pickedDate by remember { mutableStateOf<LocalDate?>(null) }
    val startOfTodayUtc = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = startOfTodayUtc,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= startOfTodayUtc
        },
    )
    val nextHour = LocalTime.now(zone).plusHours(1)
    val timeState = rememberTimePickerState(initialHour = nextHour.hour, initialMinute = 0, is24Hour = true)

    val tonight = at(today, 20)
    val tonightOk = tonight > now + 60_000L

    when (stage) {
        0 -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Envoyer plus tard") },
            text = {
                Column {
                    @Composable
                    fun Option(label: String, onClick: () -> Unit) {
                        Text(label, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp))
                    }
                    Option("Dans 1 heure") { onPick(now + 3_600_000L) }
                    Option(if (tonightOk) "Ce soir à 20 h" else "Demain à 20 h") {
                        onPick(if (tonightOk) tonight else at(today.plusDays(1), 20))
                    }
                    Option("Demain à 8 h") { onPick(at(today.plusDays(1), 8)) }
                    Option("Choisir la date et l'heure…") { stage = 1 }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
        )

        1 -> DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let {
                        pickedDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        stage = 2
                    }
                }) { Text("Suivant") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
        ) { DatePicker(state = dateState) }

        else -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Heure d'envoi") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val t = at(pickedDate ?: today, timeState.hour, timeState.minute)
                    if (t < System.currentTimeMillis() + 60_000L) {
                        Toast.makeText(ctx, "Choisissez une heure dans le futur.", Toast.LENGTH_SHORT).show()
                    } else onPick(t)
                }) { Text("Programmer") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
        )
    }
}
