#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform ScreenShadow {
    float P00;
    float P11;
    float PA;
    float PB;
    float Mode;
    float LX;
    float LY;
    float LZ;
    float Strength;
    float Reach;
    float TexelX;
    float TexelY;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

float depthAt(vec2 uv) {
    return texture(DepthSampler, uv).r;
}

// Same depth-to-view mapping as the reflection pass.
vec3 viewAt(vec2 uv) {
    float d = depthAt(uv);
    float zn = Mode > 0.5 ? d : d * 2.0 - 1.0;
    float z = -PB / (zn + PA);
    vec2 ndc = uv * 2.0 - 1.0;
    return vec3(ndc.x * (-z) / P00, ndc.y * (-z) / P11, z);
}

// Walks from each sunlit surface toward the light through the depth buffer. Anything on screen that
// stands between the surface and the light darkens it, which gives cast shadows from trees, houses and
// plants in view. Objects off screen cannot cast here.
void main() {
    vec4 base = texture(InSampler, texCoord);
    if (depthAt(texCoord) <= 0.0 || Strength <= 0.0) {
        fragColor = base;
        return;
    }
    vec2 px = vec2(TexelX, TexelY);
    vec3 P = viewAt(texCoord);
    vec3 tx = viewAt(texCoord + vec2(2.0 * px.x, 0.0)) - viewAt(texCoord - vec2(2.0 * px.x, 0.0));
    vec3 ty = viewAt(texCoord + vec2(0.0, 2.0 * px.y)) - viewAt(texCoord - vec2(0.0, 2.0 * px.y));
    vec3 N = normalize(cross(ty, tx));
    if (dot(N, P) > 0.0) {
        N = -N;
    }
    vec3 L = normalize(vec3(LX, LY, LZ));
    // Surfaces facing away from the light are left to the normal lighting.
    if (dot(N, L) <= 0.02) {
        fragColor = base;
        return;
    }
    const int STEPS = 16;
    float stepLen = Reach / float(STEPS);
    // No per-pixel noise: a fixed start offset, pushed out along the normal so grass does not shadow itself.
    vec3 start = P + N * (0.15 + 0.02 * -P.z);
    float occluded = 0.0;
    for (int i = 0; i < STEPS; i++) {
        vec3 Q = start + L * (stepLen * (float(i) + 0.5));
        if (Q.z >= -0.05) {
            break;
        }
        vec2 uv = vec2(Q.x * P00 / -Q.z, Q.y * P11 / -Q.z) * 0.5 + 0.5;
        if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) {
            break;
        }
        if (depthAt(uv) <= 0.0) {
            continue;
        }
        // Positive: the surface found at this screen spot is closer to the camera than the ray point,
        // so it blocks the light.
        float behind = viewAt(uv).z - Q.z;
        if (behind > 0.15) {
            occluded += 1.0;
        }
    }
    float shadow = smoothstep(0.0, 4.0, occluded);
    fragColor = vec4(base.rgb * (1.0 - Strength * shadow), base.a);
}
