package fr.bulle.sms.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import fr.bulle.sms.data.Msg

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationsScreen(
    convs: List<Msg>,
    unread: Map<String, Int>,
    showDefaultBanner: Boolean,
    reactBySms: Boolean,
    onToggleReactBySms: (Boolean) -> Unit,
    onMakeDefault: () -> Unit,
    onOpenStyles: () -> Unit,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    onDelete: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Msg?>(null) }
    val ctx = androidx.compose.ui.platform.LocalContext.current

    val spec = LocalStyle.current
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val menuContent: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
                DropdownMenuItem(
                    text = { Text("Envoyer les réactions par SMS") },
                    trailingIcon = { Switch(checked = reactBySms, onCheckedChange = null) },
                    onClick = { onToggleReactBySms(!reactBySms) },
                )
                DropdownMenuItem(
                    text = { Text("Style de l'application") },
                    onClick = { menu = false; onOpenStyles() },
                )
                DropdownMenuItem(
                    text = { Text("Activer le clavier Lastappsmessage") },
                    onClick = {
                        menu = false
                        ctx.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                )
                DropdownMenuItem(
                    text = { Text("Choisir le clavier") },
                    onClick = {
                        menu = false
                        (ctx.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                            as android.view.inputmethod.InputMethodManager).showInputMethodPicker()
                    },
                )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            Column {
            StyledTopAppBar(
                title = { Text("Lastappsmessage", fontWeight = FontWeight.Bold) },
                large = true, scrollBehavior = scroll,
                actions = {
                    if (spec.bar != BarKind.AERO) {
                    if (spec.fab == FabKind.NONE) {
                        IconButton(onClick = onNew) { Icon(Icons.Default.Edit, "Nouveau message") }
                    }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { menuContent() }
                    }
                },
            )
            if (spec.bar == BarKind.AERO) AeroCommandBar(onNew, menu, { menu = it }, menuContent)
            }
        },
        floatingActionButton = {
            StyledFab(onNew)
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (showDefaultBanner) {
                Card(
                    Modifier.fillMaxWidth().padding(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Lastappsmessage n'est pas votre appli SMS par défaut", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Pour recevoir et envoyer des SMS et MMS, définissez Lastappsmessage comme application SMS.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                        Button(onClick = onMakeDefault) { Text("Définir par défaut") }
                    }
                }
            }
            if (convs.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Aucune conversation.\nTouchez « Nouveau » pour écrire.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    if (spec.listGrouped) {
                        // One UI : toute la liste dans un grand bloc arrondi
                        Modifier.padding(horizontal = 12.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    } else {
                        Modifier.fillMaxSize().aeroPanel()
                    },
                ) {
                    items(convs, key = { it.threadKey }) { m ->
                        val name = rememberName(m.address)
                        val n = unread[m.threadKey] ?: 0
                        Column {
                        if (spec.list == ListKind.IOS && m !== convs.first()) {
                            HorizontalDivider(
                                Modifier.padding(start = 92.dp), thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            )
                        } else if (spec.list == ListKind.AERO && m !== convs.first()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                        }
                        val rowSrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        val rowPressed by rowSrc.collectIsPressedAsState()
                        val aeroRow = spec.list == ListKind.AERO
                        Row(
                            Modifier.fillMaxWidth()
                                .then(if (aeroRow && rowPressed) Modifier.aeroSelected(androidx.compose.foundation.isSystemInDarkTheme()) else Modifier)
                                .combinedClickable(
                                    interactionSource = rowSrc,
                                    indication = if (aeroRow) null else androidx.compose.foundation.LocalIndication.current,
                                    onClick = { onOpen(m.address) }, onLongClick = { toDelete = m },
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (spec.list == ListKind.IOS) {
                                // iOS : pastille bleue = message non lu
                                Box(
                                    Modifier.size(10.dp).clip(CircleShape)
                                        .background(if (n > 0) MaterialTheme.colorScheme.primary else Color.Transparent),
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Avatar(name)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (n > 0 || spec.boldNames) FontWeight.Bold else FontWeight.Medium,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    snippet(m), maxLines = if (spec.list == ListKind.IOS) 2 else spec.previewLines, overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (n > 0) FontWeight.SemiBold else FontWeight.Normal,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        listTime(m.timestamp), style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (spec.list == ListKind.IOS) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                                            Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (n > 0 && spec.list != ListKind.IOS) {
                                    Box(
                                        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.secondary)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            if (n > 99) "99+" else "$n",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondary,
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { m ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Supprimer la conversation ?") },
            text = { Text("Les messages seront supprimés de Bulle.") },
            confirmButton = { TextButton(onClick = { onDelete(m.threadKey); toDelete = null }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Annuler") } },
        )
    }
}
