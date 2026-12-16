package com.example.game

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun lengthXZ(): Float = sqrt(x * x + z * z)
    fun normalized(): Vec3 {
        val l = length()
        return if (l > 1e-5f) Vec3(x / l, y / l, z / l) else Vec3(0f, 0f, -1f)
    }
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
}

fun forwardFromYawPitch(yawRad: Float, pitchRad: Float): Vec3 {
    val cp = cos(pitchRad)
    return Vec3(
        sin(yawRad) * cp,
        sin(pitchRad),
        -cos(yawRad) * cp
    ).normalized()
}

fun rightFromYaw(yawRad: Float): Vec3 = Vec3(cos(yawRad), 0f, sin(yawRad))

fun normalizeAngle(a: Float): Float {
    var r = a
    val twoPi = (Math.PI * 2.0).toFloat()
    while (r > Math.PI.toFloat()) r -= twoPi
    while (r < -Math.PI.toFloat()) r += twoPi
    return r
}
