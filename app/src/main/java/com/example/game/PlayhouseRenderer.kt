package com.example.game

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * High-performance OpenGL ES 2.0 horror renderer with:
 * - Adaptive texture size & light/dust quality (BAIXA / MÉDIA / ALTA)
 * - Adjustable FPS frame limiter (30 / 60 FPS)
 * - Dynamic flashlight + flickering ceiling lights + volumetric light cones
 * - Articulated 3D toy monsters: COSTURA, TICK-TOCK, and RISO DE FERRO
 * - First-person Multi-Grab mechanical arms with extendable cables & live electric arcs
 */
class PlayhouseRenderer(
    private val sim: GameSimulation,
    @Volatile var settings: GameSettings,
    private val onHudUpdate: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private var shader: ShaderProgram? = null
    private var textures: ProceduralTextures.TextureSet? = null
    private var builtLevel: LevelGeometryBuilder.BuiltLevel? = null
    private var builtChapterIndex = -1
    private var builtQuality: GraphicsQuality? = null

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val inverseModelMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val lightPosBuf = FloatArray(18)
    private val lightColBuf = FloatArray(18)

    private var lastFrameNs = System.nanoTime()
    private var hudAccum = 0f
    private var fpsCounter = 0
    private var fpsAccum = 0f
    private var currentFps = 60

    // Ambient dust particles
    private val dustCount = 48
    private val dustX = FloatArray(dustCount)
    private val dustY = FloatArray(dustCount)
    private val dustZ = FloatArray(dustCount)
    private val dustSeed = FloatArray(dustCount)

    init {
        val rng = Random(1337)
        for (i in 0 until dustCount) {
            dustX[i] = (rng.nextFloat() - 0.5f) * 28f
            dustY[i] = 0.4f + rng.nextFloat() * 3.0f
            dustZ[i] = (rng.nextFloat() - 0.5f) * 28f
            dustSeed[i] = rng.nextFloat() * 6.28f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        shader = ShaderProgram()
        builtChapterIndex = -1
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 68f, aspect, 0.12f, 56f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val targetNs = 1_000_000_000L / settings.fpsLimit.coerceIn(30, 60)
        val elapsedNs = now - lastFrameNs
        if (elapsedNs < targetNs) {
            val sleepMs = (targetNs - elapsedNs) / 1_000_000L
            if (sleepMs > 1L) {
                try {
                    Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {
                }
            }
        }
        val frameNow = System.nanoTime()
        val dt = ((frameNow - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = frameNow

        fpsCounter++
        fpsAccum += dt
        if (fpsAccum >= 0.5f) {
            currentFps = (fpsCounter / fpsAccum).toInt().coerceIn(1, 120)
            fpsCounter = 0
            fpsAccum = 0f
        }

        sim.step(dt)

        hudAccum += dt
        if (hudAccum >= 0.06f) {
            hudAccum = 0f
            onHudUpdate(sim.snapshot(currentFps))
        }

        val ch = sim.chapter
        if (builtChapterIndex != ch.index || builtQuality != settings.quality) {
            ProceduralTextures.release(textures)
            val texSize = when (settings.quality) {
                GraphicsQuality.LOW -> 128
                GraphicsQuality.MEDIUM -> 256
                GraphicsQuality.HIGH -> 512
            }
            textures = ProceduralTextures.create(ch.wallTheme, texSize)
            builtLevel = LevelGeometryBuilder.build(ch)
            builtChapterIndex = ch.index
            builtQuality = settings.quality
        }

        val sh = shader ?: return
        val tex = textures ?: return
        val lvl = builtLevel ?: return

        GLES20.glClearColor(ch.fogR, ch.fogG, ch.fogB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(sh.programId)

        // Camera transform (jumpscare shake if caught!)
        var camX = sim.playerX
        var camY = 1.62f + sim.headBobOffset
        var camZ = sim.playerZ
        var yaw = sim.playerYaw
        var pitch = sim.playerPitch

        if (sim.isGameOver) {
            val dx = sim.monster.x - sim.playerX
            val dz = sim.monster.z - sim.playerZ
            yaw = atan2(dx, -dz)
            pitch = 0.08f + sin(sim.worldTime * 48f) * 0.08f
            camX += cos(sim.worldTime * 55f) * 0.06f
            camY += sin(sim.worldTime * 62f) * 0.06f
        }

        val lookDir = forwardFromYawPitch(yaw, pitch)
        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            camX + lookDir.x, camY + lookDir.y, camZ + lookDir.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Global uniforms
        GLES20.glUniform3f(sh.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(sh.uFlashDir, lookDir.x, lookDir.y, lookDir.z)
        GLES20.glUniform1f(sh.uFlashOn, if (sim.flashlightOn) 1f else 0f)
        GLES20.glUniform3f(sh.uFogColor, ch.fogR, ch.fogG, ch.fogB)
        val fogMul = when (settings.quality) {
            GraphicsQuality.LOW -> 1.18f
            GraphicsQuality.MEDIUM -> 1.0f
            GraphicsQuality.HIGH -> 0.92f
        }
        GLES20.glUniform1f(sh.uFogDensity, ch.fogDensity * fogMul)
        GLES20.glUniform1f(sh.uAmbient, ch.ambientBoost)

        // Upload closest flickering point lights
        val maxLights = when (settings.quality) {
            GraphicsQuality.LOW -> 3
            GraphicsQuality.MEDIUM -> 5
            GraphicsQuality.HIGH -> 6
        }
        val activeLights = ch.lights
            .sortedBy { light ->
                val dx = light.x - camX
                val dy = light.y - camY
                val dz = light.z - camZ
                dx * dx + dy * dy + dz * dz
            }
            .take(maxLights)
        GLES20.glUniform1i(sh.uLightCount, activeLights.size)
        for (i in activeLights.indices) {
            val l = activeLights[i]
            val flicker = 0.82f + 0.18f * sin(sim.worldTime * 5.2f + l.flickerSeed * 9f)
            val storm = if (sim.flickerBoost > 0f) (0.35f + 0.65f * abs(sin(sim.worldTime * 22f + i))) else 1f
            val k = l.intensity * flicker * storm
            lightPosBuf[i * 3] = l.x
            lightPosBuf[i * 3 + 1] = l.y
            lightPosBuf[i * 3 + 2] = l.z
            lightColBuf[i * 3] = l.r * k
            lightColBuf[i * 3 + 1] = l.g * k
            lightColBuf[i * 3 + 2] = l.b * k
        }
        GLES20.glUniform3fv(sh.uLightPos, maxLights, lightPosBuf, 0)
        GLES20.glUniform3fv(sh.uLightColor, maxLights, lightColBuf, 0)

        // Draw static environment
        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(sh, lvl.walls, tex.wall, 1f, 1f, 1f, 1f, 0f)
        drawMesh(sh, lvl.floors, tex.floor, 1f, 1f, 1f, 1f, 0f)
        drawMesh(sh, lvl.ceilings, tex.ceiling, 1f, 1f, 1f, 1f, 0f)
        if (lvl.crates.vertexCount > 0) drawMesh(sh, lvl.crates, tex.crate, 1f, 1f, 1f, 1f, 0f)
        if (lvl.metalProps.vertexCount > 0) drawMesh(sh, lvl.metalProps, tex.metal, 0.9f, 0.9f, 0.92f, 1f, 0f)

        // Doors
        for (d in sim.doors) {
            val cx = (d.gridX + 0.5f) * LevelGeometryBuilder.CELL_SIZE
            val cz = (d.gridZ + 0.5f) * LevelGeometryBuilder.CELL_SIZE
            val riseY = d.openAmount * 3.1f
            drawBox(
                sh, lvl.unitCube, tex.door,
                cx, 1.75f + riseY, cz,
                LevelGeometryBuilder.CELL_SIZE, 3.5f, 0.24f, 0f,
                1f, 1f, 1f, 1f, 0f
            )
        }

        // Ceiling lamp fixtures
        for (l in ch.lights) {
            drawBox(
                sh, lvl.unitCube, tex.white,
                l.x, 3.52f, l.z,
                0.7f, 0.08f, 0.28f, 0f,
                l.r, l.g, l.b, 1f, 0.95f
            )
        }

        // Exit beacon arch
        drawBox(
            sh, lvl.unitCube, tex.white,
            ch.exitX, 2.95f, ch.exitZ,
            1.4f, 0.22f, 0.22f, 0f,
            0.35f, 1.0f, 0.55f, 1f, 1f
        )

        // Interactive Multi-Grab buttons
        for (b in sim.buttons) {
            val isRight = b.handFilter == HandSide.RIGHT
            val r = if (b.activated) 0.3f else if (isRight) 0.95f else 0.18f
            val g = if (b.activated) 0.95f else if (isRight) 0.25f else 0.78f
            val bl = if (b.activated) 0.45f else if (isRight) 0.28f else 0.98f
            drawBox(sh, lvl.unitCube, tex.metal, b.x, b.y, b.z, 0.55f, 0.65f, 0.16f, 0f, 0.5f, 0.5f, 0.55f, 1f, 0f)
            drawBox(sh, lvl.unitCube, tex.white, b.x, b.y, b.z + b.normalZ * 0.11f, 0.34f, 0.34f, 0.09f, 0f, r, g, bl, 1f, 1f)
        }

        // Power circuit nodes
        for (n in sim.powerNodes) {
            val pulse = 0.75f + 0.25f * sin(sim.worldTime * 6f)
            val (r, g, bl) = when {
                n.energized -> Triple(0.18f * pulse, 0.88f * pulse, 1.0f)
                n.role == NodeRole.RELAY -> Triple(0.95f, 0.68f, 0.18f)
                else -> Triple(0.95f, 0.26f, 0.22f)
            }
            drawBox(sh, lvl.unitCube, tex.metal, n.x, n.y, n.z, 0.72f, 0.95f, 0.24f, 0f, 0.45f, 0.45f, 0.5f, 1f, 0f)
            drawBox(sh, lvl.unitCube, tex.white, n.x, n.y, n.z + 0.16f, 0.42f, 0.42f, 0.14f, 0f, r, g, bl, 1f, 1f)
        }

        // Keys (floating rotating gold badge)
        for (k in sim.keys) {
            if (k.collected) continue
            val bob = sin(sim.worldTime * 3.2f) * 0.12f
            drawBox(sh, lvl.unitCube, tex.white, k.x, k.y + bob, k.z, 0.32f, 0.14f, 0.10f, sim.worldTime * 90f, 1.0f, 0.78f, 0.22f, 1f, 0.92f)
        }

        // VHS / Document lore items
        for (l in sim.loreItems) {
            if (l.collected) continue
            val bob = sin(sim.worldTime * 2.5f + 1.2f) * 0.08f
            drawBox(sh, lvl.unitCube, tex.white, l.x, l.y + bob, l.z, 0.36f, 0.08f, 0.24f, sim.worldTime * 45f, 0.35f, 0.95f, 0.58f, 1f, 0.9f)
        }

        // Articulated 3D Monster!
        drawMonster(sh, lvl.unitCube, lvl.unitSphere, tex, sim.monster)

        // Volumetric light cones & dust motes (Medium / High)
        if (settings.quality != GraphicsQuality.LOW) {
            GLES20.glDepthMask(false)
            for (l in activeLights) {
                if (!l.isVolumetric) continue
                drawBox(
                    sh, lvl.unitCube, tex.white,
                    l.x, 2.0f, l.z,
                    1.25f, 2.9f, 1.25f, 0f,
                    l.r, l.g, l.b, 0.065f, 1f
                )
            }
            val pCount = if (settings.quality == GraphicsQuality.HIGH) dustCount else dustCount / 2
            for (i in 0 until pCount) {
                val px = sim.playerX + ((dustX[i] + sin(sim.worldTime * 0.35f + dustSeed[i]) * 1.4f)) % 14f
                val py = (dustY[i] + sin(sim.worldTime * 0.5f + dustSeed[i]) * 0.4f).coerceIn(0.3f, 3.2f)
                val pz = sim.playerZ + ((dustZ[i] + cos(sim.worldTime * 0.3f + dustSeed[i]) * 1.4f)) % 14f
                drawBox(sh, lvl.unitCube, tex.white, px, py, pz, 0.04f, 0.04f, 0.04f, 0f, 0.85f, 0.78f, 0.65f, 0.35f, 1f)
            }
            GLES20.glDepthMask(true)
        }

        // Draw Multi-Grab cables in world space
        drawCable(sh, lvl.unitSphere, tex.white, sim.leftHand, camX, camY, camZ, yaw, -0.34f, 0.17f, 0.78f, 0.96f)
        drawCable(sh, lvl.unitSphere, tex.white, sim.rightHand, camX, camY, camZ, yaw, 0.34f, 0.92f, 0.27f, 0.27f)

        // First-person Multi-Grab articulated arms rendered cleanly over foreground
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        drawFirstPersonHands(sh, lvl.unitCube, tex, camX, camY, camZ, yaw, pitch)
    }

    private fun drawMonster(sh: ShaderProgram, cube: MeshBuffer, sphere: MeshBuffer, tex: ProceduralTextures.TextureSet, m: MonsterEntity) {
        if (m.state == MonsterState.DORMANT && sim.chapter.index == 0) return
        val deg = (-m.yaw * 180f / PI.toFloat())
        val stride = if (m.state == MonsterState.CHASE) 11f else 4.5f
        val sway = sin(m.animTime * stride) * (if (m.state == MonsterState.CHASE) 0.16f else 0.06f)
        val armSwing = sin(m.animTime * stride) * 0.45f
        val rx = cos(m.yaw)
        val rz = sin(m.yaw)
        val fx = sin(m.yaw)
        val fz = -cos(m.yaw)

        val (bodyR, bodyG, bodyB) = when (m.archetype) {
            0 -> Triple(0.28f, 0.44f, 0.50f) // COSTURA: faded stitched teal
            1 -> Triple(0.68f, 0.48f, 0.20f) // TICK-TOCK: oxidized brass
            else -> Triple(0.42f, 0.16f, 0.16f) // RISO DE FERRO: blood-rust iron
        }
        val bodyTex = if (m.archetype == 0) tex.porcelain else tex.metal
        val heightScale = when (m.archetype) {
            0 -> 1.0f
            1 -> 1.18f
            else -> 1.24f
        }

        // Legs
        drawBox(sh, cube, bodyTex, m.x - rx * 0.24f, 0.55f * heightScale, m.z - rz * 0.24f, 0.24f, 1.1f * heightScale, 0.26f, deg, bodyR, bodyG, bodyB, 1f, 0f)
        drawBox(sh, cube, bodyTex, m.x + rx * 0.24f, 0.55f * heightScale, m.z + rz * 0.24f, 0.24f, 1.1f * heightScale, 0.26f, deg, bodyR, bodyG, bodyB, 1f, 0f)

        // Torso
        drawBox(sh, sphere, bodyTex, m.x + sway * rx, 1.55f * heightScale, m.z + sway * rz, 0.76f, 1.08f * heightScale, 0.52f, deg, bodyR, bodyG, bodyB, 1f, 0f)

        // Long reaching arms
        drawBox(
            sh, cube, bodyTex,
            m.x - rx * 0.56f + fx * (0.28f + armSwing * 0.35f),
            1.45f * heightScale,
            m.z - rz * 0.56f + fz * (0.28f + armSwing * 0.35f),
            0.22f, 1.15f * heightScale, 0.22f, deg, bodyR * 0.9f, bodyG * 0.9f, bodyB * 0.9f, 1f, 0f
        )
        drawBox(
            sh, cube, bodyTex,
            m.x + rx * 0.56f + fx * (0.28f - armSwing * 0.35f),
            1.45f * heightScale,
            m.z + rz * 0.56f + fz * (0.28f - armSwing * 0.35f),
            0.22f, 1.15f * heightScale, 0.22f, deg, bodyR * 0.9f, bodyG * 0.9f, bodyB * 0.9f, 1f, 0f
        )

        // Head (porcelain mask for Costura, brass drum for Tick-Tock, wide steel grin for Riso)
        val headY = 2.38f * heightScale + abs(sway) * 0.3f
        val headTex = if (m.archetype == 0) tex.porcelain else tex.metal
        drawBox(sh, sphere, headTex, m.x + sway * rx * 1.4f, headY, m.z + sway * rz * 1.4f, 0.58f, 0.62f, 0.56f, deg, 0.92f, 0.86f, 0.78f, 1f, 0f)

        // Tick-Tock spinning gear halo
        if (m.archetype == 1) {
            drawBox(sh, cube, tex.metal, m.x, headY + 0.12f, m.z - fz * 0.32f, 0.95f, 0.95f, 0.08f, sim.worldTime * 65f, 0.88f, 0.65f, 0.22f, 1f, 0.15f)
        }

        // Glowing eyes
        val eyeColor = if (m.state == MonsterState.CHASE) Triple(1.0f, 0.14f, 0.10f) else Triple(1.0f, 0.72f, 0.22f)
        drawBox(sh, sphere, tex.white, m.x - rx * 0.14f + fx * 0.27f, headY + 0.08f, m.z - rz * 0.14f + fz * 0.27f, 0.11f, 0.11f, 0.07f, deg, eyeColor.first, eyeColor.second, eyeColor.third, 1f, 1f)
        drawBox(sh, sphere, tex.white, m.x + rx * 0.14f + fx * 0.27f, headY + 0.08f, m.z + rz * 0.14f + fz * 0.27f, 0.11f, 0.11f, 0.07f, deg, eyeColor.first, eyeColor.second, eyeColor.third, 1f, 1f)

        // Eerie glowing grin
        drawBox(sh, cube, tex.white, m.x + fx * 0.28f, headY - 0.14f, m.z + fz * 0.28f, 0.30f, 0.07f, 0.06f, deg, 1.0f, 0.28f, 0.22f, 1f, 0.9f)
    }

    private fun drawCable(
        sh: ShaderProgram,
        segmentMesh: MeshBuffer,
        whiteTex: Int,
        hand: MultiGrabHand,
        camX: Float, camY: Float, camZ: Float,
        yaw: Float,
        sideOffset: Float,
        r: Float, g: Float, b: Float
    ) {
        if (hand.phase == HandPhase.IDLE || hand.progress <= 0.01f) return
        val rx = cos(yaw)
        val rz = sin(yaw)
        val start = Vec3(camX + rx * sideOffset, camY - 0.28f, camZ + rz * sideOffset)
        val end = start + (hand.targetWorld - start) * hand.progress
        val segs = 7
        val delta = end - start
        for (i in 0 until segs) {
            val f0 = i.toFloat() / segs
            val f1 = (i + 1).toFloat() / segs
            val jitter0 = if (hand.holdingPower) sin(sim.worldTime * 36f + i * 2.1f) * 0.05f else 0f
            val jitter1 = if (hand.holdingPower) sin(sim.worldTime * 36f + (i + 1) * 2.1f) * 0.05f else 0f
            val a = start + delta * f0 + Vec3(0f, jitter0, 0f)
            val z = start + delta * f1 + Vec3(0f, jitter1, 0f)
            val sx = z.x - a.x
            val sy = z.y - a.y
            val sz = z.z - a.z
            val horizontal = sqrt(sx * sx + sz * sz)
            val length = sqrt(horizontal * horizontal + sy * sy)
            val yawDeg = Math.toDegrees(atan2(sx, sz).toDouble()).toFloat()
            val pitchDeg = -Math.toDegrees(atan2(sy.toDouble(), horizontal.coerceAtLeast(0.0001f).toDouble())).toFloat()
            drawBox(
                sh, segmentMesh, whiteTex,
                (a.x + z.x) * 0.5f, (a.y + z.y) * 0.5f, (a.z + z.z) * 0.5f,
                0.055f, 0.055f, length + 0.025f, yawDeg,
                if (hand.holdingPower) 0.4f else r,
                if (hand.holdingPower) 0.95f else g,
                if (hand.holdingPower) 1.0f else b,
                1f, 0.85f,
                rotXDeg = pitchDeg
            )
        }
    }

    private fun drawFirstPersonHands(
        sh: ShaderProgram,
        cube: MeshBuffer,
        tex: ProceduralTextures.TextureSet,
        camX: Float, camY: Float, camZ: Float,
        yaw: Float, pitch: Float
    ) {
        val fwd = forwardFromYawPitch(yaw, pitch)
        val right = rightFromYaw(yaw)
        val deg = (-yaw * 180f / PI.toFloat())
        val sway = sin(sim.headBobPhase) * 0.018f

        // Left arm — Blue / Static
        val lBase = Vec3(camX, camY, camZ) + fwd * (0.68f - sim.leftHand.recoil * 0.12f) + right * (-0.36f) + Vec3(0f, -0.32f + sway, 0f)
        drawBox(sh, cube, tex.metal, lBase.x, lBase.y, lBase.z, 0.13f, 0.12f, 0.36f, deg, 0.22f, 0.24f, 0.28f, 1f, 0f)
        val lGlow = if (sim.leftHand.holdingPower) 1f else 0.72f
        drawBox(sh, cube, tex.white, lBase.x + fwd.x * 0.16f, lBase.y + fwd.y * 0.16f + 0.02f, lBase.z + fwd.z * 0.16f, 0.15f, 0.11f, 0.14f, deg, 0.17f, 0.78f * lGlow, 0.96f, 1f, if (sim.leftHand.holdingPower) 1f else 0.55f)

        // Right arm — Red / Traction
        val rBase = Vec3(camX, camY, camZ) + fwd * (0.68f - sim.rightHand.recoil * 0.12f) + right * (0.36f) + Vec3(0f, -0.32f - sway, 0f)
        drawBox(sh, cube, tex.metal, rBase.x, rBase.y, rBase.z, 0.13f, 0.12f, 0.36f, deg, 0.22f, 0.24f, 0.28f, 1f, 0f)
        drawBox(sh, cube, tex.white, rBase.x + fwd.x * 0.16f, rBase.y + fwd.y * 0.16f + 0.02f, rBase.z + fwd.z * 0.16f, 0.15f, 0.11f, 0.14f, deg, 0.90f, 0.27f, 0.27f, 1f, if (sim.rightHand.holdingPower) 1f else 0.55f)
    }

    private fun drawMesh(
        sh: ShaderProgram,
        mesh: MeshBuffer,
        textureId: Int,
        r: Float, g: Float, b: Float, a: Float,
        emissive: Float
    ) {
        val buf = mesh.buffer ?: return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(sh.uModel, 1, false, modelMatrix, 0)
        if (Matrix.invertM(inverseModelMatrix, 0, modelMatrix, 0)) {
            Matrix.transposeM(normalMatrix, 0, inverseModelMatrix, 0)
        } else {
            Matrix.setIdentityM(normalMatrix, 0)
        }
        GLES20.glUniformMatrix4fv(sh.uNormalMatrix, 1, false, normalMatrix, 0)
        GLES20.glUniformMatrix4fv(sh.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(sh.uTint, r, g, b, a)
        GLES20.glUniform1f(sh.uEmissive, emissive)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(sh.uTexture, 0)

        val stride = 8 * 4
        buf.position(0)
        GLES20.glEnableVertexAttribArray(sh.aPosition)
        GLES20.glVertexAttribPointer(sh.aPosition, 3, GLES20.GL_FLOAT, false, stride, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(sh.aNormal)
        GLES20.glVertexAttribPointer(sh.aNormal, 3, GLES20.GL_FLOAT, false, stride, buf)
        buf.position(6)
        GLES20.glEnableVertexAttribArray(sh.aTexCoord)
        GLES20.glVertexAttribPointer(sh.aTexCoord, 2, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawBox(
        sh: ShaderProgram,
        unitCube: MeshBuffer,
        textureId: Int,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        rotYDeg: Float,
        r: Float, g: Float, b: Float, a: Float,
        emissive: Float,
        rotXDeg: Float = 0f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (rotXDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotXDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMesh(sh, unitCube, textureId, r, g, b, a, emissive)
    }
}
