package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Science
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
import com.example.data.local.VoterDocumentEntity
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

    // System back button returns to Main / Home Page when inside any PDF or Demo
    BackHandler(
        enabled = uiState.selectedDocument != null && uiState.viewerState == null && !showPdfSheet
    ) {
        viewModel.goHome()
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importPdfs(uris)
        }
    }

    fun launchPdfPicker() {
        runCatching {
            pdfPickerLauncher.launch(arrayOf("application/pdf", "application/x-pdf"))
        }.onFailure {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("ফাইল ম্যানেজার খোলা যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।")
            }
        }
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
            val activeDoc = uiState.selectedDocument

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        navigationIcon = {
                            if (activeDoc != null) {
                                IconButton(
                                    onClick = { viewModel.goHome() },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("back_to_home_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "মেইন পেজে ফিরে যান"
                                    )
                                }
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = if (activeDoc != null && !isWideScreen) activeDoc.title else "ভোট সিরিয়াল",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (activeDoc != null && !isWideScreen) {
                                    Text(
                                        text = "${BengaliTextNormalizer.asciiDigitsToBengali(activeDoc.totalVoters.toString())} জন ভোটার • ${BengaliTextNormalizer.asciiDigitsToBengali(activeDoc.pageCount.toString())} পৃষ্ঠা",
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
                    if (!isWideScreen && activeDoc != null) {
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

                            if (activeDoc == null) {
                                if (uiState.documents.isEmpty()) {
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
                                    HomeSavedPdfsContent(
                                        documents = uiState.documents,
                                        isImporting = uiState.importProgress != null,
                                        onImportClick = { launchPdfPicker() },
                                        onLoadDemoClick = viewModel::loadDemoVoterList,
                                        onOpenDocument = viewModel::selectDocument,
                                        onDeleteDocument = viewModel::deleteDocument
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
                                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("পিডিএফ পাতা খুলুন")
                                            }
                                        }
                                    }
                                }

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
                                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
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

                                        itemsIndexed(
                                            items = listItems,
                                            key = { index, result -> "${result.entry.id}_$index" }
                                        ) { _, result ->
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

@Composable
private fun HomeSavedPdfsContent(
    documents: List<VoterDocumentEntity>,
    isImporting: Boolean,
    onImportClick: () -> Unit,
    onLoadDemoClick: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    onDeleteDocument: (VoterDocumentEntity) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_saved_pdfs_list")
    ) {
        item(key = "home_actions_card") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "ভোটের পিডিএফ যোগ করুন বা খুলুন",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "একসাথে এক বা একাধিক পিডিএফ ফাইল ইম্পোর্ট করুন, তারপর নিচের যেকোনো তালিকা খুলে নাম সার্চ করুন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onImportClick,
                        enabled = !isImporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("home_import_pdf_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("নতুন পিডিএফ ইম্পোর্ট করুন")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onLoadDemoClick,
                        enabled = !isImporting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("home_load_demo_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Science, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("ডেমো ভোটার তালিকা দিয়ে টেস্ট করুন")
                    }
                }
            }
        }

        item(key = "home_list_header") {
            Text(
                text = "ইম্পোর্ট করা পিডিএফ (${BengaliTextNormalizer.asciiDigitsToBengali(documents.size.toString())}টি)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        items(documents, key = { it.id }) { doc ->
            Card(
                onClick = { onOpenDocument(doc.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_pdf_card_${doc.id}"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val infoText = if (doc.isScannedImagePdf) {
                            "স্ক্যান ছবি • ${BengaliTextNormalizer.asciiDigitsToBengali(doc.pageCount.toString())} পৃষ্ঠা"
                        } else {
                            "${BengaliTextNormalizer.asciiDigitsToBengali(doc.totalVoters.toString())} জন ভোটার • ${BengaliTextNormalizer.asciiDigitsToBengali(doc.pageCount.toString())} পৃষ্ঠা"
                        }
                        Text(
                            text = infoText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onDeleteDocument(doc) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_delete_pdf_${doc.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "পিডিএফ মুছুন",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
