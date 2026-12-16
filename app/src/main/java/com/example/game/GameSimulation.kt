package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.audio.GameAudioEngine
import com.example.data.SavedCheckpoint
import java.util.ArrayDeque
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin real-time game simulation:
 * - First-person movement, sprint stamina, head-bob, and sliding collision
 * - Multi-Grab dual mechanical arms (extend, latch, pull buttons, bridge circuits!)
 * - Monster AI FSM (DORMANT, PATROL, INVESTIGATE, STALK, CHASE, COOLDOWN) with BFS grid pathfinding
 * - Checkpoints, keys, VHS/Document lore items, door opening animations, and chapter exit detection
 */
class GameSimulation(
    private val audio: GameAudioEngine,
    private val onSaveCheckpoint: (SavedCheckpoint) -> Unit,
    private val onLoreFound: (String) -> Unit,
    private val onChapterUnlocked: (Int) -> Unit
) {
    @Volatile var chapter: ChapterDefinition = ChapterData.byIndex(0)
        private set

    // Player state
    var playerX = 0f
    var playerZ = 0f
    var playerYaw = 0f
    var playerPitch = 0f
    var headBobPhase = 0f
    var headBobOffset = 0f
    var stamina = 1f
    var isSprinting = false
    var flashlightOn = true
    var stepTimer = 0f

    // Input state (updated from UI thread)
    @Volatile var moveInputX = 0f
    @Volatile var moveInputY = 0f
    @Volatile var sprintPressed = false

    // Multi-Grab hands
    var leftHand = MultiGrabHand(HandSide.LEFT)
    var rightHand = MultiGrabHand(HandSide.RIGHT)

    // World entities
    var doors = mutableListOf<DoorObject>()
    var buttons = mutableListOf<GrabButton>()
    var powerNodes = mutableListOf<PowerNode>()
    var keys = mutableListOf<KeyItem>()
    var loreItems = mutableListOf<LoreItem>()
    var checkpoints = mutableListOf<CheckpointZone>()
    var triggers = mutableListOf<TriggerZone>()
    var monster = MonsterEntity(
        id = "m", name = "COSTURA", archetype = 0,
        x = 0f, z = 0f, patrolPoints = emptyList()
    )

    val collectedKeyIds = mutableSetOf<String>()
    var worldTime = 0f
    var flickerBoost = 0f
    var jumpscareTimer = 0f

    // UI/flow flags
    var isPaused = false
    var isGameOver = false
    var isChapterComplete = false
    var isVictory = false
    var activeLore: LoreItem? = null
    var activeCheckpointName = "Entrada"
    var currentObjective = ""
    var toastMessage: String? = null
    var toastTimer = 0f

    private var savedSpawnX = 0f
    private var savedSpawnZ = 0f
    private var savedSpawnYaw = 0f
    private var circuitExitReady = false

    fun loadChapter(index: Int, fromCheckpoint: SavedCheckpoint? = null) {
        val def = ChapterData.byIndex(index)
        chapter = def
        doors = def.doors.map { it.copy() }.toMutableList()
        buttons = def.buttons.map { it.copy() }.toMutableList()
        powerNodes = def.powerNodes.map { it.copy() }.toMutableList()
        keys = def.keys.map { it.copy() }.toMutableList()
        loreItems = def.loreItems.map { it.copy() }.toMutableList()
        checkpoints = def.checkpoints.map { it.copy() }.toMutableList()
        triggers = def.triggers.map { it.copy() }.toMutableList()
        collectedKeyIds.clear()

        savedSpawnX = fromCheckpoint?.takeIf { it.chapterIndex == index }?.spawnX ?: def.spawnX
        savedSpawnZ = fromCheckpoint?.takeIf { it.chapterIndex == index }?.spawnZ ?: def.spawnZ
        savedSpawnYaw = fromCheckpoint?.takeIf { it.chapterIndex == index }?.spawnYaw ?: def.spawnYaw
        activeCheckpointName = fromCheckpoint?.takeIf { it.chapterIndex == index }?.checkpointName ?: "Entrada"

        resetToCheckpoint()
        showToast(def.introMessage, 4.5f)
    }

    fun resetToCheckpoint() {
        playerX = savedSpawnX
        playerZ = savedSpawnZ
        playerYaw = savedSpawnYaw
        playerPitch = 0f
        stamina = 1f
        isSprinting = false
        sprintPressed = false
        moveInputX = 0f
        moveInputY = 0f
        headBobPhase = 0f
        headBobOffset = 0f
        stepTimer = 0f
        isGameOver = false
        isPaused = false
        isChapterComplete = false
        isVictory = false
        activeLore = null
        jumpscareTimer = 0f
        leftHand = MultiGrabHand(HandSide.LEFT)
        rightHand = MultiGrabHand(HandSide.RIGHT)
        currentObjective = chapter.initialObjective
        circuitExitReady = isCircuitEnergized("c3_escape")

        monster = MonsterEntity(
            id = "m_${chapter.index}",
            name = chapter.monsterName,
            archetype = chapter.monsterArchetype,
            x = chapter.monsterSpawn.first,
            z = chapter.monsterSpawn.second,
            state = if (chapter.monsterStartsActive) MonsterState.PATROL else MonsterState.DORMANT,
            patrolPoints = chapter.monsterPatrol,
            targetX = chapter.monsterSpawn.first,
            targetZ = chapter.monsterSpawn.second,
            baseSpeed = 1.95f + chapter.index * 0.2f,
            chaseSpeed = 4.15f + chapter.index * 0.22f
        )
    }

    fun lookDelta(dx: Float, dy: Float, sensitivity: Float, invertY: Boolean) {
        if (isPaused || isGameOver || isChapterComplete || activeLore != null) return
        val factor = 0.0042f * sensitivity
        playerYaw = normalizeAngle(playerYaw + dx * factor)
        val ySign = if (invertY) 1f else -1f
        playerPitch = (playerPitch + dy * factor * ySign).coerceIn(-0.95f, 0.95f)
    }

    fun fireMultiGrab(side: HandSide) {
        if (isPaused || isGameOver || isChapterComplete || activeLore != null) return
        val hand = if (side == HandSide.LEFT) leftHand else rightHand
        if (hand.phase == HandPhase.EXTENDING || hand.phase == HandPhase.RETRACTING) return

        val eye = Vec3(playerX, 1.62f + headBobOffset, playerZ)
        val dir = forwardFromYawPitch(playerYaw, playerPitch)
        val maxRange = 11.5f

        // Check buttons first
        var bestDist = maxRange
        var hitPos: Vec3? = null
        var hitId: String? = null
        var isNode = false

        for (b in buttons) {
            val to = Vec3(b.x, b.y, b.z) - eye
            val d = to.length()
            if (d < bestDist && d > 0.3f && to.normalized().dot(dir) > 0.89f && hasLineOfSight(playerX, playerZ, b.x, b.z)) {
                bestDist = d
                hitPos = Vec3(b.x, b.y, b.z)
                hitId = b.id
                isNode = false
            }
        }

        for (n in powerNodes) {
            val to = Vec3(n.x, n.y, n.z) - eye
            val d = to.length()
            if (d < bestDist && d > 0.3f && to.normalized().dot(dir) > 0.88f && hasLineOfSight(playerX, playerZ, n.x, n.z)) {
                bestDist = d
                hitPos = Vec3(n.x, n.y, n.z)
                hitId = n.id
                isNode = true
            }
        }

        val target = hitPos ?: (eye + dir * raycastWallDistance(eye, dir, maxRange))
        val updated = hand.copy(
            phase = HandPhase.EXTENDING,
            progress = 0.05f,
            targetWorld = target,
            attachedObjectId = if (isNode) "node:$hitId" else hitId,
            recoil = 1f
        )
        if (side == HandSide.LEFT) leftHand = updated else rightHand = updated
        audio.playGrabLaunch()

        // Noise alerts patrolling/dormant monsters gently
        alertMonsterBySound(playerX, playerZ, if (hitPos != null) 0.52f else 0.25f)
    }

    fun interact() {
        if (isPaused || isGameOver || isChapterComplete) return
        if (activeLore != null) {
            activeLore = null
            return
        }
        val eye = Vec3(playerX, 1.62f, playerZ)
        val dir = forwardFromYawPitch(playerYaw, playerPitch)

        // Check keys
        for (k in keys) {
            if (k.collected) continue
            val to = Vec3(k.x, k.y, k.z) - eye
            if (to.length() < 3.4f && to.normalized().dot(dir) > 0.78f && hasLineOfSight(playerX, playerZ, k.x, k.z)) {
                k.collected = true
                collectedKeyIds.add(k.id)
                audio.playPickup()
                showToast("Coletou: ${k.name}", 3.0f)
                updateObjectiveText()
                return
            }
        }

        // Check lore / VHS
        for (l in loreItems) {
            if (l.collected) continue
            val to = Vec3(l.x, l.y, l.z) - eye
            if (to.length() < 3.4f && to.normalized().dot(dir) > 0.78f && hasLineOfSight(playerX, playerZ, l.x, l.z)) {
                l.collected = true
                activeLore = l
                onLoreFound(l.id)
                audio.playPickup()
                return
            }
        }

        // Check close doors
        for (d in doors) {
            if (d.state != DoorState.CLOSED) continue
            val cx = (d.gridX + 0.5f) * LevelGeometryBuilder.CELL_SIZE
            val cz = (d.gridZ + 0.5f) * LevelGeometryBuilder.CELL_SIZE
            val dist = sqrt((cx - playerX) * (cx - playerX) + (cz - playerZ) * (cz - playerZ))
            val toDoor = Vec3(cx, 1.4f, cz) - eye
            if (dist < 4.2f && toDoor.normalized().dot(dir) > 0.35f && hasLineOfSight(playerX, playerZ, cx, cz)) {
                if (canOpenDoor(d)) {
                    openDoor(d)
                } else {
                    audio.playButtonClick()
                    val reason = when {
                        d.requiredKeyId != null -> "Requer chave!"
                        d.requiredButtonId != null -> "Use o Multi-Grab no botão!"
                        d.requiredCircuitId != null -> "Conecte a energia com o Multi-Grab!"
                        else -> "Trancada."
                    }
                    showToast(reason, 2.4f)
                }
                return
            }
        }

        // Fallback: allow interacting directly with nearby buttons or nodes
        for (b in buttons) {
            val dist = (Vec3(b.x, b.y, b.z) - eye).length()
            if (dist < 3.2f) {
                fireMultiGrab(b.handFilter ?: HandSide.LEFT)
                return
            }
        }
        for (n in powerNodes) {
            val dist = (Vec3(n.x, n.y, n.z) - eye).length()
            if (dist < 3.2f) {
                fireMultiGrab(HandSide.LEFT)
                return
            }
        }
    }

    fun toggleFlashlight() {
        flashlightOn = !flashlightOn
        audio.playButtonClick()
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        worldTime += dt
        if (flickerBoost > 0f) flickerBoost = (flickerBoost - dt * 0.6f).coerceAtLeast(0f)
        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastMessage = null
        }

        if (isPaused || activeLore != null || isChapterComplete || isVictory) {
            audio.monsterProximity = 0f
            audio.isChasing = false
            return
        }

        if (isGameOver) {
            jumpscareTimer += dt
            audio.monsterProximity = 0f
            audio.isChasing = false
            return
        }

        updatePlayer(dt)
        updateMultiGrab(dt)
        updateDoors(dt)
        updateZones()
        updateMonster(dt)
    }

    private fun updatePlayer(dt: Float) {
        val inputLen = sqrt(moveInputX * moveInputX + moveInputY * moveInputY).coerceAtMost(1f)
        val moving = inputLen > 0.08f
        isSprinting = moving && sprintPressed && stamina > 0.08f

        if (isSprinting) {
            stamina = (stamina - dt * 0.28f).coerceAtLeast(0f)
        } else {
            stamina = (stamina + dt * 0.18f).coerceAtMost(1f)
        }

        val speed = if (isSprinting) 5.5f else 3.3f
        val fwd = Vec3(sin(playerYaw), 0f, -cos(playerYaw))
        val right = rightFromYaw(playerYaw)
        val rawMove = fwd * (-moveInputY.coerceIn(-1f, 1f)) + right * moveInputX.coerceIn(-1f, 1f)
        val rawLength = sqrt(rawMove.x * rawMove.x + rawMove.z * rawMove.z)
        val moveVec = if (rawLength > 1f) rawMove * (1f / rawLength) else rawMove
        val dx = moveVec.x * speed * dt
        val dz = moveVec.z * speed * dt

        val radius = 0.58f
        if (!collides(playerX + dx, playerZ, radius)) playerX += dx
        if (!collides(playerX, playerZ + dz, radius)) playerZ += dz

        if (moving) {
            val bobSpeed = if (isSprinting) 12.5f else 7.8f
            headBobPhase += dt * bobSpeed
            headBobOffset = sin(headBobPhase) * (if (isSprinting) 0.068f else 0.036f)
            stepTimer += dt * (if (isSprinting) 1.65f else 1.0f)
            if (stepTimer > 0.48f) {
                stepTimer = 0f
                audio.playFootstep(isSprinting)
                if (isSprinting) alertMonsterBySound(playerX, playerZ, 0.48f)
            }
        } else {
            headBobOffset *= 0.85f
            stepTimer = 0.25f
        }
    }

    private fun updateMultiGrab(dt: Float) {
        leftHand = advanceHand(leftHand, dt)
        rightHand = advanceHand(rightHand, dt)
    }

    private fun advanceHand(hand: MultiGrabHand, dt: Float): MultiGrabHand {
        var h = hand.copy(recoil = (hand.recoil - dt * 4.5f).coerceAtLeast(0f))
        when (h.phase) {
            HandPhase.EXTENDING -> {
                val p = h.progress + dt * 5.2f
                if (p >= 1f) {
                    h = h.copy(progress = 1f, phase = HandPhase.ATTACHED)
                    val objId = h.attachedObjectId
                    if (objId != null) {
                        audio.playGrabAttach()
                        h = resolveGrabHit(h, objId)
                    } else {
                        h = h.copy(phase = HandPhase.RETRACTING)
                    }
                } else {
                    h = h.copy(progress = p)
                }
            }
            HandPhase.ATTACHED -> {
                h = h.copy(phase = HandPhase.RETRACTING, attachedObjectId = null)
            }
            HandPhase.RETRACTING -> {
                val p = h.progress - dt * 4.4f
                h = if (p <= 0f) h.copy(progress = 0f, phase = HandPhase.IDLE) else h.copy(progress = p)
            }
            HandPhase.IDLE -> Unit
        }
        return h
    }

    private fun resolveGrabHit(hand: MultiGrabHand, rawId: String): MultiGrabHand {
        if (rawId.startsWith("node:")) {
            val nodeId = rawId.removePrefix("node:")
            val node = powerNodes.find { it.id == nodeId } ?: return hand
            audio.playElectricArc()
            return when (node.role) {
                NodeRole.SOURCE -> {
                    showToast("Energia capturada na mão ${if (hand.side == HandSide.LEFT) "AZUL" else "VERMELHA"}!", 2.5f)
                    hand.copy(holdingPower = true)
                }
                NodeRole.RELAY -> {
                    if (hand.holdingPower || hasAnyOtherChargedHand(hand.side)) {
                        node.energized = true
                        showToast("Relé ativado! Leve a carga ao terminal final.", 2.8f)
                        updateObjectiveText()
                        hand.copy(holdingPower = true)
                    } else {
                        showToast("Primeiro capture energia na Fonte azul!", 2.5f)
                        hand
                    }
                }
                NodeRole.TARGET -> {
                    val relaysDone = powerNodes.filter { it.circuitId == node.circuitId && it.role == NodeRole.RELAY }
                        .all { it.energized }
                    if (!relaysDone) {
                        showToast("Ative o Relé intermediário primeiro!", 2.6f)
                        hand
                    } else if (hand.holdingPower || hasAnyOtherChargedHand(hand.side)) {
                        node.energized = true
                        showToast("Circuito energizado! Portão liberado!", 3.2f)
                        flickerBoost = 1f
                        if (node.circuitId == "c3_escape") {
                            circuitExitReady = true
                        }
                        doors.filter { it.requiredCircuitId == node.circuitId }.forEach { openDoor(it) }
                        updateObjectiveText()
                        hand.copy(holdingPower = false)
                    } else {
                        showToast("Traga energia da Fonte usando o Multi-Grab!", 2.5f)
                        hand
                    }
                }
            }
        }

        val btn = buttons.find { it.id == rawId } ?: return hand
        if (btn.handFilter != null && btn.handFilter != hand.side) {
            val expected = if (btn.handFilter == HandSide.LEFT) "AZUL" else "VERMELHA"
            showToast("Este botão exige a mão $expected!", 2.2f)
            return hand
        }
        if (!btn.activated) {
            btn.activated = true
            audio.playButtonClick()
            showToast("${btn.label} ativado!", 2.4f)
            doors.filter { it.requiredButtonId == btn.id }.forEach { openDoor(it) }
            updateObjectiveText()
        }
        return hand
    }

    private fun hasAnyOtherChargedHand(side: HandSide): Boolean =
        if (side == HandSide.LEFT) rightHand.holdingPower else leftHand.holdingPower

    private fun canOpenDoor(d: DoorObject): Boolean {
        if (d.requiredKeyId != null && !collectedKeyIds.contains(d.requiredKeyId)) return false
        if (d.requiredButtonId != null && buttons.find { it.id == d.requiredButtonId }?.activated != true) return false
        if (d.requiredCircuitId != null && !isCircuitEnergized(d.requiredCircuitId)) return false
        return true
    }

    private fun isCircuitEnergized(circuitId: String): Boolean {
        val target = powerNodes.find { it.circuitId == circuitId && it.role == NodeRole.TARGET }
        return target?.energized == true
    }

    private fun openDoor(d: DoorObject) {
        if (d.state == DoorState.OPEN || d.state == DoorState.OPENING) return
        d.state = DoorState.OPENING
        audio.playDoorCreak()
        alertMonsterBySound(
            (d.gridX + 0.5f) * LevelGeometryBuilder.CELL_SIZE,
            (d.gridZ + 0.5f) * LevelGeometryBuilder.CELL_SIZE,
            0.58f
        )
    }

    private fun updateDoors(dt: Float) {
        for (d in doors) {
            if (d.state == DoorState.OPENING) {
                d.openAmount = (d.openAmount + dt * 0.95f).coerceAtMost(1f)
                if (d.openAmount >= 1f) d.state = DoorState.OPEN
            }
        }
    }

    private fun updateZones() {
        for (cp in checkpoints) {
            if (cp.triggered) continue
            val d = sqrt((playerX - cp.x) * (playerX - cp.x) + (playerZ - cp.z) * (playerZ - cp.z))
            if (d < cp.radius) {
                cp.triggered = true
                savedSpawnX = cp.x
                savedSpawnZ = cp.z
                savedSpawnYaw = playerYaw
                activeCheckpointName = cp.name
                onSaveCheckpoint(SavedCheckpoint(chapter.index, cp.x, cp.z, playerYaw, cp.name))
                audio.playCheckpoint()
                showToast("Checkpoint salvo: ${cp.name}", 2.6f)
            }
        }

        for (t in triggers) {
            if (t.triggered) continue
            val d = sqrt((playerX - t.x) * (playerX - t.x) + (playerZ - t.z) * (playerZ - t.z))
            if (d < t.radius) {
                t.triggered = true
                if (t.action == "wake_monster" && monster.state == MonsterState.DORMANT) {
                    monster.state = MonsterState.PATROL
                    flickerBoost = 1f
                    audio.playMonsterVocal(monster.archetype, 0.72f)
                }
                if (t.payload.isNotEmpty()) showToast(t.payload, 3.6f)
            }
        }

        // Chapter exit check
        val exitDist = sqrt((playerX - chapter.exitX) * (playerX - chapter.exitX) + (playerZ - chapter.exitZ) * (playerZ - chapter.exitZ))
        val exitAllowed = chapter.index != 2 || circuitExitReady
        if (exitDist < 2.25f && exitAllowed) {
            audio.playCheckpoint()
            if (chapter.index >= 2) {
                isVictory = true
            } else {
                isChapterComplete = true
                onChapterUnlocked(chapter.index + 1)
            }
        }
    }

    private fun alertMonsterBySound(x: Float, z: Float, amount: Float) {
        if (monster.state == MonsterState.DORMANT) return
        val dist = sqrt((monster.x - x) * (monster.x - x) + (monster.z - z) * (monster.z - z))
        if (dist < 16f) {
            monster.targetX = x
            monster.targetZ = z
            if (monster.state == MonsterState.PATROL || monster.state == MonsterState.COOLDOWN) {
                monster.state = MonsterState.INVESTIGATE
                monster.stateTimer = 5.5f
                monster.pathTimer = 0f
                audio.playMonsterVocal(monster.archetype, 0.42f)
            }
        }
    }

    private fun updateMonster(dt: Float) {
        monster.animTime += dt
        val distToPlayer = sqrt((monster.x - playerX) * (monster.x - playerX) + (monster.z - playerZ) * (monster.z - playerZ))
        val prox = (1f - (distToPlayer / 16f)).coerceIn(0f, 1f)
        audio.monsterProximity = if (monster.state == MonsterState.DORMANT) 0f else prox
        audio.isChasing = monster.state == MonsterState.CHASE

        if (monster.state == MonsterState.DORMANT) return

        val seesPlayer = distToPlayer < monster.sightRange && hasLineOfSight(monster.x, monster.z, playerX, playerZ)

        when (monster.state) {
            MonsterState.PATROL -> {
                if (seesPlayer) {
                    monster.state = MonsterState.STALK
                    monster.stateTimer = 1.6f
                    audio.playMonsterVocal(monster.archetype, 0.6f)
                } else if (monster.patrolPoints.isNotEmpty()) {
                    val wp = monster.patrolPoints[monster.patrolIndex % monster.patrolPoints.size]
                    monster.targetX = wp.first
                    monster.targetZ = wp.second
                    if (sqrt((monster.x - wp.first) * (monster.x - wp.first) + (monster.z - wp.second) * (monster.z - wp.second)) < 1.2f) {
                        monster.patrolIndex = (monster.patrolIndex + 1) % monster.patrolPoints.size
                    }
                }
            }
            MonsterState.INVESTIGATE -> {
                monster.stateTimer -= dt
                if (seesPlayer) {
                    monster.state = MonsterState.CHASE
                    monster.stateTimer = 7f
                    audio.playMonsterVocal(monster.archetype, 0.8f)
                } else if (monster.stateTimer <= 0f || distToPoint(monster.x, monster.z, monster.targetX, monster.targetZ) < 1.2f) {
                    monster.state = MonsterState.PATROL
                }
            }
            MonsterState.STALK -> {
                monster.targetX = playerX
                monster.targetZ = playerZ
                monster.stateTimer -= dt
                if (!seesPlayer) {
                    monster.state = MonsterState.INVESTIGATE
                    monster.stateTimer = 4f
                } else if (monster.stateTimer <= 0f || distToPlayer < 8.5f) {
                    monster.state = MonsterState.CHASE
                    monster.stateTimer = 8f
                    audio.playMonsterVocal(monster.archetype, 0.85f)
                }
            }
            MonsterState.CHASE -> {
                monster.targetX = playerX
                monster.targetZ = playerZ
                if (seesPlayer) {
                    monster.stateTimer = 6.5f
                } else {
                    monster.stateTimer -= dt
                    if (monster.stateTimer <= 0f) {
                        monster.state = MonsterState.COOLDOWN
                        monster.stateTimer = 3.5f
                    }
                }
                if (distToPlayer < 1.48f) {
                    isGameOver = true
                    jumpscareTimer = 0f
                    audio.playJumpscare()
                    return
                }
            }
            MonsterState.COOLDOWN -> {
                monster.stateTimer -= dt
                if (monster.stateTimer <= 0f) monster.state = MonsterState.PATROL
            }
            MonsterState.DORMANT -> Unit
        }

        // Move using BFS grid pathfinding around walls
        monster.pathTimer -= dt
        if (monster.pathTimer <= 0f) {
            monster.pathTimer = 0.55f
            monster.path = findPath(monster.x, monster.z, monster.targetX, monster.targetZ)
        }

        var moveX = monster.targetX
        var moveZ = monster.targetZ
        if (monster.path.isNotEmpty()) {
            val next = monster.path.first()
            moveX = (next.first + 0.5f) * LevelGeometryBuilder.CELL_SIZE
            moveZ = (next.second + 0.5f) * LevelGeometryBuilder.CELL_SIZE
            if (distToPoint(monster.x, monster.z, moveX, moveZ) < 0.7f) {
                monster.path = monster.path.drop(1)
            }
        }

        val dx = moveX - monster.x
        val dz = moveZ - monster.z
        val d = sqrt(dx * dx + dz * dz)
        if (d > 0.1f) {
            val speed = when (monster.state) {
                MonsterState.CHASE -> monster.chaseSpeed
                MonsterState.STALK -> monster.baseSpeed * 1.15f
                MonsterState.COOLDOWN -> monster.baseSpeed * 0.65f
                else -> monster.baseSpeed
            }
            val nx = dx / d
            val nz = dz / d
            val stepX = nx * speed * dt
            val stepZ = nz * speed * dt
            if (!collides(monster.x + stepX, monster.z, 0.5f)) monster.x += stepX
            if (!collides(monster.x, monster.z + stepZ, 0.5f)) monster.z += stepZ
            val targetYaw = atan2(nx, -nz)
            monster.yaw += normalizeAngle(targetYaw - monster.yaw) * (dt * 6f).coerceAtMost(1f)
        }
    }

    private fun updateObjectiveText() {
        currentObjective = when (chapter.index) {
            0 -> when {
                isCircuitEnergized("c1_main") -> "Fuja pelo Portão Leste até a Linha de Montagem!"
                buttons.find { it.id == "b1_gen" }?.activated == true -> "Transfira energia da Fonte ao Terminal na sala norte."
                buttons.find { it.id == "b1_lobby" }?.activated == true -> "Use a mão VERMELHA no Gerador e encontre a Chave do Depósito."
                else -> chapter.initialObjective
            }
            1 -> when {
                isCircuitEnergized("c2_line") -> "Corra para o Elevador de Carga a nordeste!"
                powerNodes.find { it.id == "p2_r1" }?.energized == true -> "Leve energia do Relé para o Painel do Elevador (Leste)."
                buttons.find { it.id == "b2_ctrl" }?.activated == true -> "Capture energia na Turbina Oeste e ative o Relé da Cabine."
                else -> chapter.initialObjective
            }
            else -> when {
                circuitExitReady -> "CORRA! Alcance o Elevador de Emergência a nordeste!"
                collectedKeyIds.contains("k3_valve") -> "Abra a Câmara e conecte a Caldeira ao Elevador!"
                else -> "Use a mão AZUL na válvula e encontre a Chave da Caldeira."
            }
        }
    }

    fun buildFocusPrompt(): FocusPrompt? {
        if (isPaused || isGameOver || activeLore != null) return null
        val eye = Vec3(playerX, 1.62f, playerZ)
        val dir = forwardFromYawPitch(playerYaw, playerPitch)

        for (k in keys) {
            if (k.collected) continue
            val to = Vec3(k.x, k.y, k.z) - eye
            if (to.length() < 3.4f && to.normalized().dot(dir) > 0.78f && hasLineOfSight(playerX, playerZ, k.x, k.z)) {
                return FocusPrompt(k.name, "Toque em USAR", Color(0xFFE8A838), canInteract = true)
            }
        }
        for (l in loreItems) {
            if (l.collected) continue
            val to = Vec3(l.x, l.y, l.z) - eye
            if (to.length() < 3.4f && to.normalized().dot(dir) > 0.78f && hasLineOfSight(playerX, playerZ, l.x, l.z)) {
                return FocusPrompt(l.title, "${l.typeLabel} — USAR", Color(0xFF5CE08C), canInteract = true)
            }
        }
        for (b in buttons) {
            val to = Vec3(b.x, b.y, b.z) - eye
            if (to.length() < 11.5f && to.normalized().dot(dir) > 0.88f && hasLineOfSight(playerX, playerZ, b.x, b.z)) {
                val hint = when (b.handFilter) {
                    HandSide.LEFT -> "Dispare mão AZUL"
                    HandSide.RIGHT -> "Dispare mão VERMELHA"
                    null -> "Dispare Multi-Grab"
                }
                return FocusPrompt(
                    b.label,
                    if (b.activated) "Ativado" else hint,
                    if (b.handFilter == HandSide.RIGHT) Color(0xFFE24444) else Color(0xFF2CC5F6),
                    canGrabLeft = b.handFilter != HandSide.RIGHT,
                    canGrabRight = b.handFilter != HandSide.LEFT
                )
            }
        }
        for (n in powerNodes) {
            val to = Vec3(n.x, n.y, n.z) - eye
            if (to.length() < 11.5f && to.normalized().dot(dir) > 0.88f && hasLineOfSight(playerX, playerZ, n.x, n.z)) {
                return FocusPrompt(
                    n.label,
                    when (n.role) {
                        NodeRole.SOURCE -> "Capture energia com Multi-Grab"
                        NodeRole.RELAY -> if (n.energized) "Energizado" else "Conecte a energia aqui"
                        NodeRole.TARGET -> if (n.energized) "Ligado" else "Transfira a energia aqui"
                    },
                    Color(0xFF2CC5F6),
                    canGrabLeft = true,
                    canGrabRight = true
                )
            }
        }
        for (d in doors) {
            if (d.state != DoorState.CLOSED) continue
            val cx = (d.gridX + 0.5f) * LevelGeometryBuilder.CELL_SIZE
            val cz = (d.gridZ + 0.5f) * LevelGeometryBuilder.CELL_SIZE
            val toDoor = Vec3(cx, 1.4f, cz) - eye
            if (distToPoint(playerX, playerZ, cx, cz) < 4.0f &&
                toDoor.normalized().dot(dir) > 0.35f && hasLineOfSight(playerX, playerZ, cx, cz)
            ) {
                return FocusPrompt(
                    d.label,
                    if (canOpenDoor(d)) "Toque em USAR" else "Trancada",
                    Color(d.colorAccent),
                    canInteract = true
                )
            }
        }
        return null
    }

    fun collides(x: Float, z: Float, radius: Float): Boolean {
        val cs = LevelGeometryBuilder.CELL_SIZE
        val minGX = floor((x - radius) / cs).toInt()
        val maxGX = floor((x + radius) / cs).toInt()
        val minGZ = floor((z - radius) / cs).toInt()
        val maxGZ = floor((z + radius) / cs).toInt()
        for (gz in minGZ..maxGZ) {
            for (gx in minGX..maxGX) {
                if (!isBlockedCell(gx, gz)) continue
                val nearestX = x.coerceIn(gx * cs, (gx + 1) * cs)
                val nearestZ = z.coerceIn(gz * cs, (gz + 1) * cs)
                val dx = x - nearestX
                val dz = z - nearestZ
                if (dx * dx + dz * dz < radius * radius) return true
            }
        }
        return false
    }

    private fun isBlockedCell(gx: Int, gz: Int): Boolean {
        val map = chapter.map
        if (gz < 0 || gz >= map.size || gx < 0 || gx >= map[gz].length) return true
        // A door may replace a wall cell in the map. Its animated state must take precedence.
        val door = doors.firstOrNull { it.gridX == gx && it.gridZ == gz }
        if (door != null) return door.openAmount < 0.72f
        return map[gz][gx] == '#'
    }

    private fun raycastWallDistance(origin: Vec3, dir: Vec3, maxDist: Float): Float {
        var t = 0.2f
        val step = 0.25f
        while (t < maxDist) {
            val p = origin + dir * t
            val gx = floor(p.x / LevelGeometryBuilder.CELL_SIZE).toInt()
            val gz = floor(p.z / LevelGeometryBuilder.CELL_SIZE).toInt()
            if (isBlockedCell(gx, gz)) return t
            t += step
        }
        return maxDist
    }

    private fun hasLineOfSight(x0: Float, z0: Float, x1: Float, z1: Float): Boolean {
        val dx = x1 - x0
        val dz = z1 - z0
        val d = sqrt(dx * dx + dz * dz)
        val steps = (d / 0.4f).toInt().coerceAtLeast(1)
        for (i in 1 until steps) {
            val f = i.toFloat() / steps
            val gx = floor((x0 + dx * f) / LevelGeometryBuilder.CELL_SIZE).toInt()
            val gz = floor((z0 + dz * f) / LevelGeometryBuilder.CELL_SIZE).toInt()
            val targetGX = floor(x1 / LevelGeometryBuilder.CELL_SIZE).toInt()
            val targetGZ = floor(z1 / LevelGeometryBuilder.CELL_SIZE).toInt()
            if ((gx != targetGX || gz != targetGZ) && isBlockedCell(gx, gz)) return false
        }
        return true
    }

    private fun findPath(sx: Float, sz: Float, tx: Float, tz: Float): List<Pair<Int, Int>> {
        val cs = LevelGeometryBuilder.CELL_SIZE
        val start = floor(sx / cs).toInt() to floor(sz / cs).toInt()
        val goal = floor(tx / cs).toInt() to floor(tz / cs).toInt()
        if (start == goal) return emptyList()

        val q = ArrayDeque<Pair<Int, Int>>()
        val parent = HashMap<Pair<Int, Int>, Pair<Int, Int>>()
        q.add(start)
        parent[start] = start

        val dirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        var found = false
        var visited = 0
        while (q.isNotEmpty() && visited < 180) {
            val cur = q.removeFirst()
            visited++
            if (cur == goal) {
                found = true
                break
            }
            for ((ox, oz) in dirs) {
                val nx = cur.first + ox
                val nz = cur.second + oz
                val next = nx to nz
                if (next !in parent && !isBlockedCell(nx, nz)) {
                    parent[next] = cur
                    q.add(next)
                }
            }
        }
        if (!found) return emptyList()
        val path = ArrayList<Pair<Int, Int>>()
        var cur = goal
        while (cur != start) {
            path.add(cur)
            cur = parent[cur] ?: break
        }
        path.reverse()
        return path
    }

    private fun distToPoint(x0: Float, z0: Float, x1: Float, z1: Float): Float =
        sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0))

    fun showToast(msg: String, duration: Float = 2.8f) {
        toastMessage = msg
        toastTimer = duration
    }

    fun snapshot(fps: Int): HudSnapshot {
        val dist = sqrt((monster.x - playerX) * (monster.x - playerX) + (monster.z - playerZ) * (monster.z - playerZ))
        val danger = if (monster.state == MonsterState.DORMANT) 0f else (1f - dist / 15f).coerceIn(0f, 1f)
        return HudSnapshot(
            chapterIndex = chapter.index,
            chapterCode = chapter.code,
            chapterTitle = chapter.title,
            objective = currentObjective,
            stamina = stamina,
            isSprinting = isSprinting,
            flashlightOn = flashlightOn,
            monsterDanger = danger,
            monsterChasing = monster.state == MonsterState.CHASE,
            monsterName = monster.name,
            focusPrompt = buildFocusPrompt(),
            collectedKeys = keys.filter { it.collected }.map { it.name },
            leftHandCharged = leftHand.holdingPower,
            rightHandCharged = rightHand.holdingPower,
            leftHandActive = leftHand.phase != HandPhase.IDLE,
            rightHandActive = rightHand.phase != HandPhase.IDLE,
            toastMessage = toastMessage,
            activeLore = activeLore,
            isPaused = isPaused,
            isGameOver = isGameOver,
            isChapterComplete = isChapterComplete,
            isVictory = isVictory,
            fps = fps,
            loreFoundCount = loreItems.count { it.collected },
            loreTotalCount = loreItems.size,
            activeCheckpointName = activeCheckpointName
        )
    }
}
