package com.example.data

import com.example.model.BodyReport
import com.example.model.ChatChannel
import com.example.model.ChatMessage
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
import com.google.firebase.Firebase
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class LobbySettingsUpdate(
    val publicRoom: Boolean,
    val mapId: GameMapId,
    val impostorCount: Int,
    val maxPlayers: Int,
    val playerSpeed: Double,
    val crewmateVision: Double,
    val impostorVision: Double,
    val killCooldownSeconds: Int,
    val emergencyMeetingsLimit: Int,
    val discussionSeconds: Int,
    val votingSeconds: Int,
    val tasksPerPlayer: Int,
    val anonymousVoting: Boolean,
    val confirmEjects: Boolean,
    val visualTasks: Boolean
)

class MultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    private fun <T> wrapStreamError(
        flow: Flow<T>,
        operationType: OperationType,
        path: String
    ): Flow<T> = flow.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser != null) {
            handleFirestoreError(toLog, operationType, path)
        }
        throw error
    }

    fun observePublicRooms(): Flow<List<GameRoom>> = flow {
        requireUserId()
        val path = "rooms"
        emitAll(
            wrapStreamError(
                db.collection(path)
                    .whereEqualTo("publicRoom", true)
                    .whereEqualTo("status", RoomStatus.LOBBY.name)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                OperationType.LIST,
                path
            )
        )
    }

    fun observeRoom(roomCode: String): Flow<GameRoom?> = flow {
        requireUserId()
        val docRef = db.collection("rooms").document(roomCode)
        emitAll(
            wrapStreamError(
                docRef.snapshots().map { snap ->
                    if (snap.exists()) {
                        snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                },
                OperationType.GET,
                docRef.path
            )
        )
    }

    fun observePlayers(roomCode: String, uid: String): Flow<List<RoomPlayer>> = flow {
        requireUserId()
        val path = "rooms/$roomCode/players"
        emitAll(
            wrapStreamError(
                db.collection("rooms").document(roomCode).collection("players")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(RoomPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.name.lowercase() }
                    },
                OperationType.LIST,
                path
            )
        )
    }

    fun observeSecretRole(roomCode: String, uid: String): Flow<SecretRole?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-user secret read." }
        val docRef = db.collection("rooms").document(roomCode).collection("secrets").document(uid)
        emitAll(
            wrapStreamError(
                docRef.snapshots().map { snap ->
                    if (snap.exists()) {
                        snap.toObject(SecretRole::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                },
                OperationType.GET,
                docRef.path
            )
        )
    }

    fun observeBodies(roomCode: String, uid: String): Flow<List<BodyReport>> = flow {
        requireUserId()
        val path = "rooms/$roomCode/bodies"
        emitAll(
            wrapStreamError(
                db.collection("rooms").document(roomCode).collection("bodies")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(BodyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                OperationType.LIST,
                path
            )
        )
    }

    fun observeMessages(roomCode: String, uid: String): Flow<List<ChatMessage>> = flow {
        requireUserId()
        val path = "rooms/$roomCode/messages"
        emitAll(
            wrapStreamError(
                db.collection("rooms").document(roomCode).collection("messages")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                    },
                OperationType.LIST,
                path
            )
        )
    }

    suspend fun createRoom(profile: UserProfile, publicRoom: Boolean): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val code = generateRoomCode()
        val roomRef = db.collection("rooms").document(code)
        return try {
            val mapDef = MapCatalog.getMap(GameMapId.SKELD)
            val roomPayload = mapOf(
                "roomCode" to code,
                "hostId" to uid,
                "hostName" to profile.username.take(24).ifBlank { "Host" },
                "publicRoom" to publicRoom,
                "status" to RoomStatus.LOBBY.name,
                "memberUids" to listOf(uid),
                "mapId" to GameMapId.SKELD.name,
                "impostorCount" to 1L,
                "maxPlayers" to 10L,
                "playerSpeed" to 1.0,
                "crewmateVision" to 1.0,
                "impostorVision" to 1.5,
                "killCooldownSeconds" to 20L,
                "emergencyMeetingsLimit" to 2L,
                "discussionSeconds" to 20L,
                "votingSeconds" to 45L,
                "tasksPerPlayer" to 4L,
                "anonymousVoting" to false,
                "confirmEjects" to true,
                "visualTasks" to true,
                "totalTasksRequired" to 0L,
                "totalTasksCompleted" to 0L,
                "activeSabotage" to SabotageType.NONE.name,
                "sabotageDeadlineMs" to 0L,
                "sabotageRepairStage" to 0L,
                "closedDoors" to emptyList<String>(),
                "meetingCallerId" to "",
                "meetingReason" to "",
                "meetingBodyColor" to "",
                "meetingDeadlineMs" to 0L,
                "meetingStage" to MeetingStage.NONE.name,
                "ejectionMessage" to "",
                "winnerTeam" to WinnerTeam.NONE.name,
                "winReason" to "",
                "revealedImpostorNames" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(roomPayload).await()

            val playerPayload = buildPlayerPayload(profile, uid, code, mapDef.spawnX.toDouble(), mapDef.spawnY.toDouble(), listOf(uid))
            roomRef.collection("players").document(uid).set(playerPayload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCode: String, profile: UserProfile): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val code = rawCode.trim().uppercase()
        if (code.length < 4 || code.length > 12 || !code.matches(Regex("^[A-Z0-9]+$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid room code."))
        }
        val roomRef = db.collection("rooms").document(code)
        return try {
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Room $code not found."))
            }
            val room = snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read room data."))

            val playerRef = roomRef.collection("players").document(uid)
            if (uid in room.memberUids) {
                // Reconnect seamlessly even if match is already in progress
                val existingPlayer = playerRef.get().await()
                if (existingPlayer.exists()) {
                    playerRef.update(
                        mapOf(
                            "connected" to true,
                            "memberUids" to room.memberUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val mapDef = MapCatalog.getMap(room.mapEnum)
                    playerRef.set(
                        buildPlayerPayload(profile, uid, code, mapDef.spawnX.toDouble(), mapDef.spawnY.toDouble(), room.memberUids)
                    ).await()
                }
                return Result.success(code)
            }

            if (room.statusEnum != RoomStatus.LOBBY) {
                return Result.failure(IllegalStateException("Match already in progress."))
            }
            if (room.memberUids.size >= room.maxPlayers) {
                return Result.failure(IllegalStateException("Room is full (${room.maxPlayers}/${room.maxPlayers})."))
            }

            val updatedMembers = (room.memberUids + uid).distinct()
            roomRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val mapDef = MapCatalog.getMap(room.mapEnum)
            val playerPayload = buildPlayerPayload(profile, uid, code, mapDef.spawnX.toDouble(), mapDef.spawnY.toDouble(), updatedMembers)
            playerRef.set(playerPayload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun findAndJoinPublicMatch(profile: UserProfile): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val querySnap = db.collection("rooms")
                .whereEqualTo("publicRoom", true)
                .whereEqualTo("status", RoomStatus.LOBBY.name)
                .get()
                .await()
            val rooms = querySnap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.memberUids.size < it.maxPlayers && uid !in it.memberUids }
                .sortedByDescending { it.memberUids.size }

            val target = rooms.firstOrNull()
            if (target != null) {
                joinRoom(target.roomCode, profile)
            } else {
                createRoom(profile, publicRoom = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "rooms")
            Result.failure(e)
        }
    }

    suspend fun syncMemberUidsOnRoomChildren(roomCode: String, memberUids: List<String>): Result<Unit> {
        val roomRef = db.collection("rooms").document(roomCode)
        return try {
            val batch = db.batch()
            memberUids.forEach { memberId ->
                batch.update(
                    roomRef.collection("players").document(memberId),
                    mapOf("memberUids" to memberUids)
                )
            }
            val bodies = roomRef.collection("bodies").whereArrayContains("memberUids", requireUserId()).get().await()
            bodies.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("memberUids" to memberUids))
            }
            val messages = roomRef.collection("messages").whereArrayContains("memberUids", requireUserId()).get().await()
            messages.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("memberUids" to memberUids))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode")
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomCode: String, players: List<RoomPlayer>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val roomRef = db.collection("rooms").document(roomCode)
        return try {
            val snap = roomRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val room = snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)

            val remaining = room.memberUids.filter { it != uid }
            if (remaining.isEmpty()) {
                // Delete player doc and room when last player leaves
                try { roomRef.collection("players").document(uid).delete().await() } catch (_: Exception) {}
                try { roomRef.collection("secrets").document(uid).delete().await() } catch (_: Exception) {}
                if (room.hostId == uid) {
                    roomRef.delete().await()
                }
                return Result.success(Unit)
            }

            val nextHostId = if (room.hostId == uid) remaining.first() else room.hostId
            val nextHostName = players.firstOrNull { it.uid == nextHostId }?.name ?: room.hostName
            val updates = mutableMapOf<String, Any>(
                "memberUids" to remaining,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (room.hostId == uid) {
                updates["hostId"] = nextHostId
                updates["hostName"] = nextHostName
            }
            roomRef.update(updates).await()
            try { roomRef.collection("players").document(uid).delete().await() } catch (_: Exception) {}
            try { roomRef.collection("secrets").document(uid).delete().await() } catch (_: Exception) {}
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateLobbySettings(roomCode: String, settings: LobbySettingsUpdate): Result<Unit> {
        requireUserId()
        val roomRef = db.collection("rooms").document(roomCode)
        return try {
            roomRef.update(
                mapOf(
                    "publicRoom" to settings.publicRoom,
                    "mapId" to settings.mapId.name,
                    "impostorCount" to settings.impostorCount.coerceIn(1, 3).toLong(),
                    "maxPlayers" to settings.maxPlayers.coerceIn(4, 15).toLong(),
                    "playerSpeed" to settings.playerSpeed.coerceIn(0.5, 2.5),
                    "crewmateVision" to settings.crewmateVision.coerceIn(0.25, 3.0),
                    "impostorVision" to settings.impostorVision.coerceIn(0.5, 3.0),
                    "killCooldownSeconds" to settings.killCooldownSeconds.coerceIn(10, 60).toLong(),
                    "emergencyMeetingsLimit" to settings.emergencyMeetingsLimit.coerceIn(0, 9).toLong(),
                    "discussionSeconds" to settings.discussionSeconds.coerceIn(10, 180).toLong(),
                    "votingSeconds" to settings.votingSeconds.coerceIn(15, 180).toLong(),
                    "tasksPerPlayer" to settings.tasksPerPlayer.coerceIn(1, 10).toLong(),
                    "anonymousVoting" to settings.anonymousVoting,
                    "confirmEjects" to settings.confirmEjects,
                    "visualTasks" to settings.visualTasks,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMyLobbyCosmetics(roomCode: String, profile: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val ref = db.collection("rooms").document(roomCode).collection("players").document(uid)
        return try {
            ref.update(
                mapOf(
                    "name" to profile.username,
                    "colorId" to profile.colorId,
                    "hatId" to profile.hatId,
                    "skinId" to profile.skinId,
                    "petId" to profile.petId,
                    "accessoryId" to profile.accessoryId,
                    "nameplateId" to profile.nameplateId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun startMatch(room: GameRoom, players: List<RoomPlayer>): Result<Unit> {
        val hostUid = requireUserId()
        if (room.hostId != hostUid) return Result.failure(IllegalStateException("Only the host can start the match."))
        if (players.size < 4) return Result.failure(IllegalArgumentException("At least 4 players are required to start."))

        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            val shuffled = players.shuffled()
            val maxAllowedImpostors = when {
                players.size >= 9 -> 3
                players.size >= 6 -> 2
                else -> 1
            }
            val actualImpostors = room.impostorCount.toInt().coerceIn(1, maxAllowedImpostors)
            val impostorUids = shuffled.take(actualImpostors).map { it.uid }
            val crewmateCount = players.size - actualImpostors

            val mapDef = MapCatalog.getMap(room.mapEnum)
            val tasksCount = room.tasksPerPlayer.toInt().coerceIn(1, mapDef.tasks.size)
            val totalTasksRequired = crewmateCount * tasksCount

            val batch = db.batch()

            // Clear old bodies if any
            val oldBodies = roomRef.collection("bodies").whereArrayContains("memberUids", hostUid).get().await()
            oldBodies.documents.forEach { batch.delete(it.reference) }

            players.forEachIndexed { index, player ->
                val isImpostor = player.uid in impostorUids
                val angle = (2.0 * Math.PI * index) / players.size
                val sx = (mapDef.spawnX + 55.0 * cos(angle)).coerceIn(40.0, mapDef.width.toDouble() - 40.0)
                val sy = (mapDef.spawnY + 55.0 * sin(angle)).coerceIn(40.0, mapDef.height.toDouble() - 40.0)

                val assignedTasks = mapDef.tasks.shuffled().take(tasksCount).map { it.id }

                val secretRef = roomRef.collection("secrets").document(player.uid)
                batch.set(
                    secretRef,
                    mapOf(
                        "uid" to player.uid,
                        "roomId" to room.roomCode,
                        "role" to if (isImpostor) PlayerRole.IMPOSTOR.name else PlayerRole.CREWMATE.name,
                        "impostorUids" to if (isImpostor) impostorUids else emptyList<String>(),
                        "assignedTaskIds" to assignedTasks,
                        "completedTaskIds" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val playerRef = roomRef.collection("players").document(player.uid)
                batch.update(
                    playerRef,
                    mapOf(
                        "posX" to sx,
                        "posY" to sy,
                        "facingRight" to true,
                        "moving" to false,
                        "alive" to true,
                        "inVent" to false,
                        "tasksCompletedCount" to 0L,
                        "tasksTotalCount" to tasksCount.toLong(),
                        "emergencyMeetingsUsed" to 0L,
                        "votedFor" to "",
                        "lastKillAtMs" to 0L,
                        "memberUids" to room.memberUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Host-only arbiter record for win condition checks & confirm ejects
            batch.set(
                roomRef.collection("arbiter").document("match"),
                mapOf(
                    "roomId" to room.roomCode,
                    "impostorUids" to impostorUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.update(
                roomRef,
                mapOf(
                    "status" to RoomStatus.ROLE_REVEAL.name,
                    "totalTasksRequired" to totalTasksRequired.toLong(),
                    "totalTasksCompleted" to 0L,
                    "activeSabotage" to SabotageType.NONE.name,
                    "sabotageDeadlineMs" to 0L,
                    "sabotageRepairStage" to 0L,
                    "closedDoors" to emptyList<String>(),
                    "meetingCallerId" to "",
                    "meetingReason" to "",
                    "meetingBodyColor" to "",
                    "meetingDeadlineMs" to 0L,
                    "meetingStage" to MeetingStage.NONE.name,
                    "ejectionMessage" to "",
                    "winnerTeam" to WinnerTeam.NONE.name,
                    "winReason" to "",
                    "revealedImpostorNames" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun setRoomStatus(roomCode: String, status: RoomStatus): Result<Unit> {
        requireUserId()
        val roomRef = db.collection("rooms").document(roomCode)
        return try {
            roomRef.update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMyPosition(
        roomCode: String,
        posX: Double,
        posY: Double,
        facingRight: Boolean,
        moving: Boolean,
        inVent: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val ref = db.collection("rooms").document(roomCode).collection("players").document(uid)
        return try {
            ref.update(
                mapOf(
                    "posX" to posX.coerceIn(0.0, 3000.0),
                    "posY" to posY.coerceIn(0.0, 3000.0),
                    "facingRight" to facingRight,
                    "moving" to moving,
                    "inVent" to inVent,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun eliminatePlayer(
        room: GameRoom,
        killerUid: String,
        victim: RoomPlayer
    ): Result<Unit> {
        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            val nowMs = System.currentTimeMillis()
            val batch = db.batch()
            val victimRef = roomRef.collection("players").document(victim.uid)
            batch.update(
                victimRef,
                mapOf(
                    "alive" to false,
                    "inVent" to false,
                    "moving" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val killerRef = roomRef.collection("players").document(killerUid)
            batch.update(
                killerRef,
                mapOf(
                    "posX" to victim.posX,
                    "posY" to victim.posY,
                    "lastKillAtMs" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val bodyRef = roomRef.collection("bodies").document("body_${victim.uid}_$nowMs")
            batch.set(
                bodyRef,
                mapOf(
                    "roomId" to room.roomCode,
                    "victimUid" to victim.uid,
                    "victimName" to victim.name,
                    "colorId" to victim.colorId,
                    "posX" to victim.posX,
                    "posY" to victim.posY,
                    "reported" to false,
                    "memberUids" to room.memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rooms/${room.roomCode}/bodies")
            Result.failure(e)
        }
    }

    suspend fun completeTask(
        roomCode: String,
        isCrewmate: Boolean,
        taskId: String,
        completedTaskIds: List<String>
    ): Result<Unit> {
        val uid = requireUserId()
        if (taskId in completedTaskIds) return Result.success(Unit)
        val newCompleted = (completedTaskIds + taskId).distinct()
        val roomRef = db.collection("rooms").document(roomCode)
        return try {
            val batch = db.batch()
            batch.update(
                roomRef.collection("secrets").document(uid),
                mapOf(
                    "completedTaskIds" to newCompleted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                roomRef.collection("players").document(uid),
                mapOf(
                    "tasksCompletedCount" to newCompleted.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (isCrewmate) {
                batch.update(
                    roomRef,
                    mapOf(
                        "totalTasksCompleted" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun triggerSabotage(roomCode: String, sabotageType: SabotageType): Result<Unit> {
        requireUserId()
        val roomRef = db.collection("rooms").document(roomCode)
        return try {
            val deadline = if (sabotageType.isCritical) {
                System.currentTimeMillis() + sabotageType.durationSec * 1000L
            } else 0L
            roomRef.update(
                mapOf(
                    "activeSabotage" to sabotageType.name,
                    "sabotageDeadlineMs" to deadline,
                    "sabotageRepairStage" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleDoorSabotage(roomCode: String, roomIdsToClose: List<String>): Result<Unit> {
        requireUserId()
        val roomRef = db.collection("rooms").document(roomCode)
        return try {
            roomRef.update(
                mapOf(
                    "closedDoors" to roomIdsToClose.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun repairSabotageNode(room: GameRoom, stageBit: Int): Result<Unit> {
        requireUserId()
        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            val sabotage = room.sabotageEnum
            val newStage = room.sabotageRepairStage.toInt() or stageBit
            val fullyRepaired = when (sabotage) {
                SabotageType.REACTOR, SabotageType.OXYGEN -> (newStage and 3) == 3
                SabotageType.LIGHTS, SabotageType.COMMS -> true
                SabotageType.NONE -> true
            }
            if (fullyRepaired) {
                roomRef.update(
                    mapOf(
                        "activeSabotage" to SabotageType.NONE.name,
                        "sabotageDeadlineMs" to 0L,
                        "sabotageRepairStage" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                roomRef.update(
                    mapOf(
                        "sabotageRepairStage" to newStage.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun callMeeting(
        room: GameRoom,
        callerUid: String,
        reason: String,
        bodyColor: String,
        bodyDocId: String?,
        callerMeetingsUsed: Long
    ): Result<Unit> {
        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            val batch = db.batch()
            val deadline = System.currentTimeMillis() + room.discussionSeconds * 1000L
            batch.update(
                roomRef,
                mapOf(
                    "status" to RoomStatus.MEETING.name,
                    "meetingCallerId" to callerUid,
                    "meetingReason" to reason.take(32),
                    "meetingBodyColor" to bodyColor.take(32),
                    "meetingDeadlineMs" to deadline,
                    "meetingStage" to MeetingStage.DISCUSSION.name,
                    "ejectionMessage" to "",
                    "activeSabotage" to SabotageType.NONE.name,
                    "sabotageDeadlineMs" to 0L,
                    "sabotageRepairStage" to 0L,
                    "closedDoors" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (reason == "EMERGENCY") {
                batch.update(
                    roomRef.collection("players").document(callerUid),
                    mapOf(
                        "emergencyMeetingsUsed" to (callerMeetingsUsed + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (!bodyDocId.isNullOrBlank()) {
                batch.update(
                    roomRef.collection("bodies").document(bodyDocId),
                    mapOf("reported" to true)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun advanceMeetingToVoting(room: GameRoom): Result<Unit> {
        requireUserId()
        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            val deadline = System.currentTimeMillis() + room.votingSeconds * 1000L
            roomRef.update(
                mapOf(
                    "meetingStage" to MeetingStage.VOTING.name,
                    "meetingDeadlineMs" to deadline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun castVote(roomCode: String, targetUid: String): Result<Unit> {
        val uid = requireUserId()
        val ref = db.collection("rooms").document(roomCode).collection("players").document(uid)
        return try {
            ref.update(
                mapOf(
                    "votedFor" to targetUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun resolveVoting(room: GameRoom, players: List<RoomPlayer>): Result<Unit> {
        val hostUid = requireUserId()
        if (room.hostId != hostUid) return Result.success(Unit)
        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            val arbiterSnap = roomRef.collection("arbiter").document("match").get().await()
            @Suppress("UNCHECKED_CAST")
            val impostorUids = (arbiterSnap.get("impostorUids") as? List<String>).orEmpty()

            val alivePlayers = players.filter { it.alive }
            val tally = mutableMapOf<String, Int>()
            alivePlayers.forEach { p ->
                val choice = p.votedFor.ifBlank { "SKIP" }
                tally[choice] = (tally[choice] ?: 0) + 1
            }

            val maxVotes = tally.values.maxOrNull() ?: 0
            val topChoices = tally.filterValues { it == maxVotes }.keys.toList()
            val ejectedPlayer = if (topChoices.size == 1 && topChoices.first() != "SKIP") {
                alivePlayers.firstOrNull { it.uid == topChoices.first() }
            } else null

            val ejectionMsg = when {
                ejectedPlayer == null && topChoices.size > 1 -> "No one was ejected. (Tie)"
                ejectedPlayer == null -> "No one was ejected. (Skipped)"
                room.confirmEjects -> {
                    val wasImp = ejectedPlayer.uid in impostorUids
                    val remImps = impostorUids.count { imp ->
                        players.any { it.uid == imp && it.alive && it.uid != ejectedPlayer.uid }
                    }
                    if (wasImp) {
                        "${ejectedPlayer.name} was an Impostor. ($remImps remaining)"
                    } else {
                        "${ejectedPlayer.name} was not an Impostor. ($remImps remaining)"
                    }
                }
                else -> "${ejectedPlayer.name} was ejected."
            }

            val batch = db.batch()
            if (ejectedPlayer != null) {
                batch.update(
                    roomRef.collection("players").document(ejectedPlayer.uid),
                    mapOf(
                        "alive" to false,
                        "inVent" to false,
                        "moving" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            // Clear all votes
            players.forEach { p ->
                if (p.votedFor.isNotEmpty()) {
                    batch.update(
                        roomRef.collection("players").document(p.uid),
                        mapOf("votedFor" to "", "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
            }
            // Delete all reported bodies after meeting
            val bodies = roomRef.collection("bodies").whereArrayContains("memberUids", hostUid).get().await()
            bodies.documents.forEach { batch.delete(it.reference) }

            batch.update(
                roomRef,
                mapOf(
                    "status" to RoomStatus.VOTING_RESULTS.name,
                    "meetingStage" to MeetingStage.RESULTS.name,
                    "ejectionMessage" to ejectionMsg,
                    "meetingDeadlineMs" to (System.currentTimeMillis() + 4500L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun continueAfterVotingOrEnd(room: GameRoom, players: List<RoomPlayer>): Result<Unit> {
        val hostUid = requireUserId()
        if (room.hostId != hostUid) return Result.success(Unit)
        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            val arbiterSnap = roomRef.collection("arbiter").document("match").get().await()
            @Suppress("UNCHECKED_CAST")
            val impostorUids = (arbiterSnap.get("impostorUids") as? List<String>).orEmpty()
            val outcome = computeWinner(room, players, impostorUids)
            if (outcome != null) {
                val (team, reason) = outcome
                val impNames = players.filter { it.uid in impostorUids }.map { it.name }.take(5)
                roomRef.update(
                    mapOf(
                        "status" to RoomStatus.ENDED.name,
                        "winnerTeam" to team.name,
                        "winReason" to reason,
                        "revealedImpostorNames" to impNames,
                        "meetingStage" to MeetingStage.NONE.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val mapDef = MapCatalog.getMap(room.mapEnum)
                val batch = db.batch()
                players.forEachIndexed { idx, p ->
                    val angle = (2.0 * Math.PI * idx) / players.size.coerceAtLeast(1)
                    val sx = (mapDef.spawnX + 45.0 * cos(angle)).coerceIn(40.0, mapDef.width.toDouble() - 40.0)
                    val sy = (mapDef.spawnY + 45.0 * sin(angle)).coerceIn(40.0, mapDef.height.toDouble() - 40.0)
                    batch.update(
                        roomRef.collection("players").document(p.uid),
                        mapOf(
                            "posX" to sx,
                            "posY" to sy,
                            "moving" to false,
                            "inVent" to false,
                            "votedFor" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.update(
                    roomRef,
                    mapOf(
                        "status" to RoomStatus.PLAYING.name,
                        "meetingStage" to MeetingStage.NONE.name,
                        "ejectionMessage" to "",
                        "meetingCallerId" to "",
                        "meetingReason" to "",
                        "meetingBodyColor" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun evaluateHostWinConditions(room: GameRoom, players: List<RoomPlayer>): Result<Unit> {
        val hostUid = requireUserId()
        if (room.hostId != hostUid || room.statusEnum != RoomStatus.PLAYING) return Result.success(Unit)
        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            val arbiterSnap = roomRef.collection("arbiter").document("match").get().await()
            if (!arbiterSnap.exists()) return Result.success(Unit)
            @Suppress("UNCHECKED_CAST")
            val impostorUids = (arbiterSnap.get("impostorUids") as? List<String>).orEmpty()
            val outcome = computeWinner(room, players, impostorUids) ?: return Result.success(Unit)
            val (team, reason) = outcome
            val impNames = players.filter { it.uid in impostorUids }.map { it.name }.take(5)
            roomRef.update(
                mapOf(
                    "status" to RoomStatus.ENDED.name,
                    "winnerTeam" to team.name,
                    "winReason" to reason,
                    "revealedImpostorNames" to impNames,
                    "activeSabotage" to SabotageType.NONE.name,
                    "sabotageDeadlineMs" to 0L,
                    "sabotageRepairStage" to 0L,
                    "closedDoors" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun returnToLobby(room: GameRoom): Result<Unit> {
        val hostUid = requireUserId()
        if (room.hostId != hostUid) return Result.failure(IllegalStateException("Only the host can reset to lobby."))
        val roomRef = db.collection("rooms").document(room.roomCode)
        return try {
            roomRef.update(
                mapOf(
                    "status" to RoomStatus.LOBBY.name,
                    "winnerTeam" to WinnerTeam.NONE.name,
                    "winReason" to "",
                    "revealedImpostorNames" to emptyList<String>(),
                    "activeSabotage" to SabotageType.NONE.name,
                    "sabotageDeadlineMs" to 0L,
                    "sabotageRepairStage" to 0L,
                    "closedDoors" to emptyList<String>(),
                    "meetingStage" to MeetingStage.NONE.name,
                    "ejectionMessage" to "",
                    "totalTasksCompleted" to 0L,
                    "totalTasksRequired" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendChatMessage(
        room: GameRoom,
        sender: RoomPlayer,
        text: String,
        channel: ChatChannel,
        quickChat: Boolean
    ): Result<Unit> {
        val uid = requireUserId()
        val clean = text.trim().take(250)
        if (clean.isEmpty()) return Result.success(Unit)
        val msgRef = db.collection("rooms").document(room.roomCode).collection("messages").document()
        return try {
            msgRef.set(
                mapOf(
                    "roomId" to room.roomCode,
                    "senderUid" to uid,
                    "senderName" to sender.name,
                    "senderColorId" to sender.colorId,
                    "text" to clean,
                    "channel" to channel.name,
                    "quickChat" to quickChat,
                    "memberUids" to room.memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    private fun computeWinner(
        room: GameRoom,
        players: List<RoomPlayer>,
        impostorUids: List<String>
    ): Pair<WinnerTeam, String>? {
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

    private fun buildPlayerPayload(
        profile: UserProfile,
        uid: String,
        roomCode: String,
        posX: Double,
        posY: Double,
        memberUids: List<String>
    ): Map<String, Any> = mapOf(
        "uid" to uid,
        "roomId" to roomCode,
        "name" to profile.username.take(24).ifBlank { "Crewmate" },
        "colorId" to profile.colorId,
        "hatId" to profile.hatId,
        "skinId" to profile.skinId,
        "petId" to profile.petId,
        "accessoryId" to profile.accessoryId,
        "nameplateId" to profile.nameplateId,
        "posX" to posX,
        "posY" to posY,
        "facingRight" to true,
        "moving" to false,
        "alive" to true,
        "inVent" to false,
        "tasksCompletedCount" to 0L,
        "tasksTotalCount" to 0L,
        "emergencyMeetingsUsed" to 0L,
        "votedFor" to "",
        "connected" to true,
        "lastKillAtMs" to 0L,
        "memberUids" to memberUids,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }
}
