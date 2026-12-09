package com.example.ui.lobby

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ProfanityMode
import com.example.data.model.VoiceMode
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateRoomSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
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
        customBannedWords: List<String>
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var roomName by remember { mutableStateOf("قصر المافيا") }
    var privateRoom by remember { mutableStateOf(false) }
    var maxPlayers by remember { mutableIntStateOf(8) }
    var mafiaCount by remember { mutableIntStateOf(2) }
    var hasDoctor by remember { mutableStateOf(true) }
    var hasDetective by remember { mutableStateOf(true) }
    var daySec by remember { mutableIntStateOf(60) }
    var nightSec by remember { mutableIntStateOf(30) }
    var voteSec by remember { mutableIntStateOf(30) }
    var voiceMode by remember { mutableStateOf(VoiceMode.OPEN_MIC) }
    var profanityMode by remember { mutableStateOf(ProfanityMode.BLOCK) }
    var newBannedWord by remember { mutableStateOf("") }
    val customBannedWords = remember { mutableStateListOf<String>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NoirSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = "إنشاء غرفة مافيا متقدمة",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = roomName,
                onValueChange = { if (it.length <= 40) roomName = it },
                label = { Text("اسم الغرفة") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_room_name_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NoirSurfaceElevated, RoundedCornerShape(14.dp))
                    .border(1.dp, NoirBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("غرفة خاصة بكود", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "لا تظهر في القائمة العامة؛ يدخلها اللاعبون بالكود فقط",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = privateRoom, onCheckedChange = { privateRoom = it })
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text("الحد الأقصى للاعبين: $maxPlayers", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = maxPlayers.toFloat(),
                onValueChange = {
                    maxPlayers = it.roundToInt().coerceIn(4, 16)
                    val maxAllowedMafia = (maxPlayers / 3).coerceAtLeast(1)
                    if (mafiaCount > maxAllowedMafia) mafiaCount = maxAllowedMafia
                },
                valueRange = 4f..16f,
                steps = 11,
                colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
            )

            Text("عدد المافيا: $mafiaCount", style = MaterialTheme.typography.titleMedium)
            val maxAllowedMafia = (maxPlayers / 3).coerceAtLeast(1).coerceAtMost(5)
            Slider(
                value = mafiaCount.toFloat(),
                onValueChange = { mafiaCount = it.roundToInt().coerceIn(1, maxAllowedMafia) },
                valueRange = 1f..maxAllowedMafia.toFloat().coerceAtLeast(1f),
                steps = (maxAllowedMafia - 2).coerceAtLeast(0),
                colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = hasDoctor,
                    onClick = { hasDoctor = !hasDoctor },
                    label = { Text("تفعيل الطبيب") },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CrimsonPrimary.copy(alpha = 0.25f))
                )
                FilterChip(
                    selected = hasDetective,
                    onClick = { hasDetective = !hasDetective },
                    label = { Text("تفعيل المحقق") },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CrimsonPrimary.copy(alpha = 0.25f))
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("مدة نقاش النهار: $daySec ثانية", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = daySec.toFloat(),
                onValueChange = { daySec = (it.roundToInt() / 15) * 15 },
                valueRange = 30f..180f,
                colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ChampagneGold)
            )

            Text("مدة الليل: $nightSec ثانية  |  التصويت: $voteSec ثانية", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(
                    value = nightSec.toFloat(),
                    onValueChange = { nightSec = (it.roundToInt() / 5) * 5 },
                    valueRange = 15f..90f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ChampagneGold)
                )
                Slider(
                    value = voteSec.toFloat(),
                    onValueChange = { voteSec = (it.roundToInt() / 5) * 5 },
                    valueRange = 15f..90f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = ChampagneGold, activeTrackColor = ChampagneGold)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("وضع الدردشة الصوتية", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceMode.entries.forEach { mode ->
                    FilterChip(
                        selected = voiceMode == mode,
                        onClick = { voiceMode = mode },
                        label = { Text(mode.arabicLabel) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("نظام حظر الكلمات المسيئة", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfanityMode.entries.forEach { mode ->
                    FilterChip(
                        selected = profanityMode == mode,
                        onClick = { profanityMode = mode },
                        label = { Text(mode.arabicLabel) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("كلمات محظورة إضافية للغرفة (اختياري)", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newBannedWord,
                    onValueChange = { if (it.length <= 24) newBannedWord = it },
                    placeholder = { Text("أضف كلمة لحظرها...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val word = newBannedWord.trim()
                        if (word.length >= 2 && word !in customBannedWords && customBannedWords.size < 50) {
                            customBannedWords.add(word)
                            newBannedWord = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(NoirSurfaceElevated, RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة كلمة محظورة", tint = ChampagneGold)
                }
            }

            if (customBannedWords.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    customBannedWords.forEach { word ->
                        InputChip(
                            selected = false,
                            onClick = { customBannedWords.remove(word) },
                            label = { Text(word) },
                            trailingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = "حذف", modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = {
                    onCreate(
                        roomName.ifBlank { "غرفة مافيا" },
                        privateRoom,
                        maxPlayers,
                        mafiaCount,
                        hasDoctor,
                        hasDetective,
                        daySec,
                        nightSec,
                        voteSec,
                        voiceMode,
                        profanityMode,
                        customBannedWords.toList()
                    )
                },
                enabled = !isBusy && roomName.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_create_room_button")
            ) {
                Text("إنشاء الغرفة والانضمام", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
