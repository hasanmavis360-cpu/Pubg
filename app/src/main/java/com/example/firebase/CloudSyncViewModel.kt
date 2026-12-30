package com.example.firebase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SavedProfile
import com.example.data.StabilizerSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class CloudSyncViewModel(
    private val repository: CloudSyncRepository,
    val currentUserId: String,
) : ViewModel() {

    val profilesState: StateFlow<CloudUiState<List<CloudProfile>>> = repository
        .observeProfiles(currentUserId)
        .map<List<CloudProfile>, CloudUiState<List<CloudProfile>>> { CloudUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            val message = when (firestoreError?.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Bulut erişim izni reddedildi"
                FirebaseFirestoreException.Code.UNAVAILABLE -> "Bulut bağlantısı şu an kullanılamıyor"
                else -> error.localizedMessage ?: "Bulut profilleri yüklenemedi"
            }
            emit(CloudUiState.Error(message))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudUiState.Loading,
        )

    val prefsState: StateFlow<CloudPrefs?> = repository
        .observePrefs(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null,
        )

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    fun syncNewProfile(
        profile: SavedProfile,
        gyroBoost500: Boolean,
        gyroBoostTarget: Int,
        targetHz: Int,
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.saveProfile(
                userId = currentUserId,
                profile = profile,
                gyroBoost500 = gyroBoost500,
                gyroBoostTarget = gyroBoostTarget,
                targetHz = targetHz,
            )
            _isSyncing.value = false
            _syncStatusMessage.value = if (result.isSuccess) {
                "\"${profile.name}\" buluta yedeklendi"
            } else {
                "Bulut yedekleme başarısız: ${result.exceptionOrNull()?.localizedMessage ?: "bilinmeyen hata"}"
            }
        }
    }

    fun deleteCloudProfile(profileId: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.deleteProfile(currentUserId, profileId)
            _isSyncing.value = false
            if (result.isFailure) {
                _syncStatusMessage.value = "Buluttan silme başarısız"
            }
        }
    }

    fun syncStabilizerPrefs(stabilizer: StabilizerSettings) {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.savePrefs(currentUserId, stabilizer)
            _isSyncing.value = false
            _syncStatusMessage.value = if (result.isSuccess) {
                "Ayarlar buluta senkronize edildi"
            } else {
                "Bulut senkronizasyonu başarısız"
            }
        }
    }

    fun syncAllLocalProfiles(
        profiles: List<SavedProfile>,
        gyroBoost500: Boolean,
        gyroBoostTarget: Int,
        targetHz: Int,
    ) {
        if (profiles.isEmpty()) {
            _syncStatusMessage.value = "Yedeklenecek yerel profil yok"
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            var okCount = 0
            profiles.forEach { profile ->
                val res = repository.saveProfile(
                    userId = currentUserId,
                    profile = profile,
                    gyroBoost500 = gyroBoost500,
                    gyroBoostTarget = gyroBoostTarget,
                    targetHz = targetHz,
                )
                if (res.isSuccess) okCount++
            }
            _isSyncing.value = false
            _syncStatusMessage.value = "$okCount / ${profiles.size} profil buluta yedeklendi"
        }
    }

    fun clearSyncMessage() {
        _syncStatusMessage.value = null
    }
}
