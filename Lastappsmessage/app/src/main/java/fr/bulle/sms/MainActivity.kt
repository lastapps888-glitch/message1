package fr.bulle.sms

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.bulle.sms.telephony.Notifier
import fr.bulle.sms.ui.App
import fr.bulle.sms.ui.BulleTheme
import fr.bulle.sms.ui.MainVm

class MainActivity : ComponentActivity() {
    private var openAddress by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openAddress = addressFrom(intent)
        setContent {
            val vm: MainVm = viewModel()
            BulleTheme(vm.style) {
                App(vm, openAddress) { openAddress = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openAddress = addressFrom(intent)
    }

    /** Numéro demandé par une notification, ou par un lien sms:/smsto: venu d'une autre appli. */
    private fun addressFrom(i: Intent?): String? {
        if (i == null) return null
        i.getStringExtra(Notifier.EXTRA_ADDRESS)?.let { return it }
        val d: Uri = i.data ?: return null
        return when (d.scheme) {
            "sms", "smsto", "mms", "mmsto" ->
                Uri.decode(d.schemeSpecificPart).substringBefore('?').takeIf { it.isNotBlank() }
            else -> null
        }
    }
}
