package fr.bulle.sms.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import fr.bulle.sms.telephony.Provider

@Composable
fun App(vm: MainVm, openAddress: String?, onOpened: () -> Unit) {
    val ctx = LocalContext.current
    var chat by rememberSaveable { mutableStateOf<String?>(null) }
    var composing by rememberSaveable { mutableStateOf(false) }
    var showStyles by rememberSaveable { mutableStateOf(false) }
    var isDefault by remember { mutableStateOf(Provider.isDefault(ctx)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isDefault = Provider.isDefault(ctx)
        vm.flush()
    }

    LaunchedEffect(openAddress) {
        if (openAddress != null) {
            composing = false
            chat = openAddress
            onOpened()
        }
    }

    // --- Permissions ---
    val perms = remember {
        buildList {
            add(Manifest.permission.SEND_SMS)
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.RECEIVE_MMS)
            add(Manifest.permission.RECEIVE_WAP_PUSH)
            add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.importHistory()
    }
    // Les permissions ne sont demandées qu'après le choix du style (premier lancement)
    LaunchedEffect(vm.styleChosen) {
        if (!vm.styleChosen) return@LaunchedEffect
        val missing = perms.filter { ctx.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) permLauncher.launch(missing.toTypedArray()) else vm.importHistory()
    }

    // --- Appli SMS par défaut ---
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = Provider.isDefault(ctx)
    }
    val makeDefault = {
        val i = if (Build.VERSION.SDK_INT >= 29) {
            ctx.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_SMS)
        } else {
            Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, ctx.packageName)
        }
        roleLauncher.launch(i)
    }

    val convs by vm.conversations.collectAsState()
    val unread by vm.unread.collectAsState()

    when {
        !vm.styleChosen -> StylePickerScreen(vm.style, firstRun = true, onPick = vm::setStyle, onDone = vm::confirmStyle)
        showStyles -> {
            BackHandler { showStyles = false }
            StylePickerScreen(vm.style, firstRun = false, onPick = vm::setStyle, onDone = { showStyles = false })
        }
        composing -> {
            BackHandler { composing = false }
            NewChatScreen(onBack = { composing = false }, onOpen = { composing = false; chat = it })
        }
        chat != null -> ChatScreen(address = chat!!, vm = vm, onBack = { chat = null })
        else -> ConversationsScreen(
            convs = convs,
            unread = unread,
            showDefaultBanner = !isDefault,
            reactBySms = vm.reactBySms,
            onToggleReactBySms = vm::setReactBySms,
            onMakeDefault = makeDefault,
            onOpenStyles = { showStyles = true },
            onOpen = { chat = it },
            onNew = { composing = true },
            onDelete = vm::deleteThread,
        )
    }
}
