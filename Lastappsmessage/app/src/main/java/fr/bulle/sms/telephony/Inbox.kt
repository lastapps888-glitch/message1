package fr.bulle.sms.telephony

import android.content.Context
import fr.bulle.sms.data.Db
import fr.bulle.sms.data.ContactShare
import fr.bulle.sms.data.Drawing
import fr.bulle.sms.data.Msg
import fr.bulle.sms.data.Place
import fr.bulle.sms.data.Reaction
import fr.bulle.sms.data.St
import fr.bulle.sms.data.Wire
import fr.bulle.sms.media.Mime
import fr.bulle.sms.media.audioDuration
import fr.bulle.sms.media.mediaDir
import java.io.File
import java.util.UUID

class Attachment(val path: String, val mime: String, val durationMs: Long)

/** Tout ce qui arrive (SMS ou MMS) passe ici. */
object Inbox {

    suspend fun onMms(ctx: Context, address: String, mms: MmsContent) {
        var text = mms.parts.filter { it.type.startsWith("text/plain") }
            .joinToString("\n") { String(it.data, Charsets.UTF_8) }.trim()
        val media = mms.parts.firstOrNull { it.type.startsWith("audio/") || it.type.startsWith("image/") || it.type.startsWith("video/") }
        var att: Attachment? = null
        if (media != null) {
            val f = File(mediaDir(ctx), "${UUID.randomUUID()}.${Mime.ext(media.type)}")
            f.writeBytes(media.data)
            val dur = if (media.type.startsWith("audio/")) audioDuration(f.path) else 0L
            att = Attachment(f.path, media.type, dur)
        } else if (text.isEmpty() && mms.parts.any { !it.type.startsWith("text/") && !it.type.contains("smil") }) {
            text = "📎 Pièce jointe non prise en charge"
        }
        onIncoming(ctx, address, text, System.currentTimeMillis(), att)
    }

    suspend fun onIncoming(ctx: Context, address: String, body: String, ts: Long, att: Attachment?) {
        val dao = Db.get(ctx).dao()
        val key = Wire.key(address)

        // Réaction envoyée par SMS ? On l'attache au message visé au lieu de l'afficher.
        Wire.decodeReaction(body)?.let { r ->
            val target = Wire.findTarget(dao, key, r.quote)
            if (target != null) {
                if (r.removed) dao.deleteReaction(target.id, false)
                else dao.upsertReaction(Reaction(target.id, false, r.emoji))
                return
            }
        }

        // Réponse à un message ?
        var text = body
        var preview: String? = null
        var replyId: Long? = null
        Wire.decodeReply(body)?.let { (quote, t) ->
            text = t
            preview = quote
            replyId = Wire.findTarget(dao, key, quote)?.id
        }

        val visible = Notifier.openKey == key
        dao.insert(
            Msg(
                threadKey = key, address = address, body = text, timestamp = ts,
                outgoing = false, status = St.RECEIVED, isMms = att != null,
                mediaPath = att?.path, mediaMime = att?.mime, durationMs = att?.durationMs ?: 0,
                replyToId = replyId, replyPreview = preview, read = visible,
            )
        )
        if (att == null) Provider.writeInbox(ctx, address, body, ts)

        if (!visible) {
            val label = when {
                Drawing.decode(text) != null -> Drawing.LABEL
                Place.decode(text) != null -> Place.LABEL
                ContactShare.decode(text) != null -> ContactShare.LABEL
                text.isNotBlank() -> text
                att?.mime?.startsWith("audio/") == true -> Wire.VOICE
                att?.mime?.startsWith("video/") == true -> "🎬 Vidéo"
                else -> Wire.PHOTO
            }
            Notifier.message(ctx, address, key, label)
        }
    }
}
