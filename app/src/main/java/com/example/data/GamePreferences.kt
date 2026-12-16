package com.example.data

import android.content.Context
import android.content.SharedPreferences

enum class GraphicsQuality(val label: String) {
    LOW("BAIXA"),
    MEDIUM("MÉDIA"),
    HIGH("ALTA")
}

data class GameSettings(
    val quality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val fpsLimit: Int = 60,
    val sensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val masterVolume: Float = 0.8f,
    val sfxEnabled: Boolean = true
)

data class SavedCheckpoint(
    val chapterIndex: Int = 0,
    val spawnX: Float = 0f,
    val spawnZ: Float = 0f,
    val spawnYaw: Float = 0f,
    val checkpointName: String = "Início"
)

class GamePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("playhouse_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): GameSettings {
        val qualityStr = prefs.getString("quality", GraphicsQuality.MEDIUM.name)
        val quality = runCatching { GraphicsQuality.valueOf(qualityStr ?: "MEDIUM") }
            .getOrDefault(GraphicsQuality.MEDIUM)
        return GameSettings(
            quality = quality,
            fpsLimit = prefs.getInt("fps_limit", 60).coerceIn(30, 60),
            sensitivity = prefs.getFloat("sensitivity", 1.0f).coerceIn(0.4f, 2.2f),
            invertY = prefs.getBoolean("invert_y", false),
            masterVolume = prefs.getFloat("master_volume", 0.8f).coerceIn(0f, 1f),
            sfxEnabled = prefs.getBoolean("sfx_enabled", true)
        )
    }

    fun saveSettings(settings: GameSettings) {
        prefs.edit()
            .putString("quality", settings.quality.name)
            .putInt("fps_limit", settings.fpsLimit)
            .putFloat("sensitivity", settings.sensitivity)
            .putBoolean("invert_y", settings.invertY)
            .putFloat("master_volume", settings.masterVolume)
            .putBoolean("sfx_enabled", settings.sfxEnabled)
            .apply()
    }

    fun getUnlockedChapter(): Int = prefs.getInt("unlocked_chapter", 0).coerceIn(0, 2)

    fun unlockChapter(index: Int) {
        if (index > getUnlockedChapter()) {
            prefs.edit().putInt("unlocked_chapter", index.coerceIn(0, 2)).apply()
        }
    }

    fun hasSaveGame(): Boolean = prefs.getBoolean("has_save", false)

    fun saveCheckpoint(cp: SavedCheckpoint) {
        prefs.edit()
            .putBoolean("has_save", true)
            .putInt("cp_chapter", cp.chapterIndex)
            .putFloat("cp_x", cp.spawnX)
            .putFloat("cp_z", cp.spawnZ)
            .putFloat("cp_yaw", cp.spawnYaw)
            .putString("cp_name", cp.checkpointName)
            .apply()
    }

    fun loadCheckpoint(): SavedCheckpoint? {
        if (!hasSaveGame()) return null
        return SavedCheckpoint(
            chapterIndex = prefs.getInt("cp_chapter", 0),
            spawnX = prefs.getFloat("cp_x", 0f),
            spawnZ = prefs.getFloat("cp_z", 0f),
            spawnYaw = prefs.getFloat("cp_yaw", 0f),
            checkpointName = prefs.getString("cp_name", "Entrada") ?: "Entrada"
        )
    }

    fun getFoundLoreIds(): Set<String> =
        prefs.getStringSet("found_lore", emptySet())?.toSet() ?: emptySet()

    fun markLoreFound(id: String) {
        val current = getFoundLoreIds().toMutableSet()
        if (current.add(id)) {
            prefs.edit().putStringSet("found_lore", current).apply()
        }
    }
}
