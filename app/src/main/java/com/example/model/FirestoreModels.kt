package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "Crewmate",
    val level: Long = 1L,
    val xp: Long = 0L,
    val colorId: String = "cyan",
    val hatId: String = "none",
    val skinId: String = "standard",
    val petId: String = "none",
    val accessoryId: String = "none",
    val nameplateId: String = "default",
    val gamesPlayed: Long = 0L,
    val crewmateWins: Long = 0L,
    val impostorWins: Long = 0L,
    val tasksCompleted: Long = 0L,
    val eliminations: Long = 0L,
    val meetingsCalled: Long = 0L,
    val votesReceived: Long = 0L,
    val playtimeSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val publicRoom: Boolean = false,
    val status: String = RoomStatus.LOBBY.name,
    val memberUids: List<String> = emptyList(),
    val mapId: String = GameMapId.SKELD.name,
    val impostorCount: Long = 1L,
    val maxPlayers: Long = 10L,
    val playerSpeed: Double = 1.0,
    val crewmateVision: Double = 1.0,
    val impostorVision: Double = 1.5,
    val killCooldownSeconds: Long = 20L,
    val emergencyMeetingsLimit: Long = 2L,
    val discussionSeconds: Long = 20L,
    val votingSeconds: Long = 45L,
    val tasksPerPlayer: Long = 4L,
    val anonymousVoting: Boolean = false,
    val confirmEjects: Boolean = true,
    val visualTasks: Boolean = true,
    val totalTasksRequired: Long = 0L,
    val totalTasksCompleted: Long = 0L,
    val activeSabotage: String = SabotageType.NONE.name,
    val sabotageDeadlineMs: Long = 0L,
    val sabotageRepairStage: Long = 0L,
    val closedDoors: List<String> = emptyList(),
    val meetingCallerId: String = "",
    val meetingReason: String = "",
    val meetingBodyColor: String = "",
    val meetingDeadlineMs: Long = 0L,
    val meetingStage: String = MeetingStage.NONE.name,
    val ejectionMessage: String = "",
    val winnerTeam: String = WinnerTeam.NONE.name,
    val winReason: String = "",
    val revealedImpostorNames: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: RoomStatus get() = RoomStatus.fromRaw(status)
    val mapEnum: GameMapId get() = GameMapId.fromRaw(mapId)
    val sabotageEnum: SabotageType get() = SabotageType.fromRaw(activeSabotage)
    val meetingStageEnum: MeetingStage get() = MeetingStage.fromRaw(meetingStage)
    val winnerTeamEnum: WinnerTeam get() = WinnerTeam.fromRaw(winnerTeam)
}

@Keep
@IgnoreExtraProperties
data class RoomPlayer(
    @DocumentId val id: String = "",
    val uid: String = "",
    val roomId: String = "",
    val name: String = "",
    val colorId: String = "cyan",
    val hatId: String = "none",
    val skinId: String = "standard",
    val petId: String = "none",
    val accessoryId: String = "none",
    val nameplateId: String = "default",
    val posX: Double = 700.0,
    val posY: Double = 230.0,
    val facingRight: Boolean = true,
    val moving: Boolean = false,
    val alive: Boolean = true,
    val inVent: Boolean = false,
    val tasksCompletedCount: Long = 0L,
    val tasksTotalCount: Long = 0L,
    val emergencyMeetingsUsed: Long = 0L,
    val votedFor: String = "",
    val connected: Boolean = true,
    val lastKillAtMs: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecretRole(
    @DocumentId val id: String = "",
    val uid: String = "",
    val roomId: String = "",
    val role: String = PlayerRole.CREWMATE.name,
    val impostorUids: List<String> = emptyList(),
    val assignedTaskIds: List<String> = emptyList(),
    val completedTaskIds: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: PlayerRole get() = PlayerRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class BodyReport(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val victimUid: String = "",
    val victimName: String = "",
    val colorId: String = "cyan",
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val reported: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderColorId: String = "cyan",
    val text: String = "",
    val channel: String = ChatChannel.LOBBY.name,
    val quickChat: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val channelEnum: ChatChannel get() = ChatChannel.fromRaw(channel)
}
