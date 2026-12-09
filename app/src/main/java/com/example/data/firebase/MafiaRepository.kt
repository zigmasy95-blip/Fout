package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ChatChannel
import com.example.data.model.ChatMessage
import com.example.data.model.GameRoom
import com.example.data.model.PlayerRole
import com.example.data.model.ProfanityMode
import com.example.data.model.RoomPlayer
import com.example.data.model.RoomStatus
import com.example.data.model.UserPrivateContact
import com.example.data.model.UserProfile
import com.example.data.model.VoiceFrame
import com.example.data.model.VoiceMode
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.random.Random

class MafiaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    // --- User Profile ---

    suspend fun ensureUserProfile(uid: String, displayName: String, photoUrl: String?): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "عدم تطابق هوية المستخدم" }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "لاعب مافيا" }.take(50)
            val safePhoto = (photoUrl ?: "").take(500)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "photoUrl" to safePhoto,
                    "registered" to false,
                    "gamesPlayed" to 0L,
                    "gamesWon" to 0L,
                    "mafiaWins" to 0L,
                    "villagerWins" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveInAppRegistration(
        uid: String,
        appName: String,
        appEmail: String,
        photoUrl: String?
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "عدم تطابق هوية المستخدم" }
            val cleanName = appName.trim().take(50)
            require(cleanName.length >= 2) { "الاسم داخل التطبيق يجب أن يكون حرفين على الأقل" }
            val cleanEmail = appEmail.trim().lowercase().take(120)
            require(cleanEmail.matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))) {
                "يرجى إدخال بريد إلكتروني صحيح"
            }

            val userRef = db.collection("users").document(uid)
            val contactRef = userRef.collection("private").document("contact")
            val userSnap = userRef.get().await()
            val contactSnap = contactRef.get().await()
            val safePhoto = (photoUrl ?: "").take(500)

            val batch = db.batch()
            if (!userSnap.exists()) {
                batch.set(
                    userRef,
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "photoUrl" to safePhoto,
                        "registered" to true,
                        "gamesPlayed" to 0L,
                        "gamesWon" to 0L,
                        "mafiaWins" to 0L,
                        "villagerWins" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanName,
                        "photoUrl" to safePhoto,
                        "registered" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (!contactSnap.exists()) {
                batch.set(
                    contactRef,
                    mapOf(
                        "userId" to uid,
                        "appEmail" to cleanEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    contactRef,
                    mapOf(
                        "appEmail" to cleanEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePrivateContact(uid: String): Flow<UserPrivateContact?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val path = "users/$uid/private/contact"
        emitAll(
            db.collection("users").document(uid).collection("private").document("contact")
                .snapshots()
                .map { it.toObject(UserPrivateContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    private suspend fun resolvePlayerName(uid: String, fallback: String?): String {
        return try {
            val snap = db.collection("users").document(uid).get().await()
            val stored = snap.getString("displayName")?.trim()
            if (!stored.isNullOrBlank()) stored.take(40)
            else (fallback ?: "لاعب مافيا").trim().ifBlank { "لاعب مافيا" }.take(40)
        } catch (_: Exception) {
            (fallback ?: "لاعب مافيا").trim().ifBlank { "لاعب مافيا" }.take(40)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordMatchResult(won: Boolean, wasMafia: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "gamesPlayed" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (won) {
                updates["gamesWon"] = FieldValue.increment(1L)
                if (wasMafia) updates["mafiaWins"] = FieldValue.increment(1L)
                else updates["villagerWins"] = FieldValue.increment(1L)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Lobby & Rooms ---

    fun observePublicRooms(): Flow<List<GameRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereEqualTo("privateRoom", false)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { uid !in it.bannedUids }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyRooms(uid: String): Flow<List<GameRoom>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid)
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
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
    ): Result<String> {
        val roomId = "room_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "rooms/$roomId"
        return try {
            val user = auth.currentUser ?: error("يجب تسجيل الدخول أولاً.")
            val uid = user.uid
            val cleanName = name.trim().take(40)
            require(cleanName.length >= 2) { "اسم الغرفة يجب أن يكون حرفين على الأقل" }

            val clampedMax = maxPlayers.coerceIn(4, 16)
            val clampedMafia = mafiaCount.coerceIn(1, (clampedMax / 3).coerceAtLeast(1).coerceAtMost(5))
            val roomCode = generateRoomCode()
            val playerName = resolvePlayerName(uid, user.displayName)
            val photoUrl = (user.photoUrl?.toString() ?: "").take(500)

            val hostPlayer = RoomPlayer(
                uid = uid,
                name = playerName,
                photoUrl = photoUrl,
                ready = true
            )

            val cleanBannedWords = customBannedWords
                .map { it.trim() }
                .filter { it.length >= 2 }
                .distinct()
                .take(50)

            val payload = mapOf(
                "roomCode" to roomCode,
                "name" to cleanName,
                "hostId" to uid,
                "coHostIds" to emptyList<String>(),
                "memberUids" to listOf(uid),
                "bannedUids" to emptyList<String>(),
                "privateRoom" to privateRoom,
                "locked" to false,
                "status" to RoomStatus.LOBBY.name,
                "roundNumber" to 0L,
                "maxPlayers" to clampedMax.toLong(),
                "mafiaCount" to clampedMafia.toLong(),
                "hasDoctor" to hasDoctor,
                "hasDetective" to hasDetective,
                "dayDurationSec" to dayDurationSec.coerceIn(30, 300).toLong(),
                "nightDurationSec" to nightDurationSec.coerceIn(15, 120).toLong(),
                "voteDurationSec" to voteDurationSec.coerceIn(15, 120).toLong(),
                "voiceMode" to voiceMode.name,
                "profanityMode" to profanityMode.name,
                "customBannedWords" to cleanBannedWords,
                "phaseEndsAtMs" to 0L,
                "winnerTeam" to "",
                "lastAnnouncement" to "تم إنشاء الغرفة بنجاح. شارك الكود $roomCode لدعوة أصدقائك!",
                "players" to mapOf(uid to hostPlayer.toMap()),
                "nightActions" to emptyMap<String, String>(),
                "detectiveResult" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(db.collection("rooms").document(roomId), payload)
            batch.set(
                db.collection("room_codes").document(roomCode),
                mapOf(
                    "roomId" to roomId,
                    "hostId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(codeInput: String): Result<String> {
        val code = codeInput.trim().uppercase()
        if (code.length < 4 || !code.matches(Regex("^[A-Z0-9]+$"))) {
            return Result.failure(IllegalArgumentException("كود الغرفة غير صالح"))
        }
        return try {
            requireUserId()
            val lookup = db.collection("room_codes").document(code).get().await()
            if (!lookup.exists()) {
                return Result.failure(IllegalStateException("لم يتم العثور على غرفة بهذا الكود"))
            }
            val roomId = lookup.getString("roomId")
                ?: return Result.failure(IllegalStateException("بيانات الغرفة غير مكتملة"))
            joinRoom(roomId).map { roomId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "room_codes/$code")
            Result.failure(e)
        }
    }

    suspend fun joinRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val user = auth.currentUser ?: error("يجب تسجيل الدخول أولاً.")
            val uid = user.uid
            val roomRef = db.collection("rooms").document(roomId)
            val snap = roomRef.get().await()
            val room = snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("الغرفة غير موجودة أو تم إغلاقها"))

            if (uid in room.bannedUids) {
                return Result.failure(IllegalStateException("تم حظرك من دخول هذه الغرفة"))
            }
            if (uid in room.memberUids) {
                return Result.success(Unit)
            }
            if (room.locked) {
                return Result.failure(IllegalStateException("الغرفة مقفلة من قبل المضيف"))
            }
            if (room.statusEnum() != RoomStatus.LOBBY) {
                return Result.failure(IllegalStateException("بدأت الجولة بالفعل في هذه الغرفة"))
            }
            if (room.memberUids.size >= room.maxPlayers) {
                return Result.failure(IllegalStateException("الغرفة ممتلئة حالياً"))
            }

            val player = RoomPlayer(
                uid = uid,
                name = resolvePlayerName(uid, user.displayName),
                photoUrl = (user.photoUrl?.toString() ?: "").take(500),
                ready = false
            )
            val updatedMembers = room.memberUids + uid
            val updatedPlayers = room.players.toMutableMap().apply { put(uid, player.toMap()) }

            roomRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "players" to updatedPlayers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(room: GameRoom): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(room.id)
            val remainingMembers = room.memberUids.filter { it != uid }
            if (remainingMembers.isEmpty() && room.hostId == uid) {
                // Last human leaving: delete room and room code lookup cleanly
                val batch = db.batch()
                batch.delete(roomRef)
                if (room.roomCode.isNotBlank()) {
                    batch.delete(db.collection("room_codes").document(room.roomCode))
                }
                batch.commit().await()
                return Result.success(Unit)
            }

            val updatedPlayers = room.players.toMutableMap().apply { remove(uid) }
            val updatedCoHosts = room.coHostIds.filter { it != uid }
            val newHostId = if (room.hostId == uid) {
                updatedCoHosts.firstOrNull() ?: remainingMembers.firstOrNull() ?: room.hostId
            } else {
                room.hostId
            }

            roomRef.update(
                mapOf(
                    "memberUids" to remainingMembers,
                    "players" to updatedPlayers,
                    "coHostIds" to updatedCoHosts.filter { it != newHostId },
                    "hostId" to newHostId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoom(roomId: String): Flow<GameRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { it.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // --- Real-time Messages & Voice Frames ---

    fun observeMessages(roomId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                        .takeLast(120)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        room: GameRoom,
        channel: ChatChannel,
        text: String
    ): Result<Unit> {
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "rooms/${room.id}/messages/$msgId"
        return try {
            val uid = requireUserId()
            val player = room.playerById(uid) ?: error("أنت لست عضواً في هذه الغرفة")
            val cleanText = text.trim().take(400)
            require(cleanText.isNotEmpty()) { "الرسالة فارغة" }

            val payload = mapOf(
                "roomId" to room.id,
                "senderId" to uid,
                "senderName" to player.name.take(50),
                "channel" to channel.name,
                "text" to cleanText,
                "memberUids" to room.memberUids.take(16),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(room.id)
                .collection("messages").document(msgId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeVoiceFrames(roomId: String): Flow<List<VoiceFrame>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/voice_frames"
        emitAll(
            db.collection("rooms").document(roomId).collection("voice_frames")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceFrame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.seq }
                        .takeLast(30)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendVoiceFrame(
        room: GameRoom,
        channel: ChatChannel,
        audioB64: String,
        seq: Long
    ): Result<Unit> {
        val frameId = "vf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "rooms/${room.id}/voice_frames/$frameId"
        return try {
            val uid = requireUserId()
            val player = room.playerById(uid) ?: return Result.failure(IllegalStateException("Not in room"))
            val payload = mapOf(
                "roomId" to room.id,
                "senderId" to uid,
                "senderName" to player.name.take(50),
                "channel" to (if (channel == ChatChannel.MAFIA) ChatChannel.MAFIA.name else ChatChannel.ALL.name),
                "audioB64" to audioB64.take(32000),
                "sampleRate" to 8000L,
                "codec" to "ADPCM4",
                "seq" to seq,
                "memberUids" to room.memberUids.take(16),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(room.id)
                .collection("voice_frames").document(frameId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Player & Host Room Management ---

    suspend fun toggleReady(room: GameRoom): Result<Unit> = updatePlayerField(room) { player ->
        player.copy(ready = !player.ready)
    }

    suspend fun setSpeakingState(room: GameRoom, speaking: Boolean): Result<Unit> =
        updatePlayerField(room) { player -> player.copy(speaking = speaking) }

    suspend fun recordProfanityStrike(room: GameRoom, autoMute: Boolean): Result<Unit> =
        updatePlayerField(room) { player ->
            val newStrikes = player.profanityStrikes + 1L
            player.copy(
                profanityStrikes = newStrikes,
                mutedText = player.mutedText || (autoMute && newStrikes >= 3L)
            )
        }

    private suspend fun updatePlayerField(
        room: GameRoom,
        transform: (RoomPlayer) -> RoomPlayer
    ): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val existingPlayer = room.playerById(uid) ?: return Result.failure(IllegalStateException("Not in room"))
            val updated = transform(existingPlayer)
            val updatedPlayers = room.players.toMutableMap().apply { put(uid, updated.toMap()) }
            db.collection("rooms").document(room.id).update(
                mapOf(
                    "players" to updatedPlayers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addPracticeBot(room: GameRoom): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            check(room.isModerator(uid)) { "للمشرف فقط" }
            if (room.players.size >= room.maxPlayers) {
                return Result.failure(IllegalStateException("الغرفة ممتلئة"))
            }
            val botNames = listOf("المحقق فهد", "سالم الغامض", "نورة الذكية", "العميل طارق", "ليلى الهادئة", "كريم الصامت", "زياد المحاور", "هند الساهرة")
            val botIndex = (room.players.values.count { (it["bot"] as? Boolean) == true }) + 1
            val botId = "bot_${UUID.randomUUID().toString().replace("-", "").take(8)}"
            val botName = "${botNames[(botIndex - 1) % botNames.size]} (آلي)"
            val botPlayer = RoomPlayer(
                uid = botId,
                name = botName,
                ready = true,
                bot = true
            )
            val updatedPlayers = room.players.toMutableMap().apply { put(botId, botPlayer.toMap()) }
            db.collection("rooms").document(room.id).update(
                mapOf(
                    "players" to updatedPlayers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomSettings(
        room: GameRoom,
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
    ): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            check(room.isModerator(uid)) { "صلاحيات المضيف أو المشرف مطلوبة" }
            val cleanName = name.trim().take(40)
            require(cleanName.length >= 2) { "اسم الغرفة قصير جداً" }
            val clampedMax = maxPlayers.coerceIn(4, 16)
            val clampedMafia = mafiaCount.coerceIn(1, 5)
            val cleanWords = customBannedWords.map { it.trim() }.filter { it.length >= 2 }.distinct().take(50)

            db.collection("rooms").document(room.id).update(
                mapOf(
                    "name" to cleanName,
                    "privateRoom" to privateRoom,
                    "locked" to locked,
                    "maxPlayers" to clampedMax.toLong(),
                    "mafiaCount" to clampedMafia.toLong(),
                    "hasDoctor" to hasDoctor,
                    "hasDetective" to hasDetective,
                    "dayDurationSec" to dayDurationSec.coerceIn(30, 300).toLong(),
                    "nightDurationSec" to nightDurationSec.coerceIn(15, 120).toLong(),
                    "voteDurationSec" to voteDurationSec.coerceIn(15, 120).toLong(),
                    "voiceMode" to voiceMode.name,
                    "profanityMode" to profanityMode.name,
                    "customBannedWords" to cleanWords,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun moderatePlayer(
        room: GameRoom,
        targetUid: String,
        toggleVoiceMute: Boolean = false,
        toggleTextMute: Boolean = false,
        toggleCoHost: Boolean = false,
        kick: Boolean = false,
        ban: Boolean = false
    ): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            check(room.isModerator(uid)) { "صلاحيات المضيف مطلوبة" }
            check(targetUid != room.hostId) { "لا يمكن تعديل صلاحيات المضيف الرئيسي" }

            val updatedPlayers = room.players.toMutableMap()
            var updatedMembers = room.memberUids
            var updatedCoHosts = room.coHostIds
            var updatedBanned = room.bannedUids

            val target = room.playerById(targetUid)
            if (kick || ban) {
                updatedPlayers.remove(targetUid)
                updatedMembers = updatedMembers.filter { it != targetUid }
                updatedCoHosts = updatedCoHosts.filter { it != targetUid }
                if (ban && !targetUid.startsWith("bot_") && targetUid !in updatedBanned) {
                    updatedBanned = (updatedBanned + targetUid).takeLast(50)
                }
            } else if (target != null) {
                var next = target
                if (toggleVoiceMute) next = next.copy(mutedVoice = !next.mutedVoice)
                if (toggleTextMute) next = next.copy(mutedText = !next.mutedText)
                updatedPlayers[targetUid] = next.toMap()

                if (toggleCoHost && uid == room.hostId && !target.bot) {
                    updatedCoHosts = if (targetUid in updatedCoHosts) {
                        updatedCoHosts.filter { it != targetUid }
                    } else if (updatedCoHosts.size < 5) {
                        updatedCoHosts + targetUid
                    } else {
                        updatedCoHosts
                    }
                }
            }

            db.collection("rooms").document(room.id).update(
                mapOf(
                    "players" to updatedPlayers,
                    "memberUids" to updatedMembers,
                    "coHostIds" to updatedCoHosts,
                    "bannedUids" to updatedBanned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Mafia Game Engine Actions ---

    suspend fun startGame(room: GameRoom): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            check(room.isModerator(uid)) { "المضيف فقط يمكنه بدء الجولة" }
            val roster = room.parsedPlayers()
            require(roster.size >= 4) { "يجب وجود 4 لاعبين على الأقل لبدء اللعبة (يمكنك إضافة لاعبين آليين للتجربة)" }

            val mafiaTotal = room.mafiaCount.toInt().coerceIn(1, (roster.size / 3).coerceAtLeast(1))
            val roles = mutableListOf<PlayerRole>()
            repeat(mafiaTotal) { roles.add(PlayerRole.MAFIA) }
            if (room.hasDoctor && roles.size < roster.size) roles.add(PlayerRole.DOCTOR)
            if (room.hasDetective && roles.size < roster.size) roles.add(PlayerRole.DETECTIVE)
            while (roles.size < roster.size) roles.add(PlayerRole.VILLAGER)
            roles.shuffle()

            val updatedPlayers = mutableMapOf<String, Map<String, Any>>()
            roster.forEachIndexed { index, player ->
                updatedPlayers[player.uid] = player.copy(
                    role = roles[index].name,
                    alive = true,
                    votedTargetId = ""
                ).toMap()
            }

            val phaseDeadline = System.currentTimeMillis() + 8_000L // 8 seconds role reveal
            db.collection("rooms").document(room.id).update(
                mapOf(
                    "status" to RoomStatus.ROLE_REVEAL.name,
                    "roundNumber" to 1L,
                    "winnerTeam" to "",
                    "lastAnnouncement" to "تم توزيع الأدوار السرية! تفقد بطاقتك قبل حلول الليل.",
                    "players" to updatedPlayers,
                    "nightActions" to emptyMap<String, String>(),
                    "detectiveResult" to "",
                    "phaseEndsAtMs" to phaseDeadline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitNightAction(room: GameRoom, targetUid: String): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val me = room.playerById(uid) ?: error("اللاعب غير موجود")
            require(me.alive) { "اللاعبون المقصيون لا يمكنهم التصرف" }

            val updatedActions = room.nightActions.toMutableMap()
            var nextDetectiveResult = room.detectiveResult

            when (me.roleEnum()) {
                PlayerRole.MAFIA -> updatedActions["mafia_$uid"] = targetUid
                PlayerRole.DOCTOR -> updatedActions["doctor"] = targetUid
                PlayerRole.DETECTIVE -> {
                    updatedActions["detective"] = targetUid
                    val target = room.playerById(targetUid)
                    val verdict = if (target?.roleEnum() == PlayerRole.MAFIA) "MAFIA" else "INNOCENT"
                    nextDetectiveResult = "$targetUid:$verdict"
                }
                PlayerRole.VILLAGER -> error("المواطنون ينامون أثناء الليل")
            }

            db.collection("rooms").document(room.id).update(
                mapOf(
                    "nightActions" to updatedActions,
                    "detectiveResult" to nextDetectiveResult,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitDayVote(room: GameRoom, targetUid: String): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val me = room.playerById(uid) ?: error("اللاعب غير موجود")
            require(me.alive) { "المقصيون لا يصوتون" }

            val updatedPlayers = room.players.toMutableMap()
            updatedPlayers[uid] = me.copy(votedTargetId = targetUid).toMap()

            db.collection("rooms").document(room.id).update(
                mapOf(
                    "players" to updatedPlayers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun advancePhaseAsHost(room: GameRoom): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            check(room.isModerator(uid)) { "المضيف فقط يدير المراحل" }
            val now = System.currentTimeMillis()
            val roster = room.parsedPlayers().toMutableList()

            when (room.statusEnum()) {
                RoomStatus.ROLE_REVEAL -> {
                    db.collection("rooms").document(room.id).update(
                        mapOf(
                            "status" to RoomStatus.NIGHT.name,
                            "nightActions" to emptyMap<String, String>(),
                            "detectiveResult" to "",
                            "phaseEndsAtMs" to (now + room.nightDurationSec * 1000L),
                            "lastAnnouncement" to "حل الليل على المدينة... تتحرك المافيا والطبيب والمحقق في الخفاء.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                RoomStatus.NIGHT -> {
                    // Simulate bots' night actions if any alive bot has a night role
                    val actions = room.nightActions.toMutableMap()
                    val aliveTown = roster.filter { it.alive && it.roleEnum() != PlayerRole.MAFIA }
                    val aliveAll = roster.filter { it.alive }
                    for (bot in roster.filter { it.bot && it.alive }) {
                        when (bot.roleEnum()) {
                            PlayerRole.MAFIA -> if (!actions.containsKey("mafia_${bot.uid}") && aliveTown.isNotEmpty()) {
                                actions["mafia_${bot.uid}"] = aliveTown.random().uid
                            }
                            PlayerRole.DOCTOR -> if (!actions.containsKey("doctor") && aliveAll.isNotEmpty()) {
                                actions["doctor"] = aliveAll.random().uid
                            }
                            PlayerRole.DETECTIVE -> if (!actions.containsKey("detective")) {
                                val others = aliveAll.filter { it.uid != bot.uid }
                                if (others.isNotEmpty()) actions["detective"] = others.random().uid
                            }
                            PlayerRole.VILLAGER -> Unit
                        }
                    }

                    val mafiaVotes = actions.filterKeys { it.startsWith("mafia_") }.values
                        .groupingBy { it }.eachCount()
                    val mafiaTargetId = mafiaVotes.maxByOrNull { it.value }?.key
                    val savedId = actions["doctor"]

                    var announcement = "أشرق الصباح بسلام! لم يُصب أحد الليلة."
                    val updatedPlayers = room.players.toMutableMap()
                    if (mafiaTargetId != null && mafiaTargetId != savedId) {
                        val victim = room.playerById(mafiaTargetId)
                        if (victim != null && victim.alive) {
                            updatedPlayers[mafiaTargetId] = victim.copy(alive = false, votedTargetId = "").toMap()
                            announcement = "أشرق الصباح على خبر صادم: تم اغتيال ${victim.name} الليلة!"
                        }
                    } else if (mafiaTargetId != null && mafiaTargetId == savedId) {
                        announcement = "تدخّل الطبيب في اللحظة الحاسمة وأنقذ الضحية من الاغتيال!"
                    }

                    val parsedAfter = updatedPlayers.values.map { RoomPlayer.fromMap(it) }
                    val winner = checkWinner(parsedAfter)
                    if (winner != null) {
                        finishGame(room.id, winner, updatedPlayers, announcement)
                    } else {
                        db.collection("rooms").document(room.id).update(
                            mapOf(
                                "status" to RoomStatus.DAY_DISCUSSION.name,
                                "players" to updatedPlayers,
                                "nightActions" to emptyMap<String, String>(),
                                "phaseEndsAtMs" to (now + room.dayDurationSec * 1000L),
                                "lastAnnouncement" to announcement,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }

                RoomStatus.DAY_DISCUSSION -> {
                    val clearedPlayers = room.players.mapValues { (_, map) ->
                        RoomPlayer.fromMap(map).copy(votedTargetId = "").toMap()
                    }
                    db.collection("rooms").document(room.id).update(
                        mapOf(
                            "status" to RoomStatus.DAY_VOTING.name,
                            "players" to clearedPlayers,
                            "phaseEndsAtMs" to (now + room.voteDurationSec * 1000L),
                            "lastAnnouncement" to "انتهى النقاش! حان وقت التصويت لطرد المشتبه به.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                RoomStatus.DAY_VOTING -> {
                    val updatedPlayers = room.players.toMutableMap()
                    val alivePlayers = roster.filter { it.alive }
                    // Bots cast votes randomly among other alive players if they haven't voted
                    for (bot in alivePlayers.filter { it.bot && it.votedTargetId.isBlank() }) {
                        val candidates = alivePlayers.filter { it.uid != bot.uid }
                        if (candidates.isNotEmpty()) {
                            updatedPlayers[bot.uid] = bot.copy(votedTargetId = candidates.random().uid).toMap()
                        }
                    }

                    val tally = updatedPlayers.values
                        .map { RoomPlayer.fromMap(it) }
                        .filter { it.alive && it.votedTargetId.isNotBlank() && it.votedTargetId != "SKIP" }
                        .groupingBy { it.votedTargetId }
                        .eachCount()

                    val sortedVotes = tally.entries.sortedByDescending { it.value }
                    val top = sortedVotes.firstOrNull()
                    val second = sortedVotes.getOrNull(1)

                    var announcement = "تعادلت الأصوات أو امتنع الجميع! لم يُقصى أحد اليوم."
                    if (top != null && (second == null || top.value > second.value)) {
                        val eliminated = updatedPlayers[top.key]?.let { RoomPlayer.fromMap(it) }
                        if (eliminated != null) {
                            updatedPlayers[top.key] = eliminated.copy(alive = false, votedTargetId = "").toMap()
                            announcement = "صوّتت المدينة على إقصاء ${eliminated.name} (${eliminated.roleEnum().arabicName})."
                        }
                    }

                    val parsedAfter = updatedPlayers.values.map { RoomPlayer.fromMap(it) }
                    val winner = checkWinner(parsedAfter)
                    if (winner != null) {
                        finishGame(room.id, winner, updatedPlayers, announcement)
                    } else {
                        db.collection("rooms").document(room.id).update(
                            mapOf(
                                "status" to RoomStatus.NIGHT.name,
                                "roundNumber" to (room.roundNumber + 1L),
                                "players" to updatedPlayers,
                                "nightActions" to emptyMap<String, String>(),
                                "detectiveResult" to "",
                                "phaseEndsAtMs" to (now + room.nightDurationSec * 1000L),
                                "lastAnnouncement" to announcement,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }

                RoomStatus.LOBBY, RoomStatus.FINISHED -> Unit
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun checkWinner(players: List<RoomPlayer>): String? {
        val aliveMafia = players.count { it.alive && it.roleEnum() == PlayerRole.MAFIA }
        val aliveTown = players.count { it.alive && it.roleEnum() != PlayerRole.MAFIA }
        return when {
            aliveMafia == 0 -> "VILLAGERS"
            aliveMafia >= aliveTown -> "MAFIA"
            else -> null
        }
    }

    private suspend fun finishGame(
        roomId: String,
        winnerTeam: String,
        updatedPlayers: Map<String, Map<String, Any>>,
        lastAnnouncement: String
    ) {
        val winMsg = if (winnerTeam == "MAFIA") {
            "سيطرت المافيا على المدينة! فازت المافيا."
        } else {
            "تم كشف جميع أفراد المافيا! فاز المواطنون."
        }
        db.collection("rooms").document(roomId).update(
            mapOf(
                "status" to RoomStatus.FINISHED.name,
                "winnerTeam" to winnerTeam,
                "players" to updatedPlayers,
                "phaseEndsAtMs" to 0L,
                "lastAnnouncement" to "$lastAnnouncement\n$winMsg",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun resetRoomToLobby(room: GameRoom): Result<Unit> {
        val path = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            check(room.isModerator(uid)) { "المضيف فقط يعيد الغرفة" }
            val resetPlayers = room.players.mapValues { (pUid, map) ->
                val p = RoomPlayer.fromMap(map)
                p.copy(
                    role = PlayerRole.VILLAGER.name,
                    alive = true,
                    ready = (pUid == room.hostId || p.bot),
                    votedTargetId = ""
                ).toMap()
            }
            db.collection("rooms").document(room.id).update(
                mapOf(
                    "status" to RoomStatus.LOBBY.name,
                    "roundNumber" to 0L,
                    "winnerTeam" to "",
                    "phaseEndsAtMs" to 0L,
                    "lastAnnouncement" to "تم تجهيز جولة جديدة! اضغط جاهز عندما تكون مستعداً.",
                    "players" to resetPlayers,
                    "nightActions" to emptyMap<String, String>(),
                    "detectiveResult" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
