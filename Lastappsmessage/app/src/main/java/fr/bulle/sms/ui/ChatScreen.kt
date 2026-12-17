package fr.bulle.sms.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image as ImageIcon
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.bulle.sms.data.isVideo
import kotlinx.coroutines.launch
import fr.bulle.sms.data.Msg
import fr.bulle.sms.data.Reaction
import fr.bulle.sms.data.St
import fr.bulle.sms.data.Wire
import fr.bulle.sms.data.isAudio
import fr.bulle.sms.data.isImage
import fr.bulle.sms.media.ImageUtil
import fr.bulle.sms.media.Player
import fr.bulle.sms.media.VoiceRecorder
import fr.bulle.sms.telephony.Notifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val QUICK_REACTIONS = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

private sealed interface Row2 {
    data class Header(val label: String) : Row2
    data class Item(val m: Msg, val lastInGroup: Boolean = true, val iosStatus: String? = null) : Row2
}

/**
 * [ios] : façon iMessage, un en-tête « jour + heure » s'ajoute après une heure de silence,
 * et le dernier message envoyé porte son état (« Distribué »…).
 */
private fun buildRows(messages: List<Msg>, ios: Boolean): List<Row2> {
    val out = ArrayList<Row2>()
    var last = ""
    var lastTs = 0L
    val lastOutId = messages.lastOrNull { it.outgoing }?.id
    messages.forEachIndexed { i, m ->
        val d = dayLabel(m.timestamp)
        val gap = ios && lastTs != 0L && m.timestamp - lastTs > 60 * 60 * 1000L
        if (d != last || gap) {
            out.add(Row2.Header(if (ios) "$d ${stampOf(m)}" else d))
            last = d
        }
        val next = messages.getOrNull(i + 1)
        val lastInGroup = next == null || next.outgoing != m.outgoing ||
            dayLabel(next.timestamp) != d || next.timestamp - m.timestamp > 2 * 60 * 1000L
        val status = if (ios && m.id == lastOutId) {
            when (m.status) {
                St.DELIVERED -> "Distribué"
                St.SENT -> "Envoyé"
                St.FAILED -> "Non distribué"
                else -> "Envoi…"
            }
        } else null
        out.add(Row2.Item(m, lastInGroup, status))
        lastTs = m.timestamp
    }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(address: String, vm: MainVm, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val key = remember(address) { Wire.key(address) }
    val messages by remember(key) { vm.thread(key) }.collectAsState(initial = emptyList())
    val reactions by remember(key) { vm.reactions(key) }.collectAsState(initial = emptyMap())
    val name = rememberName(address)

    var replyTo by remember { mutableStateOf<Msg?>(null) }
    var sheetFor by remember { mutableStateOf<Msg?>(null) }
    var draft by remember { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }

    var emojiOpen by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    BackHandler { if (emojiOpen) emojiOpen = false else onBack() }

    DisposableEffect(key) {
        Notifier.openKey = key
        onDispose { Notifier.openKey = null; Player.stop() }
    }
    LaunchedEffect(key, messages.size) { vm.markRead(key) }

    val spec = LocalStyle.current
    var chatMenu by remember { mutableStateOf(false) }
    val iosMode = spec.timeStyle == TimeStyle.IOS
    val rows = remember(messages, iosMode) { buildRows(messages, iosMode) }
    val listState = rememberLazyListState()

    // --- Recherche dans la conversation ---
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var matchPos by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.activity.compose.BackHandler(enabled = searching) { searching = false; query = "" }
    val matches = remember(rows, query) {
        if (query.isBlank()) emptyList() else rows.mapIndexedNotNull { i, r ->
            if (r is Row2.Item && r.m.body.contains(query, ignoreCase = true) &&
                fr.bulle.sms.data.Drawing.decode(r.m.body) == null &&
                fr.bulle.sms.data.Place.decode(r.m.body) == null &&
                fr.bulle.sms.data.ContactShare.decode(r.m.body) == null
            ) i else null
        }
    }
    LaunchedEffect(matches) { matchPos = matches.lastIndex.coerceAtLeast(0) }
    LaunchedEffect(matchPos, matches) {
        if (matches.isNotEmpty()) listState.animateScrollToItem(matches[matchPos.coerceIn(0, matches.lastIndex)])
    }
    LaunchedEffect(rows.size) { if (!searching && rows.isNotEmpty()) listState.animateScrollToItem(rows.lastIndex) }

    // --- Photo ---
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            vm.sendImage(address, uri, draft.trim(), replyTo)
            draft = ""; replyTo = null
        }
    }

    // --- Pièces jointes : menu Photo / Dessin / Position ---
    var attachOpen by remember { mutableStateOf(false) }
    var drawOpen by remember { mutableStateOf(false) }
    var placeFound by remember { mutableStateOf<android.location.Location?>(null) }
    var drawBg by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var scheduleOpen by remember { mutableStateOf(false) }
    var sharedContact by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var videoPath by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val annotScope = androidx.compose.runtime.rememberCoroutineScope()
    fun toast(t: String) = android.widget.Toast.makeText(ctx, t, android.widget.Toast.LENGTH_LONG).show()

    // photo choisie pour dessiner dessus
    val annotPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) annotScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                ImageUtil.compress(ctx, uri)?.let { ImageUtil.decodeSampled(it.path, 1280) }
                    ?.let { fr.bulle.sms.data.Drawing.cropToCanvas(it) }
            }
            if (bmp != null) { drawBg = bmp; drawOpen = true } else toast("Impossible d'ouvrir cette photo.")
        }
    }

    // contact choisi dans le carnet d'adresses
    val pickContact = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri != null) {
            val cr = ctx.contentResolver
            val cname = runCatching {
                cr.query(uri, arrayOf(android.provider.ContactsContract.Contacts.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null }
            }.getOrNull() ?: "Contact"
            val phones = runCatching {
                val data = android.net.Uri.withAppendedPath(uri, android.provider.ContactsContract.Contacts.Data.CONTENT_DIRECTORY)
                cr.query(
                    data, arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${android.provider.ContactsContract.Data.MIMETYPE}=?",
                    arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE), null,
                )?.use { c -> buildList { while (c.moveToNext()) c.getString(0)?.let { add(it) } } }.orEmpty().distinct()
            }.getOrDefault(emptyList())
            if (phones.isEmpty()) toast("Ce contact n'a pas de numéro de téléphone.") else sharedContact = cname to phones
        }
    }

    // mini-vidéo : l'appli caméra du téléphone filme quelques secondes en basse qualité
    val videoRec = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val f = videoPath?.let { java.io.File(it) }
        videoPath = null
        if (f != null) {
            if (res.resultCode == android.app.Activity.RESULT_OK) {
                if (!f.exists() || f.length() == 0L) {
                    res.data?.data?.let { u ->
                        runCatching { ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } } }
                    }
                }
                when {
                    !f.exists() || f.length() == 0L -> toast("Vidéo introuvable.")
                    f.length() > 300_000L -> {
                        toast("Vidéo trop lourde (${f.length() / 1024} Ko) : la limite d'un MMS est d'environ 300 Ko. Filmez quelques secondes de moins.")
                        f.delete()
                    }
                    else -> { vm.sendVideo(address, f, replyTo); replyTo = null }
                }
            } else f.delete()
        }
    }

    val startLocating: () -> Unit = {
        android.widget.Toast.makeText(ctx, "Recherche de votre position…", android.widget.Toast.LENGTH_SHORT).show()
        fr.bulle.sms.data.PlaceFinder.current(ctx) { loc ->
            if (loc != null) placeFound = loc
            else android.widget.Toast.makeText(ctx, "Position introuvable : activez la localisation du téléphone.", android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) startLocating()
        else android.widget.Toast.makeText(ctx, "Permission de localisation refusée.", android.widget.Toast.LENGTH_LONG).show()
    }

    // --- Message vocal (appui long sur le micro) ---
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val recorder = remember { VoiceRecorder(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { recorder.cancel() } }
    val replyRef = rememberUpdatedState(replyTo)
    LaunchedEffect(recording) {
        while (recording) {
            elapsed = SystemClock.elapsedRealtime() - startedAt
            delay(200)
        }
    }
    val micModifier = Modifier.pointerInput(Unit) {
        detectTapGestures(onPress = {
            if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                micPerm.launch(Manifest.permission.RECORD_AUDIO)
                return@detectTapGestures
            }
            if (!recorder.start()) return@detectTapGestures
            startedAt = SystemClock.elapsedRealtime(); elapsed = 0
            recording = true
            val released = tryAwaitRelease()
            recording = false
            val res = recorder.stop()
            if (res != null) {
                if (released) {
                    vm.sendVoice(address, res.first, res.second, replyRef.value)
                    replyTo = null
                } else res.first.delete()
            }
        })
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            StyledTopAppBar(
                title = {
                    if (searching) {
                        SearchField(query) { query = it }
                    } else if (spec.headerCentered) {
                        // iPhone : la photo au-dessus du nom
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Avatar(name, 34.dp)
                            Text(name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(name, 36.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (spec.headerChevron) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown, null,
                                    Modifier.size(22.dp), MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (searching) { searching = false; query = "" } else onBack() }) {
                        if (searching) Icon(Icons.Default.Close, "Fermer la recherche")
                        else if (spec.bar == BarKind.AERO) AeroBackGlyph()
                        else if (spec.headerCentered) Icon(Icons.Default.ArrowBackIosNew, "Retour")
                        else Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour")
                    }
                },
                actions = {
                    if (searching) {
                        if (query.isNotBlank()) {
                            Text(
                                if (matches.isEmpty()) "0/0" else "${matchPos + 1}/${matches.size}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        IconButton(onClick = { if (matches.isNotEmpty()) matchPos = (matchPos - 1 + matches.size) % matches.size }) {
                            Icon(Icons.Default.KeyboardArrowUp, "Résultat précédent")
                        }
                        IconButton(onClick = { if (matches.isNotEmpty()) matchPos = (matchPos + 1) % matches.size }) {
                            Icon(Icons.Default.KeyboardArrowDown, "Résultat suivant")
                        }
                    } else {
                        IconButton(onClick = { searching = true }) { Icon(Icons.Default.Search, "Rechercher") }
                    }
                    if (spec.callButton && !searching) {
                        Box {
                            IconButton(onClick = { chatMenu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                            DropdownMenu(expanded = chatMenu, onDismissRequest = { chatMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Appeler") },
                                    onClick = {
                                        chatMenu = false
                                        ctx.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_DIAL,
                                                android.net.Uri.parse("tel:" + address),
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            Composer(
                draft = draft, onDraft = { draft = it },
                replyTo = replyTo, onCancelReply = { replyTo = null },
                recording = recording, elapsedMs = elapsed,
                onSend = { vm.send(address, draft, replyTo); draft = ""; replyTo = null },
                onAttach = { attachOpen = true },
                onSchedule = { if (draft.isBlank()) toast("Écrivez d'abord le message à programmer.") else scheduleOpen = true },
                micModifier = micModifier,
                emojiOpen = emojiOpen,
                onToggleEmoji = {
                    if (emojiOpen) emojiOpen = false
                    else { keyboard?.hide(); focus.clearFocus(); emojiOpen = true }
                },
                onCloseEmoji = { emojiOpen = false },
                onEmoji = { draft += it },
                onBackspace = {
                    if (draft.isNotEmpty()) {
                        val cp = draft.codePointBefore(draft.length)
                        draft = draft.substring(0, draft.length - Character.charCount(cp))
                    }
                },
            )
        },
    ) { pad ->
        LazyColumn(
            state = listState,
            modifier = Modifier.padding(pad).fillMaxSize().aeroPanel(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
        ) {
            items(rows) { r ->
                when (r) {
                    is Row2.Header -> DateHeader(r.label)
                    is Row2.Item -> Bubble(
                        m = r.m,
                        lastInGroup = r.lastInGroup,
                        iosStatus = r.iosStatus,
                        highlight = if (searching) query else "",
                        reactions = reactions[r.m.id].orEmpty(),
                        onLong = { sheetFor = r.m },
                        onSwipeReply = { replyTo = r.m },
                        onRetry = { vm.retry(r.m.id) },
                    )
                }
            }
        }
    }

    if (attachOpen) {
        ModalBottomSheet(onDismissRequest = { attachOpen = false }) {
            ListItem(
                headlineContent = { Text("Photo") },
                leadingContent = { Icon(Icons.Default.ImageIcon, null) },
                modifier = Modifier.clickable {
                    attachOpen = false
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )
            ListItem(
                headlineContent = { Text("Photo + dessin") },
                supportingContent = { Text("Dessiner ou écrire sur une photo") },
                leadingContent = { Icon(Icons.Default.Brush, null) },
                modifier = Modifier.clickable {
                    attachOpen = false
                    annotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )
            ListItem(
                headlineContent = { Text("Dessin") },
                supportingContent = { Text("Les traits se redessinent chez le destinataire") },
                leadingContent = { Icon(Icons.Default.Brush, null) },
                modifier = Modifier.clickable { attachOpen = false; drawOpen = true },
            )
            ListItem(
                headlineContent = { Text("Mini-vidéo") },
                supportingContent = { Text("6 secondes en basse qualité, pour tenir dans un MMS") },
                leadingContent = { Icon(Icons.Default.Videocam, null) },
                modifier = Modifier.clickable {
                    attachOpen = false
                    val f = java.io.File(ctx.cacheDir, "video-${System.currentTimeMillis()}.mp4")
                    videoPath = f.path
                    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
                    val i = android.content.Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE)
                        .putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri)
                        .putExtra(android.provider.MediaStore.EXTRA_DURATION_LIMIT, 6)
                        .putExtra(android.provider.MediaStore.EXTRA_VIDEO_QUALITY, 0)
                        .putExtra(android.provider.MediaStore.EXTRA_SIZE_LIMIT, 290_000L)
                        .addFlags(android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { videoRec.launch(i) }.onFailure { videoPath = null; toast("Aucune appli caméra trouvée.") }
                },
            )
            ListItem(
                headlineContent = { Text("Position") },
                supportingContent = { Text("Envoie un lien de carte, lisible sur tout téléphone") },
                leadingContent = { Icon(Icons.Default.LocationOn, null) },
                modifier = Modifier.clickable {
                    attachOpen = false
                    if (fr.bulle.sms.data.PlaceFinder.hasPermission(ctx)) startLocating()
                    else locPerm.launch(
                        arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION,
                        ),
                    )
                },
            )
            ListItem(
                headlineContent = { Text("Contact") },
                supportingContent = { Text("Partager le nom et le numéro d'un contact") },
                leadingContent = { Icon(Icons.Default.Person, null) },
                modifier = Modifier.clickable { attachOpen = false; pickContact.launch(null) },
            )
            ListItem(
                headlineContent = { Text("Programmer l'envoi") },
                supportingContent = { Text("Envoie le message écrit à l'heure choisie (ou appui long sur Envoyer)") },
                leadingContent = { Icon(Icons.Default.Schedule, null) },
                modifier = Modifier.clickable {
                    attachOpen = false
                    if (draft.isBlank()) toast("Écrivez d'abord le message à programmer.") else scheduleOpen = true
                },
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (drawOpen) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { drawOpen = false; drawBg = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(Modifier.fillMaxSize()) {
                DrawScreen(
                    background = drawBg,
                    onClose = { drawOpen = false; drawBg = null },
                    onSend = { strokes ->
                        drawOpen = false
                        val bg = drawBg
                        if (bg != null) vm.sendAnnotatedPhoto(address, strokes, bg, replyTo)
                        else vm.sendDrawing(address, strokes, replyTo)
                        drawBg = null
                        replyTo = null
                    },
                )
            }
        }
    }

    if (scheduleOpen) {
        ScheduleDialog(
            onDismiss = { scheduleOpen = false },
            onPick = { whenMs ->
                scheduleOpen = false
                vm.schedule(address, draft, whenMs, replyTo)
                draft = ""; replyTo = null
                toast("Message programmé : ${schedLabel(whenMs)}")
            },
        )
    }

    sharedContact?.let { (cname, phones) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { sharedContact = null },
            title = { Text("Partager ce contact ?") },
            text = {
                Column {
                    Text("$cname sera envoyé à $name (nom et numéro). Choisissez le numéro à partager :")
                    Spacer(Modifier.height(8.dp))
                    phones.forEach { ph ->
                        androidx.compose.material3.TextButton(onClick = {
                            vm.send(address, fr.bulle.sms.data.ContactShare.encode(cname, ph), replyTo)
                            replyTo = null
                            sharedContact = null
                        }) { Text(ph) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { androidx.compose.material3.TextButton(onClick = { sharedContact = null }) { Text("Annuler") } },
        )
    }

    placeFound?.let { loc ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { placeFound = null },
            title = { Text("Partager votre position ?") },
            text = {
                Text(
                    "Votre position actuelle (précision d'environ ${loc.accuracy.toInt()} m) sera envoyée à $name " +
                        "dans un SMS, sous forme de lien de carte.",
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    vm.send(address, fr.bulle.sms.data.Place.encode(loc.latitude, loc.longitude), replyTo)
                    replyTo = null
                    placeFound = null
                }) { Text("Envoyer") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { placeFound = null }) { Text("Annuler") }
            },
        )
    }

    sheetFor?.let { m ->
        ModalBottomSheet(onDismissRequest = { sheetFor = null }) {
            val mine = reactions[m.id]?.firstOrNull { it.fromMe }?.emoji
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                QUICK_REACTIONS.forEach { e ->
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(if (e == mine) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { vm.react(m, e); sheetFor = null },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 26.sp) }
                }
            }
            if (m.status == St.SCHEDULED) {
                ListItem(
                    headlineContent = { Text("Envoyer maintenant") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.Send, null) },
                    modifier = Modifier.clickable { vm.sendScheduledNow(m); sheetFor = null },
                )
                ListItem(
                    headlineContent = { Text("Annuler l'envoi programmé") },
                    leadingContent = { Icon(Icons.Default.Delete, null) },
                    modifier = Modifier.clickable { vm.cancelScheduled(m); sheetFor = null },
                )
            }
            ListItem(
                headlineContent = { Text("Répondre") },
                leadingContent = { Icon(Icons.AutoMirrored.Filled.Reply, null) },
                modifier = Modifier.clickable { replyTo = m; sheetFor = null },
            )
            if (m.body.isNotBlank()) {
                ListItem(
                    headlineContent = { Text("Copier") },
                    leadingContent = { Icon(Icons.Default.ContentCopy, null) },
                    modifier = Modifier.clickable {
                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                        cm.setPrimaryClip(ClipData.newPlainText("message", m.body))
                        sheetFor = null
                    },
                )
            }
            ListItem(
                headlineContent = { Text("Supprimer") },
                leadingContent = { Icon(Icons.Default.Delete, null) },
                modifier = Modifier.clickable { vm.delete(m); sheetFor = null },
            )
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }
}

// ───────────────────────── Bulle de message ─────────────────────────

private fun stampOf(m: Msg): String =
    if (m.status == St.SCHEDULED) schedLabel(m.timestamp) else hourMinute(m.timestamp)

@Composable
private fun DateHeader(label: String) {
    val spec = LocalStyle.current
    val c = MaterialTheme.colorScheme
    when (spec.header) {
        HeaderKind.PLAIN -> Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        }
        HeaderKind.CHIP -> Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.clip(RoundedCornerShape(14.dp)).background(c.surfaceVariant).padding(horizontal = 12.dp, vertical = 4.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            }
        }
        HeaderKind.IOS -> Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                label, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = c.onSurfaceVariant,
            )
        }
        HeaderKind.RULE -> Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f), color = c.primary.copy(alpha = 0.35f))
            Text(label, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.labelMedium, color = c.primary)
            HorizontalDivider(Modifier.weight(1f), color = c.primary.copy(alpha = 0.35f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(
    m: Msg,
    lastInGroup: Boolean,
    iosStatus: String?,
    highlight: String,
    reactions: List<Reaction>,
    onLong: () -> Unit,
    onSwipeReply: () -> Unit,
    onRetry: () -> Unit,
) {
    val out = m.outgoing
    val scheme = MaterialTheme.colorScheme
    val spec = LocalStyle.current
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val bg = if (out) spec.outBubble(dark) ?: scheme.primaryContainer else scheme.surfaceVariant
    val fg = if (out) spec.outText(dark) ?: scheme.onPrimaryContainer else scheme.onSurface

    var dx by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val trigger = with(LocalDensity.current) { 64.dp.toPx() }
    val shown by animateFloatAsState(dx, animationSpec = if (dragging) snap() else spring(), label = "swipe")
    val swipeCb by rememberUpdatedState(onSwipeReply)

    Box(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false; if (dx > trigger) swipeCb(); dx = 0f },
                    onDragCancel = { dragging = false; dx = 0f },
                ) { _, d -> dx = (dx + d).coerceIn(0f, trigger * 1.4f) }
            },
    ) {
        if (shown > 8f) {
            Icon(
                Icons.AutoMirrored.Filled.Reply, null, tint = scheme.secondary,
                modifier = Modifier.align(Alignment.CenterStart).alpha((shown / trigger).coerceIn(0f, 1f)),
            )
        }
        Column(
            Modifier.align(if (out) Alignment.CenterEnd else Alignment.CenterStart)
                .offset { IntOffset(shown.roundToInt(), 0) },
            horizontalAlignment = if (out) Alignment.End else Alignment.Start,
        ) {
            val tail = spec.iosTail && lastInGroup
            val shape: androidx.compose.ui.graphics.Shape = if (spec.iosTail) {
                IosBubbleShape(out, spec.bubbleRadius, tail)
            } else {
                RoundedCornerShape(
                    topStart = spec.bubbleRadius, topEnd = spec.bubbleRadius,
                    bottomEnd = if (out) spec.tailRadius else spec.bubbleRadius,
                    bottomStart = if (out) spec.bubbleRadius else spec.tailRadius,
                )
            }
            val gloss = spec.bubbleGloss
            val tailPad = 7.dp
            val beside = spec.timeStyle == TimeStyle.BESIDE
            val sideNote = when (m.status) {
                St.QUEUED -> "En attente de réseau · "
                St.SCHEDULED -> "⏰ Programmé · "
                St.FAILED -> "Échec · "
                else -> ""
            }
            val sideTime: @Composable () -> Unit = {
                Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (out && (m.status == St.QUEUED || m.status == St.SENDING || m.status == St.FAILED)) {
                        StatusIcon(m.status, scheme.onSurfaceVariant)
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(sideNote + stampOf(m), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
            if (beside && out) sideTime()
            Surface(
                color = if (gloss) Color.Transparent else bg, contentColor = fg,
                shape = shape,
                shadowElevation = if (gloss) 1.dp else 0.dp,
                border = spec.bubbleBorder(dark)?.let { androidx.compose.foundation.BorderStroke(1.dp, it) },
                modifier = Modifier
                    .padding(
                        start = if (spec.iosTail && !out && !tail) tailPad else 0.dp,
                        end = if (spec.iosTail && out && !tail) tailPad else 0.dp,
                    )
                    .widthIn(max = if (beside) 250.dp else 300.dp)
                    .clip(shape)
                    .combinedClickable(onClick = { if (m.status == St.FAILED) onRetry() else onLong() }, onLongClick = onLong),
            ) {
                Column(
                    Modifier
                        .then(
                            if (gloss) Modifier.background(
                                Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(bg, Color.White, 0.6f), bg)),
                            ) else Modifier,
                        )
                        .padding(
                            start = 11.dp + (if (!out && tail) tailPad else 0.dp),
                            end = 11.dp + (if (out && tail) tailPad else 0.dp),
                            top = 7.dp, bottom = 7.dp,
                        ),
                ) {
                    m.replyPreview?.let { QuoteBlock(it, fg, scheme.secondary) }
                    val drawing = remember(m.body) { fr.bulle.sms.data.Drawing.decode(m.body) }
                    val place = remember(m.body) { fr.bulle.sms.data.Place.decode(m.body) }
                    val contact = remember(m.body) { fr.bulle.sms.data.ContactShare.decode(m.body) }
                    if (drawing != null) {
                        DrawingView(m.id, m.timestamp, drawing)
                    } else if (place != null) {
                        PlaceCard(place.first, place.second, fg)
                    } else if (contact != null) {
                        ContactCard(contact.first, contact.second, fg)
                    } else if (m.isVideo && m.mediaPath != null) {
                        VideoThumb(m.mediaPath, m.durationMs)
                    } else if (m.isImage && m.mediaPath != null) {
                        ChatImage(m.mediaPath)
                        if (m.body.isNotBlank()) Spacer(Modifier.height(4.dp))
                    }
                    if (m.isAudio && m.mediaPath != null) AudioChip(m, fg)
                    if (drawing == null && place == null && contact == null && m.body.isNotBlank()) Text(highlighted(m.body, highlight), color = fg)
                    if (spec.timeStyle == TimeStyle.INSIDE) {
                        Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                            val note = when (m.status) {
                                St.QUEUED -> "En attente de réseau · "
                                St.SCHEDULED -> "⏰ Programmé · "
                                St.FAILED -> "Échec, toucher pour réessayer · "
                                else -> ""
                            }
                            Text(
                                note + stampOf(m),
                                style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.65f),
                            )
                            if (out) {
                                Spacer(Modifier.width(4.dp))
                                StatusIcon(m.status, fg.copy(alpha = 0.65f))
                            }
                        }
                    }
                }
            }
            if (beside && !out) sideTime()
            }
            val failNote = when (m.status) {
                St.QUEUED -> "En attente de réseau"
                St.SCHEDULED -> "⏰ Programmé"
                St.FAILED -> "Échec, toucher pour réessayer"
                else -> null
            }
            if (spec.timeStyle == TimeStyle.BELOW && (lastInGroup || failNote != null)) {
                // Samsung : l'heure (et l'état) en petit sous la dernière bulle de la série
                Row(Modifier.padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (failNote?.let { "$it · " } ?: "") + stampOf(m),
                        style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
                    )
                    if (out) {
                        Spacer(Modifier.width(4.dp))
                        StatusIcon(m.status, scheme.onSurfaceVariant)
                    }
                }
            }
            if (spec.timeStyle == TimeStyle.IOS && (iosStatus != null || failNote != null)) {
                // iPhone : « Distribué » sous le dernier message envoyé
                Text(
                    failNote ?: iosStatus.orEmpty(),
                    fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = if (m.status == St.FAILED) scheme.error else scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            if (reactions.isNotEmpty()) {
                Surface(
                    shape = CircleShape, color = scheme.surface, tonalElevation = 2.dp, shadowElevation = 1.dp,
                    modifier = Modifier.offset(y = (-8).dp).padding(horizontal = 8.dp),
                ) {
                    Text(
                        reactions.joinToString(" ") { it.emoji },
                        fontSize = 14.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuoteBlock(text: String, fg: Color, accent: Color) {
    Row(
        Modifier.padding(bottom = 6.dp).height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = 0.10f)),
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
        Text(
            if (text.length >= 40) "$text…" else text,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.85f),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun StatusIcon(status: Int, tint: Color) {
    val mod = Modifier.size(14.dp)
    when (status) {
        St.QUEUED, St.SENDING, St.SCHEDULED -> Icon(Icons.Default.Schedule, "En attente", mod, tint)
        St.SENT -> Icon(Icons.Default.Done, "Envoyé", mod, tint)
        St.DELIVERED -> Icon(Icons.Default.DoneAll, "Remis", mod, tint)
        St.FAILED -> Icon(Icons.Default.ErrorOutline, "Échec", mod, MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ChatImage(path: String) {
    val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) { ImageUtil.decodeSampled(path, 720) }?.asImageBitmap()
    }
    val b = bmp
    if (b != null) {
        Image(
            bitmap = b, contentDescription = "Photo", contentScale = ContentScale.Fit,
            modifier = Modifier.sizeIn(maxWidth = 240.dp, maxHeight = 300.dp).clip(RoundedCornerShape(12.dp)),
        )
    } else {
        Box(Modifier.size(width = 200.dp, height = 140.dp).clip(RoundedCornerShape(12.dp)).background(Color.Gray.copy(alpha = 0.2f)))
    }
}

@Composable
private fun AudioChip(m: Msg, fg: Color) {
    val playing = Player.playingId == m.id
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { Player.toggle(m.id, m.mediaPath!!) }, modifier = Modifier.size(40.dp)) {
            Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Pause" else "Lire", tint = fg)
        }
        Canvas(Modifier.width(110.dp).height(28.dp)) {
            val n = 22
            val w = size.width / n
            val rnd = java.util.Random(m.id)
            for (i in 0 until n) {
                val h = size.height * (0.25f + 0.75f * rnd.nextFloat())
                drawRoundRect(
                    color = fg.copy(alpha = if (playing) 1f else 0.55f),
                    topLeft = Offset(i * w + w * 0.2f, (size.height - h) / 2f),
                    size = Size(w * 0.6f, h),
                    cornerRadius = CornerRadius(w * 0.3f),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(fmtDur(m.durationMs), color = fg, style = MaterialTheme.typography.labelMedium)
    }
}

// ───────────────────────── Zone de saisie ─────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Composer(
    draft: String,
    onDraft: (String) -> Unit,
    replyTo: Msg?,
    onCancelReply: () -> Unit,
    recording: Boolean,
    elapsedMs: Long,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    onSchedule: () -> Unit,
    micModifier: Modifier,
    emojiOpen: Boolean,
    onToggleEmoji: () -> Unit,
    onCloseEmoji: () -> Unit,
    onEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val samsungBar = LocalStyle.current.composer == ComposerKind.SAMSUNG
    Surface(
        tonalElevation = if (samsungBar) 0.dp else 3.dp,
        color = if (samsungBar) Color.Transparent else MaterialTheme.colorScheme.surface,
        modifier = Modifier.navigationBarsPadding(),
    ) {
        Column {
            if (replyTo != null) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(3.dp).height(32.dp).background(scheme.secondary))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Répondre à", style = MaterialTheme.typography.labelSmall, color = scheme.secondary)
                        Text(
                            Wire.quoteFor(replyTo), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = onCancelReply) { Icon(Icons.Default.Close, "Annuler la réponse") }
                }
            }
            val spec = LocalStyle.current
            val kind = spec.composer
            val dark = androidx.compose.foundation.isSystemInDarkTheme()
            val fieldShape = RoundedCornerShape(spec.inputRadius)
            val outline = spec.bubbleBorder(dark) ?: scheme.onSurfaceVariant.copy(alpha = 0.45f)
            val btnShape: androidx.compose.ui.graphics.Shape =
                if (kind == ComposerKind.AERO) RoundedCornerShape(3.dp) else CircleShape
            val fieldContainer = when (kind) {
                ComposerKind.IOS -> Color.Transparent
                ComposerKind.DEFAULT -> scheme.surfaceContainerHighest
                ComposerKind.SAMSUNG -> if (dark) scheme.surfaceVariant else Color.White.copy(alpha = 0.6f)
                else -> scheme.surfaceVariant
            }

            // bouton micro (maintenir) ou envoi ; plus petit et dans le champ pour iPhone
            val sendOrMic: @Composable (Dp) -> Unit = { sz ->
                val aero = kind == ComposerKind.AERO
                if (draft.isBlank() || recording) {
                    val flat = kind == ComposerKind.SAMSUNG && !recording
                    Box(
                        micModifier.size(sz).clip(btnShape)
                            .then(
                                if (aero && !recording) Modifier.aeroButton(dark)
                                else Modifier.background(if (recording) scheme.error else if (flat) Color.Transparent else scheme.primary),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (flat) {
                            // Samsung : simple icône « onde » (maintenir pour enregistrer)
                            Icon(Icons.Default.GraphicEq, "Maintenir pour enregistrer", tint = scheme.onSurface)
                        } else {
                            Icon(Icons.Default.Mic, "Maintenir pour enregistrer", tint = if (aero && !recording) scheme.onSurface else scheme.onPrimary)
                        }
                    }
                } else {
                    // toucher = envoyer ; appui long = programmer l'envoi
                    Box(
                        (if (aero) Modifier.height(36.dp).width(84.dp) else Modifier.size(sz)).clip(btnShape)
                            .then(if (aero) Modifier.aeroButton(dark) else Modifier.background(scheme.primary))
                            .combinedClickable(onClick = onSend, onLongClick = onSchedule),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (aero) {
                            Text("Envoyer", color = scheme.onSurface, fontSize = 13.sp)
                        } else {
                            Icon(
                                if (kind == ComposerKind.IOS) Icons.Default.ArrowUpward else Icons.AutoMirrored.Filled.Send,
                                "Envoyer (appui long : programmer)", tint = scheme.onPrimary,
                            )
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.Bottom) {
                if (recording) {
                    Row(Modifier.weight(1f).height(48.dp).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(scheme.error))
                        Spacer(Modifier.width(10.dp))
                        Text(fmtDur(elapsedMs), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Spacer(Modifier.width(12.dp))
                        Text("Relâchez pour envoyer", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    if (kind == ComposerKind.SAMSUNG) {
                        IconButton(onClick = onAttach) { Icon(Icons.Default.ImageIcon, "Joindre une photo") }
                    } else if (kind == ComposerKind.IOS) {
                        // pastille grise « + » (joindre une photo)
                        Box(
                            Modifier.padding(start = 4.dp, end = 2.dp, bottom = 4.dp).size(40.dp).clip(CircleShape)
                                .background(scheme.surfaceVariant).clickable(onClick = onAttach),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Add, "Joindre une photo", tint = scheme.onSurfaceVariant) }
                    } else {
                        IconButton(onClick = onAttach) { Icon(Icons.Default.ImageIcon, "Joindre une photo") }
                    }
                    if (kind != ComposerKind.SAMSUNG) {
                        IconButton(onClick = onToggleEmoji) {
                            Icon(if (emojiOpen) Icons.Default.Keyboard else Icons.Default.EmojiEmotions, "Smileys")
                        }
                    }
                    TextField(
                        value = draft, onValueChange = onDraft,
                        placeholder = { Text(if (kind == ComposerKind.IOS) "Message SMS" else "Message") },
                        maxLines = 5,
                        shape = fieldShape,
                        trailingIcon = when (kind) {
                            ComposerKind.IOS -> ({ Box(Modifier.padding(end = 4.dp)) { sendOrMic(32.dp) } })
                            ComposerKind.SAMSUNG -> ({
                                IconButton(onClick = onToggleEmoji) {
                                    Icon(if (emojiOpen) Icons.Default.Keyboard else Icons.Default.EmojiEmotions, "Smileys")
                                }
                            })
                            else -> null
                        },
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            focusedContainerColor = fieldContainer,
                            unfocusedContainerColor = fieldContainer,
                            disabledContainerColor = fieldContainer,
                        ),
                        modifier = Modifier.weight(1f)
                            .then(
                                if (kind == ComposerKind.IOS || kind == ComposerKind.AERO) {
                                    Modifier.border(1.dp, outline, fieldShape)
                                } else Modifier,
                            )
                            .onFocusChanged { if (it.isFocused) onCloseEmoji() },
                    )
                }
                if (kind != ComposerKind.IOS || recording) {
                    Spacer(Modifier.width(6.dp))
                    sendOrMic(48.dp)
                }
            }
            if (emojiOpen && !recording) EmojiKeyboard(onPick = onEmoji, onBackspace = onBackspace)
        }
    }
}
