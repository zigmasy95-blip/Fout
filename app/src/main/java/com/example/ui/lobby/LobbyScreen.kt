package com.example.ui.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.GameRoom
import com.example.data.model.RoomStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.auth.signOutUser
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.MedicEmerald
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirObsidian
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun LobbyScreen(
    viewModel: LobbyViewModel,
    onNavigateToRoom: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val privateContact by viewModel.privateContact.collectAsStateWithLifecycle()
    val publicRoomsState by viewModel.publicRooms.collectAsStateWithLifecycle()
    val myRooms by viewModel.myRooms.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

    var showCreateSheet by remember { mutableStateOf(false) }
    var showEditProfileSheet by remember { mutableStateOf(false) }
    var joinCodeInput by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionError) {
        actionError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    val loadedProfile = (profileState as? UiState.Success)?.data
    if (profileState is UiState.Loading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NoirObsidian),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = CrimsonPrimary)
        }
        return
    }

    if (profileState is UiState.Success && loadedProfile?.registered != true) {
        val googleUser = Firebase.auth.currentUser
        InAppRegistrationScreen(
            initialName = loadedProfile?.displayName?.ifBlank { null } ?: googleUser?.displayName ?: "",
            initialEmail = privateContact?.appEmail?.ifBlank { null } ?: googleUser?.email ?: "",
            isBusy = isBusy,
            errorMessage = actionError,
            onSubmit = { name, email ->
                viewModel.saveInAppRegistration(name, email)
            },
            onSignOut = {
                signOutUser(credentialManager, scope)
            }
        )
        return
    }

    Scaffold(
        containerColor = NoirObsidian,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = CrimsonPrimary,
                contentColor = Color.White,
                icon = { Icon(Icons.Rounded.Add, contentDescription = "إنشاء غرفة") },
                text = { Text("إنشاء غرفة", style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.testTag("create_room_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    val user = Firebase.auth.currentUser
                    val profile = (profileState as? UiState.Success)?.data
                    ProfileHeaderCard(
                        displayName = profile?.displayName ?: user?.displayName ?: "لاعب مافيا",
                        appEmail = privateContact?.appEmail,
                        photoUrl = profile?.photoUrl?.ifBlank { null } ?: user?.photoUrl?.toString(),
                        profile = profile,
                        onEditProfile = { showEditProfileSheet = true },
                        onSignOut = {
                            signOutUser(credentialManager, scope)
                        }
                    )
                }

                item {
                    JoinByCodeCard(
                        code = joinCodeInput,
                        onCodeChange = { joinCodeInput = it.uppercase().take(8) },
                        isBusy = isBusy,
                        onJoin = { viewModel.joinByCode(joinCodeInput, onNavigateToRoom) }
                    )
                }

                if (myRooms.isNotEmpty()) {
                    item {
                        Text(
                            text = "غرفك النشطة",
                            style = MaterialTheme.typography.titleLarge,
                            color = ChampagneGold
                        )
                    }
                    items(myRooms, key = { "my_${it.id}" }) { room ->
                        RoomCard(
                            room = room,
                            isMember = true,
                            onClick = { onNavigateToRoom(room.id) }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الغرف العامة المتاحة",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        }
                    }
                }

                when (val state = publicRoomsState) {
                    UiState.Loading -> item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = CrimsonPrimary)
                        }
                    }

                    is UiState.Error -> item {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        val rooms = state.data
                        if (rooms.isEmpty()) {
                            item {
                                EmptyLobbyCard(onCreateClick = { showCreateSheet = true })
                            }
                        } else {
                            items(rooms, key = { it.id }) { room ->
                                val uid = Firebase.auth.currentUser?.uid
                                RoomCard(
                                    room = room,
                                    isMember = uid != null && uid in room.memberUids,
                                    onClick = { viewModel.joinPublicRoom(room.id, onNavigateToRoom) }
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateSheet) {
        CreateRoomSheet(
            isBusy = isBusy,
            onDismiss = { showCreateSheet = false },
            onCreate = { name, priv, maxP, mafiaC, doc, det, dayS, nightS, voteS, vMode, pMode, words ->
                viewModel.createRoom(
                    name = name,
                    privateRoom = priv,
                    maxPlayers = maxP,
                    mafiaCount = mafiaC,
                    hasDoctor = doc,
                    hasDetective = det,
                    dayDurationSec = dayS,
                    nightDurationSec = nightS,
                    voteDurationSec = voteS,
                    voiceMode = vMode,
                    profanityMode = pMode,
                    customBannedWords = words,
                    onRoomReady = { roomId ->
                        showCreateSheet = false
                        onNavigateToRoom(roomId)
                    }
                )
            }
        )
    }

    if (showEditProfileSheet) {
        EditInAppProfileSheet(
            initialName = loadedProfile?.displayName ?: "",
            initialEmail = privateContact?.appEmail ?: "",
            isBusy = isBusy,
            onDismiss = { showEditProfileSheet = false },
            onSave = { name, email ->
                viewModel.saveInAppRegistration(name, email) {
                    showEditProfileSheet = false
                }
            }
        )
    }
}

@Composable
private fun ProfileHeaderCard(
    displayName: String,
    appEmail: String?,
    photoUrl: String?,
    profile: UserProfile?,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NoirSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NoirBorder, RoundedCornerShape(20.dp))
    ) {
        Box {
            AsyncImage(
                model = R.drawable.img_noir_lobby_banner,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                NoirObsidian.copy(alpha = 0.88f),
                                NoirSurface.copy(alpha = 0.72f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "صورة اللاعب",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(2.dp, ChampagneGold, CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(CrimsonPrimary.copy(alpha = 0.25f))
                            .border(2.dp, ChampagneGold, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.take(1),
                            style = MaterialTheme.typography.titleLarge,
                            color = ChampagneGold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!appEmail.isNullOrBlank()) {
                        Text(
                            text = appEmail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatBadge(
                            icon = Icons.Rounded.Stars,
                            text = "${profile?.gamesWon ?: 0} فوز",
                            tint = ChampagneGold
                        )
                        StatBadge(
                            icon = Icons.Rounded.Groups,
                            text = "${profile?.gamesPlayed ?: 0} جولة",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                IconButton(
                    onClick = onEditProfile,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(NoirObsidian.copy(alpha = 0.6f))
                        .testTag("edit_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "تعديل الاسم والبريد",
                        tint = ChampagneGold
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(NoirObsidian.copy(alpha = 0.6f))
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "تسجيل الخروج",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        color = NoirObsidian.copy(alpha = 0.7f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = text, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@Composable
private fun JoinByCodeCard(
    code: String,
    onCodeChange: (String) -> Unit,
    isBusy: Boolean,
    onJoin: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NoirBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = code,
                onValueChange = onCodeChange,
                placeholder = { Text("أدخل كود الغرفة (مثال: MAF482)") },
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = ChampagneGold) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("join_code_input")
            )
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onJoin,
                enabled = !isBusy && code.length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = NoirObsidian),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("join_code_button")
            ) {
                Text("دخول", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RoomCard(
    room: GameRoom,
    isMember: Boolean,
    onClick: () -> Unit
) {
    val playerCount = room.players.size
    val status = room.statusEnum()
    val hostName = room.playerById(room.hostId)?.name ?: "مضيف"

    Card(
        colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isMember) ChampagneGold.copy(alpha = 0.65f) else NoirBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .testTag("room_card_${room.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (room.locked || room.privateRoom) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "مقفلة أو خاصة",
                            tint = ChampagneGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = room.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (status == RoomStatus.LOBBY) MedicEmerald.copy(alpha = 0.18f)
                    else CrimsonPrimary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (isMember) "العودة للغرفة" else status.arabicLabel,
                        color = if (status == RoomStatus.LOBBY) MedicEmerald else CrimsonPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "المضيف: $hostName • كود: ${room.roomCode}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = room.voiceModeEnum().arabicLabel,
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = room.profanityModeEnum().arabicLabel,
                        tint = MedicEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$playerCount/${room.maxPlayers}",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLobbyCard(onCreateClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoirSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, NoirBorder, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Groups,
                contentDescription = null,
                tint = ChampagneGold,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "لا توجد غرف عامة حالياً",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "أنشئ غرفتك الأولى وادعُ أصدقاءك أو جرّب اللعب مع لاعبين آليين فوراً",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary, contentColor = Color.White)
            ) {
                Text("إنشاء غرفة جديدة")
            }
        }
    }
}
