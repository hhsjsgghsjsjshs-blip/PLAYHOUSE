package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.audio.GameAudioEngine
import com.example.data.GamePreferences
import com.example.game.GameSimulation
import com.example.game.HudSnapshot
import com.example.game.ScreenRoute
import com.example.ui.ChaptersScreen
import com.example.ui.CreditsScreen
import com.example.ui.GameHudScreen
import com.example.ui.MenuScreen
import com.example.ui.SettingsScreen
import com.example.ui.theme.PLAYHOUSETheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }

        val prefs = GamePreferences(applicationContext)
        val audio = GameAudioEngine()

        setContent {
            PLAYHOUSETheme {
                var screen by remember { mutableStateOf(ScreenRoute.MENU) }
                var previousScreen by remember { mutableStateOf(ScreenRoute.MENU) }
                var settings by remember { mutableStateOf(prefs.loadSettings()) }
                var unlockedChapter by remember { mutableIntStateOf(prefs.getUnlockedChapter()) }
                var foundLore by remember { mutableStateOf(prefs.getFoundLoreIds()) }
                var savedCheckpoint by remember { mutableStateOf(prefs.loadCheckpoint()) }
                var hud by remember { mutableStateOf(HudSnapshot()) }

                val sim = remember {
                    GameSimulation(
                        audio = audio,
                        onSaveCheckpoint = { cp ->
                            prefs.saveCheckpoint(cp)
                            savedCheckpoint = cp
                        },
                        onLoreFound = { id ->
                            prefs.markLoreFound(id)
                            foundLore = prefs.getFoundLoreIds()
                        },
                        onChapterUnlocked = { idx ->
                            prefs.unlockChapter(idx)
                            unlockedChapter = prefs.getUnlockedChapter()
                        }
                    )
                }

                DisposableEffect(Unit) {
                    audio.masterVolume = settings.masterVolume
                    audio.sfxEnabled = settings.sfxEnabled
                    audio.inMenu = true
                    audio.start()
                    onDispose { audio.stop() }
                }

                when (screen) {
                    ScreenRoute.MENU -> {
                        audio.inMenu = true
                        MenuScreen(
                            hasSave = savedCheckpoint != null,
                            checkpointLabel = savedCheckpoint?.let { "Capítulo ${it.chapterIndex + 1} • ${it.checkpointName}" },
                            onContinue = {
                                val cp = savedCheckpoint
                                sim.loadChapter(cp?.chapterIndex ?: 0, cp)
                                hud = sim.snapshot(settings.fpsLimit)
                                audio.inMenu = false
                                screen = ScreenRoute.GAME
                            },
                            onNewGame = {
                                sim.loadChapter(0, null)
                                hud = sim.snapshot(settings.fpsLimit)
                                audio.inMenu = false
                                screen = ScreenRoute.GAME
                            },
                            onOpenChapters = { screen = ScreenRoute.CHAPTERS },
                            onOpenSettings = {
                                previousScreen = ScreenRoute.MENU
                                screen = ScreenRoute.SETTINGS
                            },
                            onOpenCredits = { screen = ScreenRoute.CREDITS }
                        )
                    }

                    ScreenRoute.CHAPTERS -> {
                        audio.inMenu = true
                        ChaptersScreen(
                            unlockedIndex = unlockedChapter,
                            foundLore = foundLore,
                            onSelectChapter = { idx ->
                                sim.loadChapter(idx, null)
                                hud = sim.snapshot(settings.fpsLimit)
                                audio.inMenu = false
                                screen = ScreenRoute.GAME
                            },
                            onBack = { screen = ScreenRoute.MENU }
                        )
                    }

                    ScreenRoute.SETTINGS -> {
                        SettingsScreen(
                            settings = settings,
                            onUpdate = { updated ->
                                settings = updated
                                prefs.saveSettings(updated)
                                audio.masterVolume = updated.masterVolume
                                audio.sfxEnabled = updated.sfxEnabled
                            },
                            onBack = { screen = previousScreen }
                        )
                    }

                    ScreenRoute.CREDITS -> {
                        CreditsScreen(onBack = { screen = ScreenRoute.MENU })
                    }

                    ScreenRoute.GAME -> {
                        audio.inMenu = hud.isPaused
                        GameHudScreen(
                            sim = sim,
                            settings = settings,
                            hud = hud,
                            onHudUpdate = { hud = it },
                            onOpenSettings = {
                                previousScreen = ScreenRoute.GAME
                                screen = ScreenRoute.SETTINGS
                            },
                            onExitToMenu = {
                                sim.isPaused = false
                                audio.inMenu = true
                                screen = ScreenRoute.MENU
                            },
                            onNextChapter = {
                                val nextIdx = (sim.chapter.index + 1).coerceAtMost(2)
                                sim.loadChapter(nextIdx, null)
                                hud = sim.snapshot(settings.fpsLimit)
                            },
                            onRestartCheckpoint = {
                                sim.resetToCheckpoint()
                                hud = sim.snapshot(settings.fpsLimit)
                            }
                        )
                    }
                }
            }
        }
    }
}
