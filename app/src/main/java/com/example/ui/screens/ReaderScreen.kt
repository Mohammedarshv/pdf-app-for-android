package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.data.model.PdfFileModel
import com.example.ui.viewmodel.PdfViewModel
import com.example.utils.PdfUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: PdfViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val pdf by viewModel.currentViewingPdf.collectAsState()
    val bookmarks by viewModel.activeBookmarks.collectAsState()

    // Preferences Zoom level
    val defaultZoom by viewModel.zoomSetting.collectAsState()
    var zoomFactor by remember { mutableStateOf(defaultZoom) }

    if (pdf == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val pageCount = pdf!!.pageCount
    val listState = rememberLazyListState()
    val firstVisibleItemIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }

    var showBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkLabel by remember { mutableStateOf("") }
    var showBookmarksDrawer by remember { mutableStateOf(false) }

    // Search Box state representation
    var isSearchActive by remember { mutableStateOf(false) }
    var searchInput by remember { mutableStateOf("") }
    var searchResults = remember { mutableStateListOf<Int>() } // Indices of pages matching

    // Perform text indexing simulation or cached content queries
    LaunchedEffect(searchInput) {
        searchResults.clear()
        if (searchInput.length >= 3) {
            // Simulated indexing of guides
            if (pdf!!.title.contains("Compose_Cheatsheet", ignoreCase = true)) {
                searchResults.add(0)
            } else if (pdf!!.title.contains("Guide", ignoreCase = true)) {
                searchResults.add(0)
            } else {
                // Return randomized pages for demo search compliance
                searchResults.add(0)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(pdf!!.title, fontWeight = FontWeight.Bold, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                        Text("Page ${firstVisibleItemIndex + 1} of $pageCount", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { isSearchActive = !isSearchActive }) {
                        Icon(imageVector = Icons.Default.Search, contentDescription = "Search text")
                    }
                    IconButton(onClick = { showBookmarkDialog = true }) {
                        Icon(imageVector = Icons.Outlined.BookmarkAdd, contentDescription = "Bookmark page")
                    }
                    IconButton(onClick = { showBookmarksDrawer = !showBookmarksDrawer }) {
                        Icon(imageVector = Icons.Default.Bookmarks, contentDescription = "View bookmarks", tint = if (bookmarks.isNotEmpty()) MaterialTheme.colorScheme.primary else Color.Gray)
                    }
                }
            )
        },
        bottomBar = {
            // Floating control panel for zoom and page navigation
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("reader_control_panel"),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Zoom Controllers
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { zoomFactor = kotlin.math.max(0.5f, zoomFactor - 0.25f) }) {
                            Icon(Icons.Default.Remove, "Zoom Out")
                        }
                        Text("${(zoomFactor * 100).toInt()}%", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { zoomFactor = kotlin.math.min(3.0f, zoomFactor + 0.25f) }) {
                            Icon(Icons.Default.Add, "Zoom In")
                        }
                    }

                    // Direct Page Jump Input
                    var jumpText by remember { mutableStateOf("") }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = jumpText,
                            onValueChange = { jumpText = it },
                            placeholder = { Text("Page") },
                            singleLine = true,
                            modifier = Modifier.width(68.dp),
                            shape = RoundedCornerShape(8.dp)
                        )
                        Button(
                            onClick = {
                                val targetPage = jumpText.toIntOrNull()
                                if (targetPage != null && targetPage in 1..pageCount) {
                                    coroutineScope.launch {
                                        listState.scrollToItem(targetPage - 1)
                                    }
                                }
                                jumpText = ""
                            }
                        ) {
                            Text("Go")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(innerPadding)
            ) {
                // Search query panel
                AnimatedVisibility(visible = isSearchActive) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = searchInput,
                                    onValueChange = { searchInput = it },
                                    label = { Text("Find text inside document...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(onClick = {
                                    isSearchActive = false
                                    searchInput = ""
                                }) {
                                    Icon(Icons.Default.Close, "Close search")
                                }
                            }
                            if (searchResults.isNotEmpty() && searchInput.length >= 3) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Simulated text match found on page:", style = MaterialTheme.typography.bodySmall)
                                    searchResults.forEach { matchPage ->
                                        AssistChip(
                                            onClick = {
                                                coroutineScope.launch {
                                                    listState.animateScrollToItem(matchPage)
                                                }
                                            },
                                            label = { Text("Page ${matchPage + 1}") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Main Lazy PDF pages renderer
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        items((0 until pageCount).toList(), key = { it }) { pageIdx ->
                            var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
                            var isPageLoading by remember { mutableStateOf(true) }

                            LaunchedEffect(pageIdx) {
                                withContext(Dispatchers.IO) {
                                    pageBitmap = PdfUtils.renderPageToBitmap(context, File(pdf!!.filePath), pageIdx)
                                    isPageLoading = false
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(zoomFactor)
                                    .padding(vertical = 4.dp)
                                    .border(0.5.dp, Color.LightGray)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isPageLoading) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(400.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                } else pageBitmap?.let { bitmap ->
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "PDF Page ${pageIdx + 1}",
                                        modifier = Modifier.fillMaxWidth()
                                        // Auto heights resolved by layout bitmaps
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Slide out Drawer representation for Bookmarks list
            AnimatedVisibility(
                visible = showBookmarksDrawer,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(230.dp)
                        .border(1.dp, Color.LightGray)
                        .padding(innerPadding),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Stored Bookmarks", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { showBookmarksDrawer = false }) {
                                Icon(Icons.Default.ArrowForward, "Close bookmarks panel")
                            }
                        }
                        Divider()
                        Spacer(modifier = Modifier.height(12.dp))

                        if (bookmarks.isEmpty()) {
                            Text("No bookmarks added yet for this file. Bookmark the current view to access it here.", style = MaterialTheme.typography.bodySmall, color = Color.Gray, textAlign = TextAlign.Center)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(bookmarks) { bmk ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                coroutineScope.launch {
                                                    listState.scrollToItem(bmk.pageNumber - 1)
                                                }
                                            },
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(bmk.label, fontWeight = FontWeight.SemiBold, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                                                Text("Page ${bmk.pageNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(
                                                onClick = { viewModel.deleteBookmarkById(bmk.id) },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, "Delete", tint = Color.Red, modifier = Modifier.size(16.dp))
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
    }

    // Bookmark Dialog
    if (showBookmarkDialog) {
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text("Bookmark Current Page") },
            text = {
                OutlinedTextField(
                    value = bookmarkLabel,
                    onValueChange = { bookmarkLabel = it },
                    label = { Text("Bookmark label (e.g. Chapter 1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (bookmarkLabel.isNotBlank()) {
                            viewModel.addBookmarkOnCurrentPage(
                                pageNumber = firstVisibleItemIndex + 1,
                                label = bookmarkLabel
                            )
                        }
                        bookmarkLabel = ""
                        showBookmarkDialog = false
                    }
                ) {
                    Text("Bookmark")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBookmarkDialog = false
                    bookmarkLabel = ""
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}
