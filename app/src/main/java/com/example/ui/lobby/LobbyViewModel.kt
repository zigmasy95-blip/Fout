package com.example.ui.lobby

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MafiaRepository
import com.example.data.model.GameRoom
import com.example.data.model.ProfanityMode
import com.example.data.model.UiState
import com.example.data.model.UserPrivateContact
import com.example.data.model.UserProfile
import com.example.data.model.VoiceMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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

class LobbyViewModel(
    private val repository: MafiaRepository,
    private val currentUserId: String
) : ViewModel() {

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Profile observe error", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذّر تحميل الملف الشخصي"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val privateContact: StateFlow<UserPrivateContact?> = repository.observePrivateContact(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Private contact observe error", firestoreError ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val publicRooms: StateFlow<UiState<List<GameRoom>>> = repository.observePublicRooms()
        .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Public rooms error", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذّر تحميل الغرف العامة"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myRooms: StateFlow<List<GameRoom>> = repository.observeMyRooms(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "My rooms error", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null && user.uid == currentUserId) {
                repository.ensureUserProfile(
                    uid = user.uid,
                    displayName = user.displayName ?: "لاعب مافيا",
                    photoUrl = user.photoUrl?.toString()
                )
            }
        }
    }

    fun clearError() {
        _actionError.value = null
    }

    fun saveInAppRegistration(
        appName: String,
        appEmail: String,
        onSaved: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            val photoUrl = Firebase.auth.currentUser?.photoUrl?.toString()
            repository.saveInAppRegistration(
                uid = currentUserId,
                appName = appName,
                appEmail = appEmail,
                photoUrl = photoUrl
            ).onSuccess {
                _isBusy.value = false
                onSaved()
            }.onFailure { err ->
                _isBusy.value = false
                _actionError.value = err.localizedMessage ?: "تعذّر حفظ بيانات التسجيل الداخلي"
            }
        }
    }

    fun createRoom(
        name: String,
        privateRoom: Boolean,
        maxPlayers: Int,
        mafiaCount: Int,
        hasDoctor: Boolean,
        hasDetective: Boolean,
        dayDurationSec: Int,
        nightDurationSec: Int,
        voteDurationSec: Int,
        voiceMode: VoiceMode,
        profanityMode: ProfanityMode,
        customBannedWords: List<String>,
        onRoomReady: (String) -> Unit
    ) {
        if (_isBusy.value) return
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            repository.createRoom(
                name = name,
                privateRoom = privateRoom,
                maxPlayers = maxPlayers,
                mafiaCount = mafiaCount,
                hasDoctor = hasDoctor,
                hasDetective = hasDetective,
                dayDurationSec = dayDurationSec,
                nightDurationSec = nightDurationSec,
                voteDurationSec = voteDurationSec,
                voiceMode = voiceMode,
                profanityMode = profanityMode,
                customBannedWords = customBannedWords
            ).onSuccess { roomId ->
                _isBusy.value = false
                onRoomReady(roomId)
            }.onFailure { err ->
                _isBusy.value = false
                _actionError.value = err.localizedMessage ?: "تعذّر إنشاء الغرفة"
            }
        }
    }

    fun joinPublicRoom(roomId: String, onRoomReady: (String) -> Unit) {
        if (_isBusy.value) return
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            repository.joinRoom(roomId)
                .onSuccess {
                    _isBusy.value = false
                    onRoomReady(roomId)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionError.value = err.localizedMessage ?: "تعذّر الانضمام للغرفة"
                }
        }
    }

    fun joinByCode(code: String, onRoomReady: (String) -> Unit) {
        if (_isBusy.value) return
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            repository.joinRoomByCode(code)
                .onSuccess { roomId ->
                    _isBusy.value = false
                    onRoomReady(roomId)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _actionError.value = err.localizedMessage ?: "تعذّر الانضمام بالكود"
                }
        }
    }

    private companion object {
        const val TAG = "LobbyViewModel"
    }
}
