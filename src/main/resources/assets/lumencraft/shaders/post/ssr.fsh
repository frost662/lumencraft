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
    float Pad2;
    float Pad3;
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

// Walks the reflected ray through the depth buffer. Returns the color it hits, or sky.
vec3 trace(vec3 P, vec3 R) {
    vec3 Q = P;
    float stepLen = max(0.2, -P.z * 0.05);
    for (int i = 0; i < 48; i++) {
        Q += R * stepLen;
        stepLen *= 1.05;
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
            // The ray has just passed behind a visible surface: that surface is the reflection.
            if (Q.z < S.z && Q.z > S.z - stepLen * 2.0) {
                return texture(InSampler, uv).rgb;
            }
        }
    }
    return vec3(0.78, 0.9, 1.0);
}

void main() {
    vec4 base = texture(InSampler, texCoord);
    bool water = abs(base.a - 0.8) < 0.01;
    bool solid = !water && base.a > 0.5 && Rain > 0.01;
    // Sky, and anything that is not water or wet-able solid, passes through unchanged.
    if (depthAt(texCoord) <= 0.0 || (!water && !solid) || (water && WaterOn < 0.5)) {
        fragColor = vec4(base.rgb, 1.0);
        return;
    }
    vec2 px = 1.0 / OutSize;
    vec3 P = viewAt(texCoord);
    vec3 N = normalize(cross(viewAt(texCoord + vec2(0.0, px.y)) - P, viewAt(texCoord + vec2(px.x, 0.0)) - P));
    if (dot(N, P) > 0.0) {
        N = -N;
    }
    vec3 V = normalize(P);
    vec3 R = reflect(V, N);
    float facing = clamp(dot(N, -V), 0.0, 1.0);
    float fresnel = 0.02 + 0.98 * pow(1.0 - facing, 5.0);
    vec3 refl = trace(P, R);

    if (water) {
        fragColor = vec4(mix(base.rgb, refl, clamp(fresnel * 0.85, 0.0, 0.8)), 1.0);
        return;
    }
    // Wet ground: only surfaces facing up get the sheen, and only while it rains.
    float upness = abs(dot(N, vec3(UpX, UpY, UpZ)));
    float wet = Rain * smoothstep(0.55, 0.9, upness);
    vec3 wetColor = base.rgb * (1.0 - 0.12 * wet);
    float amount = clamp(wet * (0.12 + 0.7 * pow(1.0 - facing, 4.0)), 0.0, 0.7);
    fragColor = vec4(mix(wetColor, refl, amount), 1.0);
}
