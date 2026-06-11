package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PdfFileModel
import com.example.ui.viewmodel.PdfViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentScreen(
    viewModel: PdfViewModel,
    onPdfOpen: (PdfFileModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val recentEntities by viewModel.recents.collectAsState()
    val scannedList by viewModel.scannedPdfs.collectAsState()

    // Map recent database entries to full physical models
    val recentPdfs = remember(recentEntities, scannedList) {
        recentEntities.mapNotNull { recent ->
            scannedList.find { it.filePath == recent.filePath } ?: File(recent.filePath).let { file ->
                if (file.exists()) {
                    PdfFileModel(
                        title = file.name,
                        filePath = file.absolutePath,
                        size = file.length(),
                        lastModified = file.lastModified(),
                        pageCount = 0,
                        isFavorite = false,
                        isLocked = false
                    )
                } else null
            }
        }
    }

    var showClearConfirm by remember { mutableStateOf(false) }
    var fileToRename by remember { mutableStateOf<PdfFileModel?>(null) }
    var fileToDelete by remember { mutableStateOf<PdfFileModel?>(null) }
    var fileToLock by remember { mutableStateOf<PdfFileModel?>(null) }
    var passcodeToEnter by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Recent Views", fontWeight = FontWeight.SemiBold) },
                actions = {
                    if (recentPdfs.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(imageVector = Icons.Default.DeleteSweep, contentDescription = "Clear all recent views")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (recentPdfs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = "Empty history",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "No recently read documents.",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Files you open will appear here for snapshot access.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recentPdfs, key = { it.filePath }) { pdf ->
                    PdfFileRow(
                        pdf = pdf,
                        onItemClick = { onPdfOpen(pdf) },
                        onToggleFavorite = { viewModel.toggleFavorite(pdf, context) },
                        onRename = { fileToRename = pdf },
                        onDelete = { fileToDelete = pdf },
                        onLock = { fileToLock = pdf },
                        onShare = { sharePdf(context, File(pdf.filePath)) }
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Recent list?") },
            text = { Text("Reset recently viewed status history? This doesn't delete files from disk storage.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearRecentsList()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Rename Dialog
    fileToRename?.let { pdf ->
        var tempName by remember { mutableStateOf(File(pdf.filePath).nameWithoutExtension) }
        AlertDialog(
            onDismissRequest = { fileToRename = null },
            title = { Text("Rename PDF File") },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    label = { Text("File Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (tempName.isNotBlank()) {
                            viewModel.renameFile(context, pdf, tempName)
                        }
                        fileToRename = null
                    }
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToRename = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Confirmation Dialog
    fileToDelete?.let { pdf ->
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            title = { Text("Delete PDF File?") },
            text = { Text("Are you sure you want to permanently delete \"${pdf.title}\" from device storage? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteFile(context, pdf)
                        fileToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Lock/Passcode Dialog
    fileToLock?.let { pdf ->
        AlertDialog(
            onDismissRequest = { fileToLock = null },
            title = { Text(if (pdf.isLocked) "Unlock / Remove Password" else "Add Password Protection") },
            text = {
                Column {
                    Text(
                        if (pdf.isLocked) "Enter your current padlock password to unlock this document."
                        else "Secure this PDF file. You will be prompted to enter this password every time you open this file."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = passcodeToEnter,
                        onValueChange = { passcodeToEnter = it },
                        label = { Text("Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pdf.isLocked) {
                            if (passcodeToEnter == pdf.userPasscode) {
                                viewModel.performUnlock(context, pdf)
                                fileToLock = null
                                passcodeToEnter = ""
                            } else {
                                passcodeToEnter = ""
                            }
                        } else {
                            if (passcodeToEnter.isNotBlank()) {
                                viewModel.performLock(context, pdf, passcodeToEnter)
                                fileToLock = null
                                passcodeToEnter = ""
                            }
                        }
                    }
                ) {
                    Text(if (pdf.isLocked) "Remove Password" else "Set Password")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    fileToLock = null
                    passcodeToEnter = ""
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}
