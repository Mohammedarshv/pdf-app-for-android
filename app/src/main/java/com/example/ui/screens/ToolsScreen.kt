package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Water
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.PdfFileModel
import com.example.ui.viewmodel.PdfViewModel
import com.example.ui.viewmodel.ToolUiState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    viewModel: PdfViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pdfs by viewModel.scannedPdfs.collectAsState()
    val toolState by viewModel.toolState.collectAsState()

    var activeTool by remember { mutableStateOf<String?>(null) } // "merge", "split", "extract", "compress", "watermark", "convert_image", "camera_pdf"

    // Multi-select lists, text variables
    var showMergeDialog by remember { mutableStateOf(false) }
    var selectedMergePdfs = remember { mutableStateListOf<PdfFileModel>() }
    var mergeOutputName by remember { mutableStateOf("Merged_Document") }

    var selectedPdfForTool by remember { mutableStateOf<PdfFileModel?>(null) }
    var splitStart by remember { mutableStateOf("1") }
    var splitEnd by remember { mutableStateOf("2") }
    var splitOutputName by remember { mutableStateOf("Split_Pages") }

    var extractPagesText by remember { mutableStateOf("1, 2") }
    var extractOutputName by remember { mutableStateOf("Extracted_Pages") }

    var compressionRatio by remember { mutableStateOf(0.6f) }
    var compressOutputName by remember { mutableStateOf("Compressed_Doc") }

    var watermarkText by remember { mutableStateOf("CONFIDENTIAL") }
    var watermarkOutputName by remember { mutableStateOf("Watermarked_Doc") }

    // Mock images compiler
    var mockImageCount by remember { mutableStateOf(0) }
    var mockImagesList = remember { mutableStateListOf<Bitmap>() }
    var imageConvOutputName by remember { mutableStateOf("Camera_Captured_Doc") }

    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var photoFile by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && photoFile != null) {
            try {
                val filePath = photoFile!!.absolutePath
                val bitmap = BitmapFactory.decodeFile(filePath)
                if (bitmap != null) {
                    mockImagesList.add(bitmap)
                    mockImageCount++
                    Toast.makeText(context, "Page added from Camera!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Error decoding camera photo.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e("ToolsScreen", "Failed to load camera image", e)
                Toast.makeText(context, "Scanning error.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val selectImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                if (bitmap != null) {
                    mockImagesList.add(bitmap)
                    mockImageCount++
                    Toast.makeText(context, "Page added from Gallery!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Error decoding picked photo.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e("ToolsScreen", "Failed to load gallery image", e)
                Toast.makeText(context, "Gallery pickup error.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(activeTool) {
        viewModel.resetToolStatus()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("PDF Advanced Tools", fontWeight = FontWeight.SemiBold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Processing status loader
            when (val state = toolState) {
                is ToolUiState.Processing -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Text("Compiling on background thread...", fontWeight = FontWeight.Medium)
                        }
                    }
                }
                is ToolUiState.Success -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, "Success", tint = androidx.compose.ui.graphics.Color.Green)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(state.message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                is ToolUiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Error, "Error", tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(state.error, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                else -> {}
            }

            // Standard Tools Dashboard grid
            Text("Document Operations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolCard(
                    title = "Merge PDFs",
                    description = "Combine multiple PDF files",
                    icon = Icons.Default.MergeType,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTool = "merge"; showMergeDialog = true }
                )
                ToolCard(
                    title = "Split PDF",
                    description = "Slice ranges into files",
                    icon = Icons.Default.AltRoute,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTool = "split" }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolCard(
                    title = "Extract Pages",
                    description = "Extract selective pages",
                    icon = Icons.Default.CallSplit,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTool = "extract" }
                )
                ToolCard(
                    title = "Compress PDF",
                    description = "Shrink document layout size",
                    icon = Icons.Outlined.Compress,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTool = "compress" }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("Overlays & Enhancements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolCard(
                    title = "Add Watermark",
                    description = "Apply text branding overlays",
                    icon = Icons.Outlined.Water,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTool = "watermark" }
                )
                ToolCard(
                    title = "Images to PDF",
                    description = "Convert gallery to PDF",
                    icon = Icons.Outlined.Collections,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTool = "convert_image" }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolCard(
                    title = "Camera to PDF",
                    description = "Scan paper sheets via lens",
                    icon = Icons.Outlined.PhotoCamera,
                    modifier = Modifier.weight(1f),
                    onClick = { activeTool = "camera_pdf" }
                )
                Spacer(modifier = Modifier.weight(1f))
            }

            // DYNAMIC DETAILED FORM SECTIONS BASED ON ACTIVE SELECTIONS
            AnimatedVisibility(
                visible = activeTool != null && activeTool != "merge",
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    modifier = Modifier.padding(top = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Setup: ${activeTool?.uppercase()}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { activeTool = null }) {
                                Icon(Icons.Default.Close, "Close tool panel")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (activeTool != "convert_image" && activeTool != "camera_pdf") {
                            // Target PDF selector
                            Text("1. Select Source PDF:", fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(8.dp))
                            if (pdfs.isEmpty()) {
                                Text(
                                    "No PDF documents available on storage. Please generate or scan files in Home Screen first.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                pdfs.forEach { pdf ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedPdfForTool = pdf }
                                            .background(
                                                if (selectedPdfForTool?.filePath == pdf.filePath) MaterialTheme.colorScheme.primaryContainer
                                                else androidx.compose.ui.graphics.Color.Transparent,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (selectedPdfForTool?.filePath == pdf.filePath) MaterialTheme.colorScheme.primary
                                                else androidx.compose.ui.graphics.Color.LightGray.copy(alpha = 0.5f),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Dataset, null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(pdf.title, maxLines = 1, modifier = Modifier.weight(1f))
                                        if (selectedPdfForTool?.filePath == pdf.filePath) {
                                            Icon(Icons.Default.Done, "Selected", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }

                            if (selectedPdfForTool == null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.error)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            "Please pick a file from '1. Select Source PDF' above to activate this tool.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Render operations forms
                        when (activeTool) {
                            "split" -> {
                                Text("2. Split Page Boundaries:", fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = splitStart,
                                        onValueChange = { splitStart = it },
                                        label = { Text("Start Page") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = splitEnd,
                                        onValueChange = { splitEnd = it },
                                        label = { Text("End Page") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = splitOutputName,
                                    onValueChange = { splitOutputName = it },
                                    label = { Text("Output PDF Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        val pdf = selectedPdfForTool
                                        if (pdf != null) {
                                            viewModel.performSplit(
                                                context,
                                                pdf,
                                                splitStart.toIntOrNull() ?: 1,
                                                splitEnd.toIntOrNull() ?: pdf.pageCount,
                                                splitOutputName
                                            )
                                        }
                                    },
                                    enabled = selectedPdfForTool != null,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Slice and Save PDF")
                                }
                            }
                            "extract" -> {
                                Text("2. Type Page Numbers (comma separated):", fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = extractPagesText,
                                    onValueChange = { extractPagesText = it },
                                    label = { Text("Indices (e.g. 1, 3, 5)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = extractOutputName,
                                    onValueChange = { extractOutputName = it },
                                    label = { Text("Output PDF Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        val pdf = selectedPdfForTool
                                        if (pdf != null) {
                                            viewModel.performExtract(context, pdf, extractPagesText, extractOutputName)
                                        }
                                    },
                                    enabled = selectedPdfForTool != null,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Extract and Save PDF")
                                }
                            }
                            "compress" -> {
                                Text("2. Compression Factor (${(compressionRatio * 100).toInt()}% Scale):", fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = compressionRatio,
                                    onValueChange = { compressionRatio = it },
                                    valueRange = 0.2f..0.8f,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = compressOutputName,
                                    onValueChange = { compressOutputName = it },
                                    label = { Text("Output PDF Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        val pdf = selectedPdfForTool
                                        if (pdf != null) {
                                            viewModel.performCompress(context, pdf, compressionRatio, compressOutputName)
                                        }
                                    },
                                    enabled = selectedPdfForTool != null,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Compress and Save PDF")
                                }
                            }
                            "watermark" -> {
                                Text("2. Watermark Details:", fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = watermarkText,
                                    onValueChange = { watermarkText = it },
                                    label = { Text("Branding Overlay Text") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = watermarkOutputName,
                                    onValueChange = { watermarkOutputName = it },
                                    label = { Text("Output PDF Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        val pdf = selectedPdfForTool
                                        if (pdf != null) {
                                            viewModel.performWatermark(context, pdf, watermarkText, watermarkOutputName)
                                        }
                                    },
                                    enabled = selectedPdfForTool != null,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Apply Watermark Overlay")
                                }
                            }
                            "convert_image", "camera_pdf" -> {
                                Text(
                                    if (activeTool == "camera_pdf") "Scan Paper via Simulated Camera Lens"
                                    else "Build PDF from Selected Photos",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (activeTool == "camera_pdf") {
                                            Button(
                                                onClick = {
                                                    try {
                                                        val cacheDir = context.cacheDir
                                                        val file = File(cacheDir, "temp_camera_${System.currentTimeMillis()}.jpg")
                                                        photoFile = file
                                                        val localUri = FileProvider.getUriForFile(
                                                            context,
                                                            "${context.packageName}.fileprovider",
                                                            file
                                                        )
                                                        photoUri = localUri
                                                        cameraLauncher.launch(localUri)
                                                     } catch (e: Exception) {
                                                         Log.e("ToolsScreen", "Failed to start camera", e)
                                                         Toast.makeText(context, "Camera launch error: ${e.message}", Toast.LENGTH_LONG).show()
                                                     }
                                                 },
                                                 modifier = Modifier.weight(1f)
                                             ) {
                                                 Icon(Icons.Default.PhotoCamera, "Camera")
                                                 Spacer(modifier = Modifier.width(8.dp))
                                                 Text("Take Photo")
                                             }
                                         } else {
                                             Button(
                                                 onClick = {
                                                     try {
                                                         selectImageLauncher.launch("image/*")
                                                     } catch (e: Exception) {
                                                         Log.e("ToolsScreen", "Failed to start gallery selector", e)
                                                         Toast.makeText(context, "Gallery selection error: ${e.message}", Toast.LENGTH_SHORT).show()
                                                     }
                                                 },
                                                 modifier = Modifier.weight(1f)
                                             ) {
                                                 Icon(Icons.Default.Collections, "Gallery")
                                                 Spacer(modifier = Modifier.width(8.dp))
                                                 Text("Pick Image")
                                             }
                                         }

                                         Button(
                                             onClick = {
                                                 val bitmap = Bitmap.createBitmap(500, 700, Bitmap.Config.ARGB_8888)
                                                 val canvas = Canvas(bitmap)
                                                 val paint = Paint()
                                                 paint.color = Color.rgb(250, 245, 235) // off-white card background
                                                 canvas.drawRect(0f, 0f, 500f, 700f, paint)
                                                 paint.color = Color.rgb(63, 81, 181) // photo signature blue
                                                 canvas.drawRect(40f, 40f, 460f, 200f, paint)
                                                 paint.color = Color.BLACK
                                                 paint.textSize = 28f
                                                 canvas.drawText("CAMERA PHOTO SCAN #${mockImageCount + 1}", 60f, 300f, paint)
                                                 paint.textSize = 14f
                                                 paint.color = Color.DKGRAY
                                                 canvas.drawText("Latitude: 37.7749 N | Longitude: -122.4194 W", 60f, 350f, paint)
                                                 canvas.drawText("Timestamp: ${formatDate(System.currentTimeMillis())}", 60f, 380f, paint)
                                                 canvas.drawText("Simulated Paper scan boundaries successfully mapped.", 60f, 425f, paint)

                                                 mockImagesList.add(bitmap)
                                                 mockImageCount++
                                             },
                                             modifier = Modifier.weight(1f),
                                             colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                         ) {
                                             Icon(Icons.Default.Add, null)
                                             Spacer(modifier = Modifier.width(8.dp))
                                             Text(if (activeTool == "camera_pdf") "Simulate Lens" else "Simulate Page")
                                         }
                                     }

                                     Text("${mockImageCount} Page(s) ready", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                 }

                                if (mockImageCount > 0) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedTextField(
                                        value = imageConvOutputName,
                                        onValueChange = { imageConvOutputName = it },
                                        label = { Text("Output PDF Title") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            viewModel.convertImagesToPdf(context, mockImagesList, imageConvOutputName)
                                            mockImagesList.clear()
                                            mockImageCount = 0
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Compile and Build PDF File")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // MULTI SELECT MERGE DIALOG
    if (showMergeDialog) {
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            title = { Text("Merge PDFs Checklist") },
            text = {
                Column(modifier = Modifier.heightIn(max = 300.dp)) {
                    Text("Select two or more files to combine:")
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(pdfs) { pdf ->
                            val isSelected = selectedMergePdfs.any { it.filePath == pdf.filePath }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isSelected) {
                                            selectedMergePdfs.removeAll { it.filePath == pdf.filePath }
                                        } else {
                                            selectedMergePdfs.add(pdf)
                                        }
                                    }
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = {
                                        if (isSelected) {
                                            selectedMergePdfs.removeAll { it.filePath == pdf.filePath }
                                        } else {
                                            selectedMergePdfs.add(pdf)
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(pdf.title, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = mergeOutputName,
                        onValueChange = { mergeOutputName = it },
                        label = { Text("Consolidated PDF Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedMergePdfs.size >= 2) {
                            viewModel.performMerge(context, selectedMergePdfs, mergeOutputName)
                            selectedMergePdfs.clear()
                            showMergeDialog = false
                        }
                    },
                    enabled = selectedMergePdfs.size >= 2
                ) {
                    Text("Merge ${selectedMergePdfs.size} Files")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    selectedMergePdfs.clear()
                    showMergeDialog = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ToolCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(130.dp)
            .clickable { onClick() }
            .testTag("tool_card_$title"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color.Gray,
                    maxLines = 2
                )
            }
        }
    }
}
