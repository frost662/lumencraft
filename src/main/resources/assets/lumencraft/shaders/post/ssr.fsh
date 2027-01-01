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
    float Pad0;
    float Pad1;
    float Pad2;
    float Pad3;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Depth buffer value at a screen position, turned back into a view-space position.
vec3 viewAt(vec2 uv) {
    float zn = texture(DepthSampler, uv).r * 2.0 - 1.0;
    float z = -PB / (zn + PA);
    vec2 ndc = uv * 2.0 - 1.0;
    return vec3(ndc.x * (-z) / P00, ndc.y * (-z) / P11, z);
}

void main() {
    // DEBUG: paint raw depth as red
    fragColor = vec4(texture(DepthSampler, texCoord).r, 0.0, 0.0, 1.0);
    return;
    vec4 base = texture(InSampler, texCoord);
    // Only water carries the 0.8 alpha marker.
    if (abs(base.a - 0.8) > 0.01) {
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

    // Sky color when the walk finds nothing.
    vec3 refl = vec3(0.78, 0.9, 1.0);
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
        vec3 S = viewAt(uv);
        // The ray has just passed behind a visible surface: that surface is the reflection.
        if (Q.z < S.z && Q.z > S.z - stepLen * 2.0) {
            refl = texture(InSampler, uv).rgb;
            break;
        }
    }
    float amount = clamp(fresnel * 0.85, 0.0, 0.8);
    fragColor = vec4(mix(base.rgb, refl, amount), 1.0);
}
