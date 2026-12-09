package com.example.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.GameRoom
import com.example.data.model.ProfanityMode
import com.example.data.model.VoiceMode
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MedicEmerald
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoomManagementSheet(
    room: GameRoom,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSaveSettings: (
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
    ) -> Unit,
    onModeratePlayer: (
        targetUid: String,
        toggleVoiceMute: Boolean,
        toggleTextMute: Boolean,
        toggleCoHost: Boolean,
        kick: Boolean,
        ban: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }

    var name by remember(room.id) { mutableStateOf(room.name) }
    var privateRoom by remember(room.id) { mutableStateOf(room.privateRoom) }
    var locked by remember(room.id) { mutableStateOf(room.locked) }
    var maxPlayers by remember(room.id) { mutableIntStateOf(room.maxPlayers.toInt()) }
    var mafiaCount by remember(room.id) { mutableIntStateOf(room.mafiaCount.toInt()) }
    var hasDoctor by remember(room.id) { mutableStateOf(room.hasDoctor) }
    var hasDetective by remember(room.id) { mutableStateOf(room.hasDetective) }
    var daySec by remember(room.id) { mutableIntStateOf(room.dayDurationSec.toInt()) }
    var nightSec by remember(room.id) { mutableIntStateOf(room.nightDurationSec.toInt()) }
    var voteSec by remember(room.id) { mutableIntStateOf(room.voteDurationSec.toInt()) }
    var voiceMode by remember(room.id) { mutableStateOf(room.voiceModeEnum()) }
    var profanityMode by remember(room.id) { mutableStateOf(room.profanityModeEnum()) }
    var newWord by remember { mutableStateOf("") }
    val customWords = remember(room.id) {
        mutableStateListOf<String>().apply { addAll(room.customBannedWords) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NoirSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Text(
                text = "إدارة الغرفة المتقدمة",
                style = MaterialTheme.typography.headlineMedium,
                color = ChampagneGold
            )
            Spacer(modifier = Modifier.height(8.dp))
            TabRow(selectedTabIndex = selectedTab, containerColor = NoirSurface) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("اللاعبون والإشراف") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("الإعدادات والحماية") }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 14.dp)
            ) {
                if (selectedTab == 0) {
                    val players = room.parsedPlayers()
                    players.forEach { player ->
                        val isHost = player.uid == room.hostId
                        val isCoHost = player.uid in room.coHostIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .background(NoirSurfaceElevated, RoundedCornerShape(14.dp))
                                .border(1.dp, NoirBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = player.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = buildString {
                                        append(if (isHost) "المضيف الرئيسي" else if (isCoHost) "مشرف مساعد" else "عضو")
                                        if (player.profanityStrikes > 0) append(" • مخالفات: ${player.profanityStrikes}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (!isHost) {
                                IconButton(
                                    onClick = { onModeratePlayer(player.uid, true, false, false, false, false) }
                                ) {
                                    Icon(
                                        imageVector = if (player.mutedVoice) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        contentDescription = "كتم الصوت",
                                        tint = if (player.mutedVoice) DangerRed else MedicEmerald
                                    )
                                }
                                IconButton(
                                    onClick = { onModeratePlayer(player.uid, false, true, false, false, false) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChatBubble,
                                        contentDescription = "كتم النص",
                                        tint = if (player.mutedText) DangerRed else ChampagneGold
                                    )
                                }
                                if (currentUserId == room.hostId && !player.bot) {
                                    IconButton(
                                        onClick = { onModeratePlayer(player.uid, false, false, true, false, false) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = "ترقية لمشرف",
                                            tint = if (isCoHost) ChampagneGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onModeratePlayer(player.uid, false, false, false, true, false) }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                        contentDescription = "طرد من الغرفة",
                                        tint = ChampagneGold
                                    )
                                }
                                if (!player.bot) {
                                    IconButton(
                                        onClick = { onModeratePlayer(player.uid, false, false, false, false, true) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Block,
                                            contentDescription = "حظر دائم",
                                            tint = DangerRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it },
                        label = { Text("اسم الغرفة") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("قفل الغرفة (منع دخول جدد)")
                        Switch(checked = locked, onCheckedChange = { locked = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("غرفة خاصة بكود فقط")
                        Switch(checked = privateRoom, onCheckedChange = { privateRoom = it })
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("الحد الأقصى: $maxPlayers  |  المافيا: $mafiaCount")
                    Slider(
                        value = maxPlayers.toFloat(),
                        onValueChange = { maxPlayers = it.roundToInt().coerceIn(4, 16) },
                        valueRange = 4f..16f,
                        colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                    )
                    Slider(
                        value = mafiaCount.toFloat(),
                        onValueChange = { mafiaCount = it.roundToInt().coerceIn(1, 5) },
                        valueRange = 1f..5f,
                        colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                    )

                    Text("مؤقت النهار: ${daySec}ث  |  الليل: ${nightSec}ث  |  التصويت: ${voteSec}ث")
                    Slider(
                        value = daySec.toFloat(),
                        onValueChange = { daySec = (it.roundToInt() / 15) * 15 },
                        valueRange = 30f..180f
                    )

                    Text("وضع الصوت", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoiceMode.entries.forEach { mode ->
                            FilterChip(
                                selected = voiceMode == mode,
                                onClick = { voiceMode = mode },
                                label = { Text(mode.arabicLabel) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("حظر الكلمات المسيئة", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfanityMode.entries.forEach { mode ->
                            FilterChip(
                                selected = profanityMode == mode,
                                onClick = { profanityMode = mode },
                                label = { Text(mode.arabicLabel) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("قائمة الكلمات المحظورة المخصصة")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newWord,
                            onValueChange = { if (it.length <= 24) newWord = it },
                            placeholder = { Text("كلمة جديدة...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                val w = newWord.trim()
                                if (w.length >= 2 && w !in customWords && customWords.size < 50) {
                                    customWords.add(w)
                                    newWord = ""
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "إضافة", tint = ChampagneGold)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        customWords.forEach { word ->
                            InputChip(
                                selected = false,
                                onClick = { customWords.remove(word) },
                                label = { Text(word) },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "إزالة", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onSaveSettings(
                                name, privateRoom, locked, maxPlayers, mafiaCount,
                                hasDoctor, hasDetective, daySec, nightSec, voteSec,
                                voiceMode, profanityMode, customWords.toList()
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("حفظ إعدادات الغرفة")
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
