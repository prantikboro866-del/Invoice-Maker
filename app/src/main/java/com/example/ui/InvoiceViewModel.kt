package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Invoice
import com.example.data.InvoiceRepository
import com.example.data.LineItem
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.createDemoInvoice
import com.example.data.plusDaysIso
import com.example.data.todayIso
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ToastEvent(
    val message: String,
    val isError: Boolean = false,
)

enum class EditorTab {
    BUSINESS,
    CLIENT,
    ITEMS,
    PREVIEW,
    SAVED,
}

class InvoiceViewModel(
    private val repository: InvoiceRepository,
    val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
) : ViewModel() {

    // Auto-load demo invoice on fresh session just like the original web app
    private val _currentInvoice = MutableStateFlow(createDemoInvoice())
    val currentInvoice: StateFlow<Invoice> = _currentInvoice.asStateFlow()

    private val _userProfile = MutableStateFlow(
        UserProfile(
            id = currentUserId,
            userId = currentUserId,
            bizName = userDisplayName,
            email = userEmail,
        )
    )
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _activeTab = MutableStateFlow(EditorTab.BUSINESS)
    val activeTab: StateFlow<EditorTab> = _activeTab.asStateFlow()

    private val _events = MutableSharedFlow<ToastEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<ToastEvent> = _events.asSharedFlow()

    val savedInvoices: StateFlow<UiState<List<Invoice>>> = repository
        .observeInvoices(currentUserId)
        .map<List<Invoice>, UiState<List<Invoice>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing invoices", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load saved invoices."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading,
        )

    init {
        viewModelScope.launch {
            val result = repository.getOrCreateUserProfile(
                expectedUserId = currentUserId,
                defaultBizName = userDisplayName,
                email = userEmail,
            )
            result.onSuccess { profile ->
                _userProfile.value = profile
            }.onFailure { err ->
                Log.w(TAG, "Could not load user profile: ${err.message}")
            }
        }
    }

    fun selectTab(tab: EditorTab) {
        _activeTab.value = tab
    }

    fun emitMessage(message: String, isError: Boolean = false) {
        _events.tryEmit(ToastEvent(message = message, isError = isError))
    }

    fun updateInvoice(transform: (Invoice) -> Invoice) {
        _currentInvoice.update(transform)
    }

    fun addItem(
        description: String,
        qtyRaw: String,
        priceRaw: String,
        taxRaw: String,
    ): Boolean {
        val desc = description.trim()
        if (desc.isEmpty()) {
            emitMessage("Please enter a description for the item.", isError = true)
            return false
        }
        val qty = qtyRaw.trim().toDoubleOrNull()
        if (qty == null || qty <= 0.0 || qty > 1_000_000.0) {
            emitMessage("Please enter a valid quantity greater than 0.", isError = true)
            return false
        }
        val price = priceRaw.trim().toDoubleOrNull()
        if (price == null || price < 0.0 || price > 100_000_000.0) {
            emitMessage("Please enter a valid price.", isError = true)
            return false
        }
        val tax = if (taxRaw.isBlank()) 0.0 else taxRaw.trim().toDoubleOrNull()
        if (tax == null || tax < 0.0 || tax > 100.0) {
            emitMessage("Tax must be between 0% and 100%.", isError = true)
            return false
        }

        val current = _currentInvoice.value
        if (current.items.size >= 100) {
            emitMessage("Maximum of 100 line items per invoice.", isError = true)
            return false
        }

        val newItem = LineItem(
            id = UUID.randomUUID().toString(),
            description = desc.take(500),
            quantity = qty,
            price = price,
            tax = tax,
        )
        _currentInvoice.update { it.copy(items = it.items + newItem) }
        emitMessage("Item added to invoice.")
        return true
    }

    fun removeItem(itemId: String) {
        _currentInvoice.update { inv -> inv.copy(items = inv.items.filterNot { it.id == itemId }) }
        emitMessage("Item removed.")
    }

    fun clearAllItems() {
        if (_currentInvoice.value.items.isEmpty()) return
        _currentInvoice.update { it.copy(items = emptyList()) }
        emitMessage("All items removed.")
    }

    fun loadDemoData() {
        _currentInvoice.value = createDemoInvoice()
        emitMessage("Demo data loaded successfully!")
    }

    fun resetCurrentForm() {
        val profile = _userProfile.value
        _currentInvoice.value = Invoice(
            bizName = profile.bizName,
            bizEmail = profile.email.ifBlank { userEmail },
            invDate = todayIso(),
            invDue = plusDaysIso(14),
            invCurrency = "$",
        )
        emitMessage("Current invoice cleared.")
    }

    fun loadInvoiceIntoEditor(invoice: Invoice) {
        _currentInvoice.value = invoice.copy(items = invoice.items.map { it.copy() })
        _activeTab.value = EditorTab.BUSINESS
        emitMessage("Invoice ${invoice.invNumber} loaded into editor!")
    }

    fun saveCurrentInvoice() {
        val draft = _currentInvoice.value
        if (draft.invNumber.trim().isEmpty()) {
            emitMessage("Please enter an Invoice Number before saving.", isError = true)
            _activeTab.value = EditorTab.BUSINESS
            return
        }
        if (draft.bizName.trim().isEmpty()) {
            emitMessage("Please enter your Company Name before saving.", isError = true)
            _activeTab.value = EditorTab.BUSINESS
            return
        }
        if (_isSaving.value) return

        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveInvoice(currentUserId, draft)
            _isSaving.value = false
            result.onSuccess { saveResult ->
                val verb = if (saveResult.isUpdate) "updated" else "saved"
                emitMessage("Invoice ${draft.invNumber.trim()} $verb to cloud!")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to save invoice to cloud.", isError = true)
            }
        }
    }

    fun deleteSavedInvoice(invoice: Invoice) {
        val docId = invoice.id.ifBlank { return }
        viewModelScope.launch {
            val result = repository.deleteInvoice(currentUserId, docId)
            result.onSuccess {
                emitMessage("Invoice ${invoice.invNumber.ifBlank { docId }} deleted from cloud.")
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to delete invoice.", isError = true)
            }
        }
    }

    private companion object {
        const val TAG = "InvoiceVM"
    }
}
