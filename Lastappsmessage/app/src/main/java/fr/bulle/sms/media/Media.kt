package fr.bulle.sms.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

object Mime {
    fun ext(mime: String): String {
        val sub = mime.substringAfter('/').substringBefore(';').lowercase().removePrefix("x-")
        return when (sub) {
            "jpeg" -> "jpg"
            "mpeg" -> "mp3"
            else -> sub.ifEmpty { "bin" }
        }
    }
}

fun mediaDir(ctx: Context): File = File(ctx.filesDir, "media").also { it.mkdirs() }

fun audioDuration(path: String): Long = runCatching {
    val r = MediaMetadataRetriever()
    try {
        r.setDataSource(path)
        r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
    } finally {
        r.release()
    }
}.getOrDefault(0L)

/** Enregistre un message vocal en AMR-NB : ~1,5 Ko/s, accepté par tous les opérateurs en MMS. */
class VoiceRecorder(private val ctx: Context) {
    private var rec: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L

    fun start(): Boolean {
        return try {
            val f = File(mediaDir(ctx), "${UUID.randomUUID()}.amr")
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else {
                @Suppress("DEPRECATION") MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.AMR_NB)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
            r.setAudioSamplingRate(8000)
            r.setAudioEncodingBitRate(12200)
            r.setMaxDuration(60_000)
            r.setOutputFile(f.path)
            r.prepare()
            r.start()
            rec = r; file = f; startedAt = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            cancel()
            false
        }
    }

    /** Termine l'enregistrement. Renvoie (fichier, durée) ou null si trop court / en erreur. */
    fun stop(): Pair<File, Long>? {
        val r = rec ?: return null
        val f = file
        val dur = System.currentTimeMillis() - startedAt
        rec = null; file = null
        try { r.stop() } catch (e: Exception) { f?.delete(); r.release(); return null }
        r.release()
        if (f == null) return null
        if (dur < 700) { f.delete(); return null }
        return f to dur
    }

    fun cancel() {
        runCatching { rec?.stop() }
        runCatching { rec?.release() }
        file?.delete()
        rec = null; file = null
    }
}

/** Lecteur unique : un seul message vocal joue à la fois. */
object Player {
    var playingId by mutableStateOf<Long?>(null)
        private set
    private var mp: MediaPlayer? = null

    fun toggle(id: Long, path: String) {
        if (playingId == id) { stop(); return }
        stop()
        try {
            mp = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener { stop() }
                prepare()
                start()
            }
            playingId = id
        } catch (e: Exception) {
            stop()
        }
    }

    fun stop() {
        runCatching { mp?.release() }
        mp = null
        playingId = null
    }
}

object ImageUtil {
    /** Réduit et recompresse une photo pour tenir dans un MMS (~300 Ko max chez la plupart des opérateurs). */
    fun compress(ctx: Context, uri: android.net.Uri, maxSide: Int = 1280, maxBytes: Int = 280_000): File? =
        runCatching {
            val cr = ctx.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = cr.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts) }!!
            val orient = cr.openInputStream(uri)!!.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
            val m = Matrix()
            when (orient) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            }
            val scale = min(1f, maxSide.toFloat() / max(bmp.width, bmp.height))
            m.postScale(scale, scale)
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            val out = File(mediaDir(ctx), "${UUID.randomUUID()}.jpg")
            var q = 85
            while (true) {
                val bos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, q, bos)
                if (bos.size() <= maxBytes || q <= 35) { out.writeBytes(bos.toByteArray()); break }
                q -= 10
            }
            out
        }.getOrNull()

    fun decodeSampled(path: String, maxSide: Int): Bitmap? = runCatching {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, b)
        var s = 1
        while (max(b.outWidth, b.outHeight) / s > maxSide) s *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s })
    }.getOrNull()
}
