package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.BotDifficulty
import com.example.data.LobbySettingsUpdate
import com.example.data.OfflineRolePreference
import com.example.model.ChatChannel
import com.example.model.ChatMessage
import com.example.model.CosmeticsCatalog
import com.example.model.GameMapId
import com.example.model.GameRoom
import com.example.model.RoomPlayer
import com.example.ui.components.AstronautAvatar
import com.example.ui.theme.CrewEmerald
import com.example.ui.theme.CyanPlasma
import com.example.ui.theme.NebulaViolet
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.VoidCard
import com.example.ui.theme.VoidCardElevated
import com.example.ui.theme.VoidDeepSpace
import com.example.ui.theme.VoidOutline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbyScreen(
    room: GameRoom,
    players: List<RoomPlayer>,
    messages: List<ChatMessage>,
    currentUserId: String,
    isBusy: Boolean,
    botDifficulty: BotDifficulty = BotDifficulty.BALANCED,
    rolePreference: OfflineRolePreference = OfflineRolePreference.RANDOM,
    onUpdateOfflineBotConfig: (BotDifficulty, OfflineRolePreference) -> Unit = { _, _ -> },
    onUpdateSettings: (LobbySettingsUpdate) -> Unit,
    onStartMatch: () -> Unit,
    onSendChat: (String, Boolean) -> Unit,
    onOpenCustomize: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    BackHandler { onLeaveRoom() }

    val isHost = room.hostId == currentUserId
    val isLocalOffline = room.roomCode == "LOCAL"
    var showSettingsDialog by remember { mutableStateOf(false) }
    var chatInput by remember { mutableStateOf("") }
    val lobbyMessages = remember(messages) {
        messages.filter { it.channelEnum == ChatChannel.LOBBY }
    }
    val quickChats = listOf("Ready!", "Wait for 1 more", "Change map?", "Let's launch!")

    Scaffold(
        containerColor = VoidDeepSpace,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            if (isLocalOffline) "OFFLINE BOT LOBBY" else "ROOM ${room.roomCode}",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (isLocalOffline) ReactorAmber else CyanPlasma
                        )
                        Text(
                            "${room.mapEnum.displayName} • ${if (isLocalOffline) "Offline Bots (${botDifficulty.label})" else if (room.publicRoom) "Public" else "Private"} • ${players.size}/${room.maxPlayers}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenCustomize, modifier = Modifier.testTag("lobby_customize_button")) {
                        Icon(Icons.Filled.Checkroom, contentDescription = "Customize", tint = ReactorAmber)
                    }
                    if (isHost) {
                        IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.testTag("lobby_settings_button")) {
                            Icon(Icons.Filled.Tune, contentDescription = "Game Settings", tint = CyanPlasma)
                        }
                    }
                    IconButton(onClick = onLeaveRoom, modifier = Modifier.testTag("leave_room_button")) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Leave Room", tint = Color(0xFFFF6B6B))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VoidDeepSpace)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 840.dp)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Game Rules Summary Strip
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, VoidOutline, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VoidCard)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${room.impostorCount} Imp • ${room.tasksPerPlayer} Tasks • ${room.playerSpeed}x Speed • ${room.killCooldownSeconds}s Kill CD",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isHost) {
                            TextButton(onClick = { showSettingsDialog = true }) {
                                Text("Configure", color = CyanPlasma)
                            }
                        }
                    }
                    if (isLocalOffline) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(BotDifficulty.entries) { diff ->
                                FilterChip(
                                    selected = botDifficulty == diff,
                                    onClick = { onUpdateOfflineBotConfig(diff, rolePreference) },
                                    label = { Text("${diff.label} AI") },
                                    modifier = Modifier.testTag("lobby_bot_diff_${diff.name.lowercase()}")
                                )
                            }
                            items(OfflineRolePreference.entries) { pref ->
                                FilterChip(
                                    selected = rolePreference == pref,
                                    onClick = { onUpdateOfflineBotConfig(botDifficulty, pref) },
                                    label = { Text("Role: ${pref.label}") },
                                    modifier = Modifier.testTag("lobby_role_pref_${pref.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // Players Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(0.52f)
            ) {
                items(players, key = { it.uid }) { p ->
                    val suit = CosmeticsCatalog.colorById(p.colorId)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (p.uid == currentUserId) CyanPlasma else suit.primary.copy(alpha = 0.4f),
                                RoundedCornerShape(16.dp)
                            ),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = VoidCardElevated)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AstronautAvatar(
                                colorId = p.colorId,
                                hatId = p.hatId,
                                skinId = p.skinId,
                                petId = p.petId,
                                accessoryId = p.accessoryId,
                                size = 50.dp
                            )
                            Text(
                                text = p.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1
                            )
                            if (p.uid == room.hostId) {
                                Text("HOST", style = MaterialTheme.typography.labelSmall, color = ReactorAmber)
                            }
                        }
                    }
                }
            }

            // Lobby Chat Box
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.48f)
                    .border(1.dp, VoidOutline, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = VoidCard)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        if (lobbyMessages.isEmpty()) {
                            item {
                                Text(
                                    if (room.roomCode == "LOCAL") {
                                        "Local practice lobby ready. Bots will join automatically — press Launch Match when ready!"
                                    } else {
                                        "Lobby comms open. Say hello or invite friends with code ${room.roomCode}."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(lobbyMessages, key = { it.id }) { msg ->
                                val c = CosmeticsCatalog.colorById(msg.senderColorId).primary
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(msg.senderName + ":", style = MaterialTheme.typography.labelLarge, color = c)
                                    Text(msg.text, style = MaterialTheme.typography.bodySmall, color = Color.White)
                                }
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickChats) { preset ->
                            OutlinedButton(
                                onClick = { onSendChat(preset, true) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(preset, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it.take(250) },
                            placeholder = { Text("Lobby message...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("lobby_chat_input")
                        )
                        IconButton(
                            onClick = {
                                if (chatInput.isNotBlank()) {
                                    onSendChat(chatInput, false)
                                    chatInput = ""
                                }
                            },
                            modifier = Modifier.testTag("send_lobby_chat_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = CyanPlasma)
                        }
                    }
                }
            }

            // Host Start Match / Waiting Status Bar
            if (isHost) {
                val canStart = players.size >= 4 && !isBusy
                Button(
                    onClick = onStartMatch,
                    enabled = canStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .height(52.dp)
                        .testTag("start_match_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrewEmerald,
                        contentColor = VoidDeepSpace
                    )
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (players.size < 4) "Need 4 Players to Launch (${players.size}/4)" else "Launch Match (${players.size} Players)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NebulaViolet.copy(alpha = 0.2f))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Waiting for ${room.hostName} to start the match (${players.size}/${room.maxPlayers})...",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyanPlasma
                    )
                }
            }
        }
    }

    if (showSettingsDialog && isHost) {
        HostSettingsDialog(
            room = room,
            onDismiss = { showSettingsDialog = false },
            onApply = {
                showSettingsDialog = false
                onUpdateSettings(it)
            }
        )
    }
}

@Composable
private fun HostSettingsDialog(
    room: GameRoom,
    onDismiss: () -> Unit,
    onApply: (LobbySettingsUpdate) -> Unit
) {
    var publicRoom by remember { mutableStateOf(room.publicRoom) }
    var mapId by remember { mutableStateOf(room.mapEnum) }
    var impostorCount by remember { mutableIntStateOf(room.impostorCount.toInt()) }
    var maxPlayers by remember { mutableIntStateOf(room.maxPlayers.toInt()) }
    var playerSpeed by remember { mutableDoubleStateOf(room.playerSpeed) }
    var crewVision by remember { mutableDoubleStateOf(room.crewmateVision) }
    var impVision by remember { mutableDoubleStateOf(room.impostorVision) }
    var killCd by remember { mutableIntStateOf(room.killCooldownSeconds.toInt()) }
    var meetingsLimit by remember { mutableIntStateOf(room.emergencyMeetingsLimit.toInt()) }
    var discussionSec by remember { mutableIntStateOf(room.discussionSeconds.toInt()) }
    var votingSec by remember { mutableIntStateOf(room.votingSeconds.toInt()) }
    var tasksCount by remember { mutableIntStateOf(room.tasksPerPlayer.toInt()) }
    var anonVoting by remember { mutableStateOf(room.anonymousVoting) }
    var confirmEjects by remember { mutableStateOf(room.confirmEjects) }
    var visualTasks by remember { mutableStateOf(room.visualTasks) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VoidCard,
        title = { Text("Match Configuration", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Map Selection", style = MaterialTheme.typography.labelLarge, color = CyanPlasma)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GameMapId.entries) { m ->
                        FilterChip(
                            selected = mapId == m,
                            onClick = { mapId = m },
                            label = { Text(m.displayName) }
                        )
                    }
                }
                val isLocalPractice = room.roomCode == "LOCAL"
                if (!isLocalPractice) {
                    SettingToggle("Public Lobby", publicRoom) { publicRoom = it }
                }
                SettingSlider("Impostors: $impostorCount", impostorCount.toFloat(), 1f..3f, 1) { impostorCount = it.toInt() }
                val maxPlayerBound = if (isLocalPractice) 12f else 15f
                val maxPlayerSteps = if (isLocalPractice) 7 else 10
                SettingSlider("Max Players: $maxPlayers", maxPlayers.toFloat().coerceAtMost(maxPlayerBound), 4f..maxPlayerBound, maxPlayerSteps) { maxPlayers = it.toInt() }
                SettingSlider("Player Speed: ${"%.2f".format(playerSpeed)}x", playerSpeed.toFloat(), 0.75f..2.0f, 4) { playerSpeed = it.toDouble() }
                SettingSlider("Crewmate Vision: ${"%.2f".format(crewVision)}x", crewVision.toFloat(), 0.5f..2.0f, 5) { crewVision = it.toDouble() }
                SettingSlider("Impostor Vision: ${"%.2f".format(impVision)}x", impVision.toFloat(), 0.75f..2.5f, 6) { impVision = it.toDouble() }
                SettingSlider("Kill Cooldown: ${killCd}s", killCd.toFloat(), 10f..60f, 9) { killCd = it.toInt() }
                SettingSlider("Emergency Meetings: $meetingsLimit", meetingsLimit.toFloat(), 1f..5f, 3) { meetingsLimit = it.toInt() }
                SettingSlider("Discussion Time: ${discussionSec}s", discussionSec.toFloat(), 15f..120f, 6) { discussionSec = it.toInt() }
                SettingSlider("Voting Time: ${votingSec}s", votingSec.toFloat(), 15f..120f, 6) { votingSec = it.toInt() }
                SettingSlider("Tasks Per Player: $tasksCount", tasksCount.toFloat(), 2f..8f, 5) { tasksCount = it.toInt() }
                SettingToggle("Anonymous Voting", anonVoting) { anonVoting = it }
                SettingToggle("Confirm Ejects", confirmEjects) { confirmEjects = it }
                SettingToggle("Visual Tasks", visualTasks) { visualTasks = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        LobbySettingsUpdate(
                            publicRoom = publicRoom,
                            mapId = mapId,
                            impostorCount = impostorCount,
                            maxPlayers = maxPlayers,
                            playerSpeed = playerSpeed,
                            crewmateVision = crewVision,
                            impostorVision = impVision,
                            killCooldownSeconds = killCd,
                            emergencyMeetingsLimit = meetingsLimit,
                            discussionSeconds = discussionSec,
                            votingSeconds = votingSec,
                            tasksPerPlayer = tasksCount,
                            anonymousVoting = anonVoting,
                            confirmEjects = confirmEjects,
                            visualTasks = visualTasks
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CyanPlasma, contentColor = VoidDeepSpace)
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
