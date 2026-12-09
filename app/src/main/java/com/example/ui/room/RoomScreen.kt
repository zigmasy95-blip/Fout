package com.example.ui.room

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatChannel
import com.example.data.model.ChatMessage
import com.example.data.model.GameRoom
import com.example.data.model.PlayerRole
import com.example.data.model.RoomStatus
import com.example.data.model.UiState
import com.example.data.model.VoiceMode
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MedicEmerald
import com.example.ui.theme.NightSkyIndigo
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirObsidian
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated

@Composable
fun RoomScreen(
    viewModel: RoomViewModel,
    onLeaveCompleted: () -> Unit
) {
    val context = LocalContext.current
    val roomUiState by viewModel.roomState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val remainingSec by viewModel.remainingSeconds.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val profanityWarning by viewModel.profanityWarning.collectAsStateWithLifecycle()
    val selectedChannel by viewModel.selectedChannel.collectAsStateWithLifecycle()
    val isMicActive by viewModel.isMicActive.collectAsStateWithLifecycle()
    val isSpeakerOn by viewModel.isSpeakerOn.collectAsStateWithLifecycle()
    val micLevel by viewModel.micLevel.collectAsStateWithLifecycle()
    val activeSpeakerName by viewModel.activeSpeakerName.collectAsStateWithLifecycle()
    val localMuteRefresh by viewModel.localMutedRefresh.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showManageSheet by remember { mutableStateOf(false) }
    var chatInput by remember { mutableStateOf("") }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleMic()
        }
    }

    fun requestMicOrToggle() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.toggleMic()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    BackHandler {
        viewModel.leaveRoom(onLeaveCompleted)
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearBanner()
        }
    }

    Scaffold(
        containerColor = NoirObsidian,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (val state = roomUiState) {
                UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CrimsonPrimary)
                    }
                }

                is UiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(state.message, color = DangerRed, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            onClick = onLeaveCompleted,
                            color = CrimsonPrimary,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "العودة للصالة",
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val room = state.data
                    if (room == null) {
                        LaunchedEffect(Unit) { onLeaveCompleted() }
                    } else {
                        RoomContent(
                            room = room,
                            currentUserId = viewModel.currentUserId,
                            messages = messages,
                            remainingSec = remainingSec,
                            selectedChannel = selectedChannel,
                            profanityWarning = profanityWarning,
                            chatInput = chatInput,
                            onChatInputChange = { chatInput = it.take(400) },
                            onSendMessage = {
                                viewModel.sendTextMessage(chatInput)
                                chatInput = ""
                            },
                            onDismissProfanity = { viewModel.clearProfanityWarning() },
                            onSelectChannel = { viewModel.selectChannel(it) },
                            isMicActive = isMicActive,
                            isSpeakerOn = isSpeakerOn,
                            micLevel = micLevel,
                            activeSpeakerName = activeSpeakerName,
                            onToggleMic = { requestMicOrToggle() },
                            onPushToTalk = { active ->
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) viewModel.setPushToTalkActive(active)
                                else if (active) audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onToggleSpeaker = { viewModel.toggleSpeakerphone() },
                            isLocallyMuted = { uid ->
                                localMuteRefresh // observe refresh trigger
                                viewModel.voiceManager.isLocallyMuted(uid)
                            },
                            onToggleLocalMute = { viewModel.toggleLocalMute(it) },
                            onToggleReady = { viewModel.toggleReady() },
                            onAddBot = { viewModel.addBot() },
                            onStartGame = { viewModel.startGame() },
                            onNightAction = { viewModel.submitNightAction(it) },
                            onVotePlayer = { viewModel.submitVote(it) },
                            onAdvancePhase = { viewModel.advancePhaseNow() },
                            onResetToLobby = { viewModel.resetToLobby() },
                            onOpenManagement = { showManageSheet = true },
                            onCopyCode = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("RoomCode", room.roomCode))
                            },
                            onLeave = { viewModel.leaveRoom(onLeaveCompleted) }
                        )

                        if (showManageSheet && room.isModerator(viewModel.currentUserId)) {
                            RoomManagementSheet(
                                room = room,
                                currentUserId = viewModel.currentUserId,
                                onDismiss = { showManageSheet = false },
                                onSaveSettings = { n, priv, lck, maxP, mC, doc, det, dS, nS, vS, vM, pM, words ->
                                    viewModel.updateRoomSettings(n, priv, lck, maxP, mC, doc, det, dS, nS, vS, vM, pM, words)
                                },
                                onModeratePlayer = { target, mv, mt, ch, k, b ->
                                    viewModel.moderatePlayer(target, mv, mt, ch, k, b)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomContent(
    room: GameRoom,
    currentUserId: String,
    messages: List<ChatMessage>,
    remainingSec: Long,
    selectedChannel: ChatChannel,
    profanityWarning: String?,
    chatInput: String,
    onChatInputChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onDismissProfanity: () -> Unit,
    onSelectChannel: (ChatChannel) -> Unit,
    isMicActive: Boolean,
    isSpeakerOn: Boolean,
    micLevel: Float,
    activeSpeakerName: String?,
    onToggleMic: () -> Unit,
    onPushToTalk: (Boolean) -> Unit,
    onToggleSpeaker: () -> Unit,
    isLocallyMuted: (String) -> Boolean,
    onToggleLocalMute: (String) -> Unit,
    onToggleReady: () -> Unit,
    onAddBot: () -> Unit,
    onStartGame: () -> Unit,
    onNightAction: (String) -> Unit,
    onVotePlayer: (String) -> Unit,
    onAdvancePhase: () -> Unit,
    onResetToLobby: () -> Unit,
    onOpenManagement: () -> Unit,
    onCopyCode: () -> Unit,
    onLeave: () -> Unit
) {
    val isModerator = room.isModerator(currentUserId)
    val me = room.playerById(currentUserId)
    val status = room.statusEnum()
    val isNight = status == RoomStatus.NIGHT
    val listState = rememberLazyListState()

    val visibleMessages = remember(messages, selectedChannel, me?.role) {
        messages.filter { msg ->
            when (msg.channelEnum()) {
                ChatChannel.MAFIA -> me?.roleEnum() == PlayerRole.MAFIA
                ChatChannel.ALL, ChatChannel.SYSTEM -> selectedChannel == ChatChannel.ALL || me?.roleEnum() != PlayerRole.MAFIA
            }
        }
    }

    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .background(if (isNight) NightSkyIndigo else NoirObsidian)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NoirSurface)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onLeave, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "مغادرة الغرفة",
                    tint = Color.White
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = status.arabicLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = CrimsonPrimary
                    )
                    Surface(
                        color = NoirSurfaceElevated,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable(onClick = onCopyCode)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = room.roomCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "نسخ الكود",
                                tint = ChampagneGold,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }

            if (remainingSec > 0L) {
                Surface(
                    color = if (remainingSec <= 10) DangerRed.copy(alpha = 0.25f) else NoirSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = "الوقت المتبقي",
                            tint = if (remainingSec <= 10) DangerRed else ChampagneGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${remainingSec}ث",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }

            IconButton(onClick = onToggleSpeaker, modifier = Modifier.size(44.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "مكبر الصوت",
                    tint = if (isSpeakerOn) MedicEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isModerator) {
                IconButton(
                    onClick = onOpenManagement,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("room_manage_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "إدارة الغرفة",
                        tint = ChampagneGold
                    )
                }
            }
        }

        // Scrollable Game Stage (Upper half / flexible)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.52f)
                .verticalScroll(rememberScrollState())
        ) {
            RoomStageSection(
                room = room,
                currentUserId = currentUserId,
                isModerator = isModerator,
                isLocallyMuted = isLocallyMuted,
                onToggleLocalMute = onToggleLocalMute,
                onToggleReady = onToggleReady,
                onAddBot = onAddBot,
                onStartGame = onStartGame,
                onNightAction = onNightAction,
                onVotePlayer = onVotePlayer,
                onAdvancePhase = onAdvancePhase,
                onResetToLobby = onResetToLobby
            )
        }

        // Real-Time Chat + Voice Dock (Lower half)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.48f)
                .background(NoirSurface)
                .border(1.dp, NoirBorder, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Channel & Active Speaker Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedChannel == ChatChannel.ALL,
                        onClick = { onSelectChannel(ChatChannel.ALL) },
                        label = { Text("العامة") }
                    )
                    if (me?.roleEnum() == PlayerRole.MAFIA) {
                        FilterChip(
                            selected = selectedChannel == ChatChannel.MAFIA,
                            onClick = { onSelectChannel(ChatChannel.MAFIA) },
                            label = { Text("المافيا") }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeSpeakerName != null) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "متحدث حالي",
                            tint = MedicEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = activeSpeakerName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MedicEmerald
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "حماية الكلمات",
                            tint = ChampagneGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = room.profanityModeEnum().arabicLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(visible = profanityWarning != null) {
                Surface(
                    color = DangerRed.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable(onClick = onDismissProfanity)
                ) {
                    Text(
                        text = profanityWarning ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Messages Stream
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(visibleMessages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    val isMafiaMsg = msg.channelEnum() == ChatChannel.MAFIA
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = when {
                                isMafiaMsg -> CrimsonPrimary.copy(alpha = 0.22f)
                                isMine -> ChampagneGold.copy(alpha = 0.18f)
                                else -> NoirSurfaceElevated
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.widthIn(max = 290.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    text = if (isMafiaMsg) "${msg.senderName} • سري" else msg.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMafiaMsg) CrimsonPrimary else ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Voice Activity Level Indicator
            if (isMicActive) {
                LinearProgressIndicator(
                    progress = { micLevel.coerceIn(0.05f, 1f) },
                    color = MedicEmerald,
                    trackColor = NoirSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .padding(bottom = 2.dp)
                )
            }

            // Input & Voice Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (room.voiceModeEnum() == VoiceMode.PUSH_TO_TALK) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isMicActive) MedicEmerald else NoirSurfaceElevated)
                            .border(1.dp, if (isMicActive) MedicEmerald else NoirBorder, CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        onPushToTalk(true)
                                        tryAwaitRelease()
                                        onPushToTalk(false)
                                    }
                                )
                            }
                            .testTag("ptt_mic_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = "اضغط مطولاً للتحدث",
                            tint = if (isMicActive) NoirObsidian else ChampagneGold
                        )
                    }
                } else {
                    IconButton(
                        onClick = onToggleMic,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (isMicActive) MedicEmerald else NoirSurfaceElevated)
                            .testTag("voice_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isMicActive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = if (isMicActive) "إيقاف المايك" else "تشغيل المايك",
                            tint = if (isMicActive) NoirObsidian else Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedTextField(
                    value = chatInput,
                    onValueChange = onChatInputChange,
                    placeholder = {
                        Text(
                            text = if (me?.mutedText == true) "أنت مكتوم عن الكتابة" else "اكتب رسالة للفريق...",
                            maxLines = 1
                        )
                    },
                    enabled = me?.mutedText != true,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onSendMessage,
                    enabled = chatInput.isNotBlank() && me?.mutedText != true,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CrimsonPrimary)
                        .testTag("send_message_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال الرسالة",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
