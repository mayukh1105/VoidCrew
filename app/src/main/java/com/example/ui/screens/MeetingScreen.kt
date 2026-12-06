package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ChatChannel
import com.example.model.ChatMessage
import com.example.model.CosmeticsCatalog
import com.example.model.GameRoom
import com.example.model.MeetingStage
import com.example.model.PlayerRole
import com.example.model.RoomPlayer
import com.example.model.SecretRole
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
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun MeetingScreen(
    room: GameRoom,
    players: List<RoomPlayer>,
    messages: List<ChatMessage>,
    secretRole: SecretRole?,
    currentUserId: String,
    onVote: (String) -> Unit,
    onSendChat: (String, Boolean) -> Unit
) {
    BackHandler { /* Stay in meeting screen until voting finishes */ }

    val me = players.firstOrNull { it.uid == currentUserId }
    val amAlive = me?.alive == true
    val amImpostor = secretRole?.roleEnum == PlayerRole.IMPOSTOR
    val stage = room.meetingStageEnum

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(room.meetingDeadlineMs) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
    }
    val secondsLeft = ((room.meetingDeadlineMs - nowMs) / 1000L).coerceAtLeast(0L)

    var selectedTarget by remember { mutableStateOf<String?>(null) }
    var chatInput by remember { mutableStateOf("") }

    // Filter out GHOST channel for living players; ghosts see both MEETING and GHOST channels
    val visibleMessages = remember(messages, amAlive) {
        messages.filter { msg ->
            when (msg.channelEnum) {
                ChatChannel.MEETING -> true
                ChatChannel.GHOST -> !amAlive
                ChatChannel.LOBBY -> false
            }
        }
    }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val quickPresets = if (amAlive) {
        listOf("Where was the body?", "Who is sus?", "I was doing tasks", "Skip vote!", "Self report?")
    } else {
        listOf("Watch out!", "I finished my tasks", "They are lying!")
    }

    val bannerTitle = if (room.meetingReason == "BODY_REPORT") "BODY REPORTED" else "EMERGENCY MEETING"
    val callerName = players.firstOrNull { it.uid == room.meetingCallerId }?.name ?: "Crewmate"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidDeepSpace)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .widthIn(max = 860.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Meeting Header
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, if (room.meetingReason == "BODY_REPORT") ImpostorCrimson else ReactorAmber, RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = VoidCard)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = if (room.meetingReason == "BODY_REPORT") ImpostorCrimson else ReactorAmber,
                        modifier = Modifier.size(28.dp)
                    )
                    Column {
                        Text(bannerTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            text = if (stage == MeetingStage.RESULTS) room.ejectionMessage else "Called by $callerName • ${stage.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanPlasma
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(VoidDeepSpace)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("${secondsLeft}s", style = MaterialTheme.typography.titleMedium, color = ReactorAmber)
                }
            }
        }

        // Player Voting Grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 158.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(0.52f)
        ) {
            items(players, key = { it.uid }) { p ->
                val isSelected = selectedTarget == p.uid
                val alreadyVotedForThis = me?.votedFor == p.uid
                val canVoteTarget = amAlive && stage == MeetingStage.VOTING && p.alive && me?.votedFor.isNullOrBlank()
                val showImpostorTag = amImpostor && (p.uid in secretRole?.impostorUids.orEmpty())
                val votersForThis = if (stage == MeetingStage.RESULTS) {
                    players.filter { it.alive && it.votedFor == p.uid }
                } else emptyList()

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isSelected || alreadyVotedForThis) 2.dp else 1.dp,
                            color = when {
                                !p.alive -> Color.DarkGray
                                alreadyVotedForThis -> CrewEmerald
                                isSelected -> CyanPlasma
                                showImpostorTag -> ImpostorCrimson
                                else -> VoidOutline
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(enabled = canVoteTarget) { selectedTarget = p.uid },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = if (p.alive) VoidCardElevated else VoidCard.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AstronautAvatar(
                                colorId = p.colorId,
                                hatId = p.hatId,
                                skinId = p.skinId,
                                alive = p.alive,
                                size = 38.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (showImpostorTag) ImpostorCrimson else if (p.alive) Color.White else Color.Gray,
                                    maxLines = 1
                                )
                                Text(
                                    text = when {
                                        !p.alive -> "ELIMINATED"
                                        p.votedFor.isNotBlank() -> "I VOTED"
                                        else -> "ALIVE"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (p.votedFor.isNotBlank()) CrewEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Vote confirmation button on selected suspect
                        if (isSelected && canVoteTarget) {
                            Button(
                                onClick = {
                                    onVote(p.uid)
                                    selectedTarget = null
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .testTag("confirm_vote_${p.uid}"),
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CrewEmerald, contentColor = VoidDeepSpace)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Confirm Vote", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        // Vote tally pips during RESULTS
                        if (votersForThis.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                votersForThis.forEach { voter ->
                                    val pipColor = if (room.anonymousVoting) Color.LightGray else CosmeticsCatalog.colorById(voter.colorId).primary
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(pipColor)
                                            .border(1.dp, Color.White, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Skip Vote / Voting Status Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (amAlive && stage == MeetingStage.VOTING && me?.votedFor.isNullOrBlank()) {
                Button(
                    onClick = { onVote("SKIP") },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("skip_vote_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NebulaViolet, contentColor = Color.White)
                ) {
                    Icon(Icons.Filled.SkipNext, contentDescription = null)
                    Text(" Skip Vote", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VoidCard)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.HowToVote, contentDescription = null, tint = CyanPlasma, modifier = Modifier.size(18.dp))
                        Text(
                            text = when {
                                !amAlive -> "Eliminated Ghosts cannot vote (Ghost Chat active)"
                                stage == MeetingStage.DISCUSSION -> "Discussion phase — gather evidence before voting"
                                stage == MeetingStage.RESULTS -> room.ejectionMessage
                                !me?.votedFor.isNullOrBlank() -> "Vote locked in. Waiting for remaining crew..."
                                else -> "Select a crewmate or skip"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPlasma
                        )
                    }
                }
            }
        }

        // Meeting / Ghost Chat Panel
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
                .border(1.dp, if (amAlive) VoidOutline else NebulaViolet, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = VoidCard)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(visibleMessages, key = { it.id }) { msg ->
                        val isGhostMsg = msg.channelEnum == ChatChannel.GHOST
                        val senderColor = CosmeticsCatalog.colorById(msg.senderColorId).primary
                        val ts = msg.createdAt?.toDate()?.let { timeFormat.format(it) } ?: "--:--"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ts, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            if (isGhostMsg) {
                                Text("[GHOST]", style = MaterialTheme.typography.labelSmall, color = NebulaViolet)
                            }
                            Text(msg.senderName + ":", style = MaterialTheme.typography.labelLarge, color = senderColor)
                            Text(msg.text, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickPresets) { preset ->
                        OutlinedButton(
                            onClick = { onSendChat(preset, true) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(preset, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = chatInput,
                        onValueChange = { chatInput = it.take(250) },
                        placeholder = { Text(if (amAlive) "Discuss with living crew..." else "Ghost-only chat...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meeting_chat_input")
                    )
                    IconButton(
                        onClick = {
                            if (chatInput.isNotBlank()) {
                                onSendChat(chatInput, false)
                                chatInput = ""
                            }
                        },
                        modifier = Modifier.testTag("send_meeting_chat_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = CyanPlasma)
                    }
                }
            }
        }
    }
}
