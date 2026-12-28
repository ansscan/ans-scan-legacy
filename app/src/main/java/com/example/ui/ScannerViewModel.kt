package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.DocumentRepository
import com.example.data.ImageProcessor
import com.example.data.LibraryData
import com.example.model.MAX_DOCUMENT_PAGES
import com.example.model.PendingShare
import com.example.model.SaveAction
import com.example.model.ScanFilter
import com.example.model.ScannedDocument
import com.example.model.StorageStats
import com.example.util.ArabicUtils
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AppScreen {
  data object Home : AppScreen
  data object Review : AppScreen
  data class PageViewer(val pageIndex: Int) : AppScreen
}

data class ActiveDraft(
  val document: ScannedDocument,
  val isNewDocument: Boolean,
  val hasUnsavedChanges: Boolean,
)

data class SnackbarEvent(
  val message: String,
  val sharePayload: PendingShare? = null,
)

data class ScannerAppState(
  val screen: AppScreen = AppScreen.Home,
  val isLoadingLibrary: Boolean = true,
  val isBusy: Boolean = false,
  val documents: List<ScannedDocument> = emptyList(),
  val folders: List<String> = emptyList(),
  val selectedFolder: String? = null, // null = «كل المستندات»
  val searchQuery: String = "",
  val activeDraft: ActiveDraft? = null,
  val storageStats: StorageStats = StorageStats(),
) {
  val visibleDocuments: List<ScannedDocument>
    get() {
      val normalizedQuery = ArabicUtils.normalizeArabic(searchQuery)
      return documents
        .asSequence()
        .filter { doc ->
          selectedFolder == null || doc.folder == selectedFolder
        }
        .filter { doc ->
          if (normalizedQuery.isEmpty()) true
          else ArabicUtils.normalizeArabic(doc.name).contains(normalizedQuery)
        }
        .sortedByDescending { it.createdAt }
        .toList()
    }
}

class ScannerViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val repository = DocumentRepository(appContext)

  private val _state = MutableStateFlow(ScannerAppState())
  val state: StateFlow<ScannerAppState> = _state.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 4)
  val snackbarEvents: SharedFlow<SnackbarEvent> = _snackbarEvents.asSharedFlow()

  init {
    viewModelScope.launch {
      repository.cleanupStaleStaging()
      val library = repository.loadLibrary()
      val stats = repository.computeStorageStats(library.documents)
      _state.update {
        it.copy(
          isLoadingLibrary = false,
          documents = library.documents,
          folders = library.folders,
          storageStats = stats,
        )
      }
    }
  }

  fun pageFile(docId: String, fileName: String): File = repository.pageFile(docId, fileName)

  fun onSearchQueryChange(query: String) {
    _state.update { it.copy(searchQuery = query) }
  }

  fun selectFolder(folder: String?) {
    _state.update { it.copy(selectedFolder = folder) }
  }

  fun refreshStorageStats() {
    viewModelScope.launch {
      val stats = repository.computeStorageStats(_state.value.documents)
      _state.update { it.copy(storageStats = stats) }
    }
  }

  fun clearExports() {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      repository.clearExports()
      val stats = repository.computeStorageStats(_state.value.documents)
      _state.update { it.copy(isBusy = false, storageStats = stats) }
      emitSnackbar(appContext.getString(R.string.exports_cleared_message))
    }
  }

  // region Folder management

  fun createFolder(rawName: String): String? {
    val name = rawName.trim()
    if (name.isEmpty()) return appContext.getString(R.string.name_cannot_be_empty)
    val current = _state.value.folders
    if (current.any { ArabicUtils.normalizeArabic(it) == ArabicUtils.normalizeArabic(name) }) {
      return appContext.getString(R.string.folder_already_exists)
    }
    val updatedFolders = current + name
    _state.update { it.copy(folders = updatedFolders, selectedFolder = name) }
    persistLibrary()
    return null
  }

  fun renameFolder(oldName: String, rawNewName: String): String? {
    val newName = rawNewName.trim()
    if (newName.isEmpty()) return appContext.getString(R.string.name_cannot_be_empty)
    if (oldName == newName) return null
    val current = _state.value.folders
    if (current.any {
        it != oldName && ArabicUtils.normalizeArabic(it) == ArabicUtils.normalizeArabic(newName)
      }
    ) {
      return appContext.getString(R.string.folder_already_exists)
    }
    val updatedFolders = current.map { if (it == oldName) newName else it }
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.folder == oldName) doc.copy(folder = newName) else doc
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        if (draft.document.folder == oldName) {
          draft.copy(document = draft.document.copy(folder = newName))
        } else draft
      }
    _state.update {
      it.copy(
        folders = updatedFolders,
        documents = updatedDocs,
        selectedFolder = if (it.selectedFolder == oldName) newName else it.selectedFolder,
        activeDraft = updatedDraft,
      )
    }
    persistLibrary()
    return null
  }

  fun deleteFolder(folderName: String) {
    val updatedFolders = _state.value.folders.filterNot { it == folderName }
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.folder == folderName) doc.copy(folder = null) else doc
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        if (draft.document.folder == folderName) {
          draft.copy(document = draft.document.copy(folder = null))
        } else draft
      }
    _state.update {
      it.copy(
        folders = updatedFolders,
        documents = updatedDocs,
        selectedFolder = if (it.selectedFolder == folderName) null else it.selectedFolder,
        activeDraft = updatedDraft,
      )
    }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.folder_deleted_message))
  }

  // endregion

  // region Document library actions

  fun openDocument(doc: ScannedDocument) {
    _state.update {
      it.copy(
        activeDraft = ActiveDraft(document = doc, isNewDocument = false, hasUnsavedChanges = false),
        screen = AppScreen.Review,
      )
    }
  }

  fun renameDocument(docId: String, rawNewName: String) {
    val newName = rawNewName.trim()
    if (newName.isEmpty()) return
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.id == docId) doc.copy(name = newName) else doc
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        if (draft.document.id == docId) {
          draft.copy(document = draft.document.copy(name = newName))
        } else draft
      }
    _state.update { it.copy(documents = updatedDocs, activeDraft = updatedDraft) }
    persistLibrary()
  }

  fun moveDocumentToFolder(docId: String, folderName: String?) {
    val updatedDocs =
      _state.value.documents.map { doc ->
        if (doc.id == docId) doc.copy(folder = folderName) else doc
      }
    val updatedDraft =
      _state.value.activeDraft?.let { draft ->
        if (draft.document.id == docId) {
          draft.copy(document = draft.document.copy(folder = folderName))
        } else draft
      }
    _state.update { it.copy(documents = updatedDocs, activeDraft = updatedDraft) }
    persistLibrary()
    emitSnackbar(appContext.getString(R.string.document_moved_message))
  }

  fun deleteDocument(docId: String) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val updatedDocs = _state.value.documents.filterNot { it.id == docId }
      repository.deleteDocumentFiles(docId)
      val library = LibraryData(documents = updatedDocs, folders = _state.value.folders)
      repository.saveLibrary(library)
      val stats = repository.computeStorageStats(updatedDocs)
      _state.update { current ->
        current.copy(
          isBusy = false,
          documents = updatedDocs,
          storageStats = stats,
          activeDraft = if (current.activeDraft?.document?.id == docId) null else current.activeDraft,
          screen = if (current.activeDraft?.document?.id == docId) AppScreen.Home else current.screen,
        )
      }
      emitSnackbar(appContext.getString(R.string.document_deleted_message))
    }
  }

  fun exportSavedDocumentPdf(doc: ScannedDocument) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val pdfFile = repository.exportDocumentPdf(doc)
      val stats = repository.computeStorageStats(_state.value.documents)
      _state.update { it.copy(isBusy = false, storageStats = stats) }
      if (pdfFile != null) {
        emitSnackbar(
          message = appContext.getString(R.string.pdf_saved_message),
          sharePayload = PendingShare.Pdf(pdfFile.absolutePath, doc.name),
        )
      } else {
        emitSnackbar(appContext.getString(R.string.export_error_generic))
      }
    }
  }

  fun exportSavedDocumentJpegs(doc: ScannedDocument) {
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val files = repository.exportDocumentJpegs(doc)
      val stats = repository.computeStorageStats(_state.value.documents)
      _state.update { it.copy(isBusy = false, storageStats = stats) }
      if (files.isNotEmpty()) {
        emitSnackbar(
          message = appContext.getString(R.string.jpg_saved_message, files.size),
          sharePayload = PendingShare.Jpegs(files.map { it.absolutePath }, doc.name),
        )
      } else {
        emitSnackbar(appContext.getString(R.string.export_error_generic))
      }
    }
  }

  // endregion

  // region Scanning results

  fun onNewScanCompleted(uris: List<Uri>) {
    if (uris.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.scan_no_pages))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val docId = UUID.randomUUID().toString()
      val limitedUris = uris.take(MAX_DOCUMENT_PAGES)
      val pages = repository.importScannedUris(targetDocId = docId, uris = limitedUris, isStagedDraft = true)
      if (pages.isEmpty()) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.scan_no_pages))
        return@launch
      }
      val now = System.currentTimeMillis()
      val draftDoc =
        ScannedDocument(
          id = docId,
          name = ArabicUtils.defaultDocumentName(appContext, now),
          folder = _state.value.selectedFolder,
          createdAt = now,
          filter = ScanFilter.ORIGINAL,
          pages = pages,
        )
      _state.update {
        it.copy(
          isBusy = false,
          activeDraft = ActiveDraft(document = draftDoc, isNewDocument = true, hasUnsavedChanges = true),
          screen = AppScreen.Review,
        )
      }
    }
  }

  fun onAppendScanCompleted(uris: List<Uri>) {
    val draft = _state.value.activeDraft ?: return
    if (uris.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.scan_no_pages))
      return
    }
    val remaining = (MAX_DOCUMENT_PAGES - draft.document.pageCount).coerceAtLeast(0)
    if (remaining == 0) {
      emitSnackbar(appContext.getString(R.string.document_limit_reached))
      return
    }
    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val addedPages =
        repository.importScannedUris(
          targetDocId = draft.document.id,
          uris = uris.take(remaining),
          isStagedDraft = true,
        )
      if (addedPages.isEmpty()) {
        _state.update { it.copy(isBusy = false) }
        emitSnackbar(appContext.getString(R.string.scan_no_pages))
        return@launch
      }
      _state.update { current ->
        val currentDraft = current.activeDraft ?: return@update current.copy(isBusy = false)
        val updatedDoc = currentDraft.document.copy(pages = currentDraft.document.pages + addedPages)
        current.copy(
          isBusy = false,
          activeDraft = currentDraft.copy(document = updatedDoc, hasUnsavedChanges = true),
        )
      }
    }
  }

  fun onScanCancelled() {
    emitSnackbar(appContext.getString(R.string.scan_cancelled))
  }

  fun onScanError(message: String?) {
    val text =
      if (!message.isNullOrBlank()) {
        appContext.getString(R.string.scan_error_format, message)
      } else {
        appContext.getString(R.string.scan_error_generic)
      }
    emitSnackbar(text)
  }

  fun notifyPageLimitReached() {
    emitSnackbar(appContext.getString(R.string.document_limit_reached))
  }

  // endregion

  // region Review & Page Viewer editing

  fun openPageViewer(index: Int) {
    val draft = _state.value.activeDraft ?: return
    if (index in draft.document.pages.indices) {
      _state.update { it.copy(screen = AppScreen.PageViewer(index)) }
    }
  }

  fun closePageViewer() {
    _state.update { it.copy(screen = AppScreen.Review) }
  }

  fun updateDraftName(newName: String) {
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      current.copy(
        activeDraft =
          draft.copy(
            document = draft.document.copy(name = newName),
            hasUnsavedChanges = true,
          )
      )
    }
  }

  fun applyFilterToDocument(filter: ScanFilter) {
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      val clearedOverrides = draft.document.pages.map { it.copy(filterOverride = null) }
      current.copy(
        activeDraft =
          draft.copy(
            document = draft.document.copy(filter = filter, pages = clearedOverrides),
            hasUnsavedChanges = true,
          )
      )
    }
  }

  fun applyFilterToPage(pageIndex: Int, filter: ScanFilter?) {
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      if (pageIndex !in draft.document.pages.indices) return@update current
      val pages =
        draft.document.pages.mapIndexed { idx, page ->
          if (idx == pageIndex) page.copy(filterOverride = filter) else page
        }
      current.copy(
        activeDraft =
          draft.copy(
            document = draft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          )
      )
    }
  }

  fun rotatePage(pageIndex: Int, deltaDegrees: Int) {
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      if (pageIndex !in draft.document.pages.indices) return@update current
      val pages =
        draft.document.pages.mapIndexed { idx, page ->
          if (idx == pageIndex) {
            page.copy(rotationDegrees = ImageProcessor.normalizeRotation(page.rotationDegrees + deltaDegrees))
          } else page
        }
      current.copy(
        activeDraft =
          draft.copy(
            document = draft.document.copy(pages = pages),
            hasUnsavedChanges = true,
          )
      )
    }
  }

  /**
   * Moves page toward index - 1 (visual right in RTL) or index + 1 (visual left in RTL).
   */
  fun movePage(pageIndex: Int, deltaIndex: Int) {
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      val targetIndex = pageIndex + deltaIndex
      if (pageIndex !in draft.document.pages.indices || targetIndex !in draft.document.pages.indices) {
        return@update current
      }
      val mutable = draft.document.pages.toMutableList()
      val item = mutable.removeAt(pageIndex)
      mutable.add(targetIndex, item)
      val nextScreen =
        if (current.screen is AppScreen.PageViewer) AppScreen.PageViewer(targetIndex)
        else current.screen
      current.copy(
        screen = nextScreen,
        activeDraft =
          draft.copy(
            document = draft.document.copy(pages = mutable),
            hasUnsavedChanges = true,
          ),
      )
    }
  }

  fun deletePage(pageIndex: Int) {
    _state.update { current ->
      val draft = current.activeDraft ?: return@update current
      if (pageIndex !in draft.document.pages.indices) return@update current
      val mutable = draft.document.pages.toMutableList()
      mutable.removeAt(pageIndex)
      val nextScreen =
        when {
          mutable.isEmpty() -> AppScreen.Review
          current.screen is AppScreen.PageViewer ->
            AppScreen.PageViewer(pageIndex.coerceAtMost(mutable.lastIndex))
          else -> current.screen
        }
      current.copy(
        screen = nextScreen,
        activeDraft =
          draft.copy(
            document = draft.document.copy(pages = mutable),
            hasUnsavedChanges = true,
          ),
      )
    }
  }

  fun commitDraftAndSave(rawName: String, action: SaveAction) {
    val draft = _state.value.activeDraft ?: return
    if (draft.document.pages.isEmpty()) {
      emitSnackbar(appContext.getString(R.string.review_no_pages_title))
      return
    }
    val finalName = rawName.trim().ifEmpty { ArabicUtils.defaultDocumentName(appContext, draft.document.createdAt) }

    viewModelScope.launch {
      _state.update { it.copy(isBusy = true) }
      val committedDoc =
        repository.commitDocumentFiles(
          doc = draft.document.copy(name = finalName),
          isNewDocument = draft.isNewDocument,
        )
      val existingDocs = _state.value.documents
      val updatedDocs =
        if (existingDocs.any { it.id == committedDoc.id }) {
          existingDocs.map { if (it.id == committedDoc.id) committedDoc else it }
        } else {
          listOf(committedDoc) + existingDocs
        }.sortedByDescending { it.createdAt }

      repository.saveLibrary(LibraryData(documents = updatedDocs, folders = _state.value.folders))

      val shareEvent: SnackbarEvent =
        when (action) {
          SaveAction.LIBRARY_ONLY ->
            SnackbarEvent(appContext.getString(R.string.document_saved_message))
          SaveAction.EXPORT_PDF -> {
            val pdfFile = repository.exportDocumentPdf(committedDoc)
            if (pdfFile != null) {
              SnackbarEvent(
                message = appContext.getString(R.string.pdf_saved_message),
                sharePayload = PendingShare.Pdf(pdfFile.absolutePath, committedDoc.name),
              )
            } else {
              SnackbarEvent(appContext.getString(R.string.export_error_generic))
            }
          }
          SaveAction.EXPORT_JPG -> {
            val files = repository.exportDocumentJpegs(committedDoc)
            if (files.isNotEmpty()) {
              SnackbarEvent(
                message = appContext.getString(R.string.jpg_saved_message, files.size),
                sharePayload = PendingShare.Jpegs(files.map { it.absolutePath }, committedDoc.name),
              )
            } else {
              SnackbarEvent(appContext.getString(R.string.export_error_generic))
            }
          }
        }

      val stats = repository.computeStorageStats(updatedDocs)
      _state.update {
        it.copy(
          isBusy = false,
          documents = updatedDocs,
          storageStats = stats,
          activeDraft = null,
          screen = AppScreen.Home,
        )
      }
      _snackbarEvents.emit(shareEvent)
    }
  }

  fun discardActiveDraft() {
    val draft = _state.value.activeDraft
    viewModelScope.launch {
      if (draft != null) {
        repository.discardStagedDraft(draft.document.id)
      }
      _state.update {
        it.copy(
          activeDraft = null,
          screen = AppScreen.Home,
        )
      }
    }
  }

  // endregion

  private fun persistLibrary() {
    val snapshot = _state.value
    viewModelScope.launch {
      repository.saveLibrary(LibraryData(documents = snapshot.documents, folders = snapshot.folders))
      val stats = repository.computeStorageStats(snapshot.documents)
      _state.update { it.copy(storageStats = stats) }
    }
  }

  private fun emitSnackbar(message: String, sharePayload: PendingShare? = null) {
    _snackbarEvents.tryEmit(SnackbarEvent(message, sharePayload))
  }
}
