package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RoomStatus(val arabicLabel: String) {
    LOBBY("صالة الانتظار"),
    ROLE_REVEAL("توزيع الأدوار"),
    NIGHT("الليل"),
    DAY_DISCUSSION("نقاش النهار"),
    DAY_VOTING("التصويت"),
    FINISHED("انتهت الجولة");

    companion object {
        fun fromRaw(raw: String?): RoomStatus =
            entries.firstOrNull { it.name == raw } ?: LOBBY
    }
}

enum class PlayerRole(val arabicName: String, val arabicDesc: String) {
    MAFIA("مافيا", "تعاون مع فريقك في الظلام لتصفية المواطنين دون أن يكشفك أحد."),
    DETECTIVE("محقق", "افحص لاعباً كل ليلة لتكتشف إن كان من المافيا أم بريئاً."),
    DOCTOR("طبيب", "اختر لاعباً كل ليلة لحمايته من محاولة الاغتيال."),
    VILLAGER("مواطن", "استمع للنقاشات، حلل الأدلة، وصوّت لكشف المافيا في النهار.");

    companion object {
        fun fromRaw(raw: String?): PlayerRole =
            entries.firstOrNull { it.name == raw } ?: VILLAGER
    }
}

enum class VoiceMode(val arabicLabel: String) {
    OPEN_MIC("مايك مفتوح"),
    PUSH_TO_TALK("اضغط للتحدث"),
    TEXT_ONLY("نصي فقط");

    companion object {
        fun fromRaw(raw: String?): VoiceMode =
            entries.firstOrNull { it.name == raw } ?: OPEN_MIC
    }
}

enum class ProfanityMode(val arabicLabel: String, val description: String) {
    BLOCK("منع الإرسال", "حظر الرسالة وتنبيه اللاعب فوراً"),
    MASK("تشفير الكلمات", "استبدال الكلمات المسيئة بالنجوم ***"),
    AUTO_MUTE("كتم تلقائي", "منع الإرسال وكتم اللاعب بعد 3 مخالفات");

    companion object {
        fun fromRaw(raw: String?): ProfanityMode =
            entries.firstOrNull { it.name == raw } ?: BLOCK
    }
}

enum class ChatChannel(val arabicLabel: String) {
    ALL("الدردشة العامة"),
    MAFIA("قناة المافيا السرية"),
    SYSTEM("إشعارات النظام");

    companion object {
        fun fromRaw(raw: String?): ChatChannel =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val registered: Boolean = false,
    val gamesPlayed: Long = 0L,
    val gamesWon: Long = 0L,
    val mafiaWins: Long = 0L,
    val villagerWins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateContact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomPlayer(
    val uid: String = "",
    val name: String = "",
    val photoUrl: String = "",
    val role: String = PlayerRole.VILLAGER.name,
    val alive: Boolean = true,
    val ready: Boolean = false,
    val bot: Boolean = false,
    val mutedVoice: Boolean = false,
    val mutedText: Boolean = false,
    val speaking: Boolean = false,
    val profanityStrikes: Long = 0L,
    val votedTargetId: String = ""
) {
    fun roleEnum(): PlayerRole = PlayerRole.fromRaw(role)

    fun toMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "name" to name,
        "photoUrl" to photoUrl,
        "role" to role,
        "alive" to alive,
        "ready" to ready,
        "bot" to bot,
        "mutedVoice" to mutedVoice,
        "mutedText" to mutedText,
        "speaking" to speaking,
        "profanityStrikes" to profanityStrikes,
        "votedTargetId" to votedTargetId
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): RoomPlayer = RoomPlayer(
            uid = map["uid"] as? String ?: "",
            name = map["name"] as? String ?: "لاعب",
            photoUrl = map["photoUrl"] as? String ?: "",
            role = map["role"] as? String ?: PlayerRole.VILLAGER.name,
            alive = map["alive"] as? Boolean ?: true,
            ready = map["ready"] as? Boolean ?: false,
            bot = map["bot"] as? Boolean ?: false,
            mutedVoice = map["mutedVoice"] as? Boolean ?: false,
            mutedText = map["mutedText"] as? Boolean ?: false,
            speaking = map["speaking"] as? Boolean ?: false,
            profanityStrikes = (map["profanityStrikes"] as? Number)?.toLong() ?: 0L,
            votedTargetId = map["votedTargetId"] as? String ?: ""
        )
    }
}

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val name: String = "",
    val hostId: String = "",
    val coHostIds: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val bannedUids: List<String> = emptyList(),
    val privateRoom: Boolean = false,
    val locked: Boolean = false,
    val status: String = RoomStatus.LOBBY.name,
    val roundNumber: Long = 0L,
    val maxPlayers: Long = 8L,
    val mafiaCount: Long = 2L,
    val hasDoctor: Boolean = true,
    val hasDetective: Boolean = true,
    val dayDurationSec: Long = 60L,
    val nightDurationSec: Long = 30L,
    val voteDurationSec: Long = 30L,
    val voiceMode: String = VoiceMode.OPEN_MIC.name,
    val profanityMode: String = ProfanityMode.BLOCK.name,
    val customBannedWords: List<String> = emptyList(),
    val phaseEndsAtMs: Long = 0L,
    val winnerTeam: String = "",
    val lastAnnouncement: String = "",
    val players: Map<String, Map<String, Any>> = emptyMap(),
    val nightActions: Map<String, String> = emptyMap(),
    val detectiveResult: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): RoomStatus = RoomStatus.fromRaw(status)
    fun voiceModeEnum(): VoiceMode = VoiceMode.fromRaw(voiceMode)
    fun profanityModeEnum(): ProfanityMode = ProfanityMode.fromRaw(profanityMode)

    fun parsedPlayers(): List<RoomPlayer> =
        players.values.map { RoomPlayer.fromMap(it) }
            .sortedWith(compareByDescending<RoomPlayer> { it.uid == hostId }.thenBy { it.bot }.thenBy { it.name })

    fun playerById(uid: String): RoomPlayer? =
        players[uid]?.let { RoomPlayer.fromMap(it) }

    fun isModerator(uid: String): Boolean =
        uid == hostId || uid in coHostIds
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val channel: String = ChatChannel.ALL.name,
    val text: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun channelEnum(): ChatChannel = ChatChannel.fromRaw(channel)
}

@Keep
@IgnoreExtraProperties
data class VoiceFrame(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val channel: String = ChatChannel.ALL.name,
    val audioB64: String = "",
    val sampleRate: Long = 8000L,
    val codec: String = "ADPCM4",
    val seq: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)
