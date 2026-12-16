package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural horror audio synthesizer.
 * Produces continuous ambient factory drone + heartbeat tension + one-shot SFX
 * (footsteps, Multi-Grab launch/retract, electrical arc, door creak, VHS chime,
 * and unique monster sounds) without bloating the APK with external audio files.
 */
class GameAudioEngine {

    private val sampleRate = 22050
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null
    private var audioTrack: AudioTrack? = null

    @Volatile var masterVolume: Float = 0.8f
    @Volatile var sfxEnabled: Boolean = true
    @Volatile var monsterProximity: Float = 0f // 0..1
    @Volatile var isChasing: Boolean = false
    @Volatile var inMenu: Boolean = true

    private class ActiveSound(
        val data: FloatArray,
        var pos: Int = 0,
        val gain: Float = 1f
    )

    private val sfxLock = Any()
    private val activeSounds = ArrayList<ActiveSound>(16)

    // Pre-synthesized one-shots
    private val footstepWalk: FloatArray by lazy { synthFootstep(0.11f, 95f, 0.25f) }
    private val footstepRun: FloatArray by lazy { synthFootstep(0.12f, 120f, 0.42f) }
    private val grabLaunch: FloatArray by lazy { synthGrabLaunch() }
    private val grabAttach: FloatArray by lazy { synthMetallicClank(0.18f, 420f) }
    private val electricArc: FloatArray by lazy { synthElectricZap() }
    private val doorCreak: FloatArray by lazy { synthDoorCreak() }
    private val buttonClick: FloatArray by lazy { synthButtonClick() }
    private val pickupChime: FloatArray by lazy { synthPickupChime() }
    private val checkpointSting: FloatArray by lazy { synthCheckpointSting() }
    private val monsterCostura: FloatArray by lazy { synthMonsterSound(0) }
    private val monsterTickTock: FloatArray by lazy { synthMonsterSound(1) }
    private val monsterRiso: FloatArray by lazy { synthMonsterSound(2) }
    private val jumpscareBurst: FloatArray by lazy { synthJumpscare() }

    private val lastHeartbeatTime = AtomicReference(0L)

    fun start() {
        if (running.getAndSet(true)) return
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            null
        }

        audioTrack?.play()

        thread = Thread({
            val chunkSize = 512
            val floatBuf = FloatArray(chunkSize)
            val shortBuf = ShortArray(chunkSize)
            var phase1 = 0.0
            var phase2 = 0.0
            var lfoPhase = 0.0
            var heartbeatPhase = 0.0
            var noiseLP = 0f
            val rng = Random(42)

            while (running.get()) {
                val vol = masterVolume.coerceIn(0f, 1f)
                val prox = monsterProximity.coerceIn(0f, 1f)
                val chase = isChasing
                val menu = inMenu

                for (i in 0 until chunkSize) {
                    lfoPhase += 0.14 / sampleRate
                    val lfo = 0.5 + 0.5 * sin(2.0 * PI * lfoPhase)

                    // Low industrial drone
                    val baseFreq = if (chase) 49.0 else 41.2
                    phase1 += baseFreq / sampleRate
                    phase2 += (baseFreq * 1.498 + lfo * 1.5) / sampleRate
                    val drone = (sin(2.0 * PI * phase1) * 0.11 +
                            sin(2.0 * PI * phase2) * 0.055) * (if (menu) 0.55 else 0.75)

                    // Distant air vent rumble (low-pass filtered noise)
                    val white = (rng.nextFloat() * 2f - 1f)
                    noiseLP = noiseLP * 0.985f + white * 0.015f
                    val vent = noiseLP * (if (menu) 0.28f else 0.40f + prox * 0.35f)

                    // Dynamic heartbeat when monster is near
                    var hb = 0f
                    if (!menu && (prox > 0.25f || chase)) {
                        val bpm = if (chase) 142.0 else 68.0 + prox * 58.0
                        heartbeatPhase += (bpm / 60.0) / sampleRate
                        val t = heartbeatPhase % 1.0
                        val env1 = if (t < 0.10) exp(-t * 38.0) * sin(t * 2.0 * PI * 52.0) else 0.0
                        val env2 = if (t in 0.16..0.28) exp(-(t - 0.16) * 42.0) * sin((t - 0.16) * 2.0 * PI * 44.0) else 0.0
                        hb = ((env1 + env2 * 0.75) * (0.25 + prox * 0.45)).toFloat()
                    }

                    // Mix one-shot SFX
                    var sfx = 0f
                    if (sfxEnabled) {
                        synchronized(sfxLock) {
                            var idx = activeSounds.size - 1
                            while (idx >= 0) {
                                val s = activeSounds[idx]
                                sfx += s.data[s.pos] * s.gain
                                s.pos++
                                if (s.pos >= s.data.size) {
                                    activeSounds.removeAt(idx)
                                }
                                idx--
                            }
                        }
                    }

                    floatBuf[i] = ((drone.toFloat() + vent + hb) * 0.65f + sfx) * vol
                }

                for (i in 0 until chunkSize) {
                    val clamped = floatBuf[i].coerceIn(-1f, 1f)
                    shortBuf[i] = (clamped * 32767f).toInt().toShort()
                }
                try {
                    audioTrack?.write(shortBuf, 0, chunkSize)
                } catch (_: Throwable) {
                    break
                }
            }
        }, "PlayhouseAudioThread").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        try {
            thread?.join(250)
        } catch (_: InterruptedException) {
        }
        thread = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Throwable) {
        }
        audioTrack = null
    }

    private fun play(data: FloatArray, gain: Float = 0.7f) {
        if (!sfxEnabled || !running.get()) return
        synchronized(sfxLock) {
            if (activeSounds.size >= 14) activeSounds.removeAt(0)
            activeSounds.add(ActiveSound(data, 0, gain))
        }
    }

    fun playFootstep(sprinting: Boolean) = play(if (sprinting) footstepRun else footstepWalk, if (sprinting) 0.55f else 0.38f)
    fun playGrabLaunch() = play(grabLaunch, 0.55f)
    fun playGrabAttach() = play(grabAttach, 0.6f)
    fun playElectricArc() = play(electricArc, 0.45f)
    fun playDoorCreak() = play(doorCreak, 0.65f)
    fun playButtonClick() = play(buttonClick, 0.65f)
    fun playPickup() = play(pickupChime, 0.55f)
    fun playCheckpoint() = play(checkpointSting, 0.5f)
    fun playJumpscare() = play(jumpscareBurst, 0.85f)

    fun playMonsterVocal(monsterType: Int, gain: Float = 0.6f) {
        val now = System.currentTimeMillis()
        if (now - lastHeartbeatTime.get() < 1600L) return
        lastHeartbeatTime.set(now)
        when (monsterType) {
            0 -> play(monsterCostura, gain)
            1 -> play(monsterTickTock, gain)
            else -> play(monsterRiso, gain)
        }
    }

    private fun synthFootstep(dur: Float, freq: Float, amp: Float): FloatArray {
        val n = (sampleRate * dur).toInt()
        val rng = Random(11)
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 32f)
            val thump = sin(2.0 * PI * freq * t * (1f - t * 2f)).toFloat() * 0.6f
            val grit = (rng.nextFloat() * 2f - 1f) * 0.4f
            (thump + grit) * env * amp
        }
    }

    private fun synthGrabLaunch(): FloatArray {
        val n = (sampleRate * 0.24f).toInt()
        val rng = Random(23)
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 12f)
            val whoosh = (rng.nextFloat() * 2f - 1f) * 0.35f
            val whine = sin(2.0 * PI * (340.0 + t * 1400.0) * t).toFloat() * 0.4f
            (whoosh + whine) * env
        }
    }

    private fun synthMetallicClank(dur: Float, baseFreq: Float): FloatArray {
        val n = (sampleRate * dur).toInt()
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 18f)
            val s = sin(2.0 * PI * baseFreq * t) * 0.5 +
                    sin(2.0 * PI * baseFreq * 2.41 * t) * 0.3 +
                    sin(2.0 * PI * baseFreq * 3.85 * t) * 0.2
            s.toFloat() * env
        }
    }

    private fun synthElectricZap(): FloatArray {
        val n = (sampleRate * 0.22f).toInt()
        val rng = Random(77)
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 10f)
            val buzz = sin(2.0 * PI * 120.0 * t).toFloat() * 0.45f
            val spark = (rng.nextFloat() * 2f - 1f) * (if (i % 7 < 2) 0.7f else 0.1f)
            (buzz + spark) * env
        }
    }

    private fun synthDoorCreak(): FloatArray {
        val n = (sampleRate * 0.65f).toInt()
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = sin(PI * (t / 0.65f)).toFloat()
            val f = 145.0 + sin(t * 22.0) * 18.0 + t * 60.0
            val s = sin(2.0 * PI * f * t) * 0.45 + sin(2.0 * PI * f * 2.02 * t) * 0.3
            s.toFloat() * env * 0.55f
        }
    }

    private fun synthButtonClick(): FloatArray {
        val n = (sampleRate * 0.09f).toInt()
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 50f)
            (sin(2.0 * PI * 880.0 * t) * 0.6 + sin(2.0 * PI * 1760.0 * t) * 0.3).toFloat() * env
        }
    }

    private fun synthPickupChime(): FloatArray {
        val n = (sampleRate * 0.38f).toInt()
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val f = if (t < 0.14f) 523.25 else 783.99
            val env = exp(-(if (t < 0.14f) t else t - 0.14f) * 14f)
            sin(2.0 * PI * f * t).toFloat() * env * 0.45f
        }
    }

    private fun synthCheckpointSting(): FloatArray {
        val n = (sampleRate * 0.55f).toInt()
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 5f)
            (sin(2.0 * PI * 261.6 * t) * 0.3 + sin(2.0 * PI * 311.1 * t) * 0.25 + sin(2.0 * PI * 392.0 * t) * 0.2).toFloat() * env
        }
    }

    private fun synthMonsterSound(type: Int): FloatArray {
        val n = (sampleRate * 0.55f).toInt()
        val rng = Random(100 + type)
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = sin(PI * (t / 0.55f)).toFloat()
            when (type) {
                0 -> { // COSTURA: eerie porcelain scrape + whisper
                    val scrape = sin(2.0 * PI * (680.0 + sin(t * 28.0) * 190.0) * t).toFloat() * 0.35f
                    val rasp = (rng.nextFloat() * 2f - 1f) * 0.22f
                    (scrape + rasp) * env
                }
                1 -> { // TICK-TOCK: rhythmic metallic clockwork chime & clank
                    val tick = if (t in 0.0..0.06 || t in 0.28..0.34) exp(-((t % 0.28f) * 55f)) else 0f
                    val gear = sin(2.0 * PI * 520.0 * t).toFloat() * 0.45f + sin(2.0 * PI * 1240.0 * t).toFloat() * 0.3f
                    gear * tick
                }
                else -> { // RISO DE FERRO: distorted low metallic laugh/groan
                    val mod = 0.5f + 0.5f * sin(2.0 * PI * 9.5 * t).toFloat()
                    val groan = sin(2.0 * PI * (115.0 + mod * 55.0) * t).toFloat() * 0.5f
                    val grit = (rng.nextFloat() * 2f - 1f) * 0.25f * mod
                    (groan + grit) * env
                }
            }
        }
    }

    private fun synthJumpscare(): FloatArray {
        val n = (sampleRate * 0.72f).toInt()
        val rng = Random(666)
        return FloatArray(n) { i ->
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 2.8f)
            val screech = sin(2.0 * PI * (920.0 + sin(t * 60.0) * 260.0) * t).toFloat() * 0.42f
            val sub = sin(2.0 * PI * 68.0 * t).toFloat() * 0.5f
            val burst = (rng.nextFloat() * 2f - 1f) * 0.5f
            ((screech + sub + burst) * env).coerceIn(-1f, 1f)
        }
    }
}
