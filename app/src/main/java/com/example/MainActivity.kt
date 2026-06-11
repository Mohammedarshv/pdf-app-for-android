package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.database.PdfDatabase
import com.example.data.model.PdfFileModel
import com.example.data.repository.PdfRepository
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.PdfViewModel
import com.example.ui.viewmodel.PdfViewModelFactory

class MainActivity : ComponentActivity() {

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val storageGranted = permissions[Manifest.permission.READ_EXTERNAL_STORAGE] ?: false
        if (storageGranted) {
            Toast.makeText(this, "Storage scanner permission authorized!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Database and Repository instantiation (Constructor simple DI)
        val database = PdfDatabase.getDatabase(applicationContext)
        val repository = PdfRepository(database.pdfDao())

        setContent {
            // Obtain ViewModel bound with Repository Factory
            val pdfViewModel: PdfViewModel = viewModel(
                factory = PdfViewModelFactory(repository)
            )

            val themePref by pdfViewModel.themeSetting.collectAsState()
            val useDarkTheme = when (themePref) {
                "Dark" -> true
                "Light" -> false
                else -> isSystemInDarkTheme()
            }

            MyApplicationTheme(darkTheme = useDarkTheme) {
                AppNavigator(
                    viewModel = pdfViewModel,
                    onRequestPermissions = { checkAndRequestPermissions() }
                )
            }
        }
    }

    private fun checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            val missing = mutableListOf<String>()
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                missing.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                missing.add(Manifest.permission.CAMERA)
            }
            if (missing.isNotEmpty()) {
                requestPermissionsLauncher.launch(missing.toTypedArray())
            }
        } else {
            // On SDK 13+ standard scoped folders work fine, just request camera if wanted
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            }
        }
    }
}

@Composable
fun AppNavigator(
    viewModel: PdfViewModel,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf("home") } // "home", "recent", "favorites", "tools", "settings"
    var isReaderMode by remember { mutableStateOf(false) }

    var pdfToAuthorizeForReader by remember { mutableStateOf<PdfFileModel?>(null) }
    var inputPasscode by remember { mutableStateOf("") }
    var passcodeError by remember { mutableStateOf(false) }

    // Request permissions once on launch
    LaunchedEffect(Unit) {
        onRequestPermissions()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isReaderMode) {
            // Full Screen Reader Screen
            ReaderScreen(
                viewModel = viewModel,
                onBack = {
                    isReaderMode = false
                    viewModel.setViewingPdf(null, context)
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Primary Bottom Nav Frame
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars).testTag("bottom_nav")
                    ) {
                        NavigationBarItem(
                            selected = currentTab == "home",
                            onClick = { currentTab = "home" },
                            icon = { Icon(imageVector = if (currentTab == "home") Icons.Filled.Home else Icons.Outlined.Home, contentDescription = "Home") },
                            label = { Text("Home") },
                            modifier = Modifier.testTag("nav_tab_home")
                        )
                        NavigationBarItem(
                            selected = currentTab == "recent",
                            onClick = { currentTab = "recent" },
                            icon = { Icon(imageVector = if (currentTab == "recent") Icons.Filled.History else Icons.Outlined.History, contentDescription = "Recent") },
                            label = { Text("Recent") },
                            modifier = Modifier.testTag("nav_tab_recent")
                        )
                        NavigationBarItem(
                            selected = currentTab == "favorites",
                            onClick = { currentTab = "favorites" },
                            icon = { Icon(imageVector = if (currentTab == "favorites") Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = "Favorites") },
                            label = { Text("Favorites") },
                            modifier = Modifier.testTag("nav_tab_fav")
                        )
                        NavigationBarItem(
                            selected = currentTab == "tools",
                            onClick = { currentTab = "tools" },
                            icon = { Icon(imageVector = if (currentTab == "tools") Icons.Filled.Build else Icons.Outlined.Build, contentDescription = "Tools") },
                            label = { Text("Tools") },
                            modifier = Modifier.testTag("nav_tab_tools")
                        )
                        NavigationBarItem(
                            selected = currentTab == "settings",
                            onClick = { currentTab = "settings" },
                            icon = { Icon(imageVector = if (currentTab == "settings") Icons.Filled.Settings else Icons.Outlined.Settings, contentDescription = "Settings") },
                            label = { Text("Settings") },
                            modifier = Modifier.testTag("nav_tab_settings")
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                ) {
                    when (currentTab) {
                        "home" -> HomeScreen(
                            viewModel = viewModel,
                            onPdfOpen = { pdf ->
                                if (pdf.isLocked) {
                                    pdfToAuthorizeForReader = pdf
                                    passcodeError = false
                                } else {
                                    viewModel.setViewingPdf(pdf, context)
                                    isReaderMode = true
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        "recent" -> RecentScreen(
                            viewModel = viewModel,
                            onPdfOpen = { pdf ->
                                if (pdf.isLocked) {
                                    pdfToAuthorizeForReader = pdf
                                    passcodeError = false
                                } else {
                                    viewModel.setViewingPdf(pdf, context)
                                    isReaderMode = true
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        "favorites" -> FavoritesScreen(
                            viewModel = viewModel,
                            onPdfOpen = { pdf ->
                                if (pdf.isLocked) {
                                    pdfToAuthorizeForReader = pdf
                                    passcodeError = false
                                } else {
                                    viewModel.setViewingPdf(pdf, context)
                                    isReaderMode = true
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        "tools" -> ToolsScreen(
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize()
                        )
                        "settings" -> SettingsScreen(
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Passcode Lock Entry Dialog
        pdfToAuthorizeForReader?.let { pdf ->
            AlertDialog(
                onDismissRequest = {
                    pdfToAuthorizeForReader = null
                    inputPasscode = ""
                },
                title = { Text("File Password Required") },
                text = {
                    Column {
                        Text("This document (\"${pdf.title}\") is locked under passcode protection inside the PDF Manager database. Please enter password to read:")
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = inputPasscode,
                            onValueChange = {
                                inputPasscode = it
                                passcodeError = false
                            },
                            label = { Text("Enter Passcode") },
                            singleLine = true,
                            isError = passcodeError,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (passcodeError) {
                            Text(
                                text = "Incorrect passcode. Please try again.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (inputPasscode == pdf.userPasscode) {
                                viewModel.setViewingPdf(pdf, context)
                                isReaderMode = true
                                pdfToAuthorizeForReader = null
                                inputPasscode = ""
                            } else {
                                passcodeError = true
                            }
                        }
                    ) {
                        Text("Unlock and Open")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        pdfToAuthorizeForReader = null
                        inputPasscode = ""
                    }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
