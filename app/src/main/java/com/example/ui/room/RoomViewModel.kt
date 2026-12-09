package com.example.ui.room

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MafiaRepository
import com.example.data.model.ChatChannel
import com.example.data.model.ChatMessage
import com.example.data.model.GameRoom
import com.example.data.model.PlayerRole
import com.example.data.model.ProfanityMode
import com.example.data.model.RoomStatus
import com.example.data.model.UiState
import com.example.data.model.VoiceMode
import com.example.data.moderation.ProfanityFilterEngine
import com.example.data.voice.VoiceChatManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RoomViewModel(
    appContext: Context,
    private val repository: MafiaRepository,
    private val roomId: String,
    val currentUserId: String
) : ViewModel() {

    val roomState: StateFlow<UiState<GameRoom?>> = repository.observeRoom(roomId)
        .map<GameRoom?, UiState<GameRoom?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Room observe error", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذّر الاتصال بالغرفة"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messages: StateFlow<List<ChatMessage>> = repository.observeMessages(roomId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Messages observe error", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _remainingSeconds = MutableStateFlow(0L)
    val remainingSeconds: StateFlow<Long> = _remainingSeconds.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _profanityWarning = MutableStateFlow<String?>(null)
    val profanityWarning: StateFlow<String?> = _profanityWarning.asStateFlow()

    private val _selectedChannel = MutableStateFlow(ChatChannel.ALL)
    val selectedChannel: StateFlow<ChatChannel> = _selectedChannel.asStateFlow()

    private val _localMutedRefresh = MutableStateFlow(0)
    val localMutedRefresh: StateFlow<Int> = _localMutedRefresh.asStateFlow()

    private var recordedRoundFinish = -1L
    private var advancingLock = false

    val voiceManager: VoiceChatManager = VoiceChatManager(
        context = appContext,
        scope = viewModelScope,
        onSendVoiceFrame = { audioB64, seq ->
            val room = currentRoom() ?: return@VoiceChatManager
            val channel = activeVoiceChannel(room)
            repository.sendVoiceFrame(room, channel, audioB64, seq)
        },
        onSpeakingStateChanged = { speaking ->
            val room = currentRoom() ?: return@VoiceChatManager
            viewModelScope.launch {
                repository.setSpeakingState(room, speaking)
            }
        }
    )

    val isMicActive: StateFlow<Boolean> = voiceManager.isMicActive
    val isSpeakerOn: StateFlow<Boolean> = voiceManager.isSpeakerOn
    val micLevel: StateFlow<Float> = voiceManager.micLevel
    val activeSpeakerName: StateFlow<String?> = voiceManager.activeSpeakerName

    init {
        voiceManager.startPlaybackLoop()

        // Observe incoming voice frames and play only allowed channels
        viewModelScope.launch {
            repository.observeVoiceFrames(roomId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Voice frames error", firestoreError ?: error)
                }
                .collect { frames ->
                    val room = currentRoom() ?: return@collect
                    val me = room.playerById(currentUserId)
                    val allowedChannels = mutableSetOf(ChatChannel.ALL.name)
                    if (me?.roleEnum() == PlayerRole.MAFIA) {
                        allowedChannels.add(ChatChannel.MAFIA.name)
                    }
                    voiceManager.enqueueIncomingFrames(frames, currentUserId, allowedChannels)
                }
        }

        // Countdown & automatic Host phase progression ticker
        viewModelScope.launch {
            while (isActive) {
                delay(500L)
                val room = currentRoom() ?: continue
                val status = room.statusEnum()
                val me = room.playerById(currentUserId)

                // Enforce mic safety across phases and mutes
                if (voiceManager.isMicActive.value && !canSpeakNow(room, me)) {
                    voiceManager.stopCapture()
                }

                // Auto-switch chat channel out of MAFIA when day breaks
                if (status != RoomStatus.NIGHT && _selectedChannel.value == ChatChannel.MAFIA) {
                    _selectedChannel.value = ChatChannel.ALL
                }

                // Record lifetime stats once when game finishes
                if (status == RoomStatus.FINISHED && room.roundNumber > 0 && recordedRoundFinish != room.roundNumber) {
                    recordedRoundFinish = room.roundNumber
                    if (me != null) {
                        val isMafia = me.roleEnum() == PlayerRole.MAFIA
                        val won = (room.winnerTeam == "MAFIA" && isMafia) ||
                            (room.winnerTeam == "VILLAGERS" && !isMafia)
                        repository.recordMatchResult(won = won, wasMafia = isMafia)
                    }
                }

                // Phase timer calculation
                val deadline = room.phaseEndsAtMs
                if (deadline > 0L && status != RoomStatus.LOBBY && status != RoomStatus.FINISHED) {
                    val leftSec = ((deadline - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                    _remainingSeconds.value = leftSec

                    // Host drives phase progression deterministically on timeout or completion
                    if (room.hostId == currentUserId && !advancingLock) {
                        val shouldAdvanceEarly = when (status) {
                            RoomStatus.NIGHT -> allAliveNightRolesSubmitted(room)
                            RoomStatus.DAY_VOTING -> allAlivePlayersVoted(room)
                            else -> false
                        }
                        if (leftSec == 0L || shouldAdvanceEarly) {
                            advancingLock = true
                            repository.advancePhaseAsHost(room)
                            delay(800L)
                            advancingLock = false
                        }
                    }
                } else {
                    _remainingSeconds.value = 0L
                }
            }
        }
    }

    private fun currentRoom(): GameRoom? =
        (roomState.value as? UiState.Success)?.data

    private fun allAliveNightRolesSubmitted(room: GameRoom): Boolean {
        val roster = room.parsedPlayers().filter { it.alive && !it.bot }
        val mafiaDone = roster.filter { it.roleEnum() == PlayerRole.MAFIA }
            .all { room.nightActions.containsKey("mafia_${it.uid}") }
        val doctorAlive = roster.any { it.roleEnum() == PlayerRole.DOCTOR }
        val doctorDone = !doctorAlive || room.nightActions.containsKey("doctor")
        val detectiveAlive = roster.any { it.roleEnum() == PlayerRole.DETECTIVE }
        val detectiveDone = !detectiveAlive || room.nightActions.containsKey("detective")
        return mafiaDone && doctorDone && detectiveDone
    }

    private fun allAlivePlayersVoted(room: GameRoom): Boolean {
        val aliveHumans = room.parsedPlayers().filter { it.alive && !it.bot }
        return aliveHumans.isNotEmpty() && aliveHumans.all { it.votedTargetId.isNotBlank() }
    }

    fun canSpeakNow(room: GameRoom, me: com.example.data.model.RoomPlayer?): Boolean {
        if (me == null || me.mutedVoice) return false
        if (room.voiceModeEnum() == VoiceMode.TEXT_ONLY) return false
        return when (room.statusEnum()) {
            RoomStatus.LOBBY, RoomStatus.FINISHED, RoomStatus.ROLE_REVEAL -> true
            RoomStatus.DAY_DISCUSSION, RoomStatus.DAY_VOTING -> me.alive
            RoomStatus.NIGHT -> me.alive && me.roleEnum() == PlayerRole.MAFIA
        }
    }

    private fun activeVoiceChannel(room: GameRoom): ChatChannel {
        val me = room.playerById(currentUserId)
        return if (room.statusEnum() == RoomStatus.NIGHT && me?.roleEnum() == PlayerRole.MAFIA) {
            ChatChannel.MAFIA
        } else {
            ChatChannel.ALL
        }
    }

    fun selectChannel(channel: ChatChannel) {
        _selectedChannel.value = channel
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun clearProfanityWarning() {
        _profanityWarning.value = null
    }

    fun toggleMic() {
        val room = currentRoom() ?: return
        val me = room.playerById(currentUserId)
        if (!canSpeakNow(room, me)) {
            _statusBanner.value = when {
                me?.mutedVoice == true -> "تم كتم صوتك من قبل مشرف الغرفة"
                room.voiceModeEnum() == VoiceMode.TEXT_ONLY -> "هذه الغرفة مخصصة للدردشة النصية فقط"
                room.statusEnum() == RoomStatus.NIGHT -> "الصوت في الليل متاح للمافيا فقط"
                else -> "اللاعبون المقصيون يستمعون فقط حتى نهاية الجولة"
            }
            return
        }
        if (voiceManager.isMicActive.value) {
            voiceManager.stopCapture()
        } else {
            voiceManager.startCapture(pushToTalk = room.voiceModeEnum() == VoiceMode.PUSH_TO_TALK)
        }
    }

    fun setPushToTalkActive(active: Boolean) {
        val room = currentRoom() ?: return
        val me = room.playerById(currentUserId)
        if (active) {
            if (canSpeakNow(room, me)) {
                voiceManager.startCapture(pushToTalk = true)
            } else {
                _statusBanner.value = "غير مسموح بالتحدث الآن"
            }
        } else {
            voiceManager.stopCapture()
        }
    }

    fun toggleSpeakerphone() {
        voiceManager.setSpeakerphone(!voiceManager.isSpeakerOn.value)
    }

    fun toggleLocalMute(uid: String) {
        voiceManager.toggleLocalMute(uid)
        _localMutedRefresh.value++
    }

    fun sendTextMessage(rawText: String) {
        val room = currentRoom() ?: return
        val me = room.playerById(currentUserId) ?: return
        if (me.mutedText) {
            _profanityWarning.value = "تم كتمك عن الكتابة في هذه الغرفة"
            return
        }
        if (room.statusEnum() == RoomStatus.NIGHT && (!me.alive || me.roleEnum() != PlayerRole.MAFIA)) {
            _statusBanner.value = "الكتابة ليلاً متاحة لفريق المافيا فقط"
            return
        }
        if (!me.alive && room.statusEnum() in setOf(RoomStatus.DAY_DISCUSSION, RoomStatus.DAY_VOTING)) {
            _statusBanner.value = "اللاعبون المقصيون يتابعون بصمت حتى نهاية الجولة"
            return
        }

        val mode = room.profanityModeEnum()
        val moderation = ProfanityFilterEngine.evaluate(
            rawMessage = rawText,
            mode = mode,
            customBannedWords = room.customBannedWords
        )

        if (moderation.flagged) {
            viewModelScope.launch {
                repository.recordProfanityStrike(
                    room = room,
                    autoMute = mode == ProfanityMode.AUTO_MUTE
                )
            }
            if (!moderation.allowed) {
                val strikes = me.profanityStrikes + 1
                _profanityWarning.value = if (mode == ProfanityMode.AUTO_MUTE && strikes >= 3) {
                    "تم كتمك تلقائياً لتكرار استخدام كلمات مسيئة (3/3 مخالفات)!"
                } else {
                    "تم حظر الرسالة لاحتوائها على كلمات مسيئة (مخالفة $strikes)"
                }
                return
            } else {
                _profanityWarning.value = "تم تشفير الكلمات المسيئة تلقائياً لحماية اللاعبين"
            }
        }

        val channel = if (room.statusEnum() == RoomStatus.NIGHT && me.roleEnum() == PlayerRole.MAFIA) {
            ChatChannel.MAFIA
        } else {
            _selectedChannel.value
        }

        viewModelScope.launch {
            repository.sendMessage(room, channel, moderation.cleanText)
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "تعذّر إرسال الرسالة" }
        }
    }

    fun toggleReady() {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.toggleReady(room)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun addBot() {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.addPracticeBot(room)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun startGame() {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.startGame(room)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun submitNightAction(targetUid: String) {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.submitNightAction(room, targetUid)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun submitVote(targetUid: String) {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.submitDayVote(room, targetUid)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun advancePhaseNow() {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.advancePhaseAsHost(room)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun resetToLobby() {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.resetRoomToLobby(room)
                .onFailure { _statusBanner.value = it.localizedMessage }
        }
    }

    fun updateRoomSettings(
        name: String,
        privateRoom: Boolean,
        locked: Boolean,
        maxPlayers: Int,
        mafiaCount: Int,
        hasDoctor: Boolean,
        hasDetective: Boolean,
        dayDurationSec: Int,
        nightDurationSec: Int,
        voteDurationSec: Int,
        voiceMode: VoiceMode,
        profanityMode: ProfanityMode,
        customBannedWords: List<String>
    ) {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.updateRoomSettings(
                room, name, privateRoom, locked, maxPlayers, mafiaCount,
                hasDoctor, hasDetective, dayDurationSec, nightDurationSec,
                voteDurationSec, voiceMode, profanityMode, customBannedWords
            ).onSuccess {
                _statusBanner.value = "تم تحديث إعدادات الغرفة"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "تعذّر حفظ الإعدادات"
            }
        }
    }

    fun moderatePlayer(
        targetUid: String,
        toggleVoiceMute: Boolean = false,
        toggleTextMute: Boolean = false,
        toggleCoHost: Boolean = false,
        kick: Boolean = false,
        ban: Boolean = false
    ) {
        val room = currentRoom() ?: return
        viewModelScope.launch {
            repository.moderatePlayer(
                room, targetUid, toggleVoiceMute, toggleTextMute, toggleCoHost, kick, ban
            ).onFailure {
                _statusBanner.value = it.localizedMessage
            }
        }
    }

    fun leaveRoom(onLeft: () -> Unit) {
        voiceManager.release()
        val room = currentRoom()
        if (room == null) {
            onLeft()
            return
        }
        viewModelScope.launch {
            repository.leaveRoom(room)
            onLeft()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }

    private companion object {
        const val TAG = "RoomViewModel"
    }
}
