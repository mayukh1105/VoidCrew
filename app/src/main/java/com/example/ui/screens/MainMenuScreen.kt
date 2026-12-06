package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BotDifficulty
import com.example.data.GoogleSignInButton
import com.example.data.OfflineRolePreference
import com.example.model.CosmeticsCatalog
import com.example.model.GameMapId
import com.example.model.UserProfile
import com.example.ui.components.AstronautAvatar
import com.example.ui.theme.CrewEmerald
import com.example.ui.theme.CyanPlasma
import com.example.ui.theme.ImpostorCrimson
import com.example.ui.theme.NebulaViolet
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.VoidCard
import com.example.ui.theme.VoidCardElevated
import com.example.ui.theme.VoidDeepSpace
import com.example.ui.theme.VoidOutline
import com.example.viewmodel.UiState

@Composable
fun MainMenuScreen(
    profileState: UiState<UserProfile>,
    isBusy: Boolean,
    isGuestMode: Boolean,
    isOnline: Boolean = true,
    hasGoogleSession: Boolean = false,
    botDifficulty: BotDifficulty = BotDifficulty.BALANCED,
    rolePreference: OfflineRolePreference = OfflineRolePreference.RANDOM,
    onPlayOnline: () -> Unit,
    onCreatePrivateRoom: () -> Unit,
    onJoinPrivateRoom: (String) -> Unit,
    onFindPublicMatch: () -> Unit,
    onPlayLocalBots: (GameMapId, BotDifficulty, OfflineRolePreference) -> Unit,
    onEnterOfflineGuestMode: () -> Unit = {},
    onReturnToGoogleAccount: () -> Unit = {},
    onAuthError: (String) -> Unit,
    onHowToPlay: () -> Unit,
    onSettings: () -> Unit,
    onCustomize: () -> Unit,
    onStatistics: () -> Unit
) {
    var showJoinDialog by remember { mutableStateOf(false) }
    var joinCodeInput by remember { mutableStateOf("") }
    var showGoogleRequiredDialog by remember { mutableStateOf(false) }
    var showOfflineSetupDialog by remember { mutableStateOf(false) }

    val starDrift by rememberInfiniteTransition(label = "star_drift").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidDeepSpace)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Animated drifting starfield
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stars = 48
            for (i in 0 until stars) {
                val baseX = ((i * 197) % 1000) / 1000f
                val baseY = ((i * 389) % 1000) / 1000f
                val x = ((baseX + starDrift * (0.15f + (i % 4) * 0.08f)) % 1f) * size.width
                val y = baseY * size.height
                val r = 1.2f + (i % 3) * 1.1f
                drawCircle(
                    color = if (i % 5 == 0) CyanPlasma.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.35f + (i % 3) * 0.15f),
                    radius = r,
                    center = Offset(x, y)
                )
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Player Profile Banner
            when (profileState) {
                is UiState.Loading -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = VoidCard)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = CyanPlasma)
                            Text("Syncing Crew Manifest...", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                is UiState.Error -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = VoidCard)
                    ) {
                        Text(
                            text = profileState.message,
                            color = ImpostorCrimson,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    PlayerBannerCard(
                        profile = profileState.data,
                        isGuestMode = isGuestMode,
                        isOnline = isOnline,
                        hasGoogleSession = hasGoogleSession,
                        onCustomize = onCustomize,
                        onUpgradeGuest = {
                            if (hasGoogleSession && isOnline) {
                                onReturnToGoogleAccount()
                            } else {
                                showGoogleRequiredDialog = true
                            }
                        }
                    )
                }
            }

            // Offline Connectivity Alert / Quick Switch Banner
            if (!isGuestMode && !isOnline) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ReactorAmber.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ReactorAmber.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.WifiOff, contentDescription = null, tint = ReactorAmber)
                            Column {
                                Text("No Internet Connection", style = MaterialTheme.typography.labelLarge, color = ReactorAmber)
                                Text("Play offline against AI bots anytime.", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                        }
                        Button(
                            onClick = onEnterOfflineGuestMode,
                            modifier = Modifier.testTag("switch_offline_mode_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ReactorAmber, contentColor = VoidDeepSpace)
                        ) {
                            Text("Offline Mode")
                        }
                    }
                }
            }

            // Hero Card + Quick Play
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        1.5.dp,
                        (if (isGuestMode || !isOnline) ReactorAmber else CyanPlasma).copy(alpha = 0.45f),
                        RoundedCornerShape(24.dp)
                    )
                    .clickable(enabled = !isBusy) {
                        when {
                            isGuestMode -> onPlayLocalBots(GameMapId.SKELD, botDifficulty, rolePreference)
                            !isOnline -> onEnterOfflineGuestMode()
                            else -> onPlayOnline()
                        }
                    }
                    .testTag("play_online_button")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_spaceship_1796528943598),
                    contentDescription = "VoidCrew orbital fleet",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(VoidDeepSpace.copy(alpha = 0.92f), VoidDeepSpace.copy(alpha = 0.35f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "VOIDCREW",
                            style = MaterialTheme.typography.displaySmall,
                            color = if (isGuestMode || !isOnline) ReactorAmber else CyanPlasma
                        )
                        Text(
                            text = when {
                                isGuestMode -> "PLAY OFFLINE WITH BOTS"
                                !isOnline -> "SWITCH TO OFFLINE BOTS"
                                else -> "PLAY ONLINE"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = when {
                                isGuestMode -> "No Internet Needed • ${botDifficulty.label} Bots • ${rolePreference.label} Role"
                                !isOnline -> "Offline detected • Tap to launch solo bot mode"
                                else -> "4–15 Players • Real-Time Deduction"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(if (isGuestMode || !isOnline) ReactorAmber else CyanPlasma),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp), color = VoidDeepSpace)
                        } else {
                            Icon(
                                imageVector = if (isGuestMode || !isOnline) Icons.Filled.SmartToy else Icons.Filled.RocketLaunch,
                                contentDescription = if (isGuestMode || !isOnline) "Launch Offline Bot Match" else "Launch Play Online",
                                tint = VoidDeepSpace,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }

            // Menu Action Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 158.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    MenuTileCard(
                        title = "Offline Bot Match",
                        subtitle = if (isGuestMode) "Pick map, AI & role" else "Play bots without Wi-Fi",
                        icon = Icons.Filled.SmartToy,
                        accent = ReactorAmber,
                        tag = "play_local_bots_button",
                        enabled = !isBusy,
                        onClick = {
                            if (isGuestMode) {
                                showOfflineSetupDialog = true
                            } else {
                                onEnterOfflineGuestMode()
                            }
                        }
                    )
                }
                item {
                    MenuTileCard(
                        title = "Create Private",
                        subtitle = when {
                            !isOnline -> "Needs internet"
                            isGuestMode -> "Google account needed"
                            else -> "Host with room code"
                        },
                        icon = Icons.Filled.AddCircle,
                        accent = CrewEmerald,
                        tag = "create_private_button",
                        enabled = !isBusy,
                        onClick = {
                            when {
                                !isOnline -> onAuthError("Internet connection required for online private rooms. Use Offline Bot Match instead!")
                                isGuestMode && hasGoogleSession -> onReturnToGoogleAccount()
                                isGuestMode -> showGoogleRequiredDialog = true
                                else -> onCreatePrivateRoom()
                            }
                        }
                    )
                }
                item {
                    MenuTileCard(
                        title = "Join Private",
                        subtitle = when {
                            !isOnline -> "Needs internet"
                            isGuestMode -> "Google account needed"
                            else -> "Enter 6-char code"
                        },
                        icon = Icons.Filled.Key,
                        accent = CyanPlasma,
                        tag = "join_private_button",
                        enabled = !isBusy,
                        onClick = {
                            when {
                                !isOnline -> onAuthError("Internet connection required to join online rooms. Use Offline Bot Match instead!")
                                isGuestMode && hasGoogleSession -> onReturnToGoogleAccount()
                                isGuestMode -> showGoogleRequiredDialog = true
                                else -> showJoinDialog = true
                            }
                        }
                    )
                }
                item {
                    MenuTileCard(
                        title = "Find Public Match",
                        subtitle = when {
                            !isOnline -> "Needs internet"
                            isGuestMode -> "Google account needed"
                            else -> "Browse open lobbies"
                        },
                        icon = Icons.Filled.Public,
                        accent = NebulaViolet,
                        tag = "find_public_button",
                        enabled = !isBusy,
                        onClick = {
                            when {
                                !isOnline -> onAuthError("Internet connection required for public matchmaking. Use Offline Bot Match instead!")
                                isGuestMode && hasGoogleSession -> onReturnToGoogleAccount()
                                isGuestMode -> showGoogleRequiredDialog = true
                                else -> onFindPublicMatch()
                            }
                        }
                    )
                }
                item {
                    MenuTileCard(
                        title = "Customize",
                        subtitle = "Suits, hats & pets",
                        icon = Icons.Filled.Checkroom,
                        accent = ReactorAmber,
                        tag = "customize_button",
                        enabled = !isBusy,
                        onClick = onCustomize
                    )
                }
                item {
                    MenuTileCard(
                        title = "Statistics",
                        subtitle = if (isGuestMode) "Local wins & XP" else "Wins, tasks & XP",
                        icon = Icons.Filled.BarChart,
                        accent = Color(0xFF38BDF8),
                        tag = "statistics_button",
                        enabled = !isBusy,
                        onClick = onStatistics
                    )
                }
                item {
                    MenuTileCard(
                        title = "How to Play",
                        subtitle = "Roles, tasks & rules",
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        accent = Color(0xFF2DD4BF),
                        tag = "how_to_play_button",
                        enabled = !isBusy,
                        onClick = onHowToPlay
                    )
                }
                item {
                    MenuTileCard(
                        title = "Settings",
                        subtitle = if (isGuestMode) "Audio, offline & account" else "Music, SFX & offline mode",
                        icon = Icons.Filled.Settings,
                        accent = Color(0xFF94A3B8),
                        tag = "settings_button",
                        enabled = !isBusy,
                        onClick = onSettings
                    )
                }
            }
        }
    }

    if (showOfflineSetupDialog) {
        OfflineMatchSetupDialog(
            initialDifficulty = botDifficulty,
            initialRole = rolePreference,
            onDismiss = { showOfflineSetupDialog = false },
            onLaunch = { mapId, diff, role ->
                showOfflineSetupDialog = false
                onPlayLocalBots(mapId, diff, role)
            }
        )
    }

    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            containerColor = VoidCard,
            title = { Text("Join Private Room", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the 6-character room code shared by your host.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = { joinCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(8) },
                        label = { Text("Room Code") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showJoinDialog = false
                        onJoinPrivateRoom(joinCodeInput)
                    },
                    enabled = joinCodeInput.length >= 4,
                    modifier = Modifier.testTag("confirm_join_room_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPlasma, contentColor = VoidDeepSpace)
                ) {
                    Text("Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showGoogleRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showGoogleRequiredDialog = false },
            containerColor = VoidCard,
            title = {
                Text(
                    if (isOnline) "Online Multiplayer Requires Google" else "Offline Mode Active",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (isOnline) {
                            "Guest / Offline Mode lets you play AI bot matches, customize your astronaut, and track local stats with no account. Sign in with Google to host or join online rooms."
                        } else {
                            "No internet connection detected. You can play Offline Bot Matches right now across all 5 maps!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isOnline) {
                        GoogleSignInButton(
                            onAuthSuccess = { showGoogleRequiredDialog = false },
                            onAuthError = { msg ->
                                showGoogleRequiredDialog = false
                                onAuthError(msg)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        showGoogleRequiredDialog = false
                        showOfflineSetupDialog = true
                    }
                ) {
                    Text("Configure Offline Bots")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoogleRequiredDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun OfflineMatchSetupDialog(
    initialDifficulty: BotDifficulty,
    initialRole: OfflineRolePreference,
    onDismiss: () -> Unit,
    onLaunch: (GameMapId, BotDifficulty, OfflineRolePreference) -> Unit
) {
    var selectedMap by remember { mutableStateOf(GameMapId.SKELD) }
    var selectedDifficulty by remember { mutableStateOf(initialDifficulty) }
    var selectedRole by remember { mutableStateOf(initialRole) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VoidCard,
        title = { Text("Offline Bot Match", style = MaterialTheme.typography.titleLarge, color = ReactorAmber) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Plays 100% offline with AI Crewmates & Impostors.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Text("Map", style = MaterialTheme.typography.labelLarge, color = CyanPlasma)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GameMapId.entries) { m ->
                        FilterChip(
                            selected = selectedMap == m,
                            onClick = { selectedMap = m },
                            label = { Text(m.displayName) },
                            modifier = Modifier.testTag("offline_map_${m.name.lowercase()}")
                        )
                    }
                }

                Text("Bot Difficulty", style = MaterialTheme.typography.labelLarge, color = CyanPlasma)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BotDifficulty.entries) { diff ->
                        FilterChip(
                            selected = selectedDifficulty == diff,
                            onClick = { selectedDifficulty = diff },
                            label = { Text(diff.label) },
                            modifier = Modifier.testTag("offline_diff_${diff.name.lowercase()}")
                        )
                    }
                }

                Text("Your Role Preference", style = MaterialTheme.typography.labelLarge, color = CyanPlasma)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OfflineRolePreference.entries) { pref ->
                        FilterChip(
                            selected = selectedRole == pref,
                            onClick = { selectedRole = pref },
                            label = { Text(pref.label) },
                            modifier = Modifier.testTag("offline_role_${pref.name.lowercase()}")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onLaunch(selectedMap, selectedDifficulty, selectedRole) },
                modifier = Modifier.testTag("launch_offline_bots_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ReactorAmber, contentColor = VoidDeepSpace)
            ) {
                Text("Open Offline Lobby")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PlayerBannerCard(
    profile: UserProfile,
    isGuestMode: Boolean,
    isOnline: Boolean,
    hasGoogleSession: Boolean,
    onCustomize: () -> Unit,
    onUpgradeGuest: () -> Unit
) {
    val xpInLevel = CosmeticsCatalog.xpIntoCurrentLevel(profile.xp.toInt())
    val xpMax = CosmeticsCatalog.xpPerLevel()
    val progress = (xpInLevel.toFloat() / xpMax.toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, VoidOutline, RoundedCornerShape(22.dp))
            .clickable { onCustomize() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = VoidCard)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AstronautAvatar(
                colorId = profile.colorId,
                hatId = profile.hatId,
                skinId = profile.skinId,
                petId = profile.petId,
                accessoryId = profile.accessoryId,
                moving = true,
                size = 64.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile.username,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NebulaViolet.copy(alpha = 0.28f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "LVL ${profile.level}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPlasma
                        )
                    }
                    if (isGuestMode) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ReactorAmber.copy(alpha = 0.22f))
                                .clickable { onUpgradeGuest() }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isOnline) "GUEST" else "OFFLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = ReactorAmber
                            )
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isGuestMode || !isOnline) ReactorAmber else CyanPlasma,
                    trackColor = VoidDeepSpace
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${profile.xp} XP • ${xpInLevel}/$xpMax to next level",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isGuestMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clickable { onUpgradeGuest() }
                                .testTag("guest_upgrade_google_button")
                        ) {
                            Icon(
                                imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.WifiOff,
                                contentDescription = null,
                                tint = if (isOnline) CyanPlasma else ReactorAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    !isOnline -> "No Internet"
                                    hasGoogleSession -> "Return Online"
                                    else -> "Go Online"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOnline) CyanPlasma else ReactorAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = VoidCardElevated)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
