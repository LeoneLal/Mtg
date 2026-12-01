package fr.leonelal.mtgduel.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.leonelal.mtgduel.data.AppState
import fr.leonelal.mtgduel.data.Player
import fr.leonelal.mtgduel.data.SyncSettings
import fr.leonelal.mtgduel.data.SyncState
import fr.leonelal.mtgduel.ui.AppViewModel
import fr.leonelal.mtgduel.ui.SectionCard
import fr.leonelal.mtgduel.ui.StatLine
import fr.leonelal.mtgduel.ui.formatShortDate
import fr.leonelal.mtgduel.ui.formatTime
import fr.leonelal.mtgduel.ui.parties
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: AppState,
    viewModel: AppViewModel,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var joueurAAjouter by rememberSaveable { mutableStateOf<String?>(null) }
    var ajoutInvite by rememberSaveable { mutableStateOf(false) }
    var joueurASupprimer by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var showWipeDialog by rememberSaveable { mutableStateOf(false) }
    var crashVersion by remember { mutableIntStateOf(0) }
    val dernierPlantage = remember(crashVersion) { viewModel.lastCrash() }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val result = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(viewModel.exportToJson().toByteArray())
            } ?: error("Fichier illisible")
        }
        scope.launch {
            snackbarHostState.showSnackbar(
                if (result.isSuccess) "Sauvegarde enregistrée." else "Échec de la sauvegarde."
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (raw.isNullOrBlank()) {
            scope.launch { snackbarHostState.showSnackbar("Fichier illisible.") }
        } else {
            pendingImport = raw
        }
    }

    Scaffold(
        modifier = Modifier.padding(bottom = contentPadding.calculateBottomPadding()),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text("Réglages") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (dernierPlantage != null) {
                SectionCard(title = "Dernière erreur") {
                    Text(
                        "L'application s'est fermée de façon inattendue. Ce rapport technique indique " +
                            "précisément où : partage-le pour qu'il soit corrigé.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = dernierPlantage,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = {
                                val envoi = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "MTG Duel — rapport d'erreur")
                                    putExtra(Intent.EXTRA_TEXT, dernierPlantage)
                                }
                                context.startActivity(Intent.createChooser(envoi, "Partager le rapport"))
                            }
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Partager")
                        }
                        OutlinedButton(onClick = {
                            viewModel.clearCrash()
                            crashVersion++
                        }) { Text("Effacer") }
                    }
                }
            }

            SectionCard(title = "Les joueurs") {
                state.regulars.forEachIndexed { index, joueur ->
                    LigneJoueurReglages(
                        joueur = joueur,
                        libelle = "Joueur ${index + 1}",
                        testTag = "nom-joueur-reglages-${index + 1}",
                        suppressionPossible = state.regulars.size > 2,
                        onRenommer = { viewModel.renamePlayer(joueur.id, it) },
                        onBasculerInvite = { viewModel.setPlayerGuest(joueur.id, true) },
                        onSupprimer = { joueurASupprimer = joueur.id }
                    )
                }

                if (state.guests.isNotEmpty()) {
                    Text(
                        "Invités de passage",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    state.guests.forEachIndexed { index, joueur ->
                        LigneJoueurReglages(
                            joueur = joueur,
                            libelle = "Invité ${index + 1}",
                            testTag = "nom-invite-reglages-${index + 1}",
                            suppressionPossible = true,
                            onRenommer = { viewModel.renamePlayer(joueur.id, it) },
                            onBasculerInvite = { viewModel.setPlayerGuest(joueur.id, false) },
                            onSupprimer = { joueurASupprimer = joueur.id }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = { ajoutInvite = false; joueurAAjouter = "" },
                        modifier = Modifier.testTag("ajouter-joueur")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Joueur")
                    }
                    OutlinedButton(
                        onClick = { ajoutInvite = true; joueurAAjouter = "" },
                        modifier = Modifier.testTag("ajouter-invite")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Invité")
                    }
                }
                Text(
                    "Les noms sont utilisés partout dans l'application ; les parties déjà " +
                        "enregistrées suivent automatiquement. Un invité joue comme les autres, " +
                        "mais reste hors du tableau de score et des statistiques, et ses decks " +
                        "sont rangés à part.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = "Sauvegarde") {
                Text(
                    "Toutes les données restent sur le téléphone. Exporte un fichier JSON pour les conserver ou les transférer sur un autre appareil.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("mtg-duel-${LocalDate.now()}.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Exporter")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Importer")
                    }
                }
            }

            CarteSynchronisation(viewModel = viewModel)

            SectionCard(title = "Contenu") {
                StatLine("Parties enregistrées", "${state.games.size}")
                StatLine("Decks", "${state.decks.size}")
            }

            SectionCard(title = "Zone sensible") {
                Text(
                    "« Effacer l'historique » supprime les parties et garde les decks. " +
                        "« Tout effacer » remet l'application à neuf, decks et noms compris.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { showResetDialog = true }) {
                        Text("Effacer l'historique", color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedButton(onClick = { showWipeDialog = true }) {
                        Text("Tout effacer", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            SectionCard(title = "À propos") {
                Text("MTG Duel — suivi de parties en duel.", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Application personnelle, hors store, sans compte ni connexion internet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    val importRaw = pendingImport
    if (importRaw != null) {
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Importer la sauvegarde") },
            text = {
                Text(
                    "« Remplacer » écrase les données actuelles par le fichier. " +
                        "« Fusionner » ajoute seulement les parties et decks absents."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val result = viewModel.importFromJson(importRaw)
                    pendingImport = null
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            result.fold(
                                onSuccess = { "Import terminé : ${parties(it)}." },
                                onFailure = { "Fichier invalide." }
                            )
                        )
                    }
                }) { Text("Remplacer") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val result = viewModel.mergeFromJson(importRaw)
                        pendingImport = null
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                result.fold(
                                    onSuccess = { "${parties(it)} " + if (it > 1) "ajoutées." else "ajoutée." },
                                    onFailure = { "Fichier invalide." }
                                )
                            )
                        }
                    }) { Text("Fusionner") }
                    TextButton(onClick = { pendingImport = null }) { Text("Annuler") }
                }
            }
        )
    }

    val nouveauJoueur = joueurAAjouter
    if (nouveauJoueur != null) {
        AlertDialog(
            onDismissRequest = { joueurAAjouter = null },
            title = { Text(if (ajoutInvite) "Ajouter un invité" else "Ajouter un joueur") },
            text = {
                OutlinedTextField(
                    value = nouveauJoueur,
                    onValueChange = { joueurAAjouter = it },
                    label = { Text("Prénom") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nom-nouveau-joueur")
                )
            },
            confirmButton = {
                TextButton(
                    enabled = nouveauJoueur.isNotBlank(),
                    onClick = {
                        viewModel.addPlayer(nouveauJoueur, guest = ajoutInvite)
                        joueurAAjouter = null
                    }
                ) { Text("Ajouter") }
            },
            dismissButton = {
                TextButton(onClick = { joueurAAjouter = null }) { Text("Annuler") }
            }
        )
    }

    val aSupprimer = joueurASupprimer?.let { id -> state.players.firstOrNull { it.id == id } }
    if (aSupprimer != null) {
        val utilise = viewModel.playerIsUsed(aSupprimer.id)
        AlertDialog(
            onDismissRequest = { joueurASupprimer = null },
            title = { Text("Retirer ${aSupprimer.name} ?") },
            text = {
                Text(
                    if (utilise) {
                        "Ce joueur apparaît dans des parties ou possède des decks. Son nom " +
                            "restera visible dans l'historique, mais il ne sera plus proposé " +
                            "pour les nouvelles parties."
                    } else {
                        "Ce joueur n'apparaît nulle part, il peut être retiré sans conséquence."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePlayer(aSupprimer.id)
                    joueurASupprimer = null
                    scope.launch { snackbarHostState.showSnackbar("${aSupprimer.name} retiré.") }
                }) { Text("Retirer") }
            },
            dismissButton = {
                TextButton(onClick = { joueurASupprimer = null }) { Text("Annuler") }
            }
        )
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            title = { Text("Tout effacer ?") },
            text = { Text("Parties, decks et noms des joueurs seront remis à zéro. Pense à exporter une sauvegarde avant.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetAll()
                    showWipeDialog = false
                    scope.launch { snackbarHostState.showSnackbar("Application remise à neuf.") }
                }) { Text("Tout effacer") }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDialog = false }) { Text("Annuler") }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Effacer tout l'historique ?") },
            text = { Text("Les ${parties(state.games.size)} seront définitivement supprimées. Pense à exporter une sauvegarde avant.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAllGames()
                    showResetDialog = false
                    scope.launch { snackbarHostState.showSnackbar("Historique effacé.") }
                }) { Text("Effacer") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Annuler") }
            }
        )
    }
}


@Composable
private fun CarteSynchronisation(viewModel: AppViewModel) {
    val fluxReglages = remember(viewModel) { viewModel.syncSettings ?: MutableStateFlow(SyncSettings()) }
    val fluxEtat = remember(viewModel) { viewModel.syncState ?: MutableStateFlow<SyncState>(SyncState.Idle) }
    val reglages by fluxReglages.collectAsState()
    val etat by fluxEtat.collectAsState()

    var url by remember(reglages.url) { mutableStateOf(reglages.url) }
    var jeton by remember(reglages.token) { mutableStateOf(reglages.token) }
    var jetonVisible by rememberSaveable { mutableStateOf(false) }

    SectionCard(title = "Synchronisation entre vos deux téléphones") {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Activer la synchronisation", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Les parties et les decks sont mis en commun via votre propre serveur. " +
                        "Sans synchronisation, l'application reste entièrement hors ligne.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = reglages.enabled,
                onCheckedChange = { actif -> viewModel.updateSyncSettings { it.copy(enabled = actif) } }
            )
        }

        OutlinedTextField(
            value = url,
            onValueChange = {
                url = it
                viewModel.updateSyncSettings { reglage -> reglage.copy(url = it.trim()) }
            },
            label = { Text("Adresse de synchronisation") },
            placeholder = { Text("https://exemple.alwaysdata.net/sync.php") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = jeton,
            onValueChange = {
                jeton = it
                viewModel.updateSyncSettings { reglage -> reglage.copy(token = it.trim()) }
            },
            label = { Text("Jeton partagé") },
            singleLine = true,
            visualTransformation = if (jetonVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { jetonVisible = !jetonVisible }) {
                    Icon(
                        if (jetonVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (jetonVisible) "Masquer le jeton" else "Afficher le jeton"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            FilledTonalButton(
                onClick = { viewModel.syncNow() },
                enabled = etat != SyncState.Running && reglages.isConfigured
            ) {
                Icon(Icons.Filled.Sync, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Synchroniser")
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = when (val courant = etat) {
                    is SyncState.Running -> "Synchronisation en cours…"
                    is SyncState.Success ->
                        if (courant.received == 0) "À jour" else "${courant.received} élément(s) reçu(s)"
                    is SyncState.Failure -> courant.message
                    SyncState.Idle ->
                        if (reglages.lastSyncAt == 0L) "Jamais synchronisé"
                        else "Dernière synchro : " + formatShortDate(reglages.lastSyncAt) +
                            " à " + formatTime(reglages.lastSyncAt)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (etat is SyncState.Failure) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            "Les deux téléphones doivent utiliser exactement la même adresse et le même jeton. " +
                "Le jeton n'est jamais inclus dans les sauvegardes exportées.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LigneJoueurReglages(
    joueur: Player,
    libelle: String,
    testTag: String,
    suppressionPossible: Boolean,
    onRenommer: (String) -> Unit,
    onBasculerInvite: () -> Unit,
    onSupprimer: () -> Unit
) {
    // Le champ suit le nom venu de la synchronisation tant qu'on n'y touche pas.
    var nom by remember(joueur.id, joueur.name) { mutableStateOf(joueur.name) }
    var menuOuvert by remember { mutableStateOf(false) }

    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        OutlinedTextField(
            value = nom,
            onValueChange = {
                nom = it
                onRenommer(it)
            },
            label = { Text(libelle) },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag(testTag)
        )
        Box {
            IconButton(
                onClick = { menuOuvert = true },
                modifier = Modifier.testTag("menu-${joueur.id}")
            ) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Options pour ${joueur.name}")
            }
            DropdownMenu(expanded = menuOuvert, onDismissRequest = { menuOuvert = false }) {
                DropdownMenuItem(
                    text = {
                        Text(
                            if (joueur.guest) "Compter dans le score"
                            else "Marquer comme invité"
                        )
                    },
                    onClick = {
                        onBasculerInvite()
                        menuOuvert = false
                    }
                )
                if (suppressionPossible) {
                    DropdownMenuItem(
                        text = {
                            Text("Retirer", color = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            onSupprimer()
                            menuOuvert = false
                        }
                    )
                }
            }
        }
    }
}
