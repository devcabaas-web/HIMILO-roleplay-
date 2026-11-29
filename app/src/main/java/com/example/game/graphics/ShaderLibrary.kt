package com.example.game.graphics

class ShaderLibrary {
  val depthShadowShader =
    ShaderProgram(DEPTH_VS, DEPTH_FS, debugName = "DepthShadowShader")
  val worldLitShader =
    ShaderProgram(WORLD_VS, WORLD_FS, debugName = "WorldLitShader")
  val skyDomeShader =
    ShaderProgram(SKY_VS, SKY_FS, debugName = "SkyDomeShader")

  fun release() {
    depthShadowShader.release()
    worldLitShader.release()
    skyDomeShader.release()
  }

  companion object {
    private const val DEPTH_VS =
      """#version 300 es
layout(location = 0) in vec3 aPosition;

uniform mat4 uLightMvp;

void main() {
    gl_Position = uLightMvp * vec4(aPosition, 1.0);
}
"""

    private const val DEPTH_FS =
      """#version 300 es
precision highp float;

void main() {
    // Depth written automatically to depth attachment
}
"""

    private const val SKY_VS =
      """#version 300 es
layout(location = 0) in vec3 aPosition;

uniform mat4 uViewProj;
uniform vec3 uCameraPos;

out vec3 vWorldDir;

void main() {
    vec3 worldPos = uCameraPos + aPosition * 420.0;
    vWorldDir = normalize(aPosition);
    vec4 clipPos = uViewProj * vec4(worldPos, 1.0);
    gl_Position = clipPos.xyww;
}
"""

    private const val SKY_FS =
      """#version 300 es
precision highp float;

in vec3 vWorldDir;

uniform vec3 uSunDir;
uniform vec3 uZenithColor;
uniform vec3 uHorizonColor;
uniform vec3 uSunGlowColor;

out vec4 fragColor;

void main() {
    vec3 dir = normalize(vWorldDir);
    float up = clamp(dir.y, 0.0, 1.0);

    // Coastal Mogadishu daylight atmospheric gradient
    float horizonFactor = pow(1.0 - up, 2.3);
    vec3 sky = mix(uZenithColor, uHorizonColor, horizonFactor);

    // Subtle warm haze near horizon
    float haze = exp(-abs(dir.y) * 9.0);
    sky = mix(sky, vec3(0.95, 0.90, 0.82), haze * 0.38);

    // Mie solar glow & crisp solar disc
    float sunDot = max(dot(dir, normalize(uSunDir)), 0.0);
    float mieGlow = pow(sunDot, 16.0) * 0.40 + pow(sunDot, 140.0) * 0.55;
    float sunDisc = smoothstep(0.9985, 0.9994, sunDot);
    sky += uSunGlowColor * mieGlow + vec3(1.0, 0.97, 0.88) * sunDisc * 1.6;

    // Below horizon blend into deep coastal mist
    if (dir.y < 0.0) {
        sky = mix(uHorizonColor, vec3(0.76, 0.82, 0.84), clamp(-dir.y * 5.0, 0.0, 1.0));
    }

    fragColor = vec4(sky, 1.0);
}
"""

    private const val WORLD_VS =
      """#version 300 es
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aTexCoord;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform mat4 uLightSpaceMat;
uniform vec2 uUvScale;

out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vTexCoord;
out vec4 vLightSpacePos;

void main() {
    vec4 worldPos = uModel * vec4(aPosition, 1.0);
    vWorldPos = worldPos.xyz;
    vWorldNormal = normalize(transpose(inverse(mat3(uModel))) * aNormal);
    vTexCoord = aTexCoord * uUvScale;
    vLightSpacePos = uLightSpaceMat * worldPos;
    gl_Position = uViewProj * worldPos;
}
"""

    private const val WORLD_FS =
      """#version 300 es
precision highp float;
precision highp sampler2D;

in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vTexCoord;
in vec4 vLightSpacePos;

uniform sampler2D uTexture;
uniform sampler2D uShadowMap;

uniform vec4 uBaseColor;
uniform vec3 uEmissiveColor;
uniform float uRoughness;
uniform float uMetallic;
uniform float uIsWater;
uniform float uTime;

uniform vec3 uCameraPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyAmbient;
uniform vec3 uGroundAmbient;

uniform int uShadowQuality; // 0 = off, 1 = 1-tap, 9 = 3x3 PCF
uniform vec2 uShadowTexelSize;
uniform int uSpecularEnabled;
uniform int uWaterWavesEnabled;

uniform vec3 uFogColor;
uniform float uFogStart;
uniform float uFogEnd;

uniform int uHeadlightOn;
uniform vec3 uHeadlightPos;
uniform vec3 uHeadlightDir;

out vec4 fragColor;

float computeShadow(vec4 lightSpacePos, vec3 normal, vec3 sunDir) {
    if (uShadowQuality <= 0) return 0.0;

    vec3 projCoords = lightSpacePos.xyz / lightSpacePos.w;
    projCoords = projCoords * 0.5 + 0.5;

    if (projCoords.z > 1.0 || projCoords.x < 0.0 || projCoords.x > 1.0 || projCoords.y < 0.0 || projCoords.y > 1.0) {
        return 0.0;
    }

    float ndotl = max(dot(normal, sunDir), 0.0);
    float bias = max(0.0022 * (1.0 - ndotl), 0.0007);
    float currentDepth = projCoords.z - bias;

    if (uShadowQuality == 1) {
        float closestDepth = texture(uShadowMap, projCoords.xy).r;
        return currentDepth > closestDepth ? 1.0 : 0.0;
    }

    // 3x3 PCF soft shadows on High preset
    float shadow = 0.0;
    for (int x = -1; x <= 1; ++x) {
        for (int y = -1; y <= 1; ++y) {
            float pcfDepth = texture(uShadowMap, projCoords.xy + vec2(float(x), float(y)) * uShadowTexelSize).r;
            shadow += currentDepth > pcfDepth ? 1.0 : 0.0;
        }
    }
    return shadow / 9.0;
}

void main() {
    vec3 N = normalize(vWorldNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);
    vec3 L = normalize(uSunDir);

    vec2 uv = vTexCoord;
    if (uIsWater > 0.5 && uWaterWavesEnabled == 1) {
        uv += vec2(uTime * 0.018, -uTime * 0.012);
        float w1 = sin(vWorldPos.x * 0.45 + uTime * 1.9) * cos(vWorldPos.z * 0.38 - uTime * 1.4);
        float w2 = cos(vWorldPos.x * 0.92 - uTime * 2.5 + vWorldPos.z * 0.7);
        N = normalize(vec3((w1 + w2) * 0.06, 1.0, (w1 - w2) * 0.06));
    }

    vec4 texSample = texture(uTexture, uv);
    vec3 albedo = texSample.rgb * uBaseColor.rgb;
    float alpha = texSample.a * uBaseColor.a;

    // Realistic hemisphere ambient (sky blue above, warm Mogadishu sand bounce below)
    float hemi = N.y * 0.5 + 0.5;
    vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi) * albedo;

    // Direct sun diffuse
    float NdotL = max(dot(N, L), 0.0);
    float shadow = computeShadow(vLightSpacePos, N, L);
    vec3 diffuse = uSunColor * NdotL * albedo * (1.0 - shadow * 0.78);

    // Specular highlight (Blinn-Phong scaled by roughness & metallic)
    vec3 specular = vec3(0.0);
    if (uSpecularEnabled == 1 && NdotL > 0.0) {
        vec3 H = normalize(L + V);
        float shininess = mix(140.0, 8.0, clamp(uRoughness, 0.04, 1.0));
        float specPow = pow(max(dot(N, H), 0.0), shininess);
        float specStrength = mix(0.08, 0.85, 1.0 - uRoughness) + uMetallic * 0.35;
        vec3 specTint = mix(vec3(1.0), albedo, uMetallic * 0.65);
        specular = uSunColor * specPow * specStrength * specTint * (1.0 - shadow * 0.85);
    }

    // Water Fresnel sky reflection & shoreline foam shimmer
    if (uIsWater > 0.5) {
        float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.6);
        vec3 deepWater = vec3(0.03, 0.24, 0.36);
        vec3 shallowWater = vec3(0.09, 0.48, 0.54);
        float shoreBlend = clamp((vWorldPos.x - 40.0) / 38.0, 0.0, 1.0);
        vec3 waterBase = mix(shallowWater, deepWater, shoreBlend);
        vec3 skyRefl = vec3(0.55, 0.77, 0.92);
        ambient = mix(waterBase, skyRefl, fresnel * 0.55) * 0.72;
        diffuse = uSunColor * NdotL * waterBase * 0.55;
        // Shoreline foam ripple near x ~ 44..48
        float foamWave = sin(vWorldPos.z * 0.25 + uTime * 1.7) * 1.2;
        float foamMask = 1.0 - smoothstep(42.5 + foamWave, 47.0 + foamWave, vWorldPos.x);
        ambient += vec3(0.85, 0.92, 0.94) * foamMask * 0.45;
    }

    // Real-time vehicle headlight spotlight contribution
    vec3 headlightContrib = vec3(0.0);
    if (uHeadlightOn == 1) {
        vec3 toFrag = vWorldPos - uHeadlightPos;
        float dist = length(toFrag);
        if (dist < 42.0 && dist > 0.2) {
            vec3 fragDir = toFrag / dist;
            float spotCos = dot(fragDir, normalize(uHeadlightDir));
            float spotCone = smoothstep(0.82, 0.95, spotCos);
            float atten = 1.0 / (1.0 + 0.045 * dist + 0.008 * dist * dist);
            float hNdotL = max(dot(N, -fragDir), 0.0);
            headlightContrib = vec3(1.0, 0.94, 0.80) * albedo * hNdotL * spotCone * atten * 2.8;
        }
    }

    vec3 color = ambient + diffuse + specular + headlightContrib + uEmissiveColor;

    // Distance atmospheric coastal haze
    float camDist = length(uCameraPos - vWorldPos);
    float fogFactor = clamp((camDist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
    color = mix(color, uFogColor, fogFactor * fogFactor);

    fragColor = vec4(color, alpha);
}
"""
  }
}
