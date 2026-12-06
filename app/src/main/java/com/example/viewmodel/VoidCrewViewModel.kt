package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.AudioSettings
import com.example.data.BotDifficulty
import com.example.data.LobbySettingsUpdate
import com.example.data.LocalGuestGameEngine
import com.example.data.MultiplayerRepository
import com.example.data.OfflineRolePreference
import com.example.data.ProfileRepository
import com.example.data.SettingsDataStore
import com.example.model.BodyReport
import com.example.model.ChatChannel
import com.example.model.ChatMessage
import com.example.model.GameMapId
import com.example.model.GameRoom
import com.example.model.MapCatalog
import com.example.model.MapTaskNode
import com.example.model.MeetingStage
import com.example.model.PlayerRole
import com.example.model.RoomPlayer
import com.example.model.RoomStatus
import com.example.model.SabotageRepairNode
import com.example.model.SabotageType
import com.example.model.SecretRole
import com.example.model.UserProfile
import com.example.model.WinnerTeam
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class VoidCrewViewModel(
    private val profileRepo: ProfileRepository?,
    private val multiplayerRepo: MultiplayerRepository?,
    private val settingsStore: SettingsDataStore,
    val soundEngine: SoundEngine,
    val currentUserId: String,
    private val defaultDisplayName: String,
    val isGuestMode: Boolean = false
) : ViewModel() {

    private val localGuestEngine: LocalGuestGameEngine? = if (isGuestMode) {
        LocalGuestGameEngine(viewModelScope, currentUserId)
    } else null

    val botDifficulty: StateFlow<BotDifficulty> =
        localGuestEngine?.botDifficulty ?: MutableStateFlow(BotDifficulty.BALANCED).asStateFlow()

    val rolePreference: StateFlow<OfflineRolePreference> =
        localGuestEngine?.rolePreference ?: MutableStateFlow(OfflineRolePreference.RANDOM).asStateFlow()

    private val _activeRoomCode = MutableStateFlow<String?>(null)
    val activeRoomCode: StateFlow<String?> = _activeRoomCode.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _activeTaskNode = MutableStateFlow<MapTaskNode?>(null)
    val activeTaskNode: StateFlow<MapTaskNode?> = _activeTaskNode.asStateFlow()

    private val _activeSabotageNode = MutableStateFlow<SabotageRepairNode?>(null)
    val activeSabotageNode: StateFlow<SabotageRepairNode?> = _activeSabotageNode.asStateFlow()

    private val _showSecurityModal = MutableStateFlow(false)
    val showSecurityModal: StateFlow<Boolean> = _showSecurityModal.asStateFlow()

    private val _showSabotageMenu = MutableStateFlow(false)
    val showSabotageMenu: StateFlow<Boolean> = _showSabotageMenu.asStateFlow()

    private val _showMinimapModal = MutableStateFlow(false)
    val showMinimapModal: StateFlow<Boolean> = _showMinimapModal.asStateFlow()

    val audioSettings: StateFlow<AudioSettings> = settingsStore.audioSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AudioSettings())

    val profileState: StateFlow<UiState<UserProfile>> = if (isGuestMode) {
        settingsStore.guestSession
            .map<_, UiState<UserProfile>> { UiState.Success(it.profile) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        requireNotNull(profileRepo).observeProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile>> { profile ->
                if (profile != null) UiState.Success(profile)
                else UiState.Loading
            }
            .catch { error ->
                val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fs == null && error is CancellationException) throw error
                val root = fs ?: error
                Log.w(TAG, "Error observing profile", root)
                emit(UiState.Error(root.message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    val publicRoomsState: StateFlow<UiState<List<GameRoom>>> = if (isGuestMode) {
        MutableStateFlow<UiState<List<GameRoom>>>(UiState.Success(emptyList())).asStateFlow()
    } else {
        requireNotNull(multiplayerRepo).observePublicRooms()
            .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
            .catch { error ->
                val fs = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fs == null && error is CancellationException) throw error
                val root = fs ?: error
                Log.w(TAG, "Error observing public rooms", root)
                emit(UiState.Error(root.message ?: "Failed to load public lobbies"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    val activeRoom: StateFlow<GameRoom?> = if (isGuestMode) {
        requireNotNull(localGuestEngine).room
    } else {
        val repo = requireNotNull(multiplayerRepo)
        _activeRoomCode
            .flatMapLatest { code ->
                if (code.isNullOrBlank()) flowOf(null)
                else repo.observeRoom(code).catch { e ->
                    if (e is CancellationException && generateSequence<Throwable>(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none()) throw e
                    emit(null)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    }

    val roomPlayers: StateFlow<List<RoomPlayer>> = if (isGuestMode) {
        requireNotNull(localGuestEngine).players
    } else {
        val repo = requireNotNull(multiplayerRepo)
        _activeRoomCode
            .flatMapLatest { code ->
                if (code.isNullOrBlank()) flowOf(emptyList())
                else repo.observePlayers(code, currentUserId).catch { e ->
                    if (e is CancellationException && generateSequence<Throwable>(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none()) throw e
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    val secretRole: StateFlow<SecretRole?> = if (isGuestMode) {
        requireNotNull(localGuestEngine).secretRole
    } else {
        val repo = requireNotNull(multiplayerRepo)
        _activeRoomCode
            .flatMapLatest { code ->
                if (code.isNullOrBlank()) flowOf(null)
                else repo.observeSecretRole(code, currentUserId).catch { e ->
                    if (e is CancellationException && generateSequence<Throwable>(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none()) throw e
                    emit(null)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)
    }

    val roomBodies: StateFlow<List<BodyReport>> = if (isGuestMode) {
        requireNotNull(localGuestEngine).bodies
    } else {
        val repo = requireNotNull(multiplayerRepo)
        _activeRoomCode
            .flatMapLatest { code ->
                if (code.isNullOrBlank()) flowOf(emptyList())
                else repo.observeBodies(code, currentUserId).catch { e ->
                    if (e is CancellationException && generateSequence<Throwable>(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none()) throw e
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    val roomMessages: StateFlow<List<ChatMessage>> = if (isGuestMode) {
        requireNotNull(localGuestEngine).messages
    } else {
        val repo = requireNotNull(multiplayerRepo)
        _activeRoomCode
            .flatMapLatest { code ->
                if (code.isNullOrBlank()) flowOf(emptyList())
                else repo.observeMessages(code, currentUserId).catch { e ->
                    if (e is CancellationException && generateSequence<Throwable>(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none()) throw e
                    emit(emptyList())
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    // Match local telemetry counters for XP/stats
    private var matchStartMs = 0L
    private var localMatchKills = 0
    private var localMatchMeetings = 0
    private var lastPositionSyncMs = 0L
    private var recordedEndSignature: String? = null
    private var previousRoomStatus: RoomStatus? = null
    private var previousSabotage: SabotageType = SabotageType.NONE
    private var previousAlive: Boolean = true

    init {
        if (!isGuestMode && profileRepo != null) {
            viewModelScope.launch {
                profileRepo.ensureProfileExists(defaultDisplayName)
                    .onFailure { _bannerMessage.value = it.localizedMessage }
            }
            startHostArbiterLoop()
        }
        viewModelScope.launch {
            audioSettings.collect { settings ->
                soundEngine.musicVolume = settings.musicVolume
                soundEngine.sfxVolume = settings.sfxVolume
            }
        }
        soundEngine.startAmbientMusic()
        startAudioCueObserver()
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.stopAmbientMusic()
    }

    private fun startAudioCueObserver() {
        viewModelScope.launch {
            activeRoom.collect { room ->
                if (room == null) {
                    previousRoomStatus = null
                    previousSabotage = SabotageType.NONE
                    return@collect
                }
                val status = room.statusEnum
                if (status != previousRoomStatus) {
                    when (status) {
                        RoomStatus.ROLE_REVEAL -> {
                            matchStartMs = System.currentTimeMillis()
                            localMatchKills = 0
                            localMatchMeetings = 0
                            recordedEndSignature = null
                        }
                        RoomStatus.MEETING -> soundEngine.playEmergencyMeeting()
                        RoomStatus.ENDED -> {
                            val myRole = secretRole.value?.roleEnum ?: PlayerRole.CREWMATE
                            val iWon = (room.winnerTeamEnum == WinnerTeam.CREWMATES && myRole == PlayerRole.CREWMATE) ||
                                (room.winnerTeamEnum == WinnerTeam.IMPOSTORS && myRole == PlayerRole.IMPOSTOR)
                            if (iWon) soundEngine.playVictory() else soundEngine.playDefeat()
                            recordMyMatchResultIfNeeded(room)
                        }
                        else -> {}
                    }
                    previousRoomStatus = status
                }
                if (room.sabotageEnum != SabotageType.NONE && previousSabotage == SabotageType.NONE) {
                    soundEngine.playSabotageAlarm()
                }
                previousSabotage = room.sabotageEnum
            }
        }
        viewModelScope.launch {
            roomPlayers.collect { players ->
                val me = players.firstOrNull { it.uid == currentUserId }
                if (me != null) {
                    if (previousAlive && !me.alive) {
                        soundEngine.playElimination()
                    }
                    previousAlive = me.alive
                }
            }
        }
    }

    private fun startHostArbiterLoop() {
        val repo = multiplayerRepo ?: return
        viewModelScope.launch {
            while (isActive) {
                delay(750L)
                val room = activeRoom.value ?: continue
                val players = roomPlayers.value
                if (room.hostId != currentUserId) continue

                val needsSync = players.any { it.memberUids != room.memberUids }
                if (needsSync && room.memberUids.isNotEmpty()) {
                    repo.syncMemberUidsOnRoomChildren(room.roomCode, room.memberUids)
                }

                when (room.statusEnum) {
                    RoomStatus.ROLE_REVEAL -> {
                        val updatedMs = room.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                        if (System.currentTimeMillis() - updatedMs >= 4000L) {
                            repo.setRoomStatus(room.roomCode, RoomStatus.PLAYING)
                        }
                    }
                    RoomStatus.PLAYING -> {
                        repo.evaluateHostWinConditions(room, players)
                    }
                    RoomStatus.MEETING -> {
                        val now = System.currentTimeMillis()
                        val alivePlayers = players.filter { it.alive }
                        when (room.meetingStageEnum) {
                            MeetingStage.DISCUSSION -> {
                                if (now >= room.meetingDeadlineMs) {
                                    repo.advanceMeetingToVoting(room)
                                }
                            }
                            MeetingStage.VOTING -> {
                                val allVoted = alivePlayers.isNotEmpty() && alivePlayers.all { it.votedFor.isNotBlank() }
                                if (allVoted || now >= room.meetingDeadlineMs) {
                                    repo.resolveVoting(room, players)
                                }
                            }
                            else -> {}
                        }
                    }
                    RoomStatus.VOTING_RESULTS -> {
                        if (System.currentTimeMillis() >= room.meetingDeadlineMs) {
                            repo.continueAfterVotingOrEnd(room, players)
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun recordMyMatchResultIfNeeded(room: GameRoom) {
        val sig = "${room.roomCode}_${room.updatedAt?.seconds ?: 0L}"
        if (recordedEndSignature == sig) return
        recordedEndSignature = sig

        val role = secretRole.value?.roleEnum ?: PlayerRole.CREWMATE
        val wonCrew = room.winnerTeamEnum == WinnerTeam.CREWMATES && role == PlayerRole.CREWMATE
        val wonImp = room.winnerTeamEnum == WinnerTeam.IMPOSTORS && role == PlayerRole.IMPOSTOR
        val tasksDone = secretRole.value?.completedTaskIds?.size ?: 0
        val playtime = ((System.currentTimeMillis() - matchStartMs) / 1000L).coerceIn(10L, 3600L)
        val xp = 60 + (if (wonCrew || wonImp) 90 else 25) + tasksDone * 20 + localMatchKills * 35

        viewModelScope.launch {
            if (isGuestMode) {
                settingsStore.recordGuestMatchStats(
                    wonAsCrewmate = wonCrew,
                    wonAsImpostor = wonImp,
                    tasksDone = tasksDone,
                    kills = localMatchKills,
                    meetings = localMatchMeetings,
                    votes = 0,
                    playtimeSec = playtime,
                    xpEarned = xp
                )
            } else {
                profileRepo?.recordMatchStats(
                    wonAsCrewmate = wonCrew,
                    wonAsImpostor = wonImp,
                    tasksDone = tasksDone,
                    kills = localMatchKills,
                    meetings = localMatchMeetings,
                    votes = 0,
                    playtimeSec = playtime,
                    xpEarned = xp
                )
            }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun setMusicVolume(v: Float) {
        viewModelScope.launch { settingsStore.setMusicVolume(v) }
    }

    fun setSfxVolume(v: Float) {
        viewModelScope.launch { settingsStore.setSfxVolume(v) }
    }

    fun saveCosmetics(
        username: String,
        colorId: String,
        hatId: String,
        skinId: String,
        petId: String,
        accessoryId: String,
        nameplateId: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            if (isGuestMode) {
                settingsStore.updateGuestCosmetics(username, colorId, hatId, skinId, petId, accessoryId, nameplateId)
                    .onSuccess {
                        val updated = (profileState.value as? UiState.Success)?.data?.copy(
                            username = username.trim().take(24),
                            colorId = colorId,
                            hatId = hatId,
                            skinId = skinId,
                            petId = petId,
                            accessoryId = accessoryId,
                            nameplateId = nameplateId
                        )
                        if (updated != null) {
                            localGuestEngine?.updateGuestCosmetics(updated)
                        }
                        _bannerMessage.value = "Guest loadout saved!"
                        onSaved()
                    }
                    .onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to save loadout" }
            } else {
                profileRepo?.updateCosmetics(username, colorId, hatId, skinId, petId, accessoryId, nameplateId)
                    ?.onSuccess {
                        val code = _activeRoomCode.value
                        val updated = (profileState.value as? UiState.Success)?.data
                        if (!code.isNullOrBlank() && updated != null) {
                            multiplayerRepo?.updateMyLobbyCosmetics(code, updated)
                        }
                        _bannerMessage.value = "Loadout saved!"
                        onSaved()
                    }
                    ?.onFailure { _bannerMessage.value = it.localizedMessage ?: "Failed to save loadout" }
            }
            _isBusy.value = false
        }
    }

    fun setOfflineBotConfig(difficulty: BotDifficulty, rolePreference: OfflineRolePreference) {
        localGuestEngine?.setOfflineBotConfig(difficulty, rolePreference)
    }

    fun startLocalBotMatch(
        mapId: GameMapId = GameMapId.SKELD,
        difficulty: BotDifficulty = this.botDifficulty.value,
        rolePreference: OfflineRolePreference = this.rolePreference.value
    ) {
        val engine = localGuestEngine ?: return
        val profile = (profileState.value as? UiState.Success)?.data ?: UserProfile(
            userId = currentUserId,
            username = defaultDisplayName.take(20).ifBlank { "Guest" }
        )
        engine.createLocalLobby(
            profile = profile,
            mapId = mapId,
            difficulty = difficulty,
            rolePreference = rolePreference
        )
    }

    fun createRoom(publicRoom: Boolean, onEntered: () -> Unit) {
        if (isGuestMode) {
            startLocalBotMatch()
            onEntered()
            return
        }
        val repo = multiplayerRepo ?: return
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.createRoom(profile, publicRoom)
                .onSuccess { code ->
                    _activeRoomCode.value = code
                    onEntered()
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Unable to create room" }
            _isBusy.value = false
        }
    }

    fun joinRoom(roomCode: String, onEntered: () -> Unit) {
        if (isGuestMode) {
            _bannerMessage.value = "Sign in with Google to join online rooms."
            return
        }
        val repo = multiplayerRepo ?: return
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.joinRoom(roomCode, profile)
                .onSuccess { code ->
                    _activeRoomCode.value = code
                    onEntered()
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Unable to join room" }
            _isBusy.value = false
        }
    }

    fun quickPublicMatch(onEntered: () -> Unit) {
        if (isGuestMode) {
            startLocalBotMatch()
            onEntered()
            return
        }
        val repo = multiplayerRepo ?: return
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.findAndJoinPublicMatch(profile)
                .onSuccess { code ->
                    _activeRoomCode.value = code
                    onEntered()
                }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Matchmaking failed" }
            _isBusy.value = false
        }
    }

    fun leaveActiveRoom(onLeft: () -> Unit) {
        if (isGuestMode) {
            localGuestEngine?.leaveLobby()
            _activeTaskNode.value = null
            _activeSabotageNode.value = null
            _showSecurityModal.value = false
            _showSabotageMenu.value = false
            _showMinimapModal.value = false
            onLeft()
            return
        }
        val repo = multiplayerRepo ?: run { onLeft(); return }
        val code = _activeRoomCode.value ?: run { onLeft(); return }
        val players = roomPlayers.value
        viewModelScope.launch {
            repo.leaveRoom(code, players)
            _activeRoomCode.value = null
            _activeTaskNode.value = null
            _activeSabotageNode.value = null
            _showSecurityModal.value = false
            _showSabotageMenu.value = false
            _showMinimapModal.value = false
            onLeft()
        }
    }

    fun updateLobbySettings(settings: LobbySettingsUpdate) {
        if (isGuestMode) {
            localGuestEngine?.updateSettings(settings)
            return
        }
        val room = activeRoom.value ?: return
        if (room.hostId != currentUserId) return
        viewModelScope.launch {
            multiplayerRepo?.updateLobbySettings(room.roomCode, settings)
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun startMatch() {
        if (isGuestMode) {
            localGuestEngine?.startMatch()
            return
        }
        val room = activeRoom.value ?: return
        val players = roomPlayers.value
        viewModelScope.launch {
            _isBusy.value = true
            multiplayerRepo?.startMatch(room, players)
                ?.onFailure { _bannerMessage.value = it.localizedMessage ?: "Cannot start match" }
            _isBusy.value = false
        }
    }

    fun movePlayer(dx: Float, dy: Float, dtSeconds: Float) {
        val room = activeRoom.value ?: return
        if (room.statusEnum != RoomStatus.PLAYING) return
        val me = roomPlayers.value.firstOrNull { it.uid == currentUserId } ?: return
        if (me.inVent) return

        val mapDef = MapCatalog.getMap(room.mapEnum)
        val speed = (175.0 * room.playerSpeed).toFloat()
        val moving = kotlin.math.abs(dx) > 0.05f || kotlin.math.abs(dy) > 0.05f
        if (!moving) {
            if (me.moving) {
                if (isGuestMode) {
                    localGuestEngine?.updateGuestPosition(me.posX, me.posY, me.facingRight, false, false)
                } else {
                    syncPositionThrottled(room.roomCode, me.posX, me.posY, me.facingRight, false, false, force = true)
                }
            }
            return
        }

        val nextX = (me.posX.toFloat() + dx * speed * dtSeconds).coerceIn(24f, mapDef.width - 24f)
        val nextY = (me.posY.toFloat() + dy * speed * dtSeconds).coerceIn(24f, mapDef.height - 24f)
        val facingRight = if (kotlin.math.abs(dx) > 0.08f) dx > 0f else me.facingRight

        val finalX: Float
        val finalY: Float
        if (!me.alive) {
            finalX = nextX
            finalY = nextY
        } else {
            val canMoveXY = mapDef.isWalkable(nextX, nextY, room.closedDoors)
            val canMoveX = mapDef.isWalkable(nextX, me.posY.toFloat(), room.closedDoors)
            val canMoveY = mapDef.isWalkable(me.posX.toFloat(), nextY, room.closedDoors)
            finalX = if (canMoveXY || canMoveX) nextX else me.posX.toFloat()
            finalY = if (canMoveXY || canMoveY) nextY else me.posY.toFloat()
        }

        if (me.alive) soundEngine.playFootstep()
        if (isGuestMode) {
            localGuestEngine?.updateGuestPosition(finalX.toDouble(), finalY.toDouble(), facingRight, true, false)
        } else {
            syncPositionThrottled(room.roomCode, finalX.toDouble(), finalY.toDouble(), facingRight, true, false, force = false)
        }
    }

    private fun syncPositionThrottled(
        roomCode: String,
        x: Double,
        y: Double,
        facingRight: Boolean,
        moving: Boolean,
        inVent: Boolean,
        force: Boolean
    ) {
        val now = System.currentTimeMillis()
        if (!force && now - lastPositionSyncMs < 140L) return
        lastPositionSyncMs = now
        viewModelScope.launch {
            multiplayerRepo?.updateMyPosition(roomCode, x, y, facingRight, moving, inVent)
        }
    }

    fun openTask(task: MapTaskNode) {
        _activeTaskNode.value = task
    }

    fun closeTask() {
        _activeTaskNode.value = null
    }

    fun completeActiveTask() {
        val room = activeRoom.value ?: return
        val task = _activeTaskNode.value ?: return
        val secret = secretRole.value ?: return
        _activeTaskNode.value = null
        if (secret.roleEnum == PlayerRole.IMPOSTOR) {
            soundEngine.playTaskComplete()
            return
        }
        if (isGuestMode) {
            localGuestEngine?.completeGuestTask(task.id)
            soundEngine.playTaskComplete()
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.completeTask(room.roomCode, true, task.id, secret.completedTaskIds)
                ?.onSuccess { soundEngine.playTaskComplete() }
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun eliminateTarget(victim: RoomPlayer) {
        val room = activeRoom.value ?: return
        if (isGuestMode) {
            localGuestEngine?.guestEliminateTarget(victim)
            localMatchKills++
            soundEngine.playElimination()
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.eliminatePlayer(room, currentUserId, victim)
                ?.onSuccess {
                    localMatchKills++
                    soundEngine.playElimination()
                }
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun toggleVent(targetX: Float, targetY: Float, enter: Boolean) {
        val room = activeRoom.value ?: return
        if (isGuestMode) {
            localGuestEngine?.updateGuestPosition(targetX.toDouble(), targetY.toDouble(), true, false, enter)
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.updateMyPosition(
                roomCode = room.roomCode,
                posX = targetX.toDouble(),
                posY = targetY.toDouble(),
                facingRight = true,
                moving = false,
                inVent = enter
            )
        }
    }

    fun openSabotageMenu(open: Boolean) {
        _showSabotageMenu.value = open
    }

    fun triggerSabotage(type: SabotageType) {
        val room = activeRoom.value ?: return
        _showSabotageMenu.value = false
        if (isGuestMode) {
            localGuestEngine?.triggerSabotage(type)
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.triggerSabotage(room.roomCode, type)
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun closeDoor(roomIdToLock: String) {
        val room = activeRoom.value ?: return
        val next = if (roomIdToLock in room.closedDoors) {
            room.closedDoors - roomIdToLock
        } else {
            (room.closedDoors + roomIdToLock).take(10)
        }
        if (isGuestMode) {
            localGuestEngine?.toggleDoorSabotage(next)
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.toggleDoorSabotage(room.roomCode, next)
        }
    }

    fun openSabotageRepair(node: SabotageRepairNode?) {
        _activeSabotageNode.value = node
    }

    fun completeSabotageRepair() {
        val room = activeRoom.value ?: return
        val node = _activeSabotageNode.value ?: return
        _activeSabotageNode.value = null
        if (isGuestMode) {
            localGuestEngine?.repairSabotageNode(node.stageBit)
            soundEngine.playTaskComplete()
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.repairSabotageNode(room, node.stageBit)
                ?.onSuccess { soundEngine.playTaskComplete() }
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun callEmergencyMeeting() {
        val room = activeRoom.value ?: return
        val me = roomPlayers.value.firstOrNull { it.uid == currentUserId } ?: return
        if (!me.alive || me.emergencyMeetingsUsed >= room.emergencyMeetingsLimit) return
        if (isGuestMode) {
            localGuestEngine?.callMeeting(currentUserId, "EMERGENCY", me.colorId, null)
            localMatchMeetings++
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.callMeeting(
                room = room,
                callerUid = currentUserId,
                reason = "EMERGENCY",
                bodyColor = me.colorId,
                bodyDocId = null,
                callerMeetingsUsed = me.emergencyMeetingsUsed
            )?.onSuccess { localMatchMeetings++ }
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun reportBody(body: BodyReport) {
        val room = activeRoom.value ?: return
        val me = roomPlayers.value.firstOrNull { it.uid == currentUserId } ?: return
        if (!me.alive) return
        if (isGuestMode) {
            localGuestEngine?.callMeeting(currentUserId, "BODY_REPORT", body.colorId, body.id)
            localMatchMeetings++
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.callMeeting(
                room = room,
                callerUid = currentUserId,
                reason = "BODY_REPORT",
                bodyColor = body.colorId,
                bodyDocId = body.id,
                callerMeetingsUsed = me.emergencyMeetingsUsed
            )?.onSuccess { localMatchMeetings++ }
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun castVote(targetUidOrSkip: String) {
        val room = activeRoom.value ?: return
        if (isGuestMode) {
            localGuestEngine?.castVote(currentUserId, targetUidOrSkip)
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.castVote(room.roomCode, targetUidOrSkip)
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun sendChat(text: String, quickChat: Boolean = false) {
        val room = activeRoom.value ?: return
        val me = roomPlayers.value.firstOrNull { it.uid == currentUserId } ?: return
        val channel = when {
            room.statusEnum == RoomStatus.LOBBY -> ChatChannel.LOBBY
            !me.alive -> ChatChannel.GHOST
            else -> ChatChannel.MEETING
        }
        if (isGuestMode) {
            localGuestEngine?.sendChat(me, text, channel, quickChat)
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.sendChatMessage(room, me, text, channel, quickChat)
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun returnToLobbyAfterMatch() {
        val room = activeRoom.value ?: return
        if (isGuestMode) {
            localGuestEngine?.returnToLobby()
            return
        }
        viewModelScope.launch {
            multiplayerRepo?.returnToLobby(room)
                ?.onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun toggleSecurityModal(show: Boolean) {
        _showSecurityModal.value = show
    }

    fun toggleMinimapModal(show: Boolean) {
        _showMinimapModal.value = show
    }

    companion object {
        private const val TAG = "VoidCrewVM"
    }
}
