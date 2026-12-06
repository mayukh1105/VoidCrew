package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.SoundEngine
import com.example.data.GuestSessionState
import com.example.data.MultiplayerRepository
import com.example.data.ProfileRepository
import com.example.data.SettingsDataStore
import com.example.data.attemptAutoSignIn
import com.example.data.authStateFlow
import com.example.data.observeIsOnline
import com.example.data.signOut
import com.example.model.RoomStatus
import com.example.model.UserProfile
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.HowToPlayScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MatchmakingScreen
import com.example.ui.screens.MeetingScreen
import com.example.ui.screens.RoleRevealScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.VictoryScreen
import com.example.ui.theme.VoidCrewTheme
import com.example.viewmodel.UiState
import com.example.viewmodel.VoidCrewViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MenuDestination {
    MAIN_MENU,
    MATCHMAKING,
    CUSTOMIZE,
    STATISTICS,
    HOW_TO_PLAY,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoidCrewTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val settingsStore = remember(context) { SettingsDataStore(context.applicationContext) }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val guestSession by settingsStore.guestSession
        .collectAsStateWithLifecycle(initialValue = GuestSessionState())
    val isOnline by remember(context) { observeIsOnline(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    var offlineGuestOverride by remember { mutableStateOf(false) }

    LaunchedEffect(isOnline) {
        if (isOnline && Firebase.auth.currentUser == null && !guestSession.active) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null && guestSession.active && !offlineGuestOverride) {
            settingsStore.exitGuestMode()
        }
    }

    val user = currentUser
    when {
        offlineGuestOverride || (user == null && guestSession.active) -> {
            key("${guestSession.guestUid}_guest") {
                VoidCrewAppContent(
                    currentUserId = guestSession.guestUid,
                    userEmail = user?.email,
                    defaultDisplayName = guestSession.profile.username,
                    isGuestMode = true,
                    isOnline = isOnline,
                    hasGoogleSession = user != null,
                    onEnterOfflineGuest = {},
                    onReturnToGoogleAccount = {
                        offlineGuestOverride = false
                        scope.launch { settingsStore.exitGuestMode() }
                    },
                    onSignOutOrExitGuest = {
                        offlineGuestOverride = false
                        scope.launch { settingsStore.exitGuestMode() }
                    }
                )
            }
        }
        user != null -> {
            key(user.uid) {
                VoidCrewAppContent(
                    currentUserId = user.uid,
                    userEmail = user.email,
                    defaultDisplayName = user.displayName ?: "Crewmate",
                    isGuestMode = false,
                    isOnline = isOnline,
                    hasGoogleSession = true,
                    onEnterOfflineGuest = {
                        scope.launch {
                            settingsStore.enterGuestMode(user.displayName ?: "")
                            offlineGuestOverride = true
                        }
                    },
                    onReturnToGoogleAccount = {},
                    onSignOutOrExitGuest = {
                        offlineGuestOverride = false
                        signOut(credentialManager = credentialManager, scope = scope)
                    }
                )
            }
        }
        else -> {
            AuthScreen(
                isOnline = isOnline,
                onAuthSuccess = {},
                onContinueAsGuest = { callsign ->
                    scope.launch { settingsStore.enterGuestMode(callsign) }
                }
            )
        }
    }
}

@Composable
private fun VoidCrewAppContent(
    currentUserId: String,
    userEmail: String?,
    defaultDisplayName: String,
    isGuestMode: Boolean,
    isOnline: Boolean,
    hasGoogleSession: Boolean,
    onEnterOfflineGuest: () -> Unit,
    onReturnToGoogleAccount: () -> Unit,
    onSignOutOrExitGuest: () -> Unit
) {
    val viewModel: VoidCrewViewModel = viewModel(
        key = "${currentUserId}_$isGuestMode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val profileRepo = if (isGuestMode) null else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    ProfileRepository(FirebaseFirestore.getInstance(databaseId))
                }
                val multiplayerRepo = if (isGuestMode) null else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    MultiplayerRepository(FirebaseFirestore.getInstance(databaseId))
                }
                VoidCrewViewModel(
                    profileRepo = profileRepo,
                    multiplayerRepo = multiplayerRepo,
                    settingsStore = SettingsDataStore(app),
                    soundEngine = SoundEngine(),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName,
                    isGuestMode = isGuestMode
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val publicRoomsState by viewModel.publicRoomsState.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val players by viewModel.roomPlayers.collectAsStateWithLifecycle()
    val secretRole by viewModel.secretRole.collectAsStateWithLifecycle()
    val bodies by viewModel.roomBodies.collectAsStateWithLifecycle()
    val messages by viewModel.roomMessages.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val botDifficulty by viewModel.botDifficulty.collectAsStateWithLifecycle()
    val rolePreference by viewModel.rolePreference.collectAsStateWithLifecycle()

    val activeTaskNode by viewModel.activeTaskNode.collectAsStateWithLifecycle()
    val activeSabotageNode by viewModel.activeSabotageNode.collectAsStateWithLifecycle()
    val showSecurityModal by viewModel.showSecurityModal.collectAsStateWithLifecycle()
    val showSabotageMenu by viewModel.showSabotageMenu.collectAsStateWithLifecycle()
    val showMinimapModal by viewModel.showMinimapModal.collectAsStateWithLifecycle()

    var destination by remember { mutableStateOf(MenuDestination.MAIN_MENU) }
    var customizeFromLobby by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val currentProfile = (profileState as? UiState.Success)?.data ?: UserProfile(
        userId = currentUserId,
        username = defaultDisplayName.take(20).ifBlank { "Crewmate" }
    )

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            val room = activeRoom
            if (room != null) {
                if (customizeFromLobby && room.statusEnum == RoomStatus.LOBBY) {
                    CustomizeScreen(
                        profile = currentProfile,
                        isBusy = isBusy,
                        onSave = { name, color, hat, skin, pet, acc, plate ->
                            viewModel.saveCosmetics(name, color, hat, skin, pet, acc, plate) {
                                customizeFromLobby = false
                            }
                        },
                        onBack = { customizeFromLobby = false }
                    )
                } else {
                    when (room.statusEnum) {
                        RoomStatus.LOBBY -> {
                            LobbyScreen(
                                room = room,
                                players = players,
                                messages = messages,
                                currentUserId = currentUserId,
                                isBusy = isBusy,
                                botDifficulty = botDifficulty,
                                rolePreference = rolePreference,
                                onUpdateOfflineBotConfig = viewModel::setOfflineBotConfig,
                                onUpdateSettings = viewModel::updateLobbySettings,
                                onStartMatch = viewModel::startMatch,
                                onSendChat = viewModel::sendChat,
                                onOpenCustomize = { customizeFromLobby = true },
                                onLeaveRoom = {
                                    viewModel.leaveActiveRoom {
                                        destination = MenuDestination.MAIN_MENU
                                    }
                                }
                            )
                        }
                        RoomStatus.ROLE_REVEAL -> {
                            RoleRevealScreen(
                                room = room,
                                players = players,
                                secretRole = secretRole,
                                currentUserId = currentUserId
                            )
                        }
                        RoomStatus.PLAYING -> {
                            GameplayScreen(
                                room = room,
                                players = players,
                                secretRole = secretRole,
                                bodies = bodies,
                                currentUserId = currentUserId,
                                activeTaskNode = activeTaskNode,
                                activeSabotageNode = activeSabotageNode,
                                showSecurityModal = showSecurityModal,
                                showSabotageMenu = showSabotageMenu,
                                showMinimapModal = showMinimapModal,
                                onMove = viewModel::movePlayer,
                                onOpenTask = viewModel::openTask,
                                onCloseTask = viewModel::closeTask,
                                onCompleteTask = viewModel::completeActiveTask,
                                onEliminate = viewModel::eliminateTarget,
                                onToggleVent = viewModel::toggleVent,
                                onOpenSabotageMenu = viewModel::openSabotageMenu,
                                onTriggerSabotage = viewModel::triggerSabotage,
                                onToggleDoor = viewModel::closeDoor,
                                onOpenSabotageRepair = viewModel::openSabotageRepair,
                                onCompleteSabotageRepair = viewModel::completeSabotageRepair,
                                onCallEmergency = viewModel::callEmergencyMeeting,
                                onReportBody = viewModel::reportBody,
                                onToggleSecurity = viewModel::toggleSecurityModal,
                                onToggleMinimap = viewModel::toggleMinimapModal,
                                onLeaveGame = {
                                    viewModel.leaveActiveRoom {
                                        destination = MenuDestination.MAIN_MENU
                                    }
                                }
                            )
                        }
                        RoomStatus.MEETING, RoomStatus.VOTING_RESULTS -> {
                            MeetingScreen(
                                room = room,
                                players = players,
                                messages = messages,
                                secretRole = secretRole,
                                currentUserId = currentUserId,
                                onVote = viewModel::castVote,
                                onSendChat = viewModel::sendChat
                            )
                        }
                        RoomStatus.ENDED -> {
                            VictoryScreen(
                                room = room,
                                players = players,
                                secretRole = secretRole,
                                currentUserId = currentUserId,
                                onPlayAgain = viewModel::returnToLobbyAfterMatch,
                                onLeaveToMenu = {
                                    viewModel.leaveActiveRoom {
                                        destination = MenuDestination.MAIN_MENU
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                when (destination) {
                    MenuDestination.MAIN_MENU -> {
                        MainMenuScreen(
                            profileState = profileState,
                            isBusy = isBusy,
                            isGuestMode = isGuestMode,
                            isOnline = isOnline,
                            hasGoogleSession = hasGoogleSession,
                            botDifficulty = botDifficulty,
                            rolePreference = rolePreference,
                            onPlayOnline = {
                                if (isGuestMode) viewModel.startLocalBotMatch()
                                else viewModel.quickPublicMatch {}
                            },
                            onCreatePrivateRoom = { viewModel.createRoom(publicRoom = false) {} },
                            onJoinPrivateRoom = { code -> viewModel.joinRoom(code) {} },
                            onFindPublicMatch = { destination = MenuDestination.MATCHMAKING },
                            onPlayLocalBots = { mapId, difficulty, rolePref ->
                                viewModel.startLocalBotMatch(mapId, difficulty, rolePref)
                            },
                            onEnterOfflineGuestMode = onEnterOfflineGuest,
                            onReturnToGoogleAccount = onReturnToGoogleAccount,
                            onAuthError = { msg -> viewModel.showBanner(msg) },
                            onHowToPlay = { destination = MenuDestination.HOW_TO_PLAY },
                            onSettings = { destination = MenuDestination.SETTINGS },
                            onCustomize = { destination = MenuDestination.CUSTOMIZE },
                            onStatistics = { destination = MenuDestination.STATISTICS }
                        )
                    }
                    MenuDestination.MATCHMAKING -> {
                        MatchmakingScreen(
                            publicRoomsState = publicRoomsState,
                            isBusy = isBusy,
                            onQuickMatch = { viewModel.quickPublicMatch {} },
                            onCreatePublic = { viewModel.createRoom(publicRoom = true) {} },
                            onJoinRoom = { code -> viewModel.joinRoom(code) {} },
                            onBack = { destination = MenuDestination.MAIN_MENU }
                        )
                    }
                    MenuDestination.CUSTOMIZE -> {
                        CustomizeScreen(
                            profile = currentProfile,
                            isBusy = isBusy,
                            onSave = { name, color, hat, skin, pet, acc, plate ->
                                viewModel.saveCosmetics(name, color, hat, skin, pet, acc, plate) {
                                    destination = MenuDestination.MAIN_MENU
                                }
                            },
                            onBack = { destination = MenuDestination.MAIN_MENU }
                        )
                    }
                    MenuDestination.STATISTICS -> {
                        StatisticsScreen(
                            profile = currentProfile,
                            onBack = { destination = MenuDestination.MAIN_MENU }
                        )
                    }
                    MenuDestination.HOW_TO_PLAY -> {
                        HowToPlayScreen(onBack = { destination = MenuDestination.MAIN_MENU })
                    }
                    MenuDestination.SETTINGS -> {
                        SettingsScreen(
                            audioSettings = audioSettings,
                            userEmail = userEmail,
                            isGuestMode = isGuestMode,
                            isOnline = isOnline,
                            hasGoogleSession = hasGoogleSession,
                            onMusicVolumeChange = viewModel::setMusicVolume,
                            onSfxVolumeChange = viewModel::setSfxVolume,
                            onEnterOfflineGuestMode = onEnterOfflineGuest,
                            onReturnToGoogleAccount = onReturnToGoogleAccount,
                            onAuthError = { msg -> viewModel.showBanner(msg) },
                            onSignOut = onSignOutOrExitGuest,
                            onBack = { destination = MenuDestination.MAIN_MENU }
                        )
                    }
                }
            }
        }
    }
}
