package fr.bulle.sms

import android.app.Application
import fr.bulle.sms.telephony.Notifier

class BulleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannel(this)
    }
}
