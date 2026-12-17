package fr.bulle.sms.telephony

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.FileProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import fr.bulle.sms.data.Db
import fr.bulle.sms.data.Msg
import fr.bulle.sms.data.Reaction
import fr.bulle.sms.data.St
import fr.bulle.sms.data.Wire
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Envoi « hors-ligne d'abord » :
 *  1. le message est écrit dans la base locale (statut EN ATTENTE) → il s'affiche instantanément ;
 *  2. un travail WorkManager (sans contrainte réseau Internet) le confie à la radio de l'opérateur ;
 *  3. si le réseau mobile est absent (mode avion, zone blanche), le message reste en attente
 *     et repart tout seul dès que le signal revient.
 */
object Sender {
    const val ACTION_SMS_SENT = "fr.bulle.sms.SMS_SENT"
    const val ACTION_SMS_DELIVERED = "fr.bulle.sms.SMS_DELIVERED"
    const val ACTION_MMS_SENT = "fr.bulle.sms.MMS_SENT"

    private fun smsManager(ctx: Context): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java)
        else @Suppress("DEPRECATION") SmsManager.getDefault()

    private fun piFlags() =
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)

    private fun pi(ctx: Context, action: String, id: Long, part: Int, last: Boolean): PendingIntent {
        val i = Intent(ctx, SmsStatusReceiver::class.java)
            .setAction(action)
            .putExtra("id", id)
            .putExtra("last", last)
        val code = "$action-$id-$part".hashCode()
        return PendingIntent.getBroadcast(ctx, code, i, piFlags())
    }

    // ---------- API publique ----------

    suspend fun sendText(ctx: Context, address: String, body: String, reply: Msg?): Long {
        val text = body.trim()
        if (text.isEmpty()) return -1
        val now = System.currentTimeMillis()
        val id = Db.get(ctx).dao().insert(
            Msg(
                threadKey = Wire.key(address), address = address, body = text, timestamp = now,
                outgoing = true, status = St.QUEUED,
                replyToId = reply?.id, replyPreview = reply?.let { Wire.quoteFor(it) },
            )
        )
        Provider.writeSent(ctx, address, if (reply != null) Wire.encodeReply(Wire.quoteFor(reply), text) else text, now)
        enqueue(ctx, id)
        return id
    }

    /** Programme un SMS : il est enregistré maintenant et part à [whenMs] (WorkManager survit au redémarrage). */
    suspend fun schedule(ctx: Context, address: String, body: String, whenMs: Long, reply: Msg?): Long {
        val text = body.trim()
        if (text.isEmpty()) return -1
        val id = Db.get(ctx).dao().insert(
            Msg(
                threadKey = Wire.key(address), address = address, body = text, timestamp = whenMs,
                outgoing = true, status = St.SCHEDULED,
                replyToId = reply?.id, replyPreview = reply?.let { Wire.quoteFor(it) },
            )
        )
        enqueueScheduled(ctx, id, whenMs - System.currentTimeMillis())
        return id
    }

    fun enqueueScheduled(ctx: Context, id: Long, delayMs: Long) {
        val req = OneTimeWorkRequestBuilder<ScheduledWorker>()
            .setInputData(workDataOf("id" to id))
            .setInitialDelay(maxOf(0L, delayMs), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("sched-$id", ExistingWorkPolicy.REPLACE, req)
    }

    fun cancelScheduled(ctx: Context, id: Long) {
        WorkManager.getInstance(ctx).cancelUniqueWork("sched-$id")
    }

    /** L'heure est venue (ou « envoyer maintenant ») : le message devient un envoi normal. */
    suspend fun release(ctx: Context, id: Long) {
        val dao = Db.get(ctx).dao()
        val m0 = dao.get(id) ?: return
        if (m0.status != St.SCHEDULED) return
        cancelScheduled(ctx, id)
        dao.release(id, System.currentTimeMillis())
        val m = dao.get(id) ?: return
        if (!m.isMms) Provider.writeSent(ctx, m.address, wireBody(m), m.timestamp)
        dispatch(ctx, id)
    }

    suspend fun sendMedia(
        ctx: Context, address: String, caption: String, file: File, mime: String,
        durationMs: Long, reply: Msg?,
    ): Long {
        val id = Db.get(ctx).dao().insert(
            Msg(
                threadKey = Wire.key(address), address = address, body = caption.trim(),
                timestamp = System.currentTimeMillis(), outgoing = true, status = St.QUEUED,
                isMms = true, mediaPath = file.path, mediaMime = mime, durationMs = durationMs,
                replyToId = reply?.id, replyPreview = reply?.let { Wire.quoteFor(it) },
            )
        )
        enqueue(ctx, id)
        return id
    }

    /** Pose, change ou retire (même emoji une 2e fois) une réaction. */
    suspend fun react(ctx: Context, target: Msg, emoji: String, alsoBySms: Boolean) {
        val dao = Db.get(ctx).dao()
        val removing = dao.myReaction(target.id)?.emoji == emoji
        if (removing) dao.deleteReaction(target.id, true)
        else dao.upsertReaction(Reaction(target.id, true, emoji))
        if (!alsoBySms) return

        val q = Wire.quoteFor(target)
        val wire = if (removing) Wire.encodeUnreact(emoji, q) else Wire.encodeReaction(emoji, q)
        val id = dao.insert(
            Msg(
                threadKey = target.threadKey, address = target.address, body = wire,
                timestamp = System.currentTimeMillis(), outgoing = true, status = St.QUEUED, hidden = true,
            )
        )
        enqueue(ctx, id)
    }

    suspend fun retry(ctx: Context, id: Long) {
        Db.get(ctx).dao().setStatus(id, St.QUEUED)
        enqueue(ctx, id)
    }

    /** Au lancement : relance les messages restés en attente, libère ceux restés bloqués en « envoi ». */
    suspend fun flushQueue(ctx: Context) {
        val dao = Db.get(ctx).dao()
        dao.failStuck(System.currentTimeMillis() - 2 * 60_000)
        dao.queued().forEach { enqueue(ctx, it.id) }
    }

    fun enqueue(ctx: Context, id: Long, delayMs: Long = 0) {
        val req = OneTimeWorkRequestBuilder<SendWorker>()
            .setInputData(workDataOf("id" to id))
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("send-$id", ExistingWorkPolicy.REPLACE, req)
    }

    // ---------- Envoi effectif (appelé par le worker) ----------

    suspend fun dispatch(ctx: Context, id: Long) {
        val dao = Db.get(ctx).dao()
        val m = dao.get(id) ?: return
        if (m.status != St.QUEUED && m.status != St.FAILED) return
        dao.setStatus(id, St.SENDING)
        try {
            if (m.isMms) sendMms(ctx, m) else sendSms(ctx, m)
        } catch (e: Exception) {
            dao.setStatus(id, St.FAILED)
        }
    }

    private fun wireBody(m: Msg): String =
        if (m.replyPreview != null) Wire.encodeReply(m.replyPreview, m.body) else m.body

    private fun sendSms(ctx: Context, m: Msg) {
        val sm = smsManager(ctx)
        val parts = sm.divideMessage(wireBody(m))
        val sent = ArrayList<PendingIntent>()
        val delivered = ArrayList<PendingIntent>()
        for (i in parts.indices) {
            val last = i == parts.lastIndex
            sent.add(pi(ctx, ACTION_SMS_SENT, m.id, i, last))
            delivered.add(pi(ctx, ACTION_SMS_DELIVERED, m.id, i, last))
        }
        sm.sendMultipartTextMessage(m.address, null, parts, sent, delivered)
    }

    private fun sendMms(ctx: Context, m: Msg) {
        val parts = ArrayList<MmsPart>()
        val text = wireBody(m)
        if (text.isNotBlank()) parts.add(MmsPart("text/plain", "text.txt", text.toByteArray(Charsets.UTF_8), true))
        val f = File(m.mediaPath!!)
        parts.add(MmsPart(m.mediaMime!!, f.name, f.readBytes()))

        val pdu = File(ctx.cacheDir, "mms-send-${m.id}.pdu")
        pdu.writeBytes(MmsEncoder.build(m.address, parts))
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", pdu)
        ctx.grantUriPermission("com.android.phone", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        smsManager(ctx).sendMultimediaMessage(ctx, uri, null, null, pi(ctx, ACTION_MMS_SENT, m.id, 0, true))
    }
}

class SendWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong("id", -1L)
        if (id >= 0) Sender.dispatch(applicationContext, id)
        return Result.success()
    }
}

class ScheduledWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong("id", -1L)
        if (id >= 0) Sender.release(applicationContext, id)
        return Result.success()
    }
}
