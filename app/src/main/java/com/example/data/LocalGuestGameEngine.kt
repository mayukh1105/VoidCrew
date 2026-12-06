package com.example.data

import com.example.model.BodyReport
import com.example.model.ChatChannel
import com.example.model.ChatMessage
import com.example.model.CosmeticsCatalog
import com.example.model.GameMapDefinition
import com.example.model.GameMapId
import com.example.model.GameRoom
import com.example.model.MapCatalog
import com.example.model.MeetingStage
import com.example.model.PlayerRole
import com.example.model.RoomPlayer
import com.example.model.RoomStatus
import com.example.model.SabotageType
import com.example.model.SecretRole
import com.example.model.UserProfile
import com.example.model.WinnerTeam
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class BotDifficulty(
    val label: String,
    val taskChance: Float,
    val repairChance: Float,
    val reportChance: Float,
    val killDelayPaddingMs: Long
) {
    CASUAL("Casual", 0.028f, 0.012f, 0.25f, 8000L),
    BALANCED("Balanced", 0.045f, 0.02f, 0.42f, 3500L),
    CLEVER("Clever", 0.068f, 0.035f, 0.65f, 1000L)
}

enum class OfflineRolePreference(val label: String) {
    RANDOM("Random"),
    CREWMATE("Crewmate"),
    IMPOSTOR("Impostor")
}

private data class BotBrain(
    val uid: String,
    var waypointIndex: Int = 0,
    var route: List<Pair<Float, Float>> = emptyList(),
    var pauseUntilMs: Long = 0L,
    var killReadyAtMs: Long = 0L,
    var hasVotedInMeeting: Boolean = false,
    var meetingChatPosted: Boolean = false
)

class LocalGuestGameEngine(
    private val scope: CoroutineScope,
    private val guestUid: String
) {
    private val _room = MutableStateFlow<GameRoom?>(null)
    val room: StateFlow<GameRoom?> = _room.asStateFlow()

    private val _players = MutableStateFlow<List<RoomPlayer>>(emptyList())
    val players: StateFlow<List<RoomPlayer>> = _players.asStateFlow()

    private val _secretRole = MutableStateFlow<SecretRole?>(null)
    val secretRole: StateFlow<SecretRole?> = _secretRole.asStateFlow()

    private val _bodies = MutableStateFlow<List<BodyReport>>(emptyList())
    val bodies: StateFlow<List<BodyReport>> = _bodies.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _botDifficulty = MutableStateFlow(BotDifficulty.BALANCED)
    val botDifficulty: StateFlow<BotDifficulty> = _botDifficulty.asStateFlow()

    private val _rolePreference = MutableStateFlow(OfflineRolePreference.RANDOM)
    val rolePreference: StateFlow<OfflineRolePreference> = _rolePreference.asStateFlow()

    private var simJob: Job? = null
    private var roleRevealStartedAtMs: Long = 0L
    private var lastSabotageAtMs: Long = 0L
    private var impostorUids: List<String> = emptyList()
    private val botTasksRemaining = mutableMapOf<String, MutableList<String>>()
    private val botBrains = mutableMapOf<String, BotBrain>()

    private val botRoster = listOf(
        Triple("bot_nova", "Nova", "crimson"),
        Triple("bot_orbit", "Orbit", "emerald"),
        Triple("bot_vega", "Vega", "amber"),
        Triple("bot_pulse", "Pulse", "violet"),
        Triple("bot_comet", "Comet", "coral"),
        Triple("bot_drift", "Drift", "lime"),
        Triple("bot_solar", "Solar", "yellow"),
        Triple("bot_quasar", "Quasar", "rose"),
        Triple("bot_zenith", "Zenith", "teal"),
        Triple("bot_aether", "Aether", "indigo"),
        Triple("bot_flare", "Flare", "white")
    )

    fun setOfflineBotConfig(difficulty: BotDifficulty, rolePreference: OfflineRolePreference) {
        _botDifficulty.value = difficulty
        _rolePreference.value = rolePreference
    }

    fun createLocalLobby(
        profile: UserProfile,
        mapId: GameMapId = GameMapId.SKELD,
        difficulty: BotDifficulty = _botDifficulty.value,
        rolePreference: OfflineRolePreference = _rolePreference.value
    ) {
        stopSimulation()
        _botDifficulty.value = difficulty
        _rolePreference.value = rolePreference
        val mapDef = MapCatalog.getMap(mapId)
        val totalSlots = 7
        val initialPlayers = buildLobbyRoster(profile, mapDef, totalSlots)
        val memberUids = initialPlayers.map { it.uid }
        val now = Timestamp.now()

        _room.value = GameRoom(
            roomCode = "LOCAL",
            hostId = guestUid,
            hostName = profile.username.take(24).ifBlank { "Guest" },
            publicRoom = false,
            status = RoomStatus.LOBBY.name,
            memberUids = memberUids,
            mapId = mapId.name,
            impostorCount = 1L,
            maxPlayers = totalSlots.toLong(),
            playerSpeed = 1.0,
            crewmateVision = 1.0,
            impostorVision = 1.5,
            killCooldownSeconds = 20L,
            emergencyMeetingsLimit = 2L,
            discussionSeconds = 18L,
            votingSeconds = 35L,
            tasksPerPlayer = 4L,
            anonymousVoting = false,
            confirmEjects = true,
            visualTasks = true,
            createdAt = now,
            updatedAt = now
        )
        _players.value = initialPlayers
        _secretRole.value = null
        _bodies.value = emptyList()
        _messages.value = listOf(
            ChatMessage(
                id = "sys_welcome",
                roomId = "LOCAL",
                senderUid = "bot_nova",
                senderName = "Ship AI",
                senderColorId = "cyan",
                text = "Offline Bot Lobby (${difficulty.label} • Role: ${rolePreference.label}). No internet required!",
                channel = ChatChannel.LOBBY.name,
                quickChat = false,
                memberUids = memberUids,
                createdAt = now
            )
        )
    }

    fun leaveLobby() {
        stopSimulation()
        _room.value = null
        _players.value = emptyList()
        _secretRole.value = null
        _bodies.value = emptyList()
        _messages.value = emptyList()
    }

    fun updateGuestCosmetics(profile: UserProfile) {
        _players.value = _players.value.map { p ->
            if (p.uid == guestUid) {
                p.copy(
                    name = profile.username.take(24).ifBlank { "Guest" },
                    colorId = profile.colorId,
                    hatId = profile.hatId,
                    skinId = profile.skinId,
                    petId = profile.petId,
                    accessoryId = profile.accessoryId,
                    nameplateId = profile.nameplateId
                )
            } else p
        }
        _room.value = _room.value?.copy(hostName = profile.username.take(24).ifBlank { "Guest" })
    }

    fun updateSettings(settings: LobbySettingsUpdate) {
        val currentRoom = _room.value ?: return
        val guestPlayer = _players.value.firstOrNull { it.uid == guestUid } ?: return
        val targetPlayers = settings.maxPlayers.coerceIn(4, 12)
        val mapDef = MapCatalog.getMap(settings.mapId)
        val guestProfile = UserProfile(
            userId = guestUid,
            username = guestPlayer.name,
            colorId = guestPlayer.colorId,
            hatId = guestPlayer.hatId,
            skinId = guestPlayer.skinId,
            petId = guestPlayer.petId,
            accessoryId = guestPlayer.accessoryId,
            nameplateId = guestPlayer.nameplateId
        )
        val resizedPlayers = buildLobbyRoster(guestProfile, mapDef, targetPlayers)
        val members = resizedPlayers.map { it.uid }
        _players.value = resizedPlayers
        _room.value = currentRoom.copy(
            publicRoom = false,
            mapId = settings.mapId.name,
            impostorCount = settings.impostorCount.coerceIn(1, 3).toLong(),
            maxPlayers = targetPlayers.toLong(),
            playerSpeed = settings.playerSpeed.coerceIn(0.5, 2.5),
            crewmateVision = settings.crewmateVision.coerceIn(0.25, 3.0),
            impostorVision = settings.impostorVision.coerceIn(0.5, 3.0),
            killCooldownSeconds = settings.killCooldownSeconds.coerceIn(10, 60).toLong(),
            emergencyMeetingsLimit = settings.emergencyMeetingsLimit.coerceIn(0, 9).toLong(),
            discussionSeconds = settings.discussionSeconds.coerceIn(10, 180).toLong(),
            votingSeconds = settings.votingSeconds.coerceIn(15, 180).toLong(),
            tasksPerPlayer = settings.tasksPerPlayer.coerceIn(1, 10).toLong(),
            anonymousVoting = settings.anonymousVoting,
            confirmEjects = settings.confirmEjects,
            visualTasks = settings.visualTasks,
            memberUids = members,
            updatedAt = Timestamp.now()
        )
    }

    fun startMatch() {
        val currentRoom = _room.value ?: return
        val roster = _players.value
        if (roster.size < 4) return

        val maxAllowedImpostors = when {
            roster.size >= 9 -> 3
            roster.size >= 6 -> 2
            else -> 1
        }
        val actualImpostors = currentRoom.impostorCount.toInt().coerceIn(1, maxAllowedImpostors)
        val botsOnly = roster.filter { it.uid != guestUid }.shuffled()
        impostorUids = when (_rolePreference.value) {
            OfflineRolePreference.IMPOSTOR -> listOf(guestUid) + botsOnly.take((actualImpostors - 1).coerceAtLeast(0)).map { it.uid }
            OfflineRolePreference.CREWMATE -> botsOnly.take(actualImpostors).map { it.uid }
            OfflineRolePreference.RANDOM -> roster.shuffled().take(actualImpostors).map { it.uid }
        }
        val crewmateCount = roster.size - actualImpostors

        val mapDef = MapCatalog.getMap(currentRoom.mapEnum)
        val tasksCount = currentRoom.tasksPerPlayer.toInt().coerceIn(1, mapDef.tasks.size)
        val totalTasksRequired = crewmateCount * tasksCount

        botTasksRemaining.clear()
        botBrains.clear()

        val nowMs = System.currentTimeMillis()
        val updatedPlayers = roster.mapIndexed { idx, p ->
            val angle = (2.0 * Math.PI * idx) / roster.size
            val sx = (mapDef.spawnX + 55.0 * cos(angle)).coerceIn(40.0, mapDef.width.toDouble() - 40.0)
            val sy = (mapDef.spawnY + 55.0 * sin(angle)).coerceIn(40.0, mapDef.height.toDouble() - 40.0)
            val assigned = mapDef.tasks.shuffled().take(tasksCount).map { it.id }

            if (p.uid == guestUid) {
                val guestIsImp = p.uid in impostorUids
                _secretRole.value = SecretRole(
                    uid = guestUid,
                    roomId = "LOCAL",
                    role = if (guestIsImp) PlayerRole.IMPOSTOR.name else PlayerRole.CREWMATE.name,
                    impostorUids = if (guestIsImp) impostorUids else emptyList(),
                    assignedTaskIds = assigned,
                    completedTaskIds = emptyList(),
                    updatedAt = Timestamp.now()
                )
            } else {
                botTasksRemaining[p.uid] = assigned.toMutableList()
                botBrains[p.uid] = BotBrain(
                    uid = p.uid,
                    route = buildBotRoute(mapDef),
                    killReadyAtMs = nowMs + currentRoom.killCooldownSeconds * 1000L + Random.nextLong(2000L, 6000L)
                )
            }

            p.copy(
                posX = sx,
                posY = sy,
                facingRight = true,
                moving = false,
                alive = true,
                inVent = false,
                tasksCompletedCount = 0L,
                tasksTotalCount = tasksCount.toLong(),
                emergencyMeetingsUsed = 0L,
                votedFor = "",
                lastKillAtMs = 0L,
                updatedAt = Timestamp.now()
            )
        }

        _bodies.value = emptyList()
        roleRevealStartedAtMs = nowMs
        lastSabotageAtMs = nowMs
        _players.value = updatedPlayers
        _room.value = currentRoom.copy(
            status = RoomStatus.ROLE_REVEAL.name,
            totalTasksRequired = totalTasksRequired.toLong(),
            totalTasksCompleted = 0L,
            activeSabotage = SabotageType.NONE.name,
            sabotageDeadlineMs = 0L,
            sabotageRepairStage = 0L,
            closedDoors = emptyList(),
            meetingCallerId = "",
            meetingReason = "",
            meetingBodyColor = "",
            meetingDeadlineMs = 0L,
            meetingStage = MeetingStage.NONE.name,
            ejectionMessage = "",
            winnerTeam = WinnerTeam.NONE.name,
            winReason = "",
            revealedImpostorNames = emptyList(),
            updatedAt = Timestamp.now()
        )
        startSimulationLoop()
    }

    fun updateGuestPosition(x: Double, y: Double, facingRight: Boolean, moving: Boolean, inVent: Boolean) {
        _players.value = _players.value.map { p ->
            if (p.uid == guestUid) {
                p.copy(posX = x, posY = y, facingRight = facingRight, moving = moving, inVent = inVent)
            } else p
        }
    }

    fun completeGuestTask(taskId: String) {
        val secret = _secretRole.value ?: return
        if (taskId in secret.completedTaskIds) return
        val newDone = (secret.completedTaskIds + taskId).distinct()
        _secretRole.value = secret.copy(completedTaskIds = newDone, updatedAt = Timestamp.now())
        _players.value = _players.value.map { p ->
            if (p.uid == guestUid) p.copy(tasksCompletedCount = newDone.size.toLong()) else p
        }
        if (secret.roleEnum == PlayerRole.CREWMATE) {
            val room = _room.value ?: return
            _room.value = room.copy(totalTasksCompleted = room.totalTasksCompleted + 1L)
            checkAndApplyWinner()
        }
    }

    fun guestEliminateTarget(victim: RoomPlayer) {
        val room = _room.value ?: return
        if (guestUid !in impostorUids || !victim.alive || victim.uid in impostorUids) return
        val nowMs = System.currentTimeMillis()
        _players.value = _players.value.map { p ->
            when (p.uid) {
                victim.uid -> p.copy(alive = false, inVent = false, moving = false)
                guestUid -> p.copy(posX = victim.posX, posY = victim.posY, lastKillAtMs = nowMs)
                else -> p
            }
        }
        _bodies.value = _bodies.value + BodyReport(
            id = "body_${victim.uid}_$nowMs",
            roomId = "LOCAL",
            victimUid = victim.uid,
            victimName = victim.name,
            colorId = victim.colorId,
            posX = victim.posX,
            posY = victim.posY,
            reported = false,
            memberUids = room.memberUids,
            createdAt = Timestamp.now()
        )
        checkAndApplyWinner()
    }

    fun triggerSabotage(type: SabotageType) {
        val room = _room.value ?: return
        if (guestUid !in impostorUids) return
        val deadline = if (type.isCritical) System.currentTimeMillis() + type.durationSec * 1000L else 0L
        lastSabotageAtMs = System.currentTimeMillis()
        _room.value = room.copy(
            activeSabotage = type.name,
            sabotageDeadlineMs = deadline,
            sabotageRepairStage = 0L,
            updatedAt = Timestamp.now()
        )
    }

    fun toggleDoorSabotage(closedDoors: List<String>) {
        val room = _room.value ?: return
        _room.value = room.copy(closedDoors = closedDoors.take(10), updatedAt = Timestamp.now())
    }

    fun repairSabotageNode(stageBit: Int) {
        val room = _room.value ?: return
        val sabotage = room.sabotageEnum
        val newStage = room.sabotageRepairStage.toInt() or stageBit
        val fullyRepaired = when (sabotage) {
            SabotageType.REACTOR, SabotageType.OXYGEN -> (newStage and 3) == 3
            SabotageType.LIGHTS, SabotageType.COMMS, SabotageType.NONE -> true
        }
        _room.value = if (fullyRepaired) {
            room.copy(
                activeSabotage = SabotageType.NONE.name,
                sabotageDeadlineMs = 0L,
                sabotageRepairStage = 0L,
                updatedAt = Timestamp.now()
            )
        } else {
            room.copy(sabotageRepairStage = newStage.toLong(), updatedAt = Timestamp.now())
        }
    }

    fun callMeeting(callerUid: String, reason: String, bodyColor: String, bodyDocId: String?) {
        val room = _room.value ?: return
        if (room.statusEnum != RoomStatus.PLAYING) return
        val deadline = System.currentTimeMillis() + room.discussionSeconds * 1000L
        botBrains.values.forEach {
            it.hasVotedInMeeting = false
            it.meetingChatPosted = false
        }
        if (reason == "EMERGENCY") {
            _players.value = _players.value.map { p ->
                if (p.uid == callerUid) p.copy(emergencyMeetingsUsed = p.emergencyMeetingsUsed + 1L) else p
            }
        }
        if (!bodyDocId.isNullOrBlank()) {
            _bodies.value = _bodies.value.map { b ->
                if (b.id == bodyDocId) b.copy(reported = true) else b
            }
        }
        _room.value = room.copy(
            status = RoomStatus.MEETING.name,
            meetingCallerId = callerUid,
            meetingReason = reason.take(32),
            meetingBodyColor = bodyColor.take(32),
            meetingDeadlineMs = deadline,
            meetingStage = MeetingStage.DISCUSSION.name,
            ejectionMessage = "",
            activeSabotage = SabotageType.NONE.name,
            sabotageDeadlineMs = 0L,
            sabotageRepairStage = 0L,
            closedDoors = emptyList(),
            updatedAt = Timestamp.now()
        )
    }

    fun castVote(voterUid: String, targetUidOrSkip: String) {
        _players.value = _players.value.map { p ->
            if (p.uid == voterUid) p.copy(votedFor = targetUidOrSkip) else p
        }
    }

    fun sendChat(sender: RoomPlayer, text: String, channel: ChatChannel, quickChat: Boolean) {
        val room = _room.value ?: return
        val clean = text.trim().take(250)
        if (clean.isEmpty()) return
        val msg = ChatMessage(
            id = "msg_${System.currentTimeMillis()}_${Random.nextInt(999)}",
            roomId = "LOCAL",
            senderUid = sender.uid,
            senderName = sender.name,
            senderColorId = sender.colorId,
            text = clean,
            channel = channel.name,
            quickChat = quickChat,
            memberUids = room.memberUids,
            createdAt = Timestamp.now()
        )
        _messages.value = _messages.value + msg
    }

    fun returnToLobby() {
        stopSimulation()
        val room = _room.value ?: return
        val mapDef = MapCatalog.getMap(room.mapEnum)
        _bodies.value = emptyList()
        _secretRole.value = null
        _players.value = _players.value.mapIndexed { idx, p ->
            val angle = (2.0 * Math.PI * idx) / _players.value.size.coerceAtLeast(1)
            val sx = (mapDef.spawnX + 55.0 * cos(angle)).coerceIn(40.0, mapDef.width.toDouble() - 40.0)
            val sy = (mapDef.spawnY + 55.0 * sin(angle)).coerceIn(40.0, mapDef.height.toDouble() - 40.0)
            p.copy(
                posX = sx,
                posY = sy,
                alive = true,
                moving = false,
                inVent = false,
                tasksCompletedCount = 0L,
                votedFor = "",
                emergencyMeetingsUsed = 0L
            )
        }
        _room.value = room.copy(
            status = RoomStatus.LOBBY.name,
            winnerTeam = WinnerTeam.NONE.name,
            winReason = "",
            revealedImpostorNames = emptyList(),
            activeSabotage = SabotageType.NONE.name,
            sabotageDeadlineMs = 0L,
            sabotageRepairStage = 0L,
            closedDoors = emptyList(),
            meetingStage = MeetingStage.NONE.name,
            ejectionMessage = "",
            totalTasksCompleted = 0L,
            totalTasksRequired = 0L,
            updatedAt = Timestamp.now()
        )
    }

    private fun startSimulationLoop() {
        simJob?.cancel()
        simJob = scope.launch {
            while (isActive) {
                delay(160L)
                val currentRoom = _room.value ?: break
                val now = System.currentTimeMillis()
                when (currentRoom.statusEnum) {
                    RoomStatus.ROLE_REVEAL -> {
                        if (now - roleRevealStartedAtMs >= 3600L) {
                            _room.value = currentRoom.copy(status = RoomStatus.PLAYING.name, updatedAt = Timestamp.now())
                        }
                    }
                    RoomStatus.PLAYING -> tickPlaying(currentRoom, now)
                    RoomStatus.MEETING -> tickMeeting(currentRoom, now)
                    RoomStatus.VOTING_RESULTS -> {
                        if (now >= currentRoom.meetingDeadlineMs) {
                            finishVotingResults(currentRoom)
                        }
                    }
                    RoomStatus.ENDED, RoomStatus.LOBBY -> Unit
                }
            }
        }
    }

    private fun stopSimulation() {
        simJob?.cancel()
        simJob = null
    }

    private fun tickPlaying(room: GameRoom, nowMs: Long) {
        val mapDef = MapCatalog.getMap(room.mapEnum)
        val dt = 0.16f
        val speed = (145.0 * room.playerSpeed).toFloat()
        var currentPlayers = _players.value.toMutableList()
        var currentBodies = _bodies.value
        var updatedRoom = room

        for (i in currentPlayers.indices) {
            val p = currentPlayers[i]
            if (p.uid == guestUid) continue
            val brain = botBrains[p.uid] ?: continue

            if (!p.alive) {
                // Ghosts wander calmly
                currentPlayers[i] = stepBotAlongRoute(p, brain, mapDef, speed * 0.8f, dt, nowMs, ignoreCollisions = true)
                continue
            }

            val diff = _botDifficulty.value

            // Check if Crewmate bot spots a body nearby
            if (p.uid !in impostorUids && currentBodies.isNotEmpty()) {
                val nearBody = currentBodies.firstOrNull { b ->
                    !b.reported && hypot(p.posX - b.posX, p.posY - b.posY) < 92.0
                }
                if (nearBody != null && Random.nextFloat() < diff.reportChance) {
                    callMeeting(p.uid, "BODY_REPORT", nearBody.colorId, nearBody.id)
                    return
                }
            }

            // Move bot along route
            var moved = stepBotAlongRoute(p, brain, mapDef, speed, dt, nowMs, ignoreCollisions = false)

            // If paused at waypoint, Crewmate bots complete a task; Impostor bots may sabotage or eliminate
            if (!moved.moving && p.uid !in impostorUids) {
                val remaining = botTasksRemaining[p.uid]
                if (!remaining.isNullOrEmpty() && Random.nextFloat() < diff.taskChance) {
                    val doneTask = remaining.removeAt(0)
                    if (doneTask.isNotEmpty()) {
                        moved = moved.copy(tasksCompletedCount = moved.tasksCompletedCount + 1L)
                        updatedRoom = updatedRoom.copy(totalTasksCompleted = updatedRoom.totalTasksCompleted + 1L)
                    }
                }
            }

            // Bot sabotage repair assistance (after a 7s reaction window)
            if (updatedRoom.sabotageEnum != SabotageType.NONE &&
                nowMs - lastSabotageAtMs > 7000L &&
                Random.nextFloat() < diff.repairChance
            ) {
                val repairNode = mapDef.sabotageNodes.firstOrNull { it.sabotageType == updatedRoom.sabotageEnum }
                if (repairNode != null) {
                    repairSabotageNode(repairNode.stageBit)
                    updatedRoom = _room.value ?: updatedRoom
                }
            }

            // Bot Impostor kill & sabotage logic
            if (p.uid in impostorUids && nowMs >= brain.killReadyAtMs) {
                val victimIdx = currentPlayers.indexOfFirst { cand ->
                    cand.alive && cand.uid != p.uid && cand.uid !in impostorUids &&
                        hypot(cand.posX - moved.posX, cand.posY - moved.posY) < 78.0
                }
                if (victimIdx >= 0) {
                    val victim = currentPlayers[victimIdx]
                    currentPlayers[victimIdx] = victim.copy(alive = false, inVent = false, moving = false)
                    moved = moved.copy(posX = victim.posX, posY = victim.posY, lastKillAtMs = nowMs)
                    brain.killReadyAtMs = nowMs + updatedRoom.killCooldownSeconds * 1000L + diff.killDelayPaddingMs
                    currentBodies = currentBodies + BodyReport(
                        id = "body_${victim.uid}_$nowMs",
                        roomId = "LOCAL",
                        victimUid = victim.uid,
                        victimName = victim.name,
                        colorId = victim.colorId,
                        posX = victim.posX,
                        posY = victim.posY,
                        reported = false,
                        memberUids = updatedRoom.memberUids,
                        createdAt = Timestamp.now()
                    )
                } else if (updatedRoom.sabotageEnum == SabotageType.NONE &&
                    nowMs - lastSabotageAtMs > 24000L &&
                    Random.nextFloat() < 0.012f
                ) {
                    val sab = listOf(SabotageType.LIGHTS, SabotageType.REACTOR, SabotageType.OXYGEN, SabotageType.COMMS).random()
                    lastSabotageAtMs = nowMs
                    updatedRoom = updatedRoom.copy(
                        activeSabotage = sab.name,
                        sabotageDeadlineMs = if (sab.isCritical) nowMs + sab.durationSec * 1000L else 0L,
                        sabotageRepairStage = 0L
                    )
                }
            }

            currentPlayers[i] = moved
        }

        _players.value = currentPlayers
        _bodies.value = currentBodies
        _room.value = updatedRoom
        checkAndApplyWinner()
    }

    private fun stepBotAlongRoute(
        p: RoomPlayer,
        brain: BotBrain,
        mapDef: GameMapDefinition,
        speed: Float,
        dt: Float,
        nowMs: Long,
        ignoreCollisions: Boolean
    ): RoomPlayer {
        if (nowMs < brain.pauseUntilMs) {
            return p.copy(moving = false)
        }
        if (brain.route.isEmpty()) {
            brain.route = buildBotRoute(mapDef)
            brain.waypointIndex = 0
        }
        val target = brain.route[brain.waypointIndex % brain.route.size]
        val dx = target.first - p.posX.toFloat()
        val dy = target.second - p.posY.toFloat()
        val dist = hypot(dx, dy)
        if (dist < 18f) {
            brain.waypointIndex = (brain.waypointIndex + 1) % brain.route.size
            brain.pauseUntilMs = nowMs + Random.nextLong(900L, 2600L)
            return p.copy(moving = false)
        }
        val nx = dx / dist
        val ny = dy / dist
        val candX = (p.posX.toFloat() + nx * speed * dt).coerceIn(24f, mapDef.width - 24f)
        val candY = (p.posY.toFloat() + ny * speed * dt).coerceIn(24f, mapDef.height - 24f)
        val facingRight = if (kotlin.math.abs(nx) > 0.08f) nx > 0f else p.facingRight

        if (ignoreCollisions || mapDef.isWalkable(candX, candY, _room.value?.closedDoors.orEmpty())) {
            return p.copy(posX = candX.toDouble(), posY = candY.toDouble(), facingRight = facingRight, moving = true)
        }
        // Fallback: gently hop to next waypoint if blocked by a closed door
        brain.waypointIndex = (brain.waypointIndex + 1) % brain.route.size
        brain.pauseUntilMs = nowMs + 600L
        return p.copy(moving = false)
    }

    private fun tickMeeting(room: GameRoom, nowMs: Long) {
        val currentPlayers = _players.value
        val alivePlayers = currentPlayers.filter { it.alive }
        when (room.meetingStageEnum) {
            MeetingStage.DISCUSSION -> {
                // Have 1-2 bots drop short discussion clues
                val mapDef = MapCatalog.getMap(room.mapEnum)
                alivePlayers.filter { it.uid != guestUid }.forEach { bot ->
                    val brain = botBrains[bot.uid] ?: return@forEach
                    if (!brain.meetingChatPosted && Random.nextFloat() < 0.055f) {
                        brain.meetingChatPosted = true
                        val nearestRoom = mapDef.rooms.minByOrNull { r ->
                            hypot(bot.posX - (r.x + r.width / 2f), bot.posY - (r.y + r.height / 2f))
                        }?.name ?: "the corridor"
                        val lines = listOf(
                            "I was finishing tasks in $nearestRoom.",
                            "Anyone see who was near $nearestRoom?",
                            "Check the vents—someone looked suspicious.",
                            "Where was everyone when the alarm rang?"
                        )
                        sendChat(bot, lines.random(), ChatChannel.MEETING, quickChat = true)
                    }
                }
                if (nowMs >= room.meetingDeadlineMs) {
                    _room.value = room.copy(
                        meetingStage = MeetingStage.VOTING.name,
                        meetingDeadlineMs = nowMs + room.votingSeconds * 1000L,
                        updatedAt = Timestamp.now()
                    )
                }
            }
            MeetingStage.VOTING -> {
                val updated = currentPlayers.map { p ->
                    val brain = botBrains[p.uid]
                    if (p.alive && p.uid != guestUid && brain != null && p.votedFor.isBlank() && Random.nextFloat() < 0.14f) {
                        brain.hasVotedInMeeting = true
                        val suspects = alivePlayers.filter { it.uid != p.uid }
                        val choice = if (suspects.isNotEmpty() && Random.nextFloat() < 0.45f) {
                            suspects.random().uid
                        } else "SKIP"
                        p.copy(votedFor = choice)
                    } else p
                }
                _players.value = updated
                val stillAlive = updated.filter { it.alive }
                val allVoted = stillAlive.isNotEmpty() && stillAlive.all { it.votedFor.isNotBlank() }
                if (allVoted || nowMs >= room.meetingDeadlineMs) {
                    resolveLocalVoting(room, updated)
                }
            }
            else -> Unit
        }
    }

    private fun resolveLocalVoting(room: GameRoom, players: List<RoomPlayer>) {
        val alivePlayers = players.filter { it.alive }
        val tally = mutableMapOf<String, Int>()
        alivePlayers.forEach { p ->
            val choice = p.votedFor.ifBlank { "SKIP" }
            tally[choice] = (tally[choice] ?: 0) + 1
        }
        val maxVotes = tally.values.maxOrNull() ?: 0
        val topChoices = tally.filterValues { it == maxVotes }.keys.toList()
        val ejected = if (topChoices.size == 1 && topChoices.first() != "SKIP") {
            alivePlayers.firstOrNull { it.uid == topChoices.first() }
        } else null

        val ejectionMsg = when {
            ejected == null && topChoices.size > 1 -> "No one was ejected. (Tie)"
            ejected == null -> "No one was ejected. (Skipped)"
            room.confirmEjects -> {
                val wasImp = ejected.uid in impostorUids
                val remImps = impostorUids.count { imp ->
                    players.any { it.uid == imp && it.alive && it.uid != ejected.uid }
                }
                if (wasImp) "${ejected.name} was an Impostor. ($remImps remaining)"
                else "${ejected.name} was not an Impostor. ($remImps remaining)"
            }
            else -> "${ejected.name} was ejected."
        }

        _players.value = players.map { p ->
            val nextAlive = if (ejected != null && p.uid == ejected.uid) false else p.alive
            p.copy(alive = nextAlive, moving = false, inVent = false)
        }
        _bodies.value = emptyList()
        _room.value = room.copy(
            status = RoomStatus.VOTING_RESULTS.name,
            meetingStage = MeetingStage.RESULTS.name,
            ejectionMessage = ejectionMsg,
            meetingDeadlineMs = System.currentTimeMillis() + 4200L,
            updatedAt = Timestamp.now()
        )
    }

    private fun finishVotingResults(room: GameRoom) {
        val players = _players.value
        val outcome = computeWinner(room, players)
        if (outcome != null) {
            val (team, reason) = outcome
            val impNames = players.filter { it.uid in impostorUids }.map { it.name }
            _room.value = room.copy(
                status = RoomStatus.ENDED.name,
                winnerTeam = team.name,
                winReason = reason,
                revealedImpostorNames = impNames,
                meetingStage = MeetingStage.NONE.name,
                updatedAt = Timestamp.now()
            )
            stopSimulation()
            return
        }

        val mapDef = MapCatalog.getMap(room.mapEnum)
        _players.value = players.mapIndexed { idx, p ->
            val angle = (2.0 * Math.PI * idx) / players.size.coerceAtLeast(1)
            val sx = (mapDef.spawnX + 45.0 * cos(angle)).coerceIn(40.0, mapDef.width.toDouble() - 40.0)
            val sy = (mapDef.spawnY + 45.0 * sin(angle)).coerceIn(40.0, mapDef.height.toDouble() - 40.0)
            p.copy(posX = sx, posY = sy, moving = false, inVent = false, votedFor = "")
        }
        _room.value = room.copy(
            status = RoomStatus.PLAYING.name,
            meetingStage = MeetingStage.NONE.name,
            ejectionMessage = "",
            meetingCallerId = "",
            meetingReason = "",
            meetingBodyColor = "",
            updatedAt = Timestamp.now()
        )
    }

    private fun checkAndApplyWinner() {
        val room = _room.value ?: return
        if (room.statusEnum != RoomStatus.PLAYING) return
        val players = _players.value
        val outcome = computeWinner(room, players) ?: return
        val (team, reason) = outcome
        val impNames = players.filter { it.uid in impostorUids }.map { it.name }
        _room.value = room.copy(
            status = RoomStatus.ENDED.name,
            winnerTeam = team.name,
            winReason = reason,
            revealedImpostorNames = impNames,
            activeSabotage = SabotageType.NONE.name,
            sabotageDeadlineMs = 0L,
            sabotageRepairStage = 0L,
            closedDoors = emptyList(),
            updatedAt = Timestamp.now()
        )
        stopSimulation()
    }

    private fun computeWinner(room: GameRoom, players: List<RoomPlayer>): Pair<WinnerTeam, String>? {
        val alivePlayers = players.filter { it.alive }
        val aliveImpostors = alivePlayers.count { it.uid in impostorUids }
        val aliveCrewmates = alivePlayers.count { it.uid !in impostorUids }

        if (aliveImpostors == 0 && impostorUids.isNotEmpty()) {
            return WinnerTeam.CREWMATES to "All Impostors were eliminated!"
        }
        if (room.totalTasksRequired > 0 && room.totalTasksCompleted >= room.totalTasksRequired) {
            return WinnerTeam.CREWMATES to "All Crewmate tasks completed!"
        }
        if (aliveImpostors >= aliveCrewmates && alivePlayers.isNotEmpty()) {
            return WinnerTeam.IMPOSTORS to "Impostors outnumbered the Crew!"
        }
        if (room.sabotageEnum.isCritical &&
            room.sabotageDeadlineMs > 0L &&
            System.currentTimeMillis() >= room.sabotageDeadlineMs
        ) {
            return WinnerTeam.IMPOSTORS to "${room.sabotageEnum.label} was not repaired in time!"
        }
        return null
    }

    private fun buildLobbyRoster(
        guestProfile: UserProfile,
        mapDef: GameMapDefinition,
        totalSlots: Int
    ): List<RoomPlayer> {
        val memberUids = listOf(guestUid) + botRoster.take(totalSlots - 1).map { it.first }
        val guestPlayer = RoomPlayer(
            uid = guestUid,
            roomId = "LOCAL",
            name = guestProfile.username.take(24).ifBlank { "Guest" },
            colorId = guestProfile.colorId,
            hatId = guestProfile.hatId,
            skinId = guestProfile.skinId,
            petId = guestProfile.petId,
            accessoryId = guestProfile.accessoryId,
            nameplateId = guestProfile.nameplateId,
            posX = mapDef.spawnX.toDouble(),
            posY = mapDef.spawnY.toDouble(),
            memberUids = memberUids
        )
        val usedColors = mutableSetOf(guestProfile.colorId)
        val hats = CosmeticsCatalog.hats.map { it.id }
        val bots = botRoster.take(totalSlots - 1).mapIndexed { idx, (uid, name, preferredColor) ->
            val color = if (preferredColor !in usedColors) preferredColor
            else CosmeticsCatalog.colors.firstOrNull { it.id !in usedColors }?.id ?: preferredColor
            usedColors.add(color)
            val angle = (2.0 * Math.PI * (idx + 1)) / totalSlots
            RoomPlayer(
                uid = uid,
                roomId = "LOCAL",
                name = name,
                colorId = color,
                hatId = hats[(idx + 1) % hats.size],
                skinId = "standard",
                petId = "none",
                accessoryId = "none",
                nameplateId = "default",
                posX = mapDef.spawnX + 42.0 * cos(angle),
                posY = mapDef.spawnY + 42.0 * sin(angle),
                memberUids = memberUids
            )
        }
        return listOf(guestPlayer) + bots
    }

    private fun buildBotRoute(mapDef: GameMapDefinition): List<Pair<Float, Float>> {
        val roomCenters = mapDef.rooms.shuffled().take(5).map { r ->
            (r.x + r.width / 2f) to (r.y + r.height / 2f)
        }
        val spawn = mapDef.spawnX to mapDef.spawnY
        return buildList {
            roomCenters.forEach { center ->
                add(spawn)
                add(center)
            }
        }
    }
}
