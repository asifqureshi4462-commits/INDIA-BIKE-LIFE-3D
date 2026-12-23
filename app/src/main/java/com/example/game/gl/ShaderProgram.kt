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
        // Upgraded PBR-lite World Shader:
        // Hemisphere ambient + Sun directional diffuse + Blinn-Phong specular
        // + Fresnel sky reflection sheen on metallic paint/glass
        // + world-space seamless triplanar-style texture sampling
        // + headlight cone beam + night emissive boost + exponential atmospheric fog.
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
                vNormal = normalize(vec3(uModel * vec4(aNormal, 0.0)));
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
            uniform vec2 uTexScroll;   // animated UV offset (water ripples!)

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
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uSunDir);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 H = normalize(L + V);

                // Triplanar-style seamless UV sample (no UV stretching on walls or hills!)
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
                }

                float NdotL = max(dot(N, L), 0.0);
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi);
                vec3 diffuse = uSunColor * NdotL * 1.08;

                // Clearcoat metallic specular + crisp Fresnel sky reflection on bikes/cars/glass!
                float gloss = vMat.x;
                float specPow = mix(10.0, 92.0, gloss);
                float spec = pow(max(dot(N, H), 0.0001), specPow) * gloss * (0.4 + NdotL * 0.7);
                float fresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.0001), 3.2) * gloss * 0.42;
                vec3 skyRefl = mix(uFogColor, uSkyAmbient * 1.55, max(N.y, 0.0)) * fresnel;

                // Player vehicle headlight beam cone on nearby road/buildings
                vec3 headContrib = vec3(0.0);
                if (uHeadlightOn > 0.5) {
                    vec3 toFrag = vWorldPos - uHeadlightPos;
                    float d = length(toFrag);
                    if (d < 46.0 && d > 0.4) {
                        vec3 dir = toFrag / d;
                        float cone = smoothstep(0.68, 0.94, dot(dir, normalize(uHeadlightDir)));
                        float atten = 1.0 / (1.0 + 0.04 * d + 0.006 * d * d);
                        float beam = cone * atten * (0.45 + 0.55 * max(dot(N, -dir), 0.0));
                        headContrib = vec3(0.95, 0.97, 1.0) * beam * (0.95 + uNightFactor * 1.65);
                    }
                }

                vec3 baseColor = vColor.rgb * texTint;
                // Night glowing window boost inside skyscraper texture (warm yellow pixels pop at night!)
                float warmWin = max(texTint.r - texTint.b, 0.0) * uUseTex * uNightFactor * 0.85;
                float emissiveBoost = vMat.y * (0.55 + uNightFactor * 1.55) + warmWin;

                vec3 lit = baseColor * (ambient + diffuse + headContrib) + uSunColor * spec * 0.72 + skyRefl + baseColor * emissiveBoost;

                float dist = length(uCameraPos - vWorldPos);
                float fog = 1.0 - exp(-pow(max(dist * uFogDensity, 0.0001), 1.7));
                fog = clamp(fog, 0.0, 1.0) * (1.0 - vMat.y * 0.58);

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
                    ? mix(uHorizonColor, uTopColor, pow(max(h, 0.0001), 0.56))
                    : mix(uHorizonColor, uBottomColor, clamp(-h * 3.0, 0.0, 1.0));

                float sunDot = max(dot(normalize(vDir), normalize(uSunDir)), 0.0);
                col += uSunDiscColor * pow(max(sunDot, 0.0001), 18.0) * 0.42;
                col += uSunDiscColor * smoothstep(0.9960, 0.9990, sunDot) * 1.25;

                // Soft layered drifting clouds
                if (h > 0.03) {
                    vec2 uv = vDir.xz / (h + 0.16);
                    float c1 = sin(uv.x * 1.45 + uTime * 0.025) * cos(uv.y * 1.2 - uTime * 0.018);
                    float c2 = sin(uv.x * 2.9 - uTime * 0.014 + 1.4) * sin(uv.y * 2.1 + 0.8);
                    float c3 = cos(uv.x * 4.8 + uv.y * 3.2 + uTime * 0.01) * 0.3;
                    float cloud = smoothstep(0.24, 0.80, (c1 + c2 * 0.55 + c3) * 0.5 + 0.28)
                        * smoothstep(0.03, 0.20, h) * (1.0 - smoothstep(0.42, 0.95, h));
                    vec3 cloudCol = mix(uHorizonColor, vec3(1.0, 0.99, 0.96), 0.72);
                    col = mix(col, cloudCol, cloud * 0.44);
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
