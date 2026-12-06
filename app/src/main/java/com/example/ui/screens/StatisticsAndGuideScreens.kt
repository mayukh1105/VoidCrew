package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AudioSettings
import com.example.model.CosmeticsCatalog
import com.example.model.UserProfile
import com.example.ui.theme.CrewEmerald
import com.example.ui.theme.CyanPlasma
import com.example.ui.theme.ImpostorCrimson
import com.example.ui.theme.NebulaViolet
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.VoidCard
import com.example.ui.theme.VoidDeepSpace
import com.example.ui.theme.VoidOutline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    profile: UserProfile,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val totalWins = profile.crewmateWins + profile.impostorWins
    val winRate = if (profile.gamesPlayed > 0) ((totalWins * 100) / profile.gamesPlayed).toInt() else 0
    val minutesPlayed = profile.playtimeSeconds / 60L
    val xpInLevel = CosmeticsCatalog.xpIntoCurrentLevel(profile.xp.toInt())
    val xpMax = CosmeticsCatalog.xpPerLevel()

    Scaffold(
        containerColor = VoidDeepSpace,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Service Record & Stats", style = MaterialTheme.typography.titleLarge) },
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
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, VoidOutline, RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = VoidCard)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${profile.username} • Level ${profile.level}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CyanPlasma
                    )
                    LinearProgressIndicator(
                        progress = { (xpInLevel.toFloat() / xpMax.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = CyanPlasma,
                        trackColor = VoidDeepSpace
                    )
                    Text(
                        text = "${profile.xp} Total XP ($xpInLevel / $xpMax to Level ${profile.level + 1})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.weight(1f)
            ) {
                item { StatCard("Games Played", "${profile.gamesPlayed}", CyanPlasma) }
                item { StatCard("Win Rate", "$winRate%", CrewEmerald) }
                item { StatCard("Crewmate Wins", "${profile.crewmateWins}", CyanPlasma) }
                item { StatCard("Impostor Wins", "${profile.impostorWins}", ImpostorCrimson) }
                item { StatCard("Tasks Completed", "${profile.tasksCompleted}", CrewEmerald) }
                item { StatCard("Eliminations", "${profile.eliminations}", ImpostorCrimson) }
                item { StatCard("Meetings Called", "${profile.meetingsCalled}", ReactorAmber) }
                item { StatCard("Votes Received", "${profile.votesReceived}", NebulaViolet) }
                item { StatCard("Playtime", "${minutesPlayed}m ${profile.playtimeSeconds % 60}s", Color(0xFF38BDF8)) }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, accent: Color) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VoidCard)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HowToPlayScreen(onBack: () -> Unit) {
    BackHandler { onBack() }

    val sections = listOf(
        Triple("Crewmates", CyanPlasma, "Complete all assigned interactive tasks around the ship, repair critical Reactor/O2 sabotages before timers expire, monitor Security cameras, and report fallen crewmates to vote out the Impostors."),
        Triple("Impostors", ImpostorCrimson, "Blend in by faking tasks, travel secretly through vents, sabotage Lights, Comms, Reactor, Oxygen, or lock room doors, and eliminate Crewmates until Impostors equal or outnumber the Crew."),
        Triple("Meetings & Voting", ReactorAmber, "Use the Emergency Button or Report a body to summon a meeting. Discuss in chat (living players cannot see Ghost chat!), then vote to eject a suspect or Skip. Ties result in no ejection."),
        Triple("Ghosts", NebulaViolet, "Eliminated players become Ghosts. You can pass freely through walls and locked doors, finish your remaining Crewmate tasks to help your team win, and chat privately with other Ghosts."),
        Triple("Controls", CrewEmerald, "Move with the bottom-left virtual joystick on touchscreens or WASD / Arrow keys on desktop keyboards. Tap contextual Task, Report, Kill, Vent, Sabotage, and Emergency buttons as you approach targets.")
    )

    Scaffold(
        containerColor = VoidDeepSpace,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("How to Play VoidCrew", style = MaterialTheme.typography.titleLarge) },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(sections.size) { i ->
                val (title, accent, body) = sections[i]
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = VoidCard)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = accent)
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    audioSettings: AudioSettings,
    userEmail: String?,
    isGuestMode: Boolean = false,
    isOnline: Boolean = true,
    hasGoogleSession: Boolean = false,
    onMusicVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onEnterOfflineGuestMode: () -> Unit = {},
    onReturnToGoogleAccount: () -> Unit = {},
    onAuthError: (String) -> Unit = {},
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Scaffold(
        containerColor = VoidDeepSpace,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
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
                .widthIn(max = 640.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, VoidOutline, RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = VoidCard)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Audio Controls", style = MaterialTheme.typography.titleLarge, color = CyanPlasma)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.MusicNote, contentDescription = "Music", tint = CyanPlasma)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Music Volume (${(audioSettings.musicVolume * 100).toInt()}%)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Slider(
                                value = audioSettings.musicVolume,
                                onValueChange = onMusicVolumeChange,
                                colors = SliderDefaults.colors(thumbColor = CyanPlasma, activeTrackColor = CyanPlasma)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "SFX", tint = NebulaViolet)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Sound Effects (${(audioSettings.sfxVolume * 100).toInt()}%)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Slider(
                                value = audioSettings.sfxVolume,
                                onValueChange = onSfxVolumeChange,
                                colors = SliderDefaults.colors(thumbColor = NebulaViolet, activeTrackColor = NebulaViolet)
                            )
                        }
                    }
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, VoidOutline, RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = VoidCard)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Account & Connectivity", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        text = if (isOnline) "Network: Online" else "Network: Offline (No Internet)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isOnline) CrewEmerald else ReactorAmber
                    )
                    if (isGuestMode) {
                        Text(
                            text = if (hasGoogleSession) {
                                "Offline Bot Mode Active • Suits & stats saved locally while Google session is paused."
                            } else {
                                "Guest / Offline Bot Mode • Suits & stats are stored locally on this device."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ReactorAmber
                        )
                        if (hasGoogleSession) {
                            Button(
                                onClick = onReturnToGoogleAccount,
                                enabled = isOnline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("return_google_account_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = CyanPlasma, contentColor = VoidDeepSpace)
                            ) {
                                Text(
                                    if (isOnline) "Return to Google Account" else "Connect to Internet to Resume Online",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        } else if (isOnline) {
                            com.example.data.GoogleSignInButton(
                                onAuthSuccess = {},
                                onAuthError = onAuthError,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                text = "Internet connection required to link or sign in with Google.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("exit_guest_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Text("  Exit Guest / Offline Mode", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Text(
                            text = userEmail ?: "Signed in with Google",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        androidx.compose.material3.OutlinedButton(
                            onClick = onEnterOfflineGuestMode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_offline_mode_button")
                        ) {
                            Text("Switch to Offline Bot Mode", style = MaterialTheme.typography.labelLarge, color = ReactorAmber)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onSignOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ImpostorCrimson, contentColor = Color.White)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Text("  Sign Out", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
