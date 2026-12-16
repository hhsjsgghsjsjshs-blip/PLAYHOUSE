package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.game.ChapterData
import com.example.game.ChapterDefinition
import com.example.ui.theme.ConcretePanel
import com.example.ui.theme.DustyGray
import com.example.ui.theme.GrabCyan
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.RustedSurface
import com.example.ui.theme.SodiumAmber
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.VoidBlack
import kotlin.math.sin

@Composable
fun MenuScreen(
    hasSave: Boolean,
    checkpointLabel: String?,
    onContinue: () -> Unit,
    onNewGame: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCredits: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "menu_anim")
    val pan by infinite.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.11f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "pan"
    )
    val flicker by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
        label = "flicker"
    )
    val dustPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label = "dust"
    )

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        // Animated factory corridor backdrop
        Image(
            painter = painterResource(id = R.drawable.img_menu_backdrop),
            contentDescription = "Corredor abandonado da fábrica Playhouse",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = pan
                    scaleY = pan
                    translationX = sin(dustPhase) * 18f
                }
        )

        // Cinematic dark gradient vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to VoidBlack.copy(alpha = 0.72f),
                        0.45f to VoidBlack.copy(alpha = 0.36f),
                        0.82f to VoidBlack.copy(alpha = 0.86f),
                        1f to VoidBlack.copy(alpha = 0.96f)
                    )
                )
        )

        // Subtle drifting dust motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (i in 0 until 24) {
                val fx = ((i * 73 % 100) / 100f + sin(dustPhase + i) * 0.02f).coerceIn(0f, 1f)
                val fy = ((i * 41 % 100) / 100f + (dustPhase / 6.283f) * 0.08f * (if (i % 2 == 0) 1 else -1) + 1f) % 1f
                drawCircle(
                    color = SodiumAmber.copy(alpha = 0.12f + (i % 3) * 0.06f),
                    radius = (1.5f + (i % 4) * 1.1f).dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 28.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            // Top factory dossier header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ARQUIVO CONFIDENCIAL // 1998",
                    style = MaterialTheme.typography.labelSmall,
                    color = SodiumAmber.copy(alpha = 0.85f)
                )
                Text(
                    text = "SETOR 01-03",
                    style = MaterialTheme.typography.labelSmall,
                    color = DustyGray
                )
            }

            // Title + Navigation Menu
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "PLAYHOUSE",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp, letterSpacing = 6.sp),
                    color = ParchmentWhite.copy(alpha = flicker)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(2.dp)
                            .background(SodiumAmber)
                    )
                    Text(
                        text = "THE FORGOTTEN FACTORY",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.6.sp),
                        color = SodiumAmber
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (hasSave) {
                    MenuPrimaryButton(
                        text = "CONTINUAR",
                        subLabel = checkpointLabel ?: "Checkpoint",
                        tag = "menu_continue_button",
                        highlighted = true,
                        onClick = onContinue
                    )
                }

                MenuPrimaryButton(
                    text = "NOVO JOGO",
                    subLabel = if (hasSave) "Reiniciar do Capítulo I" else "Entrar na fábrica",
                    tag = "menu_new_game_button",
                    highlighted = !hasSave,
                    onClick = onNewGame
                )

                MenuSecondaryButton(
                    text = "CAPÍTULOS",
                    tag = "menu_chapters_button",
                    icon = Icons.Filled.ViewCarousel,
                    onClick = onOpenChapters
                )
                MenuSecondaryButton(
                    text = "CONFIGURAÇÕES",
                    tag = "menu_settings_button",
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings
                )
                MenuSecondaryButton(
                    text = "CRÉDITOS",
                    tag = "menu_credits_button",
                    icon = null,
                    onClick = onOpenCredits
                )
            }

            // Footer version note
            Text(
                text = "Fones de ouvido recomendados • v1.0",
                style = MaterialTheme.typography.labelSmall,
                color = DustyGray.copy(alpha = 0.7f),
                modifier = Modifier.navigationBarsPadding()
            )
        }
    }
}

@Composable
private fun MenuPrimaryButton(
    text: String,
    subLabel: String,
    tag: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .testTag(tag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) SodiumAmber.copy(alpha = 0.92f) else RustedSurface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, if (highlighted) SodiumAmber else SteelBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (highlighted) VoidBlack else ParchmentWhite
                )
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlighted) VoidBlack.copy(alpha = 0.75f) else DustyGray
                )
            }
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = text,
                tint = if (highlighted) VoidBlack else SodiumAmber,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun MenuSecondaryButton(
    text: String,
    tag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag(tag),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SteelBorder.copy(alpha = 0.9f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = ConcretePanel.copy(alpha = 0.74f),
            contentColor = ParchmentWhite
        ),
        contentPadding = PaddingValues(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = text, style = MaterialTheme.typography.titleMedium)
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = DustyGray, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun ChaptersScreen(
    unlockedIndex: Int,
    foundLore: Set<String>,
    onSelectChapter: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val chapters = ChapterData.allChapters()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        ScreenHeader(title = "SELEÇÃO DE CAPÍTULOS", onBack = onBack)
        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(chapters) { ch ->
                val unlocked = ch.index <= unlockedIndex
                ChapterCard(
                    chapter = ch,
                    unlocked = unlocked,
                    foundLore = foundLore,
                    onClick = { if (unlocked) onSelectChapter(ch.index) }
                )
            }
        }
    }
}

@Composable
private fun ChapterCard(
    chapter: ChapterDefinition,
    unlocked: Boolean,
    foundLore: Set<String>,
    onClick: () -> Unit
) {
    val imgRes = when (chapter.index) {
        0 -> R.drawable.img_chapter_1
        1 -> R.drawable.img_chapter_2
        else -> R.drawable.img_chapter_3
    }
    val foundInChapter = chapter.loreItems.count { it.id in foundLore }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chapter_card_${chapter.index}")
            .clickable(enabled = unlocked, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = ConcretePanel),
        border = BorderStroke(1.dp, if (unlocked) SodiumAmber.copy(alpha = 0.55f) else SteelBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            Box(modifier = Modifier.width(136.dp).fillMaxSize()) {
                Image(
                    painter = painterResource(id = imgRes),
                    contentDescription = chapter.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (unlocked) 0.92f else 0.35f)
                )
                if (!unlocked) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(VoidBlack.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Bloqueado", tint = DustyGray)
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = chapter.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unlocked) SodiumAmber else DustyGray
                        )
                        Text(
                            text = "$foundInChapter/${chapter.loreItems.size} FITAS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TerminalGreen.copy(alpha = 0.85f)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = chapter.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (unlocked) ParchmentWhite else DustyGray
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = chapter.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DustyGray,
                        maxLines = 2
                    )
                }
                Text(
                    text = if (unlocked) "Ameaça: ${chapter.monsterName}" else "Conclua o capítulo anterior",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (unlocked) GrabCyan else DustyGray.copy(alpha = 0.65f)
                )
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onUpdate: (GameSettings) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        ScreenHeader(title = "CONFIGURAÇÕES", onBack = onBack)
        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                SettingsCard(title = "QUALIDADE GRÁFICA") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GraphicsQuality.entries.forEach { q ->
                            val selected = settings.quality == q
                            Button(
                                onClick = { onUpdate(settings.copy(quality = q)) },
                                modifier = Modifier.weight(1f).testTag("quality_${q.name.lowercase()}"),
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) SodiumAmber else RustedSurface,
                                    contentColor = if (selected) VoidBlack else ParchmentWhite
                                )
                            ) {
                                Text(q.label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when (settings.quality) {
                            GraphicsQuality.LOW -> "Máxima estabilidade para celulares básicos (texturas leves, sem névoa volumétrica)."
                            GraphicsQuality.MEDIUM -> "Equilíbrio ideal entre iluminação dinâmica e desempenho."
                            GraphicsQuality.HIGH -> "Texturas detalhadas, iluminação volumétrica e partículas de poeira completas."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = DustyGray
                    )
                }
            }

            item {
                SettingsCard(title = "LIMITE DE FPS") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(30, 60).forEach { fps ->
                            val selected = settings.fpsLimit == fps
                            Button(
                                onClick = { onUpdate(settings.copy(fpsLimit = fps)) },
                                modifier = Modifier.weight(1f).testTag("fps_$fps"),
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) GrabCyan else RustedSurface,
                                    contentColor = if (selected) VoidBlack else ParchmentWhite
                                )
                            ) {
                                Text("$fps FPS", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            item {
                SettingsCard(title = "CONTROLES DA CÂMERA") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Sensibilidade", style = MaterialTheme.typography.bodyLarge, color = ParchmentWhite)
                        Text(
                            String.format("%.1fx", settings.sensitivity),
                            style = MaterialTheme.typography.labelLarge,
                            color = SodiumAmber
                        )
                    }
                    Slider(
                        value = settings.sensitivity,
                        onValueChange = { onUpdate(settings.copy(sensitivity = it)) },
                        valueRange = 0.4f..2.2f,
                        colors = SliderDefaults.colors(
                            thumbColor = SodiumAmber,
                            activeTrackColor = SodiumAmber
                        )
                    )
                    HorizontalDivider(color = SteelBorder)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Inverter eixo Y", style = MaterialTheme.typography.bodyLarge, color = ParchmentWhite)
                        Switch(
                            checked = settings.invertY,
                            onCheckedChange = { onUpdate(settings.copy(invertY = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = SodiumAmber)
                        )
                    }
                }
            }

            item {
                SettingsCard(title = "ÁUDIO E TENSÃO") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Volume mestre", style = MaterialTheme.typography.bodyLarge, color = ParchmentWhite)
                        Text(
                            "${(settings.masterVolume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = SodiumAmber
                        )
                    }
                    Slider(
                        value = settings.masterVolume,
                        onValueChange = { onUpdate(settings.copy(masterVolume = it)) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = SodiumAmber,
                            activeTrackColor = SodiumAmber
                        )
                    )
                    HorizontalDivider(color = SteelBorder)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Efeitos sonoros", style = MaterialTheme.typography.bodyLarge, color = ParchmentWhite)
                        Switch(
                            checked = settings.sfxEnabled,
                            onCheckedChange = { onUpdate(settings.copy(sfxEnabled = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = SodiumAmber)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = ConcretePanel),
        border = BorderStroke(1.dp, SteelBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = SodiumAmber)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun CreditsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp)
    ) {
        ScreenHeader(title = "CRÉDITOS", onBack = onBack)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "PLAYHOUSE",
                style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 5.sp),
                color = ParchmentWhite
            )
            Text(
                text = "THE FORGOTTEN FACTORY",
                style = MaterialTheme.typography.labelLarge,
                color = SodiumAmber
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Criaturas Originais\nCostura • Tick-Tock • Riso de Ferro",
                style = MaterialTheme.typography.bodyLarge,
                color = ParchmentWhite,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Motor 3D OpenGL ES 2.0 • Síntese de Áudio Procedural\nMecânica Multi-Grab Dual • IA de Perseguição e Patrulha",
                style = MaterialTheme.typography.bodyMedium,
                color = DustyGray,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Obrigado por sobreviver à fábrica.",
                style = MaterialTheme.typography.labelSmall,
                color = TerminalGreen
            )
        }
    }
}

@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar",
                tint = ParchmentWhite
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = ParchmentWhite
        )
    }
}
