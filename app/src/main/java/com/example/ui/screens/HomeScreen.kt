package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.example.data.model.PdfFileModel
import com.example.ui.viewmodel.PdfViewModel
import com.example.ui.viewmodel.SortOption
import com.example.utils.PdfUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: PdfViewModel,
    onPdfOpen: (PdfFileModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val query by viewModel.searchQuery.collectAsState()
    val sortBy by viewModel.sortOption.collectAsState()
    val pdfs by viewModel.filteredPdfs.collectAsState()

    var showSortMenu by remember { mutableStateOf(false) }
    var fileToRename by remember { mutableStateOf<PdfFileModel?>(null) }
    var fileToDelete by remember { mutableStateOf<PdfFileModel?>(null) }
    var fileToLock by remember { mutableStateOf<PdfFileModel?>(null) }
    var passcodeToEnter by remember { mutableStateOf("") }

    // Scan initially or when active
    LaunchedEffect(Unit) {
        viewModel.scanFiles(context)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("PDF Documents", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = { viewModel.scanFiles(context) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh scan")
                    }
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(imageVector = Icons.Default.Sort, contentDescription = "Sort PDFs")
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Sort by Date (Newest)") },
                            onClick = {
                                viewModel.setSortOption(SortOption.DATE)
                                showSortMenu = false
                            },
                            leadingIcon = { Icon(Icons.Default.Schedule, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort by Name (A-Z)") },
                            onClick = {
                                viewModel.setSortOption(SortOption.NAME)
                                showSortMenu = false
                            },
                            leadingIcon = { Icon(Icons.Default.SortByAlpha, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort by Size (Largest)") },
                            onClick = {
                                viewModel.setSortOption(SortOption.SIZE)
                                showSortMenu = false
                            },
                            leadingIcon = { Icon(Icons.Default.Storage, null) }
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // Search Bar
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("Search PDF documents...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "Search icon") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_bar"),
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            )

            // Scanning Results
            if (pdfs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = "No files",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "No PDF files discovered.",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "Pull down or click refresh to search storage.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(pdfs, key = { it.filePath }) { pdf ->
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
                                // Simple toast or vibration could go here, we just close on mismatch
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

@Composable
fun PdfFileRow(
    pdf: PdfFileModel,
    onItemClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onShare: () -> Unit
) {
    var showOptions by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onItemClick() }
            .testTag("pdf_item_${pdf.title}"),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // PDF Page 1 Preview Thumbnail
            PdfThumbnailPreview(
                filePath = pdf.filePath,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.LightGray)
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Text Info Details
            Column(
                modifier = Modifier
                    .weight(1f)
                    .align(Alignment.CenterVertically)
            ) {
                Text(
                    text = pdf.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatFileSize(pdf.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                    Text(
                        text = formatDate(pdf.lastModified),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
                if (pdf.pageCount > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${pdf.pageCount} Pages",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            // Quick Actions Block
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (pdf.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (pdf.isFavorite) Color.Red else Color.Gray
                    )
                }

                Box {
                    IconButton(onClick = { showOptions = true }) {
                        Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Actions menu")
                    }
                    DropdownMenu(expanded = showOptions, onDismissRequest = { showOptions = false }) {
                        DropdownMenuItem(
                            text = { Text("Open Reader") },
                            onClick = {
                                onItemClick()
                                showOptions = false
                            },
                            leadingIcon = { Icon(Icons.Default.Book, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Rename File") },
                            onClick = {
                                onRename()
                                showOptions = false
                            },
                            leadingIcon = { Icon(Icons.Default.Edit, null) }
                        )
                        DropdownMenuItem(
                            text = { Text(if (pdf.isLocked) "Remove Password" else "Add Password") },
                            onClick = {
                                onLock()
                                showOptions = false
                            },
                            leadingIcon = { Icon(if (pdf.isLocked) Icons.Default.LockOpen else Icons.Default.Lock, null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Share document") },
                            onClick = {
                                onShare()
                                showOptions = false
                            },
                            leadingIcon = { Icon(Icons.Default.Share, null) }
                        )
                        Divider()
                        DropdownMenuItem(
                            text = { Text("Delete permanently", color = Color.Red) },
                            onClick = {
                                onDelete()
                                showOptions = false
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = Color.Red) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PdfThumbnailPreview(
    filePath: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmapState by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(filePath) {
        withContext(Dispatchers.IO) {
            val file = File(filePath)
            if (file.exists()) {
                bitmapState = PdfUtils.renderPageToBitmap(context, file, 0)
            }
        }
    }

    if (bitmapState != null) {
        Image(
            bitmap = bitmapState!!.asImageBitmap(),
            contentDescription = "PDF Page Thumbnail Preview",
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    return DecimalFormat("#,##0.#").format(bytes / Math.pow(1024.0, digitGroups.toDouble())) + " " + units[digitGroups]
}

fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

fun sharePdf(context: Context, file: File) {
    try {
        if (!file.exists()) return
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share PDF File via"))
    } catch (e: Exception) {
        Log.e("HomeScreen", "Error sharing PDF", e)
    }
}
