package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.search.BengaliTextNormalizer
import com.example.ui.components.BestAutoMatchCard
import com.example.ui.components.EmptyOnboardingContent
import com.example.ui.components.ImportProgressBanner
import com.example.ui.components.PdfLibraryBottomSheet
import com.example.ui.components.PdfLibrarySidebar
import com.example.ui.components.PdfPageViewerOverlay
import com.example.ui.components.VoterResultCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: VoterFinderViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showPdfSheet by remember { mutableStateOf(false) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.importPdf(uri)
        }
    }

    fun launchPdfPicker() {
        pdfPickerLauncher.launch(arrayOf("application/pdf"))
    }

    fun copySerialToClipboard(serial: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Voter Serial", serial))
        coroutineScope.launch {
            snackbarHostState.showSnackbar("সিরিয়াল নাম্বার কপি হয়েছে: $serial")
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val err = uiState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.dismissError()
        }
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissStatusBanner()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 680.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        title = {
                            Column {
                                Text(
                                    text = "ভোট সিরিয়াল",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val doc = uiState.selectedDocument
                                if (doc != null && !isWideScreen) {
                                    Text(
                                        text = "${doc.title} (${BengaliTextNormalizer.asciiDigitsToBengali(doc.totalVoters.toString())} জন)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            if (!isWideScreen && uiState.documents.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showPdfSheet = true },
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("switch_pdf_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("পিডিএফ (${BengaliTextNormalizer.asciiDigitsToBengali(uiState.documents.size.toString())})")
                                }
                            }
                        }
                    )
                },
                floatingActionButton = {
                    if (!isWideScreen && uiState.documents.isNotEmpty()) {
                        FloatingActionButton(
                            onClick = { launchPdfPicker() },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .testTag("fab_import_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.UploadFile,
                                contentDescription = "নতুন পিডিএফ ইম্পোর্ট করুন"
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWideScreen) {
                        PdfLibrarySidebar(
                            documents = uiState.documents,
                            selectedDocumentId = uiState.selectedDocumentId,
                            isImporting = uiState.importProgress != null,
                            onImportClick = { launchPdfPicker() },
                            onLoadDemoClick = viewModel::loadDemoVoterList,
                            onSelectDocument = viewModel::selectDocument,
                            onDeleteDocument = viewModel::deleteDocument
                        )
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        )
                    }

                    // Main search and serial workspace
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 760.dp)
                                .padding(horizontal = 16.dp)
                        ) {
                            AnimatedVisibility(visible = uiState.importProgress != null) {
                                uiState.importProgress?.let { progress ->
                                    ImportProgressBanner(
                                        progress = progress,
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )
                                }
                            }

                            val activeDoc = uiState.selectedDocument
                            if (activeDoc == null) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyOnboardingContent(
                                        onImportClick = { launchPdfPicker() },
                                        onLoadDemoClick = viewModel::loadDemoVoterList
                                    )
                                }
                            } else {
                                // Search Input Bar
                                OutlinedTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = viewModel::onSearchQueryChanged,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("voter_search_input"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                    ),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "সার্চ",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    trailingIcon = {
                                        if (uiState.searchQuery.isNotEmpty()) {
                                            IconButton(
                                                onClick = { viewModel.onSearchQueryChanged("") },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("clear_search_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Clear,
                                                    contentDescription = "সার্চ মুছুন"
                                                )
                                            }
                                        }
                                    },
                                    placeholder = {
                                        Text(
                                            text = "নাম বা সিরিয়াল লিখুন (যেমন: বশির, মোঃ বশির হোসাইন)",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { focusManager.clearFocus() }
                                    )
                                )

                                if (uiState.isSearching) {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                // Scanned PDF warning if image-only
                                if (activeDoc.isScannedImagePdf) {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Info,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "স্ক্যান করা ছবি পিডিএফ",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "এই পিডিএফ ফাইলে সরাসরি টেক্সট নেই (শুধু ছবি)। আপনি নিচের বাটন দিয়ে সব পাতা দেখে নিতে পারবেন।",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Button(
                                                onClick = { viewModel.openPageViewer(activeDoc, 1) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(Icons.Default.MenuBook, contentDescription = null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("পিডিএফ পাতা খুলুন")
                                            }
                                        }
                                    }
                                }

                                // Result count & strong match filter bar
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val countText = if (uiState.searchQuery.isBlank()) {
                                        "মোট ভোটার: ${BengaliTextNormalizer.asciiDigitsToBengali(activeDoc.totalVoters.toString())} জন"
                                    } else {
                                        "মিল পাওয়া গেছে: ${BengaliTextNormalizer.asciiDigitsToBengali(uiState.results.size.toString())}টি"
                                    }

                                    Text(
                                        text = countText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (uiState.searchQuery.trim().contains(' ')) {
                                            FilterChip(
                                                selected = uiState.onlyStrongMatches,
                                                onClick = viewModel::toggleOnlyStrongMatches,
                                                label = { Text("পুরো নাম মিল") },
                                                modifier = Modifier.testTag("strong_match_filter_chip")
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        TextButton(
                                            onClick = { viewModel.openPageViewer(activeDoc, 1) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("browse_pdf_pages_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MenuBook,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("পিডিএফ দেখুন")
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                val bestMatch = uiState.bestAutoMatch
                                val listItems = if (bestMatch != null) {
                                    uiState.results.filter { it.entry.id != bestMatch.entry.id }
                                } else {
                                    uiState.results
                                }

                                if (uiState.results.isEmpty() && uiState.searchQuery.isNotBlank() && !uiState.isSearching) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 16.dp)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(24.dp)
                                        ) {
                                            Text(
                                                text = "\"${uiState.searchQuery}\" নামে কোনো মিল পাওয়া যায়নি",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "শুধু নামের একটি অংশ লিখুন (যেমন: বশির) অথবা সিরিয়াল নাম্বার লিখে দেখুন।",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        contentPadding = PaddingValues(bottom = 96.dp),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("voter_results_list")
                                    ) {
                                        if (bestMatch != null) {
                                            item(key = "best_${bestMatch.entry.id}") {
                                                BestAutoMatchCard(
                                                    result = bestMatch,
                                                    searchQuery = uiState.searchQuery,
                                                    onCopySerial = ::copySerialToClipboard,
                                                    onOpenPage = { page ->
                                                        viewModel.openPageViewer(activeDoc, page)
                                                    }
                                                )
                                            }
                                        }

                                        if (bestMatch != null && listItems.isNotEmpty()) {
                                            item(key = "related_header") {
                                                Text(
                                                    text = "অন্যান্য মিল (${BengaliTextNormalizer.asciiDigitsToBengali(listItems.size.toString())}টি)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                                )
                                            }
                                        }

                                        items(listItems, key = { it.entry.id }) { result ->
                                            VoterResultCard(
                                                result = result,
                                                searchQuery = uiState.searchQuery,
                                                onCopySerial = ::copySerialToClipboard,
                                                onOpenPage = { page ->
                                                    viewModel.openPageViewer(activeDoc, page)
                                                }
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

        if (showPdfSheet) {
            PdfLibraryBottomSheet(
                documents = uiState.documents,
                selectedDocumentId = uiState.selectedDocumentId,
                isImporting = uiState.importProgress != null,
                onImportClick = { launchPdfPicker() },
                onLoadDemoClick = viewModel::loadDemoVoterList,
                onSelectDocument = viewModel::selectDocument,
                onDeleteDocument = viewModel::deleteDocument,
                onDismiss = { showPdfSheet = false }
            )
        }

        uiState.viewerState?.let { viewer ->
            PdfPageViewerOverlay(
                viewerState = viewer,
                onPageChange = viewModel::changeViewerPage,
                onClose = viewModel::closePageViewer
            )
        }
    }
}
