package com.example.game

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Interleaved vertex buffer builder: [pos.x, pos.y, pos.z, norm.x, norm.y, norm.z, u, v]
 */
class MeshBuffer(private val capacityFloats: Int = 24000) {
    private var data = FloatArray(capacityFloats)
    var vertexCount = 0
        private set
    private var floatPos = 0
    var buffer: FloatBuffer? = null
        private set

    fun clear() {
        vertexCount = 0
        floatPos = 0
    }

    private fun ensure(extraFloats: Int) {
        if (floatPos + extraFloats > data.size) {
            data = data.copyOf((data.size * 2).coerceAtLeast(floatPos + extraFloats))
        }
    }

    fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) {
        ensure(8)
        data[floatPos++] = x
        data[floatPos++] = y
        data[floatPos++] = z
        data[floatPos++] = nx
        data[floatPos++] = ny
        data[floatPos++] = nz
        data[floatPos++] = u
        data[floatPos++] = v
        vertexCount++
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        addVertex(x0, y0, z0, nx, ny, nz, u0, v0)
        addVertex(x1, y1, z1, nx, ny, nz, u1, v1)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2)
        addVertex(x0, y0, z0, nx, ny, nz, u0, v0)
        addVertex(x2, y2, z2, nx, ny, nz, u2, v2)
        addVertex(x3, y3, z3, nx, ny, nz, u3, v3)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, uvScale: Float = 1f) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // Front (+Z)
        addQuad(x0, y0, z1, 0f, uvScale, x1, y0, z1, uvScale, uvScale, x1, y1, z1, uvScale, 0f, x0, y1, z1, 0f, 0f, 0f, 0f, 1f)
        // Back (-Z)
        addQuad(x1, y0, z0, 0f, uvScale, x0, y0, z0, uvScale, uvScale, x0, y1, z0, uvScale, 0f, x1, y1, z0, 0f, 0f, 0f, 0f, -1f)
        // Right (+X)
        addQuad(x1, y0, z1, 0f, uvScale, x1, y0, z0, uvScale, uvScale, x1, y1, z0, uvScale, 0f, x1, y1, z1, 0f, 0f, 1f, 0f, 0f)
        // Left (-X)
        addQuad(x0, y0, z0, 0f, uvScale, x0, y0, z1, uvScale, uvScale, x0, y1, z1, uvScale, 0f, x0, y1, z0, 0f, 0f, -1f, 0f, 0f)
        // Top (+Y)
        addQuad(x0, y1, z1, 0f, uvScale, x1, y1, z1, uvScale, uvScale, x1, y1, z0, uvScale, 0f, x0, y1, z0, 0f, 0f, 0f, 1f, 0f)
        // Bottom (-Y)
        addQuad(x0, y0, z0, 0f, uvScale, x1, y0, z0, uvScale, uvScale, x1, y0, z1, uvScale, 0f, x0, y0, z1, 0f, 0f, 0f, -1f, 0f)
    }

    fun addUvSphere(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        rings: Int = 12,
        segments: Int = 20
    ) {
        fun put(ring: Int, segment: Int) {
            val v = ring.toFloat() / rings
            val theta = Math.PI.toFloat() * v
            val u = segment.toFloat() / segments
            val phi = (Math.PI * 2.0).toFloat() * u
            val ny = kotlin.math.cos(theta)
            val radial = kotlin.math.sin(theta)
            val nx = radial * kotlin.math.cos(phi)
            val nz = radial * kotlin.math.sin(phi)
            val normalX = nx / rx
            val normalY = ny / ry
            val normalZ = nz / rz
            val normalLength = kotlin.math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ)
                .coerceAtLeast(0.0001f)
            addVertex(
                cx + nx * rx, cy + ny * ry, cz + nz * rz,
                normalX / normalLength, normalY / normalLength, normalZ / normalLength,
                u, 1f - v
            )
        }
        for (ring in 0 until rings) {
            for (segment in 0 until segments) {
                val next = segment + 1
                // Winding faces outward; duplicate vertices keep the latitude-longitude seam clean.
                put(ring, segment); put(ring, next); put(ring + 1, next)
                put(ring, segment); put(ring + 1, next); put(ring + 1, segment)
            }
        }
    }

    fun upload(): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(floatPos * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, floatPos)
        fb.position(0)
        buffer = fb
        return fb
    }
}

object LevelGeometryBuilder {
    const val CELL_SIZE = 3.2f
    const val WALL_HEIGHT = 3.6f

    class BuiltLevel(
        val walls: MeshBuffer,
        val floors: MeshBuffer,
        val ceilings: MeshBuffer,
        val crates: MeshBuffer,
        val metalProps: MeshBuffer,
        val unitCube: MeshBuffer,
        val unitSphere: MeshBuffer
    )

    fun build(chapter: ChapterDefinition): BuiltLevel {
        val walls = MeshBuffer(28000)
        val floors = MeshBuffer(14000)
        val ceilings = MeshBuffer(14000)
        val crates = MeshBuffer(6000)
        val metalProps = MeshBuffer(6000)
        val unitCube = MeshBuffer(300)
        unitCube.addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f)
        unitCube.upload()
        val unitSphere = MeshBuffer(6000)
        unitSphere.addUvSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, rings = 18, segments = 24)
        unitSphere.upload()

        val map = chapter.map
        val rows = map.size
        val cols = map[0].length

        fun isWall(gx: Int, gz: Int): Boolean {
            if (gz < 0 || gz >= rows || gx < 0 || gx >= cols) return true
            return map[gz][gx] == '#'
        }

        for (gz in 0 until rows) {
            for (gx in 0 until cols) {
                if (isWall(gx, gz)) continue
                val x0 = gx * CELL_SIZE
                val x1 = x0 + CELL_SIZE
                val z0 = gz * CELL_SIZE
                val z1 = z0 + CELL_SIZE

                // Floor & ceiling
                floors.addQuad(
                    x0, 0f, z1, 0f, 1f,
                    x1, 0f, z1, 1f, 1f,
                    x1, 0f, z0, 1f, 0f,
                    x0, 0f, z0, 0f, 0f,
                    0f, 1f, 0f
                )
                ceilings.addQuad(
                    x0, WALL_HEIGHT, z0, 0f, 1f,
                    x1, WALL_HEIGHT, z0, 1f, 1f,
                    x1, WALL_HEIGHT, z1, 1f, 0f,
                    x0, WALL_HEIGHT, z1, 0f, 0f,
                    0f, -1f, 0f
                )

                // Walls bordering solid cells
                if (isWall(gx, gz - 1)) {
                    walls.addQuad(
                        x0, 0f, z0, 0f, 1f,
                        x1, 0f, z0, 1f, 1f,
                        x1, WALL_HEIGHT, z0, 1f, 0f,
                        x0, WALL_HEIGHT, z0, 0f, 0f,
                        0f, 0f, 1f
                    )
                }
                if (isWall(gx, gz + 1)) {
                    walls.addQuad(
                        x1, 0f, z1, 0f, 1f,
                        x0, 0f, z1, 1f, 1f,
                        x0, WALL_HEIGHT, z1, 1f, 0f,
                        x1, WALL_HEIGHT, z1, 0f, 0f,
                        0f, 0f, -1f
                    )
                }
                if (isWall(gx - 1, gz)) {
                    walls.addQuad(
                        x0, 0f, z1, 0f, 1f,
                        x0, 0f, z0, 1f, 1f,
                        x0, WALL_HEIGHT, z0, 1f, 0f,
                        x0, WALL_HEIGHT, z1, 0f, 0f,
                        1f, 0f, 0f
                    )
                }
                if (isWall(gx + 1, gz)) {
                    walls.addQuad(
                        x1, 0f, z0, 0f, 1f,
                        x1, 0f, z1, 1f, 1f,
                        x1, WALL_HEIGHT, z1, 1f, 0f,
                        x1, WALL_HEIGHT, z0, 0f, 0f,
                        -1f, 0f, 0f
                    )
                }
            }
        }

        // Static environmental props (crates, conveyor benches, steel pillars)
        for (prop in chapter.props) {
            when (prop.kind) {
                0 -> crates.addBox(prop.x, prop.height * 0.5f, prop.z, prop.width, prop.height, prop.depth)
                else -> metalProps.addBox(prop.x, prop.height * 0.5f, prop.z, prop.width, prop.height, prop.depth)
            }
        }

        walls.upload()
        floors.upload()
        ceilings.upload()
        crates.upload()
        metalProps.upload()

        return BuiltLevel(walls, floors, ceilings, crates, metalProps, unitCube, unitSphere)
    }
}
