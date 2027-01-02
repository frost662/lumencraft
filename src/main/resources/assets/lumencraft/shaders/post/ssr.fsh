#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ReflSettings {
    float P00;
    float P11;
    float PA;
    float PB;
    float Mode;
    float UpX;
    float UpY;
    float UpZ;
    float Rain;
    float WaterOn;
    float WaterStrength;
    float SheenStrength;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

float depthAt(vec2 uv) {
    return texture(DepthSampler, uv).r;
}

// Depth value to view-space position. Mode 1: depth is NDC 0..1. Mode 0: NDC -1..1.
vec3 viewAt(vec2 uv) {
    float d = depthAt(uv);
    float zn = Mode > 0.5 ? d : d * 2.0 - 1.0;
    float z = -PB / (zn + PA);
    vec2 ndc = uv * 2.0 - 1.0;
    return vec3(ndc.x * (-z) / P00, ndc.y * (-z) / P11, z);
}

// Walks the reflected ray through the depth buffer. hit is 1 when it lands on a surface,
// 0 when it finds nothing (sky). The landing color is averaged over 4 taps to hide edges.
vec3 trace(vec3 P, vec3 R, out float hit) {
    hit = 0.0;
    vec3 Q = P;
    float stepLen = max(0.2, -P.z * 0.05);
    for (int i = 0; i < 32; i++) {
        Q += R * stepLen;
        stepLen *= 1.07;
        if (Q.z > -0.01) {
            break;
        }
        vec2 ndc = vec2(Q.x * P00 / -Q.z, Q.y * P11 / -Q.z);
        if (abs(ndc.x) > 0.98 || abs(ndc.y) > 0.98) {
            break;
        }
        vec2 uv = ndc * 0.5 + 0.5;
        if (depthAt(uv) > 0.0) {
            vec3 S = viewAt(uv);
            if (Q.z < S.z && Q.z > S.z - stepLen * 2.0) {
                vec2 o = 1.5 / OutSize;
                vec3 c = texture(InSampler, uv + vec2(o.x, o.y)).rgb
                       + texture(InSampler, uv + vec2(-o.x, o.y)).rgb
                       + texture(InSampler, uv + vec2(o.x, -o.y)).rgb
                       + texture(InSampler, uv + vec2(-o.x, -o.y)).rgb;
                hit = 1.0;
                return c * 0.25;
            }
        }
    }
    return vec3(0.78, 0.9, 1.0);
}

// 1 when the open sky is above this point, 0 under a roof. Walks straight up and counts
// surfaces standing between the camera and those points.
float skyAccess(vec3 P) {
    vec3 up = vec3(UpX, UpY, UpZ);
    float blocked = 0.0;
    for (int i = 1; i <= 8; i++) {
        vec3 Q = P + up * (0.9 * float(i));
        if (Q.z > -0.01) {
            break;
        }
        vec2 ndc = vec2(Q.x * P00 / -Q.z, Q.y * P11 / -Q.z);
        if (abs(ndc.x) > 0.98 || abs(ndc.y) > 0.98) {
            break;
        }
        vec2 uv = ndc * 0.5 + 0.5;
        if (depthAt(uv) > 0.0 && viewAt(uv).z > Q.z + 0.2) {
            blocked += 1.0;
        }
    }
    return 1.0 - smoothstep(0.125, 0.5, blocked / 8.0);
}

void main() {
    vec4 base = texture(InSampler, texCoord);
    float depth = depthAt(texCoord);
    bool water = abs(base.a - 0.8) < 0.01;
    bool solid = !water && base.a > 0.5;
    bool waterOn = water && WaterOn > 0.5 && WaterStrength > 0.001;
    bool wetOn = solid && Rain > 0.01 && SheenStrength > 0.001;
    // Sky, and pixels that are neither water nor wet-able ground, pass through unchanged.
    if (depth <= 0.0 || (!waterOn && !wetOn)) {
        fragColor = vec4(base.rgb, 1.0);
        return;
    }

    vec2 px = 1.0 / OutSize;
    vec3 P = viewAt(texCoord);
    // Normal from central differences over 2 px: flatter than one-pixel differences, so no streaks.
    vec3 tx = viewAt(texCoord + vec2(2.0 * px.x, 0.0)) - viewAt(texCoord - vec2(2.0 * px.x, 0.0));
    vec3 ty = viewAt(texCoord + vec2(0.0, 2.0 * px.y)) - viewAt(texCoord - vec2(0.0, 2.0 * px.y));
    vec3 N = normalize(cross(ty, tx));
    if (dot(N, P) > 0.0) {
        N = -N;
    }
    vec3 V = normalize(P);
    vec3 R = reflect(V, N);
    float facing = clamp(dot(N, -V), 0.0, 1.0);

    if (waterOn) {
        float amount = clamp((0.02 + 0.98 * pow(1.0 - facing, 5.0)) * 0.85 * WaterStrength, 0.0, 0.9);
        // Looking nearly straight down, the reflection is too faint to be worth tracing.
        if (amount > 0.03) {
            float hit;
            vec3 refl = trace(P, R, hit);
            fragColor = vec4(mix(base.rgb, refl, amount), 1.0);
        } else {
            fragColor = vec4(base.rgb, 1.0);
        }
        return;
    }

    // Wet ground: only up-facing surfaces, only while it rains, and only where the sky reaches.
    float upness = abs(dot(N, vec3(UpX, UpY, UpZ)));
    float wet = Rain * SheenStrength * smoothstep(0.55, 0.9, upness);
    if (wet > 0.001) {
        wet *= skyAccess(P);
    }
    vec3 color = base.rgb * (1.0 - 0.12 * wet);
    float amount = wet * (0.12 + 0.7 * pow(1.0 - facing, 4.0));
    if (amount > 0.03) {
        float hit;
        vec3 refl = trace(P, R, hit);
        // A miss is not a reflection, so it adds no sheen: the sky is not painted onto the ground.
        amount *= hit;
        color = mix(color, refl, clamp(amount, 0.0, 0.7));
    }
    fragColor = vec4(color, 1.0);
}
