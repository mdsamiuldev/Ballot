package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.VoterDatabase
import com.example.data.local.VoterDocumentEntity
import com.example.data.repository.ImportProgress
import com.example.data.repository.VoterRepository
import com.example.domain.search.MatchQuality
import com.example.domain.search.VoterSearchResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PdfViewerState(
    val documentTitle: String,
    val filePath: String,
    val currentPage: Int,
    val totalPages: Int
)

data class VoterFinderUiState(
    val documents: List<VoterDocumentEntity> = emptyList(),
    val selectedDocumentId: Long? = null,
    val searchQuery: String = "",
    val onlyStrongMatches: Boolean = false,
    val results: List<VoterSearchResult> = emptyList(),
    val bestAutoMatch: VoterSearchResult? = null,
    val isSearching: Boolean = false,
    val importProgress: ImportProgress? = null,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val viewerState: PdfViewerState? = null
) {
    val selectedDocument: VoterDocumentEntity?
        get() = documents.firstOrNull { it.id == selectedDocumentId }
}

class VoterFinderViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VoterRepository(
        context = application.applicationContext,
        dao = VoterDatabase.getInstance(application.applicationContext).voterDao()
    )

    private val _uiState = MutableStateFlow(VoterFinderUiState())
    val uiState: StateFlow<VoterFinderUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            repository.documentsFlow.collectLatest { docs ->
                val stateSnapshot = _uiState.value
                val currentId = stateSnapshot.selectedDocumentId
                val nextSelectedId = when {
                    currentId != null && docs.any { it.id == currentId } -> currentId
                    currentId != null && stateSnapshot.importProgress != null -> currentId
                    else -> null
                }
                _uiState.update {
                    it.copy(
                        documents = docs,
                        selectedDocumentId = nextSelectedId
                    )
                }
                if (nextSelectedId != null && docs.any { it.id == nextSelectedId }) {
                    triggerSearch(immediate = true)
                }
            }
        }
    }

    fun selectDocument(documentId: Long) {
        if (_uiState.value.selectedDocumentId == documentId) return
        _uiState.update {
            it.copy(
                selectedDocumentId = documentId,
                searchQuery = "",
                onlyStrongMatches = false
            )
        }
        triggerSearch(immediate = true)
    }

    fun goHome() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                selectedDocumentId = null,
                searchQuery = "",
                onlyStrongMatches = false,
                results = emptyList(),
                bestAutoMatch = null,
                isSearching = false,
                viewerState = null
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        triggerSearch(immediate = query.isBlank())
    }

    fun toggleOnlyStrongMatches() {
        _uiState.update { it.copy(onlyStrongMatches = !it.onlyStrongMatches) }
        triggerSearch(immediate = true)
    }

    fun importPdfs(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.importProgress != null) return
        viewModelScope.launch {
            var lastSuccessDoc: VoterDocumentEntity? = null
            var totalImportedCount = 0

            for (uri in uris) {
                _uiState.update {
                    it.copy(
                        errorMessage = null,
                        statusBanner = null,
                        importProgress = ImportProgress(
                            fileName = "পিডিএফ লোড হচ্ছে...",
                            currentPage = 0,
                            totalPages = 1,
                            votersParsed = 0
                        )
                    )
                }

                val result = repository.importPdf(uri) { progress ->
                    _uiState.update { it.copy(importProgress = progress) }
                }

                result.fold(
                    onSuccess = { importedDoc ->
                        lastSuccessDoc = importedDoc
                        totalImportedCount++
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                errorMessage = error.localizedMessage ?: "পিডিএফ ফাইল ইম্পোর্ট করতে সমস্যা হয়েছে।"
                            )
                        }
                    }
                )
            }

            val doc = lastSuccessDoc
            if (doc != null) {
                val bannerText = when {
                    totalImportedCount > 1 -> "$totalImportedCount টি পিডিএফ ইম্পোর্ট সম্পন্ন! এখন নাম লিখে সার্চ করুন।"
                    doc.isScannedImagePdf -> "${doc.title}: স্ক্যান করা ছবি পিডিএফ (টেক্সট পাওয়া যায়নি)।"
                    else -> "${doc.title} ইম্পোর্ট সম্পন্ন (${doc.totalVoters} জন ভোটার)।"
                }
                _uiState.update {
                    it.copy(
                        importProgress = null,
                        selectedDocumentId = doc.id,
                        searchQuery = "",
                        statusBanner = bannerText
                    )
                }
                triggerSearch(immediate = true)
            } else {
                _uiState.update { it.copy(importProgress = null) }
            }
        }
    }

    fun loadDemoVoterList() {
        if (_uiState.value.importProgress != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
            val result = repository.loadDemoVoterDocument()
            result.fold(
                onSuccess = { demoDoc ->
                    _uiState.update {
                        it.copy(
                            selectedDocumentId = demoDoc.id,
                            searchQuery = "",
                            statusBanner = "ডেমো ভোটার তালিকা লোড হয়েছে (${demoDoc.totalVoters} জন)। এখন \"বশির\" বা \"মোহাম্মদ বশির হোসাইন\" লিখে টেস্ট করুন!"
                        )
                    }
                    triggerSearch(immediate = true)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            errorMessage = error.localizedMessage ?: "ডেমো তালিকা লোড করা যায়নি।"
                        )
                    }
                }
            )
        }
    }

    fun deleteDocument(document: VoterDocumentEntity) {
        viewModelScope.launch {
            if (_uiState.value.selectedDocumentId == document.id) {
                goHome()
            }
            repository.deleteDocument(document)
        }
    }

    fun openPageViewer(document: VoterDocumentEntity, pageNumber: Int) {
        _uiState.update {
            it.copy(
                viewerState = PdfViewerState(
                    documentTitle = document.title,
                    filePath = document.localFilePath,
                    currentPage = pageNumber.coerceIn(1, document.pageCount.coerceAtLeast(1)),
                    totalPages = document.pageCount.coerceAtLeast(1)
                )
            )
        }
    }

    fun changeViewerPage(newPage: Int) {
        _uiState.update { state ->
            val viewer = state.viewerState ?: return@update state
            state.copy(
                viewerState = viewer.copy(
                    currentPage = newPage.coerceIn(1, viewer.totalPages)
                )
            )
        }
    }

    fun closePageViewer() {
        _uiState.update { it.copy(viewerState = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun triggerSearch(immediate: Boolean) {
        searchJob?.cancel()
        val docId = _uiState.value.selectedDocumentId
        if (docId == null) {
            _uiState.update {
                it.copy(
                    results = emptyList(),
                    bestAutoMatch = null,
                    isSearching = false
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            if (!immediate) {
                _uiState.update { it.copy(isSearching = true) }
                delay(70)
            }

            val query = _uiState.value.searchQuery
            val onlyStrong = _uiState.value.onlyStrongMatches
            val allMatches = repository.searchInDocument(
                documentId = docId,
                query = query,
                onlyStrongMatches = onlyStrong
            )

            val topMatch = if (query.isNotBlank() && allMatches.isNotEmpty()) {
                val first = allMatches.first()
                when (first.matchQuality) {
                    MatchQuality.EXACT_FULL,
                    MatchQuality.STRONG_ALL_TOKENS,
                    MatchQuality.SERIAL_OR_ID_MATCH -> first
                    MatchQuality.PARTIAL_MATCH -> if (allMatches.size == 1) first else null
                }
            } else {
                null
            }

            _uiState.update {
                it.copy(
                    results = allMatches,
                    bestAutoMatch = topMatch,
                    isSearching = false
                )
            }
        }
    }
}
