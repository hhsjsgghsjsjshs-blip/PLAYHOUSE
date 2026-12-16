package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.GameSettings
import com.example.game.GameSimulation
import com.example.game.HandSide
import com.example.game.HudSnapshot
import com.example.game.PlayhouseRenderer
import com.example.ui.theme.BloodAlert
import com.example.ui.theme.ConcretePanel
import com.example.ui.theme.DustyGray
import com.example.ui.theme.GrabCrimson
import com.example.ui.theme.GrabCyan
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.RustedSurface
import com.example.ui.theme.SodiumAmber
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.VoidBlack
import kotlin.math.sqrt

@Composable
fun GameHudScreen(
    sim: GameSimulation,
    settings: GameSettings,
    hud: HudSnapshot,
    onHudUpdate: (HudSnapshot) -> Unit,
    onOpenSettings: () -> Unit,
    onExitToMenu: () -> Unit,
    onNextChapter: () -> Unit,
    onRestartCheckpoint: () -> Unit
) {
    BackHandler {
        if (hud.activeLore != null) {
            sim.activeLore = null
        } else if (!hud.isGameOver && !hud.isChapterComplete && !hud.isVictory) {
            sim.isPaused = !sim.isPaused
        }
    }

    val context = LocalContext.current
    val renderer = remember {
        PlayhouseRenderer(sim, settings) { snapshot -> onHudUpdate(snapshot) }
    }
    LaunchedEffect(settings) { renderer.settings = settings }

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(glView) {
        glView.onResume()
        onDispose { glView.onPause() }
    }

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        // Real-time 3D OpenGL Factory View
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        // Right-side camera drag look layer (behind buttons)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(settings.sensitivity, settings.invertY) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        sim.lookDelta(dragAmount.x, dragAmount.y, settings.sensitivity, settings.invertY)
                    }
                }
        )

        // Danger heartbeat crimson vignette
        if (hud.monsterDanger > 0.22f && !hud.isGameOver) {
            val alpha = ((hud.monsterDanger - 0.22f) * (if (hud.monsterChasing) 0.72f else 0.38f)).coerceIn(0f, 0.72f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.42f to Color.Transparent,
                            1.0f to BloodAlert.copy(alpha = alpha)
                        )
                    )
            )
        }

        // Crosshair + Focus Prompt
        if (!hud.isPaused && !hud.isGameOver && hud.activeLore == null) {
            Box(modifier = Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                val prompt = hud.focusPrompt
                val ringColor = prompt?.accent ?: ParchmentWhite.copy(alpha = 0.65f)
                Canvas(modifier = Modifier.size(28.dp)) {
                    drawCircle(
                        color = ringColor,
                        radius = if (prompt != null) 9.dp.toPx() else 3.dp.toPx(),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx())
                    )
                    drawCircle(color = ringColor, radius = 1.8.dp.toPx())
                }
                if (prompt != null) {
                    Surface(
                        modifier = Modifier.padding(top = 64.dp),
                        color = VoidBlack.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, prompt.accent.copy(alpha = 0.7f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(prompt.text, style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                            if (prompt.subHint.isNotEmpty()) {
                                Text(prompt.subHint, style = MaterialTheme.typography.labelSmall, color = prompt.accent)
                            }
                        }
                    }
                }
            }
        }

        // Top HUD bar (Objective + Flashlight + Pause + FPS)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 260.dp),
                shape = RoundedCornerShape(8.dp),
                color = VoidBlack.copy(alpha = 0.68f),
                border = BorderStroke(1.dp, SteelBorder.copy(alpha = 0.75f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(hud.chapterCode, style = MaterialTheme.typography.labelSmall, color = SodiumAmber)
                        Text("${hud.fps} FPS", style = MaterialTheme.typography.labelSmall, color = TerminalGreen)
                        if (hud.monsterChasing) {
                            Text("PERSEGUIÇÃO!", style = MaterialTheme.typography.labelSmall, color = GrabCrimson)
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = hud.objective,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentWhite,
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { hud.stamina.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                        color = if (hud.isSprinting) SodiumAmber else GrabCyan,
                        trackColor = SteelBorder.copy(alpha = 0.5f)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = VoidBlack.copy(alpha = 0.68f),
                    border = BorderStroke(1.dp, if (hud.flashlightOn) SodiumAmber else SteelBorder)
                ) {
                    IconButton(
                        onClick = { sim.toggleFlashlight() },
                        modifier = Modifier.size(48.dp).testTag("flashlight_button")
                    ) {
                        Icon(
                            imageVector = if (hud.flashlightOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                            contentDescription = "Lanterna",
                            tint = if (hud.flashlightOn) SodiumAmber else DustyGray
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = VoidBlack.copy(alpha = 0.68f),
                    border = BorderStroke(1.dp, SteelBorder)
                ) {
                    IconButton(
                        onClick = { sim.isPaused = true },
                        modifier = Modifier.size(48.dp).testTag("pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = "Pausar jogo",
                            tint = ParchmentWhite
                        )
                    }
                }
            }
        }

        // Toast notifications (story & puzzle feedback)
        AnimatedVisibility(
            visible = hud.toastMessage != null && !hud.isPaused && hud.activeLore == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 86.dp)
        ) {
            Surface(
                color = VoidBlack.copy(alpha = 0.84f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, SodiumAmber.copy(alpha = 0.7f)),
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = hud.toastMessage ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentWhite,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Bottom Controls: Left Virtual Joystick & Right Multi-Grab / Action Cluster
        if (!hud.isPaused && !hud.isGameOver && !hud.isChapterComplete && !hud.isVictory && hud.activeLore == null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                VirtualJoystick(
                    onMove = { x, y ->
                        sim.moveInputX = x
                        sim.moveInputY = y
                    }
                )

                // Right ergonomic Multi-Grab + Actions cluster
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Interact
                        ActionCircleButton(
                            label = "USAR",
                            tag = "interact_button",
                            accent = SodiumAmber,
                            active = hud.focusPrompt?.canInteract == true,
                            icon = Icons.Filled.TouchApp,
                            onClick = { sim.interact() }
                        )
                        // Sprint hold button
                        SprintHoldButton(
                            onSprintChanged = { sim.sprintPressed = it },
                            sprinting = hud.isSprinting
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Multi-Grab Left (Blue)
                        GrabButtonCircle(
                            label = "AZUL",
                            tag = "grab_left_button",
                            accent = GrabCyan,
                            charged = hud.leftHandCharged,
                            onClick = { sim.fireMultiGrab(HandSide.LEFT) }
                        )
                        // Multi-Grab Right (Red)
                        GrabButtonCircle(
                            label = "VERM.",
                            tag = "grab_right_button",
                            accent = GrabCrimson,
                            charged = hud.rightHandCharged,
                            onClick = { sim.fireMultiGrab(HandSide.RIGHT) }
                        )
                    }
                }
            }
        }

        // VHS / Document Reader Modal
        hud.activeLore?.let { lore ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidBlack.copy(alpha = 0.82f))
                    .clickable(enabled = true) {},
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                        .widthIn(max = 460.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = ConcretePanel),
                    border = BorderStroke(1.dp, TerminalGreen.copy(alpha = 0.8f))
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(lore.typeLabel, style = MaterialTheme.typography.labelSmall, color = TerminalGreen)
                        Text(lore.title, style = MaterialTheme.typography.headlineMedium, color = ParchmentWhite)
                        Text("Por: ${lore.speaker}", style = MaterialTheme.typography.labelSmall, color = SodiumAmber)
                        Text(lore.transcript, style = MaterialTheme.typography.bodyLarge, color = ParchmentWhite)
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { sim.activeLore = null },
                            modifier = Modifier.fillMaxWidth().testTag("close_lore_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = TerminalGreen, contentColor = VoidBlack)
                        ) {
                            Text("FECHAR REGISTRO", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Pause Modal
        if (hud.isPaused) {
            OverlayModal(
                title = "PAUSADO",
                subtitle = "${hud.chapterCode} • ${hud.activeCheckpointName}",
                accent = SodiumAmber
            ) {
                Button(
                    onClick = { sim.isPaused = false },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SodiumAmber, contentColor = VoidBlack)
                ) { Text("RETOMAR") }
                OutlinedButton(
                    onClick = onRestartCheckpoint,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restart_checkpoint_button"),
                    border = BorderStroke(1.dp, SteelBorder)
                ) { Text("VOLTAR AO CHECKPOINT", color = ParchmentWhite) }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button"),
                    border = BorderStroke(1.dp, SteelBorder)
                ) { Text("CONFIGURAÇÕES", color = ParchmentWhite) }
                OutlinedButton(
                    onClick = onExitToMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("exit_menu_button"),
                    border = BorderStroke(1.dp, GrabCrimson.copy(alpha = 0.7f))
                ) { Text("MENU PRINCIPAL", color = GrabCrimson) }
            }
        }

        // Game Over / Jumpscare Modal
        if (hud.isGameOver) {
            OverlayModal(
                title = "CAPTURADO",
                subtitle = "${hud.monsterName} encontrou você.",
                accent = BloodAlert
            ) {
                Button(
                    onClick = onRestartCheckpoint,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("retry_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GrabCrimson, contentColor = ParchmentWhite)
                ) { Text("TENTAR NOVAMENTE") }
                OutlinedButton(
                    onClick = onExitToMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    border = BorderStroke(1.dp, SteelBorder)
                ) { Text("MENU PRINCIPAL", color = ParchmentWhite) }
            }
        }

        // Chapter Complete Modal
        if (hud.isChapterComplete) {
            OverlayModal(
                title = "CAPÍTULO CONCLUÍDO",
                subtitle = "${hud.chapterTitle} • Fitas: ${hud.loreFoundCount}/${hud.loreTotalCount}",
                accent = TerminalGreen
            ) {
                Button(
                    onClick = onNextChapter,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("next_chapter_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = TerminalGreen, contentColor = VoidBlack)
                ) { Text("PRÓXIMO CAPÍTULO") }
                OutlinedButton(
                    onClick = onExitToMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    border = BorderStroke(1.dp, SteelBorder)
                ) { Text("MENU PRINCIPAL", color = ParchmentWhite) }
            }
        }

        // Victory Screen
        if (hud.isVictory) {
            OverlayModal(
                title = "FIM DO ARQUIVO",
                subtitle = "Você escapou da Playhouse… por enquanto.",
                accent = SodiumAmber
            ) {
                Button(
                    onClick = onExitToMenu,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("victory_menu_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SodiumAmber, contentColor = VoidBlack)
                ) { Text("VOLTAR AO MENU") }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(onMove: (Float, Float) -> Unit) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadius = 46f

    Box(
        modifier = Modifier
            .size(126.dp)
            .clip(CircleShape)
            .background(VoidBlack.copy(alpha = 0.42f))
            .border(1.5.dp, ParchmentWhite.copy(alpha = 0.35f), CircleShape)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {},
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
                        val len = sqrt(raw.x * raw.x + raw.y * raw.y)
                        val clamped = if (len > maxRadius * density) {
                            val f = (maxRadius * density) / len
                            Offset(raw.x * f, raw.y * f)
                        } else raw
                        knobOffset = clamped
                        onMove(
                            (clamped.x / (maxRadius * density)).coerceIn(-1f, 1f),
                            (clamped.y / (maxRadius * density)).coerceIn(-1f, 1f)
                        )
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = SodiumAmber.copy(alpha = 0.16f),
                radius = 44.dp.toPx()
            )
            drawCircle(
                color = ParchmentWhite.copy(alpha = 0.78f),
                radius = 22.dp.toPx(),
                center = center + knobOffset
            )
        }
    }
}

@Composable
private fun GrabButtonCircle(
    label: String,
    tag: String,
    accent: Color,
    charged: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(62.dp)
            .testTag(tag)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (charged) accent.copy(alpha = 0.85f) else RustedSurface.copy(alpha = 0.78f),
        border = BorderStroke(2.dp, accent)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = label,
                tint = if (charged) VoidBlack else accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = if (charged) VoidBlack else ParchmentWhite
            )
        }
    }
}

@Composable
private fun ActionCircleButton(
    label: String,
    tag: String,
    accent: Color,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(56.dp)
            .testTag(tag)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.9f) else VoidBlack.copy(alpha = 0.65f),
        border = BorderStroke(1.5.dp, if (active) accent else SteelBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) VoidBlack else accent,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (active) VoidBlack else ParchmentWhite
            )
        }
    }
}

@Composable
private fun SprintHoldButton(
    onSprintChanged: (Boolean) -> Unit,
    sprinting: Boolean
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    LaunchedEffect(pressed) { onSprintChanged(pressed) }

    Surface(
        modifier = Modifier
            .size(56.dp)
            .testTag("sprint_button")
            .clickable(interactionSource = interactionSource, indication = null, onClick = {}),
        shape = CircleShape,
        color = if (sprinting || pressed) SodiumAmber.copy(alpha = 0.85f) else VoidBlack.copy(alpha = 0.65f),
        border = BorderStroke(1.5.dp, if (sprinting || pressed) SodiumAmber else SteelBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                contentDescription = "Correr",
                tint = if (sprinting || pressed) VoidBlack else ParchmentWhite,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "CORRER",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = if (sprinting || pressed) VoidBlack else ParchmentWhite
            )
        }
    }
}

@Composable
private fun OverlayModal(
    title: String,
    subtitle: String,
    accent: Color,
    actions: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = ConcretePanel),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.8f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = accent)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = DustyGray, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(6.dp))
                actions()
            }
        }
    }
}
