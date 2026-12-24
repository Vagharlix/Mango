package com.mango.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mango.MangoApp
import com.mango.data.BackupCodec
import com.mango.data.Backups
import com.mango.data.Repository

class KlimbExportViewModel(repo: Repository, private val backups: Backups) : MangoViewModel(repo) {
    fun export(uri: Uri) = launchSafe {
        backups.saveClimbingTo(uri)
        toast("Saved – now restore this file in Klimb")
    }

    fun delete(onDone: () -> Unit) = launchSafe {
        repo.deleteClimbingExport()
        onDone()
    }
}

/** The way out for the climbing data of Mango 1: a file that Klimb restores. */
@Composable
fun KlimbExportScreen(onBack: () -> Unit) {
    val backups = (LocalContext.current.applicationContext as MangoApp).backups
    val vm = mangoViewModel { KlimbExportViewModel(it, backups) }
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val links = LocalUriHandler.current
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupCodec.MIME)) { uri -> uri?.let(vm::export) }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BackHeader("Climbing moved to Klimb", onBack)
            Text(
                "Climbing training now has its own app, Klimb. Mango kept your climbing settings, grades, weak points and test results: " +
                    "bring them over with a file.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionCard {
                listOf("Save the file below.", "Install and open Klimb.", "On its welcome screen, choose Restore a backup and pick the file.")
                    .forEachIndexed { i, step -> Text("${i + 1}. $step", fontSize = 15.sp) }
                PrimaryButton("Save my climbing data…", { saveFile.launch("mango-climbing.json") }, Modifier.fillMaxWidth(), icon = Icons.Filled.FileDownload)
                TextButton(onClick = { links.openUri("https://github.com/Vagharlix/Klimb/releases/latest") }) { Text("Get Klimb") }
            }
            TextButton(onClick = { confirmDelete = true }) { Text("Everything is in Klimb: delete it from Mango", color = Danger) }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete the climbing data?") },
            text = { Text("Mango forgets your climbing settings and test results. This can't be undone, so check them in Klimb first.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(onBack)
                }) { Text("Delete", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
