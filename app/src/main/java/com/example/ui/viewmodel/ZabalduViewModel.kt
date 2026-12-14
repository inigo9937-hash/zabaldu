package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Campaign
import com.example.data.model.CampaignVisibility
import com.example.data.model.CauseCategory
import com.example.data.model.Contribution
import com.example.data.model.CoverPreset
import com.example.data.model.Donation
import com.example.data.model.UserProfile
import com.example.data.repository.ZabalduRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface UiFeedback {
    data class Message(val text: String, val isError: Boolean = false) : UiFeedback
}

@OptIn(ExperimentalCoroutinesApi::class)
class ZabalduViewModel(
    private val repository: ZabalduRepository,
    val currentUserId: String,
    val currentUserName: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<CauseCategory?>(null)
    val selectedCategory: StateFlow<CauseCategory?> = _selectedCategory.asStateFlow()

    private val _selectedCampaignId = MutableStateFlow<String?>(null)

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedback = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 4)
    val feedback = _feedback.asSharedFlow()

    init {
        FirebaseAuth.getInstance().currentUser?.let { user ->
            viewModelScope.launch {
                repository.ensureUserProfile(user)
            }
        }
    }

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("No se pudo cargar tu perfil.")

    val publicCampaigns: StateFlow<UiState<List<Campaign>>> =
        repository.observePublicCampaigns(currentUserId)
            .toUiState("No se pudieron cargar las campañas.")

    val filteredPublicCampaigns: StateFlow<UiState<List<Campaign>>> =
        combine(publicCampaigns, _searchQuery, _selectedCategory) { state, query, category ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val trimmed = query.trim().lowercase()
                    val filtered = state.data.filter { campaign ->
                        val matchesCategory = category == null || campaign.categoryEnum == category
                        val matchesQuery = trimmed.isEmpty() ||
                            campaign.title.lowercase().contains(trimmed) ||
                            campaign.summary.lowercase().contains(trimmed) ||
                            campaign.location.lowercase().contains(trimmed) ||
                            campaign.ownerName.lowercase().contains(trimmed)
                        matchesCategory && matchesQuery
                    }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val myCampaigns: StateFlow<UiState<List<Campaign>>> =
        repository.observeMyCampaigns(currentUserId)
            .toUiState("No se pudieron cargar tus campañas.")

    val myContributions: StateFlow<UiState<List<Contribution>>> =
        repository.observeMyContributions(currentUserId)
            .toUiState("No se pudieron cargar tus aportaciones.")

    val selectedCampaign: StateFlow<UiState<Campaign?>> =
        _selectedCampaignId
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(null)
                else repository.observeCampaign(id, currentUserId)
            }
            .toUiState("No se pudo cargar el detalle de la campaña.")

    val selectedCampaignDonations: StateFlow<UiState<List<Donation>>> =
        _selectedCampaignId
            .flatMapLatest { id ->
                if (id.isNullOrBlank()) flowOf(emptyList())
                else repository.observeCampaignDonations(id, currentUserId)
            }
            .toUiState("No se pudieron cargar las aportaciones de esta campaña.")

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onCategorySelected(category: CauseCategory?) {
        _selectedCategory.value = category
    }

    fun selectCampaign(campaignId: String?) {
        _selectedCampaignId.value = campaignId
    }

    fun createCampaign(
        title: String,
        summary: String,
        story: String,
        category: CauseCategory,
        location: String,
        coverPreset: CoverPreset,
        goalEurosText: String,
        onCreated: (String) -> Unit
    ) {
        val goalEuros = goalEurosText.replace(",", ".").toDoubleOrNull()
        if (goalEuros == null || goalEuros < 10.0 || goalEuros > 1_000_000.0) {
            emitFeedback("Introduce una meta válida entre 10 € y 1.000.000 €.", isError = true)
            return
        }
        val goalCents = Math.round(goalEuros * 100.0)
        val profileName = (userProfile.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() } ?: currentUserName

        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createCampaign(
                ownerName = profileName,
                title = title,
                summary = summary,
                story = story,
                category = category,
                location = location,
                coverPreset = coverPreset,
                goalCents = goalCents
            )
            _isSubmitting.value = false
            result.onSuccess { newId ->
                emitFeedback("Campaña publicada con 0% comisiones.")
                onCreated(newId)
            }.onFailure { err ->
                emitFeedback(err.message ?: "No se pudo crear la campaña.", isError = true)
            }
        }
    }

    fun updateCampaign(
        campaignId: String,
        title: String,
        summary: String,
        story: String,
        category: CauseCategory,
        location: String,
        coverPreset: CoverPreset,
        goalEurosText: String,
        onUpdated: () -> Unit
    ) {
        val goalEuros = goalEurosText.replace(",", ".").toDoubleOrNull()
        if (goalEuros == null || goalEuros < 10.0 || goalEuros > 1_000_000.0) {
            emitFeedback("Introduce una meta válida entre 10 € y 1.000.000 €.", isError = true)
            return
        }
        val goalCents = Math.round(goalEuros * 100.0)

        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateCampaignDetails(
                campaignId = campaignId,
                title = title,
                summary = summary,
                story = story,
                category = category,
                location = location,
                coverPreset = coverPreset,
                goalCents = goalCents
            )
            _isSubmitting.value = false
            result.onSuccess {
                emitFeedback("Campaña actualizada correctamente.")
                onUpdated()
            }.onFailure { err ->
                emitFeedback(err.message ?: "No se pudo actualizar la campaña.", isError = true)
            }
        }
    }

    fun toggleVisibility(campaign: Campaign) {
        val next = if (campaign.visibilityEnum == CampaignVisibility.PUBLIC) {
            CampaignVisibility.PAUSED
        } else {
            CampaignVisibility.PUBLIC
        }
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.setCampaignVisibility(campaign.id, next)
            _isSubmitting.value = false
            result.onSuccess {
                val msg = if (next == CampaignVisibility.PUBLIC) {
                    "Campaña visible de nuevo para la comunidad."
                } else {
                    "Campaña pausada temporalmente."
                }
                emitFeedback(msg)
            }.onFailure { err ->
                emitFeedback(err.message ?: "No se pudo cambiar la visibilidad.", isError = true)
            }
        }
    }

    fun closeCampaign(campaign: Campaign) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.closeCampaign(campaign.id)
            _isSubmitting.value = false
            result.onSuccess {
                emitFeedback("Campaña marcada como finalizada.")
            }.onFailure { err ->
                emitFeedback(err.message ?: "No se pudo finalizar la campaña.", isError = true)
            }
        }
    }

    fun deleteCampaign(campaign: Campaign, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deleteEmptyCampaign(campaign)
            _isSubmitting.value = false
            result.onSuccess {
                emitFeedback("Campaña eliminada.")
                onDeleted()
            }.onFailure { err ->
                emitFeedback(err.message ?: "No se pudo eliminar la campaña.", isError = true)
            }
        }
    }

    fun donate(
        campaign: Campaign,
        amountEurosText: String,
        message: String,
        anonymousDonor: Boolean,
        onSuccess: () -> Unit
    ) {
        val euros = amountEurosText.replace(",", ".").toDoubleOrNull()
        if (euros == null || euros < 1.0 || euros > 100_000.0) {
            emitFeedback("Introduce una aportación válida entre 1 € y 100.000 €.", isError = true)
            return
        }
        val amountCents = Math.round(euros * 100.0)
        val profileName = (userProfile.value as? UiState.Success)?.data?.displayName
            ?.takeIf { it.isNotBlank() } ?: currentUserName

        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.donateToCampaign(
                campaign = campaign,
                donorName = profileName,
                amountCents = amountCents,
                message = message,
                anonymousDonor = anonymousDonor
            )
            _isSubmitting.value = false
            result.onSuccess {
                emitFeedback("¡Gracias! Tu aportación llegó íntegra (0 € de comisión).")
                onSuccess()
            }.onFailure { err ->
                emitFeedback(err.message ?: "No se pudo registrar la aportación.", isError = true)
            }
        }
    }

    fun updateProfile(displayName: String, bio: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateUserProfile(displayName, bio)
            _isSubmitting.value = false
            result.onSuccess {
                emitFeedback("Perfil actualizado.")
                onSaved()
            }.onFailure { err ->
                emitFeedback(err.message ?: "No se pudo guardar el perfil.", isError = true)
            }
        }
    }

    private fun emitFeedback(text: String, isError: Boolean = false) {
        _feedback.tryEmit(UiFeedback.Message(text, isError))
    }

    private fun <T> Flow<T>.toUiState(fallbackMessage: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream failure", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "ZabalduVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
