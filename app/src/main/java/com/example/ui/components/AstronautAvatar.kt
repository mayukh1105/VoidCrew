package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CosmeticsCatalog
import kotlin.math.sin

@Composable
fun AstronautAvatar(
    colorId: String,
    hatId: String = "none",
    skinId: String = "standard",
    petId: String = "none",
    accessoryId: String = "none",
    alive: Boolean = true,
    moving: Boolean = false,
    facingRight: Boolean = true,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "astronaut_anim")
    val walkPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "walk_phase"
    )
    val ghostFloat by transition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ghost_float"
    )

    Canvas(modifier = modifier.size(size)) {
        drawAstronaut(
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            radius = this.size.minDimension * 0.34f,
            colorId = colorId,
            hatId = hatId,
            skinId = skinId,
            petId = petId,
            accessoryId = accessoryId,
            alive = alive,
            moving = moving,
            facingRight = facingRight,
            walkPhase = if (moving) walkPhase else 0f,
            floatOffset = if (!alive) ghostFloat else 0f
        )
    }
}

fun DrawScope.drawAstronaut(
    center: Offset,
    radius: Float,
    colorId: String,
    hatId: String,
    skinId: String,
    petId: String,
    accessoryId: String,
    alive: Boolean,
    moving: Boolean,
    facingRight: Boolean,
    walkPhase: Float,
    floatOffset: Float = 0f
) {
    val suit = CosmeticsCatalog.colorById(colorId)
    val alpha = if (alive) 1f else 0.52f
    val dir = if (facingRight) 1f else -1f
    val bob = if (moving && alive) kotlin.math.abs(sin(walkPhase)) * radius * 0.12f else 0f
    val c = Offset(center.x, center.y + floatOffset - bob)

    // Ground shadow
    if (alive) {
        drawOval(
            color = Color.Black.copy(alpha = 0.35f),
            topLeft = Offset(center.x - radius * 0.85f, center.y + radius * 0.92f),
            size = Size(radius * 1.7f, radius * 0.38f)
        )
    }

    // Companion pet trailing behind
    if (petId != "none" && alive) {
        val petX = c.x - dir * radius * 1.35f
        val petY = c.y + radius * 0.55f + sin(walkPhase) * radius * 0.08f
        when (petId) {
            "mini_drone" -> {
                drawCircle(Color(0xFF94A3B8), radius * 0.28f, Offset(petX, petY))
                drawCircle(Color(0xFF00E5FF), radius * 0.13f, Offset(petX + dir * radius * 0.08f, petY))
            }
            "void_slime" -> {
                drawOval(
                    Color(0xFF8B5CF6),
                    Offset(petX - radius * 0.28f, petY - radius * 0.15f),
                    Size(radius * 0.56f, radius * 0.4f)
                )
                drawCircle(Color.White, radius * 0.06f, Offset(petX + dir * radius * 0.08f, petY))
            }
            "astro_pup" -> {
                drawRoundRect(
                    Color(0xFFE2E8F0),
                    Offset(petX - radius * 0.25f, petY - radius * 0.18f),
                    Size(radius * 0.5f, radius * 0.38f),
                    CornerRadius(radius * 0.14f)
                )
                drawCircle(Color(0xFF38BDF8), radius * 0.1f, Offset(petX + dir * radius * 0.1f, petY - radius * 0.04f))
            }
            "holo_bot" -> {
                drawRoundRect(
                    Color(0xFF00E5FF).copy(alpha = 0.85f),
                    Offset(petX - radius * 0.22f, petY - radius * 0.22f),
                    Size(radius * 0.44f, radius * 0.44f),
                    CornerRadius(radius * 0.08f)
                )
            }
            else -> {
                drawCircle(Color(0xFFFF6B6B), radius * 0.24f, Offset(petX, petY))
            }
        }
    }

    // Oxygen backpack
    val packX = if (facingRight) c.x - radius * 0.95f else c.x + radius * 0.42f
    drawRoundRect(
        color = suit.shadow.copy(alpha = alpha),
        topLeft = Offset(packX, c.y - radius * 0.45f),
        size = Size(radius * 0.52f, radius * 0.98f),
        cornerRadius = CornerRadius(radius * 0.22f)
    )

    // Legs (animated stride when alive, wispy ghost tail when dead)
    if (alive) {
        val leftSwing = if (moving) sin(walkPhase) * radius * 0.22f else 0f
        val rightSwing = if (moving) -sin(walkPhase) * radius * 0.22f else 0f
        drawRoundRect(
            color = suit.shadow,
            topLeft = Offset(c.x - radius * 0.52f + leftSwing, c.y + radius * 0.55f),
            size = Size(radius * 0.38f, radius * 0.48f),
            cornerRadius = CornerRadius(radius * 0.15f)
        )
        drawRoundRect(
            color = suit.primary,
            topLeft = Offset(c.x + radius * 0.14f + rightSwing, c.y + radius * 0.55f),
            size = Size(radius * 0.38f, radius * 0.48f),
            cornerRadius = CornerRadius(radius * 0.15f)
        )
    } else {
        val tail = Path().apply {
            moveTo(c.x - radius * 0.68f, c.y + radius * 0.45f)
            lineTo(c.x - radius * 0.45f, c.y + radius * 0.92f)
            lineTo(c.x - radius * 0.12f, c.y + radius * 0.65f)
            lineTo(c.x + radius * 0.22f, c.y + radius * 0.95f)
            lineTo(c.x + radius * 0.68f, c.y + radius * 0.45f)
            close()
        }
        drawPath(tail, color = suit.primary.copy(alpha = alpha))
    }

    // Main suit torso & dome
    drawRoundRect(
        color = suit.primary.copy(alpha = alpha),
        topLeft = Offset(c.x - radius * 0.7f, c.y - radius * 0.88f),
        size = Size(radius * 1.4f, radius * 1.56f),
        cornerRadius = CornerRadius(radius * 0.68f)
    )

    // Suit skin overlay
    when (skinId) {
        "flight_suit" -> {
            drawRoundRect(
                color = Color(0xFF1E293B).copy(alpha = alpha),
                topLeft = Offset(c.x - radius * 0.68f, c.y + radius * 0.05f),
                size = Size(radius * 1.36f, radius * 0.6f),
                cornerRadius = CornerRadius(radius * 0.25f)
            )
        }
        "hazmat" -> {
            drawRect(
                color = Color(0xFFFACC15).copy(alpha = 0.65f * alpha),
                topLeft = Offset(c.x - radius * 0.66f, c.y + radius * 0.12f),
                size = Size(radius * 1.32f, radius * 0.2f)
            )
        }
        "captain" -> {
            drawRoundRect(
                color = Color(0xFF0F172A).copy(alpha = alpha),
                topLeft = Offset(c.x - radius * 0.7f, c.y + radius * 0.02f),
                size = Size(radius * 1.4f, radius * 0.64f),
                cornerRadius = CornerRadius(radius * 0.28f)
            )
            drawCircle(Color(0xFFFACC15).copy(alpha = alpha), radius * 0.12f, Offset(c.x - dir * radius * 0.25f, c.y + radius * 0.25f))
        }
        "cyber" -> {
            drawLine(
                color = Color(0xFF00E5FF).copy(alpha = alpha),
                start = Offset(c.x - radius * 0.5f, c.y + radius * 0.2f),
                end = Offset(c.x + radius * 0.5f, c.y + radius * 0.2f),
                strokeWidth = radius * 0.12f,
                cap = StrokeCap.Round
            )
        }
        "stealth" -> {
            drawRoundRect(
                color = Color(0xFF090D16).copy(alpha = 0.85f * alpha),
                topLeft = Offset(c.x - radius * 0.68f, c.y - radius * 0.05f),
                size = Size(radius * 1.36f, radius * 0.72f),
                cornerRadius = CornerRadius(radius * 0.25f)
            )
        }
    }

    // Outline
    drawRoundRect(
        color = Color(0xFF090D16).copy(alpha = 0.9f * alpha),
        topLeft = Offset(c.x - radius * 0.7f, c.y - radius * 0.88f),
        size = Size(radius * 1.4f, radius * 1.56f),
        cornerRadius = CornerRadius(radius * 0.68f),
        style = Stroke(width = (radius * 0.09f).coerceAtLeast(1.5f))
    )

    // Helmet visor
    val visorX = if (facingRight) c.x - radius * 0.12f else c.x - radius * 0.64f
    drawRoundRect(
        color = Color(0xFF93E5FF).copy(alpha = alpha),
        topLeft = Offset(visorX, c.y - radius * 0.52f),
        size = Size(radius * 0.76f, radius * 0.48f),
        cornerRadius = CornerRadius(radius * 0.24f)
    )
    // Visor shine
    drawRoundRect(
        color = Color.White.copy(alpha = 0.72f * alpha),
        topLeft = Offset(visorX + radius * 0.12f, c.y - radius * 0.44f),
        size = Size(radius * 0.34f, radius * 0.13f),
        cornerRadius = CornerRadius(radius * 0.06f)
    )

    // Accessories
    when (accessoryId) {
        "holo_glasses" -> {
            drawRoundRect(
                color = Color(0xFFFF2E54).copy(alpha = 0.85f * alpha),
                topLeft = Offset(visorX + radius * 0.04f, c.y - radius * 0.44f),
                size = Size(radius * 0.68f, radius * 0.22f),
                cornerRadius = CornerRadius(radius * 0.08f)
            )
        }
        "visor_scar" -> {
            drawLine(
                color = Color(0xFFFF2E54).copy(alpha = alpha),
                start = Offset(visorX + radius * 0.16f, c.y - radius * 0.48f),
                end = Offset(visorX + radius * 0.54f, c.y - radius * 0.1f),
                strokeWidth = radius * 0.08f,
                cap = StrokeCap.Round
            )
        }
        "med_mask" -> {
            drawRoundRect(
                color = Color(0xFFE2E8F0).copy(alpha = alpha),
                topLeft = Offset(visorX + radius * 0.08f, c.y - radius * 0.18f),
                size = Size(radius * 0.6f, radius * 0.26f),
                cornerRadius = CornerRadius(radius * 0.08f)
            )
        }
        "monocle" -> {
            drawCircle(
                color = Color(0xFFFACC15).copy(alpha = alpha),
                radius = radius * 0.18f,
                center = Offset(visorX + radius * 0.52f, c.y - radius * 0.28f),
                style = Stroke(width = radius * 0.06f)
            )
        }
        "comms_ear" -> {
            drawCircle(
                color = Color(0xFF00E5FF).copy(alpha = alpha),
                radius = radius * 0.12f,
                center = Offset(c.x - dir * radius * 0.45f, c.y - radius * 0.24f)
            )
        }
    }

    // Hats
    when (hatId) {
        "antenna" -> {
            drawLine(
                Color(0xFF94A3B8).copy(alpha = alpha),
                Offset(c.x, c.y - radius * 0.88f),
                Offset(c.x, c.y - radius * 1.25f),
                strokeWidth = radius * 0.08f
            )
            drawCircle(Color(0xFF00E5FF).copy(alpha = alpha), radius * 0.12f, Offset(c.x, c.y - radius * 1.28f))
        }
        "visor_cap" -> {
            drawRoundRect(
                Color(0xFF1E40AF).copy(alpha = alpha),
                Offset(c.x - radius * 0.58f, c.y - radius * 1.12f),
                Size(radius * 1.16f, radius * 0.34f),
                CornerRadius(radius * 0.15f)
            )
        }
        "crown" -> {
            val path = Path().apply {
                moveTo(c.x - radius * 0.45f, c.y - radius * 0.84f)
                lineTo(c.x - radius * 0.45f, c.y - radius * 1.25f)
                lineTo(c.x - radius * 0.15f, c.y - radius * 1.02f)
                lineTo(c.x, c.y - radius * 1.32f)
                lineTo(c.x + radius * 0.15f, c.y - radius * 1.02f)
                lineTo(c.x + radius * 0.45f, c.y - radius * 1.25f)
                lineTo(c.x + radius * 0.45f, c.y - radius * 0.84f)
                close()
            }
            drawPath(path, color = Color(0xFFFACC15).copy(alpha = alpha))
        }
        "leaf" -> {
            drawOval(
                Color(0xFF00E676).copy(alpha = alpha),
                Offset(c.x - radius * 0.05f, c.y - radius * 1.26f),
                Size(radius * 0.45f, radius * 0.25f)
            )
        }
        "chef" -> {
            drawCircle(Color.White.copy(alpha = alpha), radius * 0.32f, Offset(c.x - radius * 0.18f, c.y - radius * 1.14f))
            drawCircle(Color.White.copy(alpha = alpha), radius * 0.32f, Offset(c.x + radius * 0.18f, c.y - radius * 1.14f))
            drawRect(Color.White.copy(alpha = alpha), Offset(c.x - radius * 0.38f, c.y - radius * 1.04f), Size(radius * 0.76f, radius * 0.24f))
        }
        "halo" -> {
            drawOval(
                Color(0xFF00E5FF).copy(alpha = alpha),
                Offset(c.x - radius * 0.5f, c.y - radius * 1.25f),
                Size(radius, radius * 0.24f),
                style = Stroke(width = radius * 0.09f)
            )
        }
        "horns" -> {
            val leftHorn = Path().apply {
                moveTo(c.x - radius * 0.42f, c.y - radius * 0.82f)
                lineTo(c.x - radius * 0.62f, c.y - radius * 1.26f)
                lineTo(c.x - radius * 0.2f, c.y - radius * 0.88f)
                close()
            }
            val rightHorn = Path().apply {
                moveTo(c.x + radius * 0.42f, c.y - radius * 0.82f)
                lineTo(c.x + radius * 0.62f, c.y - radius * 1.26f)
                lineTo(c.x + radius * 0.2f, c.y - radius * 0.88f)
                close()
            }
            drawPath(leftHorn, Color(0xFFFF2E54).copy(alpha = alpha))
            drawPath(rightHorn, Color(0xFFFF2E54).copy(alpha = alpha))
        }
    }
}

fun DrawScope.drawEliminatedBody(
    center: Offset,
    radius: Float,
    colorId: String
) {
    val suit = CosmeticsCatalog.colorById(colorId)
    drawOval(
        color = Color.Black.copy(alpha = 0.4f),
        topLeft = Offset(center.x - radius * 0.8f, center.y + radius * 0.1f),
        size = Size(radius * 1.6f, radius * 0.7f)
    )
    drawRoundRect(
        color = suit.primary,
        topLeft = Offset(center.x - radius * 0.6f, center.y - radius * 0.15f),
        size = Size(radius * 1.2f, radius * 0.7f),
        cornerRadius = CornerRadius(radius * 0.35f)
    )
    // Exposed bone
    drawLine(
        color = Color(0xFFF1F5F9),
        start = Offset(center.x, center.y - radius * 0.05f),
        end = Offset(center.x, center.y - radius * 0.42f),
        strokeWidth = radius * 0.22f,
        cap = StrokeCap.Round
    )
    drawCircle(Color(0xFFF1F5F9), radius * 0.13f, Offset(center.x - radius * 0.1f, center.y - radius * 0.45f))
    drawCircle(Color(0xFFF1F5F9), radius * 0.13f, Offset(center.x + radius * 0.1f, center.y - radius * 0.45f))
}
