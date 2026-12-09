package com.example.ui.room

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.GameRoom
import com.example.data.model.PlayerRole
import com.example.data.model.RoomPlayer
import com.example.data.model.RoomStatus
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DetectiveSapphire
import com.example.ui.theme.MedicEmerald
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirObsidian
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomStageSection(
    room: GameRoom,
    currentUserId: String,
    isModerator: Boolean,
    isLocallyMuted: (String) -> Boolean,
    onToggleLocalMute: (String) -> Unit,
    onToggleReady: () -> Unit,
    onAddBot: () -> Unit,
    onStartGame: () -> Unit,
    onNightAction: (String) -> Unit,
    onVotePlayer: (String) -> Unit,
    onAdvancePhase: () -> Unit,
    onResetToLobby: () -> Unit
) {
    val players = room.parsedPlayers()
    val me = room.playerById(currentUserId)
    val status = room.statusEnum()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Announcement Banner
        if (room.lastAnnouncement.isNotBlank()) {
            Surface(
                color = NoirSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ChampagneGold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            ) {
                Text(
                    text = room.lastAnnouncement,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChampagneGold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        when (status) {
            RoomStatus.ROLE_REVEAL -> {
                val myRole = me?.roleEnum() ?: PlayerRole.VILLAGER
                val fellowMafia = if (myRole == PlayerRole.MAFIA) {
                    players.filter { it.roleEnum() == PlayerRole.MAFIA && it.uid != currentUserId }
                } else emptyList()

                RoleRevealCard(role = myRole, fellowMafia = fellowMafia)
            }

            RoomStatus.FINISHED -> {
                val mafiaWon = room.winnerTeam == "MAFIA"
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (mafiaWon) CrimsonPrimary.copy(alpha = 0.18f) else MedicEmerald.copy(alpha = 0.18f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            if (mafiaWon) CrimsonPrimary else MedicEmerald,
                            RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "الفوز",
                            tint = ChampagneGold,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (mafiaWon) "فوز المافيا!" else "فوز المواطنين!",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (isModerator) {
                            Button(
                                onClick = onResetToLobby,
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = NoirObsidian)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("بدء جولة جديدة", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            else -> Unit
        }

        // Detective private verdict banner
        if (status == RoomStatus.NIGHT && me?.roleEnum() == PlayerRole.DETECTIVE && room.detectiveResult.contains(":")) {
            val parts = room.detectiveResult.split(":")
            val targetName = room.playerById(parts[0])?.name ?: "اللاعب"
            val isMafia = parts.getOrNull(1) == "MAFIA"
            Surface(
                color = if (isMafia) CrimsonPrimary.copy(alpha = 0.22f) else MedicEmerald.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (isMafia) CrimsonPrimary else MedicEmerald, RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = if (isMafia) "نتيجة التحقيق: $targetName ينتمي إلى المافيا!"
                    else "نتيجة التحقيق: $targetName بريء (ليس من المافيا).",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Player Roster Grid (compact, high-density tactile cards)
        val voteCounts = players
            .filter { it.alive && it.votedTargetId.isNotBlank() && it.votedTargetId != "SKIP" }
            .groupingBy { it.votedTargetId }
            .eachCount()

        val selectedNightTarget = when (me?.roleEnum()) {
            PlayerRole.MAFIA -> room.nightActions["mafia_$currentUserId"]
            PlayerRole.DOCTOR -> room.nightActions["doctor"]
            PlayerRole.DETECTIVE -> room.nightActions["detective"]
            else -> null
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 2
        ) {
            players.forEach { player ->
                val isMe = player.uid == currentUserId
                val canTapAction = when {
                    me == null || !me.alive -> false
                    status == RoomStatus.NIGHT && me.roleEnum() == PlayerRole.MAFIA ->
                        player.alive && player.roleEnum() != PlayerRole.MAFIA
                    status == RoomStatus.NIGHT && me.roleEnum() == PlayerRole.DOCTOR ->
                        player.alive
                    status == RoomStatus.NIGHT && me.roleEnum() == PlayerRole.DETECTIVE ->
                        player.alive && !isMe
                    status == RoomStatus.DAY_VOTING ->
                        player.alive && !isMe
                    else -> false
                }

                val isSelected = when (status) {
                    RoomStatus.NIGHT -> selectedNightTarget == player.uid
                    RoomStatus.DAY_VOTING -> me?.votedTargetId == player.uid
                    else -> false
                }

                PlayerCompactCard(
                    player = player,
                    isHost = player.uid == room.hostId,
                    isCoHost = player.uid in room.coHostIds,
                    isMe = isMe,
                    revealRole = status == RoomStatus.FINISHED || isMe ||
                        (me?.roleEnum() == PlayerRole.MAFIA && player.roleEnum() == PlayerRole.MAFIA),
                    voteCount = voteCounts[player.uid] ?: 0,
                    isSelectedTarget = isSelected,
                    canTapAction = canTapAction,
                    locallyMuted = isLocallyMuted(player.uid),
                    onToggleLocalMute = { onToggleLocalMute(player.uid) },
                    onActionClick = {
                        if (status == RoomStatus.NIGHT) onNightAction(player.uid)
                        else if (status == RoomStatus.DAY_VOTING) onVotePlayer(player.uid)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Contextual Action Controls Row
        when (status) {
            RoomStatus.LOBBY -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleReady,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ready_toggle_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (me?.ready == true) "جاهز ✓" else "تأكيد الجاهزية")
                    }

                    if (isModerator) {
                        OutlinedButton(
                            onClick = onAddBot,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_bot_button")
                        ) {
                            Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = ChampagneGold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ آلي")
                        }

                        Button(
                            onClick = onStartGame,
                            enabled = players.size >= 4,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_game_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ابدأ (${players.size}/4+)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            RoomStatus.DAY_VOTING -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (me?.alive == true) {
                        OutlinedButton(
                            onClick = { onVotePlayer("SKIP") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.HowToVote, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (me.votedTargetId == "SKIP") "تم الامتناع ✓" else "امتناع عن التصويت")
                        }
                    }
                    if (isModerator) {
                        Button(
                            onClick = onAdvancePhase,
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = NoirObsidian),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("إنهاء التصويت", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            RoomStatus.NIGHT, RoomStatus.DAY_DISCUSSION, RoomStatus.ROLE_REVEAL -> {
                if (isModerator) {
                    OutlinedButton(
                        onClick = onAdvancePhase,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("الانتقال للمرحلة التالية الآن")
                    }
                }
            }

            RoomStatus.FINISHED -> Unit
        }
    }
}

@Composable
private fun RoleRevealCard(
    role: PlayerRole,
    fellowMafia: List<RoomPlayer>
) {
    val drawableRes = when (role) {
        PlayerRole.MAFIA -> R.drawable.img_role_mafia
        PlayerRole.DETECTIVE -> R.drawable.img_role_detective
        PlayerRole.DOCTOR -> R.drawable.img_role_doctor
        PlayerRole.VILLAGER -> R.drawable.img_noir_lobby_banner
    }
    val accent = when (role) {
        PlayerRole.MAFIA -> CrimsonPrimary
        PlayerRole.DETECTIVE -> DetectiveSapphire
        PlayerRole.DOCTOR -> MedicEmerald
        PlayerRole.VILLAGER -> ChampagneGold
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accent, RoundedCornerShape(18.dp))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = drawableRes,
                contentDescription = role.arabicName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(NoirObsidian.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.35f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text("دورك السري", style = MaterialTheme.typography.labelLarge, color = accent)
                Text(role.arabicName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = role.arabicDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f)
                )
                if (fellowMafia.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "شركاؤك: ${fellowMafia.joinToString("، ") { it.name }}",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrimsonPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerCompactCard(
    player: RoomPlayer,
    isHost: Boolean,
    isCoHost: Boolean,
    isMe: Boolean,
    revealRole: Boolean,
    voteCount: Int,
    isSelectedTarget: Boolean,
    canTapAction: Boolean,
    locallyMuted: Boolean,
    onToggleLocalMute: () -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelectedTarget -> CrimsonPrimary
            player.speaking -> MedicEmerald
            isMe -> ChampagneGold.copy(alpha = 0.65f)
            else -> NoirBorder
        },
        label = "player_border"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = NoirSurface),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .alpha(if (player.alive) 1f else 0.48f)
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .then(if (canTapAction) Modifier.clickable(onClick = onActionClick) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(NoirSurfaceElevated)
                    .border(
                        width = if (player.speaking) 2.dp else 1.dp,
                        color = if (player.speaking) MedicEmerald else NoirBorder,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (player.photoUrl.isNotBlank()) {
                    AsyncImage(
                        model = player.photoUrl,
                        contentDescription = player.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(36.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (player.bot) Icons.Rounded.SmartToy else Icons.Rounded.Person,
                        contentDescription = player.name,
                        tint = ChampagneGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMe) "${player.name} (أنت)" else player.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val badge = buildString {
                    if (!player.alive) append("مُقصى")
                    else if (revealRole) append(player.roleEnum().arabicName)
                    else if (isHost) append("المضيف")
                    else if (isCoHost) append("مشرف")
                    else if (player.ready) append("جاهز")
                    else append("ينتظر")
                    if (voteCount > 0) append(" • $voteCount صوت")
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!player.alive) DangerRed else if (player.speaking) MedicEmerald else ChampagneGold,
                    maxLines = 1
                )
            }

            if (player.speaking) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "يتحدث الآن",
                    tint = MedicEmerald,
                    modifier = Modifier.size(18.dp)
                )
            } else if (player.mutedVoice) {
                Icon(
                    imageVector = Icons.Rounded.MicOff,
                    contentDescription = "مكتوم",
                    tint = DangerRed,
                    modifier = Modifier.size(16.dp)
                )
            } else if (!isMe && !player.bot) {
                IconButton(
                    onClick = onToggleLocalMute,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (locallyMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "كتم محلي للاعب",
                        tint = if (locallyMuted) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
