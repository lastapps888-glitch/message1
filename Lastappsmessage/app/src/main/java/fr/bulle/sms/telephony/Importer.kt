package fr.bulle.sms.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import fr.bulle.sms.data.Db
import fr.bulle.sms.data.Msg
import fr.bulle.sms.data.St
import fr.bulle.sms.data.Wire

/** Importe une seule fois l'historique SMS existant du téléphone dans la base de Bulle. */
object Importer {
    suspend fun importSms(ctx: Context) {
        val prefs = ctx.getSharedPreferences("bulle", Context.MODE_PRIVATE)
        if (prefs.getBoolean("imported", false)) return
        if (ctx.checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) return

        val list = ArrayList<Msg>()
        runCatching {
            ctx.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE, Telephony.Sms.READ),
                null, null, "date ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val type = c.getInt(3)
                    if (type != Telephony.Sms.MESSAGE_TYPE_INBOX && type != Telephony.Sms.MESSAGE_TYPE_SENT) continue
                    val address = c.getString(0) ?: continue
                    val out = type == Telephony.Sms.MESSAGE_TYPE_SENT
                    list.add(
                        Msg(
                            threadKey = Wire.key(address), address = address, body = c.getString(1) ?: "",
                            timestamp = c.getLong(2), outgoing = out,
                            status = if (out) St.SENT else St.RECEIVED, read = c.getInt(4) == 1,
                        )
                    )
                }
            }
        }
        if (list.isNotEmpty()) Db.get(ctx).dao().insertAll(list)
        prefs.edit().putBoolean("imported", true).apply()
    }
}
