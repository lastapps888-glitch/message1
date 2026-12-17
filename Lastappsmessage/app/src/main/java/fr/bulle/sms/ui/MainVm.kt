package fr.bulle.sms.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.bulle.sms.data.DStroke
import fr.bulle.sms.data.Db
import fr.bulle.sms.data.Drawing
import fr.bulle.sms.data.Msg
import fr.bulle.sms.data.Reaction
import fr.bulle.sms.data.Settings
import fr.bulle.sms.media.ImageUtil
import fr.bulle.sms.telephony.Importer
import fr.bulle.sms.telephony.Notifier
import fr.bulle.sms.telephony.Sender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class MainVm(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val dao = Db.get(ctx).dao()

    val conversations: StateFlow<List<Msg>> =
        dao.conversations().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unread: StateFlow<Map<String, Int>> =
        dao.unread().map { l -> l.associate { it.threadKey to it.c } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    var reactBySms by mutableStateOf(Settings.reactBySms(ctx))
        private set

    fun setReactBySms(v: Boolean) {
        reactBySms = v
        Settings.setReactBySms(ctx, v)
    }

    var style by mutableStateOf(Settings.style(ctx))
        private set
    var styleChosen by mutableStateOf(Settings.styleChosen(ctx))
        private set

    fun setStyle(s: AppStyle) {
        style = s
        Settings.setStyle(ctx, s)
    }

    fun confirmStyle() {
        styleChosen = true
        Settings.setStyleChosen(ctx)
    }

    fun thread(key: String): Flow<List<Msg>> = dao.thread(key)
    fun reactions(key: String): Flow<Map<Long, List<Reaction>>> =
        dao.reactions(key).map { l -> l.groupBy { it.messageId } }

    fun importHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            Importer.importSms(ctx)
            Sender.flushQueue(ctx)
        }
    }

    fun flush() {
        viewModelScope.launch(Dispatchers.IO) { Sender.flushQueue(ctx) }
    }

    fun markRead(key: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.markRead(key)
            Notifier.cancel(ctx, key)
        }
    }

    fun send(address: String, text: String, reply: Msg?) {
        viewModelScope.launch(Dispatchers.IO) { Sender.sendText(ctx, address, text, reply) }
    }

    fun sendVoice(address: String, file: File, durationMs: Long, reply: Msg?) {
        viewModelScope.launch(Dispatchers.IO) {
            Sender.sendMedia(ctx, address, "", file, "audio/amr", durationMs, reply)
        }
    }

    fun sendImage(address: String, uri: Uri, caption: String, reply: Msg?) {
        viewModelScope.launch(Dispatchers.IO) {
            val f = ImageUtil.compress(ctx, uri) ?: return@launch
            Sender.sendMedia(ctx, address, caption, f, "image/jpeg", 0, reply)
        }
    }

    /** Envoie un dessin : image PNG + traits (rejoués chez un destinataire qui a Lastappsmessage). */
    fun sendDrawing(address: String, strokes: List<DStroke>, reply: Msg?) {
        if (strokes.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val s = Drawing.prepare(strokes)
            val f = Drawing.savePng(ctx, s)
            Sender.sendMedia(ctx, address, Drawing.encode(s), f, "image/png", 0, reply)
        }
    }

    /** Photo annotée : traits aplatis sur la photo, envoyée comme une photo. */
    fun sendAnnotatedPhoto(address: String, strokes: List<DStroke>, base: android.graphics.Bitmap, reply: Msg?) {
        if (strokes.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val f = Drawing.saveOnPhoto(ctx, Drawing.prepare(strokes), base)
            Sender.sendMedia(ctx, address, "", f, "image/jpeg", 0, reply)
        }
    }

    /** Mini-vidéo enregistrée par l'appli caméra (quelques secondes, ~300 Ko max). */
    fun sendVideo(address: String, file: File, reply: Msg?) {
        viewModelScope.launch(Dispatchers.IO) {
            var mime = "video/mp4"
            var dur = 0L
            runCatching {
                val r = android.media.MediaMetadataRetriever()
                r.setDataSource(file.path)
                r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { mime = it }
                dur = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                r.release()
            }
            val dest = File(fr.bulle.sms.media.mediaDir(ctx), "${java.util.UUID.randomUUID()}.${fr.bulle.sms.media.Mime.ext(mime)}")
            file.copyTo(dest, overwrite = true)
            file.delete()
            Sender.sendMedia(ctx, address, "", dest, mime, dur, reply)
        }
    }

    /** Message programmé : part à l'heure choisie. */
    fun schedule(address: String, text: String, whenMs: Long, reply: Msg?) {
        viewModelScope.launch(Dispatchers.IO) { Sender.schedule(ctx, address, text, whenMs, reply) }
    }

    fun sendScheduledNow(m: Msg) {
        viewModelScope.launch(Dispatchers.IO) { Sender.release(ctx, m.id) }
    }

    fun cancelScheduled(m: Msg) {
        viewModelScope.launch(Dispatchers.IO) {
            Sender.cancelScheduled(ctx, m.id)
            dao.delete(m.id)
        }
    }

    fun react(target: Msg, emoji: String) {
        viewModelScope.launch(Dispatchers.IO) { Sender.react(ctx, target, emoji, reactBySms) }
    }

    fun retry(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { Sender.retry(ctx, id) }
    }

    fun delete(m: Msg) {
        viewModelScope.launch(Dispatchers.IO) {
            m.mediaPath?.let { File(it).delete() }
            dao.deleteReactionsOf(m.id)
            dao.delete(m.id)
        }
    }

    fun deleteThread(key: String) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.all(key).forEach { m -> m.mediaPath?.let { File(it).delete() } }
            dao.deleteThreadReactions(key)
            dao.deleteThread(key)
        }
    }
}
