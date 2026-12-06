package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.MapTaskNode
import com.example.model.SabotageRepairNode
import com.example.model.SabotageType
import com.example.model.TaskCategory
import com.example.ui.theme.CrewEmerald
import com.example.ui.theme.CyanPlasma
import com.example.ui.theme.ImpostorCrimson
import com.example.ui.theme.NebulaViolet
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.VoidCard
import com.example.ui.theme.VoidDeepSpace
import com.example.ui.theme.VoidOutline
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun TaskMinigameDialog(
    task: MapTaskNode,
    onComplete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VoidCard,
        title = {
            Column {
                Text(task.title, style = MaterialTheme.typography.titleLarge, color = CyanPlasma)
                Text(task.category.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            when (task.category) {
                TaskCategory.ELECTRICAL -> WiringMinigame(onComplete)
                TaskCategory.NAVIGATION -> NavigationMinigame(onComplete)
                TaskCategory.REACTOR -> ReactorSequenceMinigame(onComplete)
                TaskCategory.COMMUNICATIONS -> CommsUploadMinigame(onComplete)
                TaskCategory.STORAGE -> FuelCanisterMinigame(onComplete)
                TaskCategory.ADMIN -> SwipeKeycardMinigame(onComplete)
                TaskCategory.ENGINE -> AlignEngineMinigame(onComplete)
                TaskCategory.MEDICAL -> MedScanMinigame(onComplete)
                TaskCategory.WEAPONS -> AsteroidsMinigame(onComplete)
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun WiringMinigame(onComplete: () -> Unit) {
    val wireColors = listOf(ImpostorCrimson, CyanPlasma, ReactorAmber, NebulaViolet)
    val rightOrder = remember { listOf(2, 0, 3, 1) }
    var selectedLeft by remember { mutableStateOf<Int?>(null) }
    val matched = remember { mutableStateListOf<Int>() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Match each left terminal to its same-color right terminal.", style = MaterialTheme.typography.bodySmall)
        for (row in 0 until 4) {
            val rightIdx = rightOrder[row]
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(wireColors[row])
                        .border(if (selectedLeft == row) 3.dp else 1.dp, Color.White, RoundedCornerShape(10.dp))
                        .clickable(enabled = row !in matched) { selectedLeft = row },
                    contentAlignment = Alignment.Center
                ) {
                    if (row in matched) Text("OK", color = VoidDeepSpace, style = MaterialTheme.typography.labelSmall)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .padding(horizontal = 8.dp)
                        .background(if (row in matched) wireColors[row] else VoidOutline)
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(wireColors[rightIdx])
                        .border(1.dp, Color.White, RoundedCornerShape(10.dp))
                        .clickable(enabled = rightIdx !in matched) {
                            if (selectedLeft == rightIdx) {
                                matched.add(rightIdx)
                                selectedLeft = null
                                if (matched.size == 4) onComplete()
                            } else {
                                selectedLeft = null
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (rightIdx in matched) Text("OK", color = VoidDeepSpace, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun NavigationMinigame(onComplete: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val labels = listOf("Alpha Beacon", "Nebula Gate", "Orbit Vector", "Docking Lock")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Engage navigation waypoints in sequence (${step}/4):", style = MaterialTheme.typography.bodySmall)
        labels.forEachIndexed { idx, label ->
            Button(
                onClick = {
                    if (idx == step) {
                        step++
                        if (step >= 4) onComplete()
                    }
                },
                enabled = idx >= step,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (idx < step) CrewEmerald else if (idx == step) CyanPlasma else VoidDeepSpace,
                    contentColor = if (idx <= step) VoidDeepSpace else Color.White
                )
            ) {
                Text(if (idx < step) "$label - LOCKED" else label)
            }
        }
    }
}

@Composable
private fun ReactorSequenceMinigame(onComplete: () -> Unit) {
    val sequence = remember { List(4) { Random.nextInt(9) } }
    var showingIndex by remember { mutableIntStateOf(-1) }
    var userStep by remember { mutableIntStateOf(0) }
    var replayTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(replayTrigger) {
        userStep = 0
        for (i in sequence.indices) {
            delay(350)
            showingIndex = sequence[i]
            delay(450)
            showingIndex = -1
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Repeat the 4-pulse reactor sequence (${userStep}/4):", style = MaterialTheme.typography.bodySmall)
        for (r in 0 until 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in 0 until 3) {
                    val idx = r * 3 + c
                    val lit = showingIndex == idx
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (lit) CyanPlasma else VoidDeepSpace)
                            .border(1.5.dp, CyanPlasma.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .clickable(enabled = showingIndex == -1) {
                                if (sequence[userStep] == idx) {
                                    userStep++
                                    if (userStep >= sequence.size) onComplete()
                                } else {
                                    replayTrigger++
                                }
                            }
                    )
                }
            }
        }
        TextButton(onClick = { replayTrigger++ }) { Text("Replay Pattern", color = ReactorAmber) }
    }
}

@Composable
private fun CommsUploadMinigame(onComplete: () -> Unit) {
    var progress by remember { mutableFloatStateOf(0f) }
    var uploading by remember { mutableStateOf(false) }

    LaunchedEffect(uploading) {
        while (uploading && progress < 1f) {
            delay(80)
            progress = (progress + 0.05f).coerceAtMost(1f)
            if (progress >= 1f) onComplete()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Transmit ship telemetry packet to Orbital Command:", style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)),
            color = CrewEmerald,
            trackColor = VoidDeepSpace
        )
        Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, color = CyanPlasma)
        Button(
            onClick = { uploading = true },
            enabled = !uploading,
            colors = ButtonDefaults.buttonColors(containerColor = CyanPlasma, contentColor = VoidDeepSpace)
        ) {
            Text(if (uploading) "Uploading..." else "Start Upload")
        }
    }
}

@Composable
private fun FuelCanisterMinigame(onComplete: () -> Unit) {
    var level by remember { mutableFloatStateOf(0f) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Pump plasma fuel until the tank reaches 100%:", style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(
            progress = { level },
            modifier = Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)),
            color = ReactorAmber,
            trackColor = VoidDeepSpace
        )
        Button(
            onClick = {
                level = (level + 0.25f).coerceAtMost(1f)
                if (level >= 1f) onComplete()
            },
            colors = ButtonDefaults.buttonColors(containerColor = ReactorAmber, contentColor = VoidDeepSpace)
        ) {
            Text("Pump Fuel (+25%)")
        }
    }
}

@Composable
private fun SwipeKeycardMinigame(onComplete: () -> Unit) {
    var slidePos by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("Slide the keycard smoothly to the right end.") }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(status, style = MaterialTheme.typography.bodySmall, color = CyanPlasma)
        Slider(
            value = slidePos,
            onValueChange = {
                slidePos = it
                if (it >= 0.95f) {
                    status = "Keycard Accepted!"
                    onComplete()
                }
            }
        )
    }
}

@Composable
private fun AlignEngineMinigame(onComplete: () -> Unit) {
    var angle by remember { mutableFloatStateOf(-28f) }
    val aligned = abs(angle) <= 3.5f
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Center the thruster gimbal to 0°:", style = MaterialTheme.typography.bodySmall)
        Text("${angle.toInt()}°", style = MaterialTheme.typography.headlineMedium, color = if (aligned) CrewEmerald else ReactorAmber)
        Slider(value = angle, onValueChange = { angle = it }, valueRange = -45f..45f)
        Button(
            onClick = onComplete,
            enabled = aligned,
            colors = ButtonDefaults.buttonColors(containerColor = CrewEmerald, contentColor = VoidDeepSpace)
        ) {
            Text(if (aligned) "Lock Alignment" else "Center Gimbal First")
        }
    }
}

@Composable
private fun MedScanMinigame(onComplete: () -> Unit) {
    var scanProgress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (scanProgress < 1f) {
            delay(75)
            scanProgress = (scanProgress + 0.03f).coerceAtMost(1f)
        }
        onComplete()
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Running MedBay Bio-Scan...", style = MaterialTheme.typography.titleMedium, color = CrewEmerald)
        LinearProgressIndicator(
            progress = { scanProgress },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)),
            color = CrewEmerald,
            trackColor = VoidDeepSpace
        )
        Text("Blood Type: O-Void • Vital Signs: Nominal", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun AsteroidsMinigame(onComplete: () -> Unit) {
    var remaining by remember { mutableIntStateOf(5) }
    var targetX by remember { mutableFloatStateOf(0.5f) }
    var targetY by remember { mutableFloatStateOf(0.5f) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Destroy $remaining incoming asteroids:", style = MaterialTheme.typography.bodySmall)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(VoidDeepSpace)
                .border(1.dp, CrewEmerald.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = (targetX * 190).dp, top = (targetY * 110).dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ReactorAmber)
                    .border(2.dp, ImpostorCrimson, CircleShape)
                    .clickable {
                        remaining--
                        if (remaining <= 0) {
                            onComplete()
                        } else {
                            targetX = Random.nextFloat().coerceIn(0.05f, 0.85f)
                            targetY = Random.nextFloat().coerceIn(0.05f, 0.85f)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("HIT", style = MaterialTheme.typography.labelSmall, color = VoidDeepSpace)
            }
        }
    }
}

@Composable
fun SabotageRepairDialog(
    node: SabotageRepairNode,
    onRepaired: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VoidCard,
        title = {
            Text("Repair: ${node.label}", style = MaterialTheme.typography.titleLarge, color = ImpostorCrimson)
        },
        text = {
            when (node.sabotageType) {
                SabotageType.LIGHTS -> {
                    val switches = remember { mutableStateListOf(false, true, false, false, true) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Turn ON all 5 electrical breakers:", style = MaterialTheme.typography.bodySmall)
                        switches.forEachIndexed { idx, on ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Breaker #${idx + 1}", color = if (on) CrewEmerald else Color.White)
                                Switch(
                                    checked = on,
                                    onCheckedChange = {
                                        switches[idx] = it
                                        if (switches.all { s -> s }) onRepaired()
                                    }
                                )
                            }
                        }
                    }
                }
                SabotageType.REACTOR -> {
                    var holdPct by remember { mutableFloatStateOf(0f) }
                    LaunchedEffect(holdPct) {
                        if (holdPct > 0f && holdPct < 1f) {
                            delay(80)
                            holdPct = (holdPct + 0.1f).coerceAtMost(1f)
                            if (holdPct >= 1f) onRepaired()
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Activate palm stabilizer to cool Reactor Core:", style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(
                            progress = { holdPct },
                            modifier = Modifier.fillMaxWidth().height(12.dp),
                            color = CyanPlasma
                        )
                        Button(
                            onClick = { holdPct = 0.1f },
                            colors = ButtonDefaults.buttonColors(containerColor = ImpostorCrimson, contentColor = Color.White)
                        ) { Text("Stabilize Reactor") }
                    }
                }
                SabotageType.OXYGEN -> {
                    val code = remember { "${Random.nextInt(1000, 9999)}" }
                    var entered by remember { mutableStateOf("") }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Emergency Code: $code", style = MaterialTheme.typography.titleLarge, color = ReactorAmber)
                        Text("Entered: $entered", style = MaterialTheme.typography.titleMedium, color = CyanPlasma)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (d in 0..4) {
                                OutlinedButton(onClick = {
                                    entered += d.toString()
                                    if (entered == code) onRepaired()
                                    else if (entered.length >= 4) entered = ""
                                }, modifier = Modifier.weight(1f)) { Text("$d") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (d in 5..9) {
                                OutlinedButton(onClick = {
                                    entered += d.toString()
                                    if (entered == code) onRepaired()
                                    else if (entered.length >= 4) entered = ""
                                }, modifier = Modifier.weight(1f)) { Text("$d") }
                            }
                        }
                    }
                }
                SabotageType.COMMS -> {
                    val target = remember { 0.72f }
                    var freq by remember { mutableFloatStateOf(0.25f) }
                    val matched = abs(freq - target) < 0.06f
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Tune radio dial to match the green carrier wave:", style = MaterialTheme.typography.bodySmall)
                        Canvas(modifier = Modifier.fillMaxWidth().height(70.dp).background(VoidDeepSpace)) {
                            for (x in 0 until size.width.toInt() step 6) {
                                val t = x / size.width
                                val yTarget = size.height / 2f + sin(t * 2f * PI.toFloat() * (2f + target * 5f)) * 22f
                                val yMine = size.height / 2f + sin(t * 2f * PI.toFloat() * (2f + freq * 5f)) * 22f
                                drawCircle(CrewEmerald.copy(alpha = 0.6f), 2f, Offset(x.toFloat(), yTarget))
                                drawCircle(CyanPlasma, 2f, Offset(x.toFloat(), yMine))
                            }
                        }
                        Slider(value = freq, onValueChange = { freq = it })
                        Button(
                            onClick = onRepaired,
                            enabled = matched,
                            colors = ButtonDefaults.buttonColors(containerColor = CrewEmerald, contentColor = VoidDeepSpace)
                        ) { Text(if (matched) "Restore Comms" else "Keep Tuning") }
                    }
                }
                SabotageType.NONE -> {}
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
