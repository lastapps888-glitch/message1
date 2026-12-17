package fr.bulle.sms.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import fr.bulle.sms.data.Contacts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val numberRe = Regex("^[+\\d][\\d\\s().-]{2,}$")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val results by produceState(initialValue = emptyList<Contacts.Entry>(), key1 = q) {
        value = withContext(Dispatchers.IO) { Contacts.search(ctx, q.trim()) }
    }
    val isNumber = numberRe.matches(q.trim())

    Scaffold(
        topBar = {
            StyledTopAppBar(
                title = { Text("Nouveau message") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            OutlinedTextField(
                value = q, onValueChange = { q = it },
                label = { Text("À : nom ou numéro") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (isNumber) onOpen(q.trim()) }),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            LazyColumn {
                if (isNumber) {
                    item {
                        ListItem(
                            headlineContent = { Text("Écrire à ${q.trim()}") },
                            modifier = Modifier.clickable { onOpen(q.trim()) },
                        )
                    }
                }
                items(results) { c ->
                    ListItem(
                        leadingContent = { Avatar(c.name.ifEmpty { c.number }) },
                        headlineContent = { Text(c.name.ifEmpty { c.number }) },
                        supportingContent = { Text(c.number) },
                        modifier = Modifier.clickable { onOpen(c.number) },
                    )
                }
            }
        }
    }
}
