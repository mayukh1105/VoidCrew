package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.GameRoom
import com.example.ui.theme.CrewEmerald
import com.example.ui.theme.CyanPlasma
import com.example.ui.theme.ImpostorCrimson
import com.example.ui.theme.NebulaViolet
import com.example.ui.theme.VoidCard
import com.example.ui.theme.VoidDeepSpace
import com.example.ui.theme.VoidOutline
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchmakingScreen(
    publicRoomsState: UiState<List<GameRoom>>,
    isBusy: Boolean,
    onQuickMatch: () -> Unit,
    onCreatePublic: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Scaffold(
        containerColor = VoidDeepSpace,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Public Matchmaking", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VoidDeepSpace,
                    titleContentColor = Color.White,
                    navigationIconContentColor = CyanPlasma
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onQuickMatch,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_match_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPlasma, contentColor = VoidDeepSpace)
                ) {
                    Icon(Icons.Filled.FlashOn, contentDescription = null)
                    Text(" Quick Match", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onCreatePublic,
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("create_public_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(" Host Public", style = MaterialTheme.typography.labelLarge)
                }
            }

            when (publicRoomsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CyanPlasma)
                    }
                }
                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(publicRoomsState.message, color = ImpostorCrimson)
                    }
                }
                is UiState.Success -> {
                    val rooms = publicRoomsState.data
                    if (rooms.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Public, contentDescription = null, tint = NebulaViolet, modifier = Modifier.padding(8.dp))
                                Text("No open public lobbies right now", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap Quick Match or Host Public to open a new starship lobby.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(rooms, key = { it.roomCode }) { room ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, VoidOutline, RoundedCornerShape(18.dp)),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = VoidCard)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "${room.hostName}'s Ship • ${room.mapEnum.displayName}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Code: ${room.roomCode} • ${room.impostorCount} Impostor(s) • ${room.memberUids.size}/${room.maxPlayers} Players",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CyanPlasma
                                            )
                                        }
                                        Button(
                                            onClick = { onJoinRoom(room.roomCode) },
                                            enabled = !isBusy && room.memberUids.size < room.maxPlayers,
                                            colors = ButtonDefaults.buttonColors(containerColor = CrewEmerald, contentColor = VoidDeepSpace)
                                        ) {
                                            Text("Join")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
