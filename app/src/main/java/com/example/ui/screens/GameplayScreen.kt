package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BodyReport
import com.example.model.GameRoom
import com.example.model.MapCatalog
import com.example.model.MapTaskNode
import com.example.model.PlayerRole
import com.example.model.RoomPlayer
import com.example.model.SabotageRepairNode
import com.example.model.SabotageType
import com.example.model.SecretRole
import com.example.ui.components.SabotageRepairDialog
import com.example.ui.components.TaskMinigameDialog
import com.example.ui.components.drawAstronaut
import com.example.ui.components.drawEliminatedBody
import com.example.ui.theme.CrewEmerald
import com.example.ui.theme.CyanPlasma
import com.example.ui.theme.ImpostorCrimson
import com.example.ui.theme.NebulaViolet
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.VoidCard
import com.example.ui.theme.VoidDeepSpace
import com.example.ui.theme.VoidOutline
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun GameplayScreen(
    room: GameRoom,
    players: List<RoomPlayer>,
    secretRole: SecretRole?,
    bodies: List<BodyReport>,
    currentUserId: String,
    activeTaskNode: MapTaskNode?,
    activeSabotageNode: SabotageRepairNode?,
    showSecurityModal: Boolean,
    showSabotageMenu: Boolean,
    showMinimapModal: Boolean,
    onMove: (Float, Float, Float) -> Unit,
    onOpenTask: (MapTaskNode) -> Unit,
    onCloseTask: () -> Unit,
    onCompleteTask: () -> Unit,
    onEliminate: (RoomPlayer) -> Unit,
    onToggleVent: (Float, Float, Boolean) -> Unit,
    onOpenSabotageMenu: (Boolean) -> Unit,
    onTriggerSabotage: (SabotageType) -> Unit,
    onToggleDoor: (String) -> Unit,
    onOpenSabotageRepair: (SabotageRepairNode?) -> Unit,
    onCompleteSabotageRepair: () -> Unit,
    onCallEmergency: () -> Unit,
    onReportBody: (BodyReport) -> Unit,
    onToggleSecurity: (Boolean) -> Unit,
    onToggleMinimap: (Boolean) -> Unit,
    onLeaveGame: () -> Unit
) {
    BackHandler { onToggleMinimap(!showMinimapModal) }

    val mapDef = remember(room.mapId) { MapCatalog.getMap(room.mapEnum) }
    val me = players.firstOrNull { it.uid == currentUserId }
    val isImpostor = secretRole?.roleEnum == PlayerRole.IMPOSTOR
    val amAlive = me?.alive == true

    // Smooth local input state (joystick + desktop keyboard WASD/Arrows)
    var joyDx by remember { mutableFloatStateOf(0f) }
    var joyDy by remember { mutableFloatStateOf(0f) }
    val heldKeys = remember { mutableSetOf<Key>() }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(32L)
            var kx = 0f
            var ky = 0f
            if (Key.A in heldKeys || Key.DirectionLeft in heldKeys) kx -= 1f
            if (Key.D in heldKeys || Key.DirectionRight in heldKeys) kx += 1f
            if (Key.W in heldKeys || Key.DirectionUp in heldKeys) ky -= 1f
            if (Key.S in heldKeys || Key.DirectionDown in heldKeys) ky += 1f
            val dx = if (kx != 0f || ky != 0f) kx else joyDx
            val dy = if (kx != 0f || ky != 0f) ky else joyDy
            val len = hypot(dx, dy)
            if (len > 0.05f) {
                onMove(dx / len.coerceAtLeast(1f), dy / len.coerceAtLeast(1f), 0.032f)
            } else {
                onMove(0f, 0f, 0.032f)
            }
        }
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(250L)
        }
    }

    val myX = me?.posX?.toFloat() ?: mapDef.spawnX
    val myY = me?.posY?.toFloat() ?: mapDef.spawnY

    val assignedTasks = remember(secretRole, mapDef) {
        val ids = secretRole?.assignedTaskIds.orEmpty()
        mapDef.tasks.filter { it.id in ids }
    }
    val completedIds = secretRole?.completedTaskIds.orEmpty()

    val nearbyTask = assignedTasks.firstOrNull {
        it.id !in completedIds && hypot(it.x - myX, it.y - myY) < 88f
    }
    val nearbyRepair = if (room.sabotageEnum != SabotageType.NONE && amAlive) {
        mapDef.sabotageNodes.firstOrNull {
            it.sabotageType == room.sabotageEnum &&
                (room.sabotageRepairStage.toInt() and it.stageBit) == 0 &&
                hypot(it.x - myX, it.y - myY) < 92f
        }
    } else null
    val nearbyBody = if (amAlive) {
        bodies.firstOrNull { !it.reported && hypot(it.posX.toFloat() - myX, it.posY.toFloat() - myY) < 105f }
    } else null
    val nearEmergency = amAlive &&
        me != null &&
        me.emergencyMeetingsUsed < room.emergencyMeetingsLimit &&
        room.sabotageEnum == SabotageType.NONE &&
        hypot(mapDef.emergencyButtonX - myX, mapDef.emergencyButtonY - myY) < 95f
    val nearSecurity = amAlive && hypot(mapDef.securityMonitorX - myX, mapDef.securityMonitorY - myY) < 90f

    // Impostor targets & vents
    val nearbyVictim = if (isImpostor && amAlive && me?.inVent == false) {
        players.firstOrNull { p ->
            p.uid != currentUserId &&
                p.alive &&
                p.uid !in secretRole?.impostorUids.orEmpty() &&
                hypot(p.posX.toFloat() - myX, p.posY.toFloat() - myY) < 96f
        }
    } else null
    val killCdRemainingSec = if (isImpostor && me != null) {
        val elapsed = (nowMs - me.lastKillAtMs) / 1000L
        (room.killCooldownSeconds - elapsed).coerceAtLeast(0L)
    } else 0L
    val nearbyVent = if (isImpostor && amAlive) {
        mapDef.vents.firstOrNull { hypot(it.x - myX, it.y - myY) < 82f }
    } else null

    val commsSabotaged = room.sabotageEnum == SabotageType.COMMS
    val lightsSabotaged = room.sabotageEnum == SabotageType.LIGHTS && !isImpostor && amAlive
    val visionScale = if (isImpostor) room.impostorVision.toFloat() else room.crewmateVision.toFloat()
    val visionRadiusFactor = when {
        !amAlive -> 1.8f
        lightsSabotaged -> 0.24f
        else -> (0.55f * visionScale).coerceIn(0.32f, 1.35f)
    }

    val textMeasurer = rememberTextMeasurer()
    var showTaskList by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(mapDef.backdropColor)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                val pressed = ev.type == KeyEventType.KeyDown
                val released = ev.type == KeyEventType.KeyUp
                when (ev.key) {
                    Key.W, Key.A, Key.S, Key.D,
                    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> {
                        if (pressed) heldKeys.add(ev.key) else if (released) heldKeys.remove(ev.key)
                        true
                    }
                    else -> false
                }
            }
    ) {
        // 2D Top-Down Map & Entities Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val camX = size.width / 2f - myX
            val camY = size.height / 2f - myY

            // Corridors
            mapDef.corridors.forEach { c ->
                drawRect(
                    color = mapDef.corridorColor,
                    topLeft = Offset(c.x + camX, c.y + camY),
                    size = Size(c.width, c.height)
                )
            }

            // Rooms
            mapDef.rooms.forEach { r ->
                val rx = r.x + camX
                val ry = r.y + camY
                drawRoundRect(
                    color = r.floorColor,
                    topLeft = Offset(rx, ry),
                    size = Size(r.width, r.height),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                drawRoundRect(
                    color = if (r.id in room.closedDoors) ImpostorCrimson else r.accentColor.copy(alpha = 0.45f),
                    topLeft = Offset(rx, ry),
                    size = Size(r.width, r.height),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = if (r.id in room.closedDoors) 6f else 3f)
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = r.name.uppercase(),
                    topLeft = Offset(rx + 12f, ry + 10f),
                    style = TextStyle(color = r.accentColor.copy(alpha = 0.7f), fontSize = 11.sp)
                )
            }

            // Vents
            mapDef.vents.forEach { v ->
                drawRoundRect(
                    color = Color(0xFF334155),
                    topLeft = Offset(v.x + camX - 16f, v.y + camY - 12f),
                    size = Size(32f, 24f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = if (isImpostor) ImpostorCrimson.copy(alpha = 0.7f) else Color(0xFF64748B),
                    topLeft = Offset(v.x + camX - 16f, v.y + camY - 12f),
                    size = Size(32f, 24f),
                    cornerRadius = CornerRadius(5f, 5f),
                    style = Stroke(width = 2f)
                )
            }

            // Emergency Button Table & Security Monitor
            drawCircle(
                color = ReactorAmber.copy(alpha = 0.25f),
                radius = 30f,
                center = Offset(mapDef.emergencyButtonX + camX, mapDef.emergencyButtonY + camY)
            )
            drawCircle(
                color = ImpostorCrimson,
                radius = 14f,
                center = Offset(mapDef.emergencyButtonX + camX, mapDef.emergencyButtonY + camY)
            )
            drawRoundRect(
                color = CyanPlasma.copy(alpha = 0.85f),
                topLeft = Offset(mapDef.securityMonitorX + camX - 16f, mapDef.securityMonitorY + camY - 14f),
                size = Size(32f, 28f),
                cornerRadius = CornerRadius(6f)
            )

            // Assigned Task Beacons
            if (!commsSabotaged) {
                assignedTasks.forEach { t ->
                    val done = t.id in completedIds
                    val col = if (done) CrewEmerald.copy(alpha = 0.4f) else ReactorAmber
                    drawCircle(col.copy(alpha = 0.25f), 26f, Offset(t.x + camX, t.y + camY))
                    drawCircle(col, 11f, Offset(t.x + camX, t.y + camY))
                }
            }

            // Active Sabotage Repair Beacons
            if (room.sabotageEnum != SabotageType.NONE) {
                mapDef.sabotageNodes.filter {
                    it.sabotageType == room.sabotageEnum && (room.sabotageRepairStage.toInt() and it.stageBit) == 0
                }.forEach { node ->
                    drawCircle(ImpostorCrimson.copy(alpha = 0.35f), 32f, Offset(node.x + camX, node.y + camY))
                    drawCircle(ImpostorCrimson, 14f, Offset(node.x + camX, node.y + camY))
                }
            }

            // Eliminated Bodies
            bodies.filter { !it.reported }.forEach { b ->
                drawEliminatedBody(
                    center = Offset(b.posX.toFloat() + camX, b.posY.toFloat() + camY),
                    radius = 22f,
                    colorId = b.colorId
                )
            }

            // Players (hide ghosts from living players; hide vented impostors)
            players.forEach { p ->
                val visible = when {
                    p.uid == currentUserId -> true
                    p.inVent -> false
                    !p.alive && amAlive -> false
                    else -> hypot(p.posX.toFloat() - myX, p.posY.toFloat() - myY) <= size.minDimension * visionRadiusFactor * 1.15f
                }
                if (visible && !p.inVent) {
                    val px = p.posX.toFloat() + camX
                    val py = p.posY.toFloat() + camY
                    drawAstronaut(
                        center = Offset(px, py),
                        radius = 24f,
                        colorId = p.colorId,
                        hatId = p.hatId,
                        skinId = p.skinId,
                        petId = p.petId,
                        accessoryId = p.accessoryId,
                        alive = p.alive,
                        moving = p.moving,
                        facingRight = p.facingRight,
                        walkPhase = (nowMs % 420L) / 420f * 6.28f
                    )
                    val labelColor = if (isImpostor && p.uid in secretRole?.impostorUids.orEmpty()) ImpostorCrimson else Color.White
                    drawText(
                        textMeasurer = textMeasurer,
                        text = p.name,
                        topLeft = Offset(px - 28f, py - 46f),
                        style = TextStyle(color = labelColor, fontSize = 11.sp)
                    )
                }
            }

            // Vision Fog Overlay
            val clearRadius = size.minDimension * visionRadiusFactor
            drawRect(
                brush = Brush.radialGradient(
                    0.0f to Color.Transparent,
                    0.75f to Color.Transparent,
                    1.0f to Color(0xEE04060E),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = clearRadius
                ),
                size = size
            )

            // Critical Sabotage Red Alert Tint
            if (room.sabotageEnum.isCritical) {
                val pulseAlpha = if ((nowMs / 500L) % 2L == 0L) 0.20f else 0.06f
                drawRect(color = ImpostorCrimson.copy(alpha = pulseAlpha), size = size)
            }
        }

        // TOP HUD: Task Bar & Sabotage Banner & Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Task Bar
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .border(1.dp, VoidOutline, RoundedCornerShape(14.dp))
                        .clickable { showTaskList = !showTaskList },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = VoidCard.copy(alpha = 0.88f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (commsSabotaged) "COMMS JAMMED" else "TOTAL TASKS",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (commsSabotaged) ImpostorCrimson else CrewEmerald
                            )
                            Text(
                                text = if (isImpostor) "IMPOSTOR" else if (!amAlive) "GHOST" else "CREWMATE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isImpostor) ImpostorCrimson else CyanPlasma
                            )
                        }
                        val progress = if (commsSabotaged || room.totalTasksRequired <= 0L) 0f
                        else (room.totalTasksCompleted.toFloat() / room.totalTasksRequired.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = CrewEmerald,
                            trackColor = VoidDeepSpace
                        )
                    }
                }

                AnimatedVisibility(visible = showTaskList && !commsSabotaged) {
                    Card(
                        modifier = Modifier.fillMaxWidth(0.75f),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = VoidCard.copy(alpha = 0.82f))
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            assignedTasks.forEach { t ->
                                val done = t.id in completedIds
                                val roomName = mapDef.rooms.firstOrNull { it.id == t.roomId }?.name ?: t.roomId
                                Text(
                                    text = "${if (done) "✓" else "•"} $roomName: ${t.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (done) CrewEmerald else Color.White
                                )
                            }
                        }
                    }
                }

                if (room.sabotageEnum != SabotageType.NONE) {
                    val leftSec = if (room.sabotageEnum.isCritical) {
                        ((room.sabotageDeadlineMs - nowMs) / 1000L).coerceAtLeast(0L)
                    } else null
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ImpostorCrimson.copy(alpha = 0.9f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (leftSec != null) "ALERT: ${room.sabotageEnum.label} (${leftSec}s)" else "SABOTAGE: ${room.sabotageEnum.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = { onToggleMinimap(true) },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(VoidCard.copy(alpha = 0.88f))
                        .testTag("minimap_button")
                ) {
                    Icon(Icons.Filled.Map, contentDescription = "Minimap", tint = CyanPlasma)
                }
                IconButton(
                    onClick = onLeaveGame,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(VoidCard.copy(alpha = 0.88f))
                        .testTag("leave_game_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Leave Match", tint = ImpostorCrimson)
                }
            }
        }

        // BOTTOM CONTROLS: Virtual Joystick (Left) + Action Cluster (Right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // Virtual Joystick
            VirtualJoystick(
                onMove = { dx, dy ->
                    joyDx = dx
                    joyDy = dy
                }
            )

            // Action Buttons Cluster
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (nearSecurity) {
                        HudActionButton(
                            label = "CAMS",
                            color = CyanPlasma,
                            icon = Icons.Filled.Videocam,
                            tag = "security_cams_button",
                            onClick = { onToggleSecurity(true) }
                        )
                    }
                    if (nearEmergency) {
                        HudActionButton(
                            label = "MEETING",
                            color = ReactorAmber,
                            icon = Icons.Filled.Campaign,
                            tag = "emergency_button",
                            onClick = onCallEmergency
                        )
                    }
                    if (nearbyBody != null) {
                        HudActionButton(
                            label = "REPORT",
                            color = ImpostorCrimson,
                            icon = Icons.Filled.Report,
                            tag = "report_body_button",
                            onClick = { onReportBody(nearbyBody) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isImpostor && amAlive) {
                        HudActionButton(
                            label = "SABOTAGE",
                            color = ReactorAmber,
                            icon = Icons.Filled.Warning,
                            tag = "sabotage_button",
                            onClick = { onOpenSabotageMenu(true) }
                        )
                        if (nearbyVent != null) {
                            val inVentNow = me?.inVent == true
                            HudActionButton(
                                label = if (inVentNow) "EXIT VENT" else "VENT",
                                color = NebulaViolet,
                                icon = Icons.Filled.Build,
                                tag = "vent_button",
                                onClick = {
                                    if (!inVentNow) {
                                        onToggleVent(nearbyVent.x, nearbyVent.y, true)
                                    } else {
                                        val nextId = nearbyVent.connectedVentIds.firstOrNull()
                                        val nextVent = mapDef.vents.firstOrNull { it.id == nextId } ?: nearbyVent
                                        onToggleVent(nextVent.x, nextVent.y, false)
                                    }
                                }
                            )
                        }
                        HudActionButton(
                            label = if (killCdRemainingSec > 0L) "${killCdRemainingSec}s" else "KILL",
                            color = if (nearbyVictim != null && killCdRemainingSec == 0L) ImpostorCrimson else Color.Gray,
                            icon = Icons.Filled.Dangerous,
                            tag = "kill_button",
                            enabled = nearbyVictim != null && killCdRemainingSec == 0L,
                            onClick = { nearbyVictim?.let(onEliminate) }
                        )
                    }

                    if (nearbyRepair != null) {
                        HudActionButton(
                            label = "REPAIR",
                            color = ImpostorCrimson,
                            icon = Icons.Filled.Build,
                            tag = "repair_sabotage_button",
                            onClick = { onOpenSabotageRepair(nearbyRepair) }
                        )
                    } else if (nearbyTask != null) {
                        HudActionButton(
                            label = if (isImpostor) "FAKE TASK" else "USE TASK",
                            color = CrewEmerald,
                            icon = Icons.Filled.Build,
                            tag = "use_task_button",
                            onClick = { onOpenTask(nearbyTask) }
                        )
                    }
                }
            }
        }
    }

    // Modals: Task Minigame, Sabotage Repair, Sabotage Picker, Security Cams, Full Minimap
    if (activeTaskNode != null) {
        TaskMinigameDialog(
            task = activeTaskNode,
            onComplete = onCompleteTask,
            onDismiss = onCloseTask
        )
    }

    if (activeSabotageNode != null) {
        SabotageRepairDialog(
            node = activeSabotageNode,
            onRepaired = onCompleteSabotageRepair,
            onDismiss = { onOpenSabotageRepair(null) }
        )
    }

    if (showSabotageMenu && isImpostor) {
        AlertDialog(
            onDismissRequest = { onOpenSabotageMenu(false) },
            containerColor = VoidCard,
            title = { Text("Impostor Sabotage Panel", style = MaterialTheme.typography.titleLarge, color = ImpostorCrimson) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Trigger Ship Sabotage", style = MaterialTheme.typography.labelLarge, color = ReactorAmber)
                    listOf(SabotageType.LIGHTS, SabotageType.REACTOR, SabotageType.OXYGEN, SabotageType.COMMS).forEach { s ->
                        Button(
                            onClick = { onTriggerSabotage(s) },
                            enabled = room.sabotageEnum == SabotageType.NONE,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ImpostorCrimson, contentColor = Color.White)
                        ) {
                            Text(s.label)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Lock / Unlock Room Doors", style = MaterialTheme.typography.labelLarge, color = CyanPlasma)
                    LazyColumn(modifier = Modifier.height(140.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(mapDef.rooms.filter { it.hasDoor }) { r ->
                            val locked = r.id in room.closedDoors
                            OutlinedButton(
                                onClick = { onToggleDoor(r.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (locked) "Unlock ${r.name}" else "Lock ${r.name}")
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { onOpenSabotageMenu(false) }) { Text("Close") }
            }
        )
    }

    if (showSecurityModal) {
        var camIdx by remember { mutableIntStateOf(0) }
        val cam = mapDef.securityCameras[camIdx % mapDef.securityCameras.size]
        val nearbyCamPlayers = players.filter {
            it.alive && !it.inVent && hypot(it.posX.toFloat() - cam.x, it.posY.toFloat() - cam.y) < 230f
        }
        AlertDialog(
            onDismissRequest = { onToggleSecurity(false) },
            containerColor = VoidCard,
            title = { Text("Security Feed: ${cam.label}", color = CyanPlasma) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VoidDeepSpace)
                    ) {
                        nearbyCamPlayers.forEach { p ->
                            val dx = (p.posX.toFloat() - cam.x) * 0.6f + size.width / 2f
                            val dy = (p.posY.toFloat() - cam.y) * 0.6f + size.height / 2f
                            drawAstronaut(
                                center = Offset(dx, dy),
                                radius = 16f,
                                colorId = p.colorId,
                                hatId = p.hatId,
                                skinId = p.skinId,
                                petId = p.petId,
                                accessoryId = p.accessoryId,
                                alive = true,
                                moving = p.moving,
                                facingRight = p.facingRight,
                                walkPhase = 0f
                            )
                        }
                    }
                    Text(
                        text = if (nearbyCamPlayers.isEmpty()) "No movement detected on ${cam.label}."
                        else "Detected: ${nearbyCamPlayers.joinToString { it.name }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrewEmerald
                    )
                    Button(
                        onClick = { camIdx = (camIdx + 1) % mapDef.securityCameras.size },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Next Camera (${camIdx + 1}/${mapDef.securityCameras.size})")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { onToggleSecurity(false) }) { Text("Exit Cams") }
            }
        )
    }

    if (showMinimapModal) {
        AlertDialog(
            onDismissRequest = { onToggleMinimap(false) },
            containerColor = VoidCard,
            title = { Text("${room.mapEnum.displayName} Tactical Map", color = CyanPlasma) },
            text = {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VoidDeepSpace)
                ) {
                    val sx = size.width / mapDef.width
                    val sy = size.height / mapDef.height
                    mapDef.corridors.forEach { c ->
                        drawRect(mapDef.corridorColor, Offset(c.x * sx, c.y * sy), Size(c.width * sx, c.height * sy))
                    }
                    mapDef.rooms.forEach { r ->
                        drawRect(r.floorColor, Offset(r.x * sx, r.y * sy), Size(r.width * sx, r.height * sy))
                        drawRect(r.accentColor, Offset(r.x * sx, r.y * sy), Size(r.width * sx, r.height * sy), style = Stroke(1.5f))
                    }
                    if (!commsSabotaged) {
                        assignedTasks.filter { it.id !in completedIds }.forEach { t ->
                            drawCircle(ReactorAmber, 6f, Offset(t.x * sx, t.y * sy))
                        }
                    }
                    if (room.sabotageEnum != SabotageType.NONE) {
                        mapDef.sabotageNodes.filter { it.sabotageType == room.sabotageEnum }.forEach { n ->
                            drawCircle(ImpostorCrimson, 8f, Offset(n.x * sx, n.y * sy))
                        }
                    }
                    drawCircle(CyanPlasma, 7f, Offset(myX * sx, myY * sy))
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { onToggleMinimap(false) }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadius = 56f

    Box(
        modifier = Modifier
            .size(124.dp)
            .clip(CircleShape)
            .background(VoidCard.copy(alpha = 0.65f))
            .border(2.dp, CyanPlasma.copy(alpha = 0.45f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val dist = hypot(raw.x, raw.y)
                        knobOffset = if (dist > maxRadius) {
                            Offset(raw.x / dist * maxRadius, raw.y / dist * maxRadius)
                        } else raw
                        onMove(knobOffset.x / maxRadius, knobOffset.y / maxRadius)
                    }
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = CyanPlasma.copy(alpha = 0.85f),
                radius = 22.dp.toPx(),
                center = Offset(size.width / 2f + knobOffset.x, size.height / 2f + knobOffset.y)
            )
        }
    }
}

@Composable
private fun HudActionButton(
    label: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) color.copy(alpha = 0.22f) else VoidCard.copy(alpha = 0.5f))
            .border(2.dp, if (enabled) color else Color.DarkGray, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) color else Color.Gray, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (enabled) Color.White else Color.Gray)
    }
}
