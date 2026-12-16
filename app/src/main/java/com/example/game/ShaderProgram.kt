package com.example.game

import android.opengl.GLES20

/**
 * Per-fragment OpenGL ES 2.0 horror shader supporting:
 * - Dynamic flashlight spotlight cone attached to player camera
 * - Up to 6 flickering factory point lights
 * - Exponential distance fog matching each chapter's atmosphere
 * - Emissive override for glowing eyes, Multi-Grab energy, and circuit arcs
 */
class ShaderProgram {
    val programId: Int

    val aPosition: Int
    val aNormal: Int
    val aTexCoord: Int

    val uMVP: Int
    val uModel: Int
    val uTexture: Int
    val uTint: Int
    val uEmissive: Int

    val uCameraPos: Int
    val uFlashDir: Int
    val uFlashOn: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uAmbient: Int

    val uLightCount: Int
    val uLightPos: Int
    val uLightColor: Int

    init {
        val vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")

        uMVP = GLES20.glGetUniformLocation(programId, "uMVP")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
        uTint = GLES20.glGetUniformLocation(programId, "uTint")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")

        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uFlashDir = GLES20.glGetUniformLocation(programId, "uFlashDir")
        uFlashOn = GLES20.glGetUniformLocation(programId, "uFlashOn")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uAmbient = GLES20.glGetUniformLocation(programId, "uAmbient")

        uLightCount = GLES20.glGetUniformLocation(programId, "uLightCount")
        uLightPos = GLES20.glGetUniformLocation(programId, "uLightPos")
        uLightColor = GLES20.glGetUniformLocation(programId, "uLightColor")
    }

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    private fun compile(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;

            uniform mat4 uMVP;
            uniform mat4 uModel;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vTexCoord;

            void main() {
                vec4 world = uModel * vec4(aPosition, 1.0);
                vWorldPos = world.xyz;
                vNormal = normalize((uModel * vec4(aNormal, 0.0)).xyz);
                vTexCoord = aTexCoord;
                gl_Position = uMVP * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vTexCoord;

            uniform sampler2D uTexture;
            uniform vec4 uTint;
            uniform float uEmissive;

            uniform vec3 uCameraPos;
            uniform vec3 uFlashDir;
            uniform float uFlashOn;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uAmbient;

            uniform int uLightCount;
            uniform vec3 uLightPos[6];
            uniform vec3 uLightColor[6];

            void main() {
                vec4 base = texture2D(uTexture, vTexCoord) * uTint;
                if (uEmissive > 0.99) {
                    gl_FragColor = vec4(base.rgb, base.a);
                    return;
                }

                vec3 N = normalize(vNormal);
                vec3 lighting = vec3(uAmbient);

                // Player flashlight spotlight
                if (uFlashOn > 0.5) {
                    vec3 toFrag = vWorldPos - uCameraPos;
                    float dist = length(toFrag);
                    vec3 dir = toFrag / max(dist, 0.001);
                    float theta = dot(dir, normalize(uFlashDir));
                    float spot = smoothstep(0.76, 0.94, theta);
                    float atten = 1.0 / (1.0 + 0.09 * dist + 0.025 * dist * dist);
                    float ndl = max(dot(N, -dir), 0.15);
                    lighting += vec3(1.0, 0.93, 0.80) * spot * atten * ndl * 2.1;
                }

                // Dynamic flickering point lights
                for (int i = 0; i < 6; i++) {
                    if (i >= uLightCount) break;
                    vec3 lVec = uLightPos[i] - vWorldPos;
                    float d = length(lVec);
                    vec3 lDir = lVec / max(d, 0.001);
                    float ndl = max(dot(N, lDir), 0.18);
                    float att = 1.0 / (1.0 + 0.18 * d + 0.075 * d * d);
                    lighting += uLightColor[i] * att * ndl * 1.6;
                }

                vec3 lit = base.rgb * lighting;
                lit = mix(lit, base.rgb, uEmissive);

                // Atmospheric exponential fog
                float camDist = length(vWorldPos - uCameraPos);
                float fogFactor = clamp(exp(-pow(camDist * uFogDensity, 1.55)), 0.0, 1.0);
                vec3 finalRgb = mix(uFogColor, lit, fogFactor);
                gl_FragColor = vec4(finalRgb, base.a);
            }
        """
    }
}
