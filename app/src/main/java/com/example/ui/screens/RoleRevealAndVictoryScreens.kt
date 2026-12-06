package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.GameRoom
import com.example.model.PlayerRole
import com.example.model.RoomPlayer
import com.example.model.SecretRole
import com.example.model.WinnerTeam
import com.example.ui.components.AstronautAvatar
import com.example.ui.theme.CyanPlasma
import com.example.ui.theme.ImpostorCrimson
import com.example.ui.theme.VoidCard
import com.example.ui.theme.VoidDeepSpace
import com.example.ui.theme.VoidOutline

@Composable
fun RoleRevealScreen(
    room: GameRoom,
    players: List<RoomPlayer>,
    secretRole: SecretRole?,
    currentUserId: String
) {
    BackHandler { /* Prevent accidental back during dramatic role reveal */ }

    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.72f,
        animationSpec = tween(550),
        label = "role_scale"
    )

    val role = secretRole?.roleEnum ?: PlayerRole.CREWMATE
    val isImpostor = role == PlayerRole.IMPOSTOR
    val accent = if (isImpostor) ImpostorCrimson else CyanPlasma

    // Crewmates NEVER see other Impostors; Impostors see fellow Impostors only
    val spotlightPlayers = if (isImpostor) {
        players.filter { it.uid in secretRole?.impostorUids.orEmpty() }
    } else {
        players.filter { it.uid == currentUserId }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.25f), VoidDeepSpace)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .scale(scale)
                .widthIn(max = 600.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = if (isImpostor) "IMPOSTOR" else "CREWMATE",
                style = MaterialTheme.typography.displayLarge,
                color = accent
            )
            Text(
                text = if (isImpostor) {
                    "Sabotage the ship, eliminate the Crew, and deceive them in meetings."
                } else {
                    "Complete your assigned tasks across ${room.mapEnum.displayName} and eject the Impostor(s)."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(spotlightPlayers, key = { it.uid }) { p ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AstronautAvatar(
                            colorId = p.colorId,
                            hatId = p.hatId,
                            skinId = p.skinId,
                            petId = p.petId,
                            accessoryId = p.accessoryId,
                            size = 82.dp
                        )
                        Text(p.name, style = MaterialTheme.typography.titleMedium, color = accent)
                    }
                }
            }

            if (isImpostor && spotlightPlayers.size > 1) {
                Text(
                    text = "Your fellow Impostors are shown above.",
                    style = MaterialTheme.typography.labelMedium,
                    color = ImpostorCrimson
                )
            } else if (!isImpostor) {
                Text(
                    text = "There ${if (room.impostorCount == 1L) "is 1 Impostor" else "are ${room.impostorCount} Impostors"} among us.",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanPlasma
                )
            }
        }
    }
}

@Composable
fun VictoryScreen(
    room: GameRoom,
    players: List<RoomPlayer>,
    secretRole: SecretRole?,
    currentUserId: String,
    onPlayAgain: () -> Unit,
    onLeaveToMenu: () -> Unit
) {
    BackHandler { onLeaveToMenu() }

    val crewWon = room.winnerTeamEnum == WinnerTeam.CREWMATES
    val myRole = secretRole?.roleEnum ?: PlayerRole.CREWMATE
    val iWon = (crewWon && myRole == PlayerRole.CREWMATE) || (!crewWon && myRole == PlayerRole.IMPOSTOR)
    val accent = if (crewWon) CyanPlasma else ImpostorCrimson
    val isHost = room.hostId == currentUserId

    val winners = if (crewWon) {
        players.filter { it.name !in room.revealedImpostorNames }
    } else {
        players.filter { it.name in room.revealedImpostorNames }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(accent.copy(alpha = 0.25f), VoidDeepSpace))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (iWon) "VICTORY" else "DEFEAT",
                style = MaterialTheme.typography.displayLarge,
                color = accent
            )
            Text(
                text = if (crewWon) "CREWMATES WIN" else "IMPOSTORS WIN",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Text(
                text = room.winReason,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(winners, key = { it.uid }) { p ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AstronautAvatar(
                            colorId = p.colorId,
                            hatId = p.hatId,
                            skinId = p.skinId,
                            petId = p.petId,
                            accessoryId = p.accessoryId,
                            moving = true,
                            size = 72.dp
                        )
                        Text(p.name, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, VoidOutline, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = VoidCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Match Summary", style = MaterialTheme.typography.titleMedium, color = CyanPlasma)
                    Text(
                        "Impostors: ${room.revealedImpostorNames.joinToString(", ").ifBlank { "Unknown" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ImpostorCrimson
                    )
                    Text(
                        "Tasks Completed: ${room.totalTasksCompleted} / ${room.totalTasksRequired}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Map: ${room.mapEnum.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isHost) {
                    Button(
                        onClick = onPlayAgain,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("play_again_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPlasma, contentColor = VoidDeepSpace)
                    ) {
                        Text("Return to Lobby")
                    }
                }
                OutlinedButton(
                    onClick = onLeaveToMenu,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("leave_after_match_button")
                ) {
                    Text("Main Menu")
                }
            }
        }
    }
}
