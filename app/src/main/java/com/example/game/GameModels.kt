package com.example.game

import androidx.compose.ui.graphics.Color

enum class ScreenRoute {
    MENU,
    CHAPTERS,
    SETTINGS,
    CREDITS,
    GAME
}

enum class HandSide { LEFT, RIGHT }

enum class HandPhase { IDLE, EXTENDING, ATTACHED, RETRACTING }

data class MultiGrabHand(
    val side: HandSide,
    val phase: HandPhase = HandPhase.IDLE,
    val progress: Float = 0f, // 0..1 extension
    val targetWorld: Vec3 = Vec3(0f, 0f, 0f),
    val attachedObjectId: String? = null,
    val holdingPower: Boolean = false,
    val recoil: Float = 0f
)

enum class MonsterState {
    DORMANT,
    PATROL,
    INVESTIGATE,
    STALK,
    CHASE,
    COOLDOWN
}

data class MonsterEntity(
    val id: String,
    val name: String,
    val archetype: Int, // 0 = Costura, 1 = Tick-Tock, 2 = Riso de Ferro
    var x: Float,
    var z: Float,
    var yaw: Float = 0f,
    var state: MonsterState = MonsterState.DORMANT,
    var stateTimer: Float = 0f,
    var alertLevel: Float = 0f,
    var patrolIndex: Int = 0,
    val patrolPoints: List<Pair<Float, Float>>,
    var targetX: Float = x,
    var targetZ: Float = z,
    var animTime: Float = 0f,
    var path: List<Pair<Int, Int>> = emptyList(),
    var pathTimer: Float = 0f,
    val baseSpeed: Float = 2.0f,
    val chaseSpeed: Float = 4.35f,
    val sightRange: Float = 13f
)

enum class DoorState { CLOSED, OPENING, OPEN }

data class DoorObject(
    val id: String,
    val gridX: Int,
    val gridZ: Int,
    val vertical: Boolean, // true = oriented along Z axis (blocks X passage)
    val label: String,
    val requiredKeyId: String? = null,
    val requiredButtonId: String? = null,
    val requiredCircuitId: String? = null,
    val colorAccent: Long = 0xFFE8A838,
    var state: DoorState = DoorState.CLOSED,
    var openAmount: Float = 0f
)

data class GrabButton(
    val id: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val normalX: Float,
    val normalZ: Float,
    val label: String,
    val handFilter: HandSide? = null, // null = either hand
    var activated: Boolean = false
)

enum class NodeRole { SOURCE, RELAY, TARGET }

data class PowerNode(
    val id: String,
    val circuitId: String,
    val role: NodeRole,
    val x: Float,
    val y: Float,
    val z: Float,
    val label: String,
    var energized: Boolean = (role == NodeRole.SOURCE)
)

data class KeyItem(
    val id: String,
    val name: String,
    val x: Float,
    val y: Float,
    val z: Float,
    var collected: Boolean = false
)

data class LoreItem(
    val id: String,
    val title: String,
    val typeLabel: String, // "FITA VHS", "DOCUMENTO", "ÁUDIO"
    val speaker: String,
    val transcript: String,
    val x: Float,
    val y: Float,
    val z: Float,
    var collected: Boolean = false
)

data class PropBox(
    val x: Float,
    val z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val yaw: Float = 0f,
    val kind: Int = 0 // 0 = wood crate, 1 = conveyor/table, 2 = metal barrel/pillar
)

data class SceneLight(
    val x: Float,
    val y: Float,
    val z: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val intensity: Float,
    val flickerSeed: Float = 0f,
    val isVolumetric: Boolean = false
)

data class CheckpointZone(
    val id: String,
    val name: String,
    val x: Float,
    val z: Float,
    val radius: Float = 2.2f,
    var triggered: Boolean = false
)

data class TriggerZone(
    val id: String,
    val x: Float,
    val z: Float,
    val radius: Float = 2.0f,
    val action: String, // "wake_monster", "flicker", "message"
    val payload: String = "",
    var triggered: Boolean = false
)

data class ChapterDefinition(
    val index: Int,
    val code: String,
    val title: String,
    val subtitle: String,
    val monsterName: String,
    val monsterArchetype: Int,
    val map: List<String>,
    val spawnX: Float,
    val spawnZ: Float,
    val spawnYaw: Float,
    val exitX: Float,
    val exitZ: Float,
    val fogR: Float,
    val fogG: Float,
    val fogB: Float,
    val fogDensity: Float,
    val ambientBoost: Float,
    val wallTheme: Int,
    val initialObjective: String,
    val introTitle: String,
    val introMessage: String,
    val doors: List<DoorObject>,
    val buttons: List<GrabButton>,
    val powerNodes: List<PowerNode>,
    val keys: List<KeyItem>,
    val loreItems: List<LoreItem>,
    val props: List<PropBox>,
    val lights: List<SceneLight>,
    val checkpoints: List<CheckpointZone>,
    val triggers: List<TriggerZone>,
    val monsterPatrol: List<Pair<Float, Float>>,
    val monsterSpawn: Pair<Float, Float>,
    val monsterStartsActive: Boolean = false
)

data class FocusPrompt(
    val text: String,
    val subHint: String = "",
    val accent: Color = Color(0xFFE8A838),
    val canInteract: Boolean = false,
    val canGrabLeft: Boolean = false,
    val canGrabRight: Boolean = false
)

data class HudSnapshot(
    val chapterIndex: Int = 0,
    val chapterCode: String = "CAPÍTULO I",
    val chapterTitle: String = "A Recepção Esquecida",
    val objective: String = "",
    val stamina: Float = 1f,
    val isSprinting: Boolean = false,
    val flashlightOn: Boolean = true,
    val monsterDanger: Float = 0f, // 0..1 proximity / heartbeat
    val monsterChasing: Boolean = false,
    val monsterName: String = "",
    val focusPrompt: FocusPrompt? = null,
    val collectedKeys: List<String> = emptyList(),
    val leftHandCharged: Boolean = false,
    val rightHandCharged: Boolean = false,
    val leftHandActive: Boolean = false,
    val rightHandActive: Boolean = false,
    val toastMessage: String? = null,
    val activeLore: LoreItem? = null,
    val isPaused: Boolean = false,
    val isGameOver: Boolean = false,
    val isChapterComplete: Boolean = false,
    val isVictory: Boolean = false,
    val fps: Int = 60,
    val loreFoundCount: Int = 0,
    val loreTotalCount: Int = 2,
    val activeCheckpointName: String = "Entrada"
)
