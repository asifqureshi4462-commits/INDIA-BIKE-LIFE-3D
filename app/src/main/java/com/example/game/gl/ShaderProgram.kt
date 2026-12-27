package com.example.game.gl

import android.opengl.GLES20
import android.util.Log

class ShaderProgram(vertexSource: String, fragmentSource: String, private val name: String) {
    val programId: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource, "$name.vert")
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource, "$name.frag")
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)

        val status = IntArray(1)
        GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("IBL3D-Shader", "Link failed for $name: ${GLES20.glGetProgramInfoLog(programId)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
    }

    fun use() = GLES20.glUseProgram(programId)
    fun attr(name: String): Int = GLES20.glGetAttribLocation(programId, name)
    fun uniform(name: String): Int = GLES20.glGetUniformLocation(programId, name)
    fun delete() = GLES20.glDeleteProgram(programId)

    private fun compileShader(type: Int, src: String, label: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, src)
        GLES20.glCompileShader(id)
        val status = IntArray(1)
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("IBL3D-Shader", "Compile error ($label): ${GLES20.glGetShaderInfoLog(id)}")
        }
        return id
    }

    companion object {
        // Improved PBR-lite World Shader:
        // Hemisphere ambient + Sun directional diffuse + controlled Blinn-Phong specular
        // + softer Fresnel sky reflection + world-space triplanar texture sampling
        // + road stripe preservation + highlight tone mapping to reduce cartoon/plastic sheen.
        const val WORLD_VERT = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform vec3 uTintColor;
            uniform float uTintAmount;

            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            attribute vec2 aMat; // x = specularity/gloss (0..1), y = emissive (0..1)

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying vec2 vMat;

            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vec3 n = vec3(uModel * vec4(aNormal, 0.0));
                float nLen = length(n);
                vNormal = nLen > 0.0001 ? (n / nLen) : vec3(0.0, 1.0, 0.0);
                vec3 rgb = mix(aColor.rgb, uTintColor, uTintAmount * aColor.a);
                vColor = vec4(rgb, aColor.a);
                vMat = aMat;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        const val WORLD_FRAG = """
            precision mediump float;

            uniform sampler2D uTex;
            uniform float uUseTex;     // 0 = pure shaded vertex color, 1 = multiply seamless world texture
            uniform float uTexScale;   // world tiling scale
            uniform vec2 uTexScroll;   // animated UV offset (water ripples)

            uniform vec3 uCameraPos;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyAmbient;
            uniform vec3 uGroundAmbient;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uNightFactor;
            uniform float uAlpha;
            uniform float uHeadlightOn;
            uniform vec3 uHeadlightPos;
            uniform vec3 uHeadlightDir;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec4 vColor;
            varying vec2 vMat;

            void main() {
                float nLen = length(vNormal);
                vec3 N = nLen > 0.0001 ? (vNormal / nLen) : vec3(0.0, 1.0, 0.0);
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 H = normalize(L + V);

                // Triplanar-style seamless UV sample (no UV stretching on walls or hills)
                vec3 texTint = vec3(1.0);
                if (uUseTex > 0.5) {
                    vec3 an = abs(N);
                    vec2 uv;
                    if (an.y >= an.x && an.y >= an.z) {
                        uv = vWorldPos.xz * uTexScale;
                    } else if (an.x >= an.z) {
                        uv = vec2(vWorldPos.z, vWorldPos.y) * uTexScale;
                    } else {
                        uv = vec2(vWorldPos.x, vWorldPos.y) * uTexScale;
                    }
                    texTint = texture2D(uTex, uv + uTexScroll).rgb;

                    // Keep bright white/yellow road markings & curbs crisp instead of staining with asphalt cracks
                    if (an.y > 0.8 && uTexScale > 0.14) {
                        float lum = dot(vColor.rgb, vec3(0.299, 0.587, 0.114));
                        float paintMask = smoothstep(0.62, 0.86, lum);
                        texTint = mix(texTint, vec3(0.95), paintMask * 0.78);
                    }
                }

                float NdotL = max(dot(N, L), 0.0);
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi);
                vec3 diffuse = uSunColor * NdotL * 0.98;

                // Controlled metallic specular + restrained Fresnel so vehicles look painted, not plastic
                float gloss = clamp(vMat.x, 0.0, 1.0);
                float specPow = mix(14.0, 88.0, gloss);
                float spec = pow(max(dot(N, H), 0.0001), specPow) * gloss * (0.28 + NdotL * 0.65);
                float fresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.0001), 4.0) * gloss * 0.24;
                vec3 skyRefl = mix(uFogColor, uSkyAmbient * 1.35, max(N.y, 0.0)) * fresnel;

                // Player vehicle headlight beam cone on nearby road/buildings
                vec3 headContrib = vec3(0.0);
                if (uHeadlightOn > 0.5) {
                    vec3 toFrag = vWorldPos - uHeadlightPos;
                    float d = length(toFrag);
                    if (d < 52.0 && d > 0.4) {
                        vec3 dir = toFrag / d;
                        float cone = smoothstep(0.66, 0.93, dot(dir, normalize(uHeadlightDir)));
                        float atten = 1.0 / (1.0 + 0.035 * d + 0.005 * d * d);
                        float beam = cone * atten * (0.45 + 0.55 * max(dot(N, -dir), 0.0));
                        headContrib = vec3(1.0, 0.96, 0.88) * beam * (0.95 + uNightFactor * 1.85);
                    }
                }

                vec3 baseColor = vColor.rgb * texTint;
                // Night glowing window boost inside skyscraper texture (warm yellow pixels pop at night)
                float warmWin = max(texTint.r - texTint.b, 0.0) * uUseTex * uNightFactor * 0.9;
                float emissiveBoost = vMat.y * (0.48 + uNightFactor * 1.55) + warmWin;

                vec3 lit = baseColor * (ambient + diffuse + headContrib)
                    + uSunColor * spec * 0.58
                    + skyRefl
                    + baseColor * emissiveBoost;

                // Gentle highlight roll-off to keep daylight natural instead of blown-out cartoon neon
                lit = lit / (vec3(1.0) + max(lit - vec3(0.75), vec3(0.0)) * 0.35);

                float luma = dot(lit, vec3(0.299, 0.587, 0.114));
                lit = clamp(mix(vec3(luma), lit, 1.12), 0.0, 1.0);

                float dist = length(uCameraPos - vWorldPos);
                float fog = 1.0 - exp(-pow(max(dist * uFogDensity, 0.0001), 1.65));
                fog = clamp(fog, 0.0, 1.0) * (1.0 - vMat.y * 0.55);

                gl_FragColor = vec4(mix(lit, uFogColor, fog), uAlpha);
            }
        """

        // Dynamic sky dome shader
        const val SKY_VERT = """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            varying vec3 vDir;
            void main() {
                vDir = normalize(aPos);
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        const val SKY_FRAG = """
            precision mediump float;
            uniform vec3 uTopColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uBottomColor;
            uniform vec3 uSunDir;
            uniform vec3 uSunDiscColor;
            uniform float uTime;

            varying vec3 vDir;

            void main() {
                float h = clamp(vDir.y, -1.0, 1.0);
                vec3 col = h >= 0.0
                    ? mix(uHorizonColor, uTopColor, pow(max(h, 0.0001), 0.52))
                    : mix(uHorizonColor, uBottomColor, clamp(-h * 3.0, 0.0, 1.0));

                float sunDot = max(dot(normalize(vDir), normalize(uSunDir)), 0.0);
                col += uSunDiscColor * pow(max(sunDot, 0.0001), 22.0) * 0.36;
                col += uSunDiscColor * smoothstep(0.9965, 0.9990, sunDot) * 1.15;

                // Soft layered drifting clouds
                if (h > 0.04) {
                    vec2 uv = vDir.xz / (h + 0.18);
                    float c1 = sin(uv.x * 1.4 + uTime * 0.022) * cos(uv.y * 1.15 - uTime * 0.016);
                    float c2 = sin(uv.x * 2.8 - uTime * 0.013 + 1.4) * sin(uv.y * 2.0 + 0.8);
                    float c3 = cos(uv.x * 4.5 + uv.y * 3.1 + uTime * 0.009) * 0.28;
                    float cloud = smoothstep(0.28, 0.82, (c1 + c2 * 0.55 + c3) * 0.5 + 0.26)
                        * smoothstep(0.04, 0.22, h) * (1.0 - smoothstep(0.45, 0.95, h));
                    vec3 cloudCol = mix(uHorizonColor, vec3(0.97, 0.96, 0.93), 0.72);
                    col = mix(col, cloudCol, cloud * 0.38);
                }

                gl_FragColor = vec4(col, 1.0);
            }
        """

        // Soft alpha contact shadow decal shader
        const val SHADOW_VERT = """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            attribute vec2 aUV;
            varying vec2 vUV;
            void main() {
                vUV = aUV;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        const val SHADOW_FRAG = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform float uStrength;
            varying vec2 vUV;
            void main() {
                vec4 s = texture2D(uTex, vUV);
                gl_FragColor = vec4(s.rgb, s.a * uStrength);
            }
        """
    }
}
