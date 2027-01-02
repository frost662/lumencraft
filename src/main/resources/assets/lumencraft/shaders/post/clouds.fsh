#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D DepthSampler;

layout(std140) uniform CloudSettings {
    float P00;
    float P11;
    float M0x;
    float M0y;
    float M0z;
    float M1x;
    float M1y;
    float M1z;
    float M2x;
    float M2y;
    float M2z;
    float SunX;
    float SunY;
    float SunZ;
    float YBot;
    float YTop;
    float Coverage;
    float Density;
    float Time;
    float CamX;
    float CamZ;
    float Clock;
};

// Wind direction in world axes. Time is the distance the clouds have drifted along it, in blocks.
const vec2 WIND = vec2(0.894, 0.447);

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Hash without sin(): stays accurate when the noise domain has drifted far from the origin.
float hash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

// Three octaves, normalized to 0..1. Cheap on purpose: this runs for every cloud sample.
// Finer octaves roll a little faster than the large shapes, so the edges boil as the clouds drift.
float fbm(vec2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 3; i++) {
        float roll = Clock * 0.008 * float(i + 1);
        s += a * valueNoise(p + vec2(roll, -roll * 0.6));
        p = p * 2.03 + vec2(17.0, 9.0);
        a *= 0.5;
    }
    return s / 0.875;
}

// Cloud density at a camera-relative point. Fades at the top and bottom of the layer.
float density(vec3 p) {
    float h = (p.y - YBot) / (YTop - YBot);
    float profile = smoothstep(0.0, 0.2, h) * (1.0 - smoothstep(0.7, 1.0, h));
    if (profile <= 0.0) {
        return 0.0;
    }
    // Camera-relative point plus camera position gives the world position, so the clouds stay put
    // in the world and only drift with the wind.
    vec2 q = (p.xz + vec2(CamX, CamZ) + WIND * Time) * 0.012;
    float threshold = mix(0.68, 0.38, clamp(Coverage, 0.0, 1.0));
    return clamp((fbm(q) - threshold) * 3.0, 0.0, 1.0) * profile * Density;
}

void main() {
    // Only sky pixels (depth 0) can show clouds. Everything else is left to the composite.
    if (texture(DepthSampler, texCoord).r > 0.0 || YBot <= 0.0) {
        fragColor = vec4(0.0);
        return;
    }
    vec2 ndc = texCoord * 2.0 - 1.0;
    vec3 v = vec3(ndc.x / P00, ndc.y / P11, -1.0);
    vec3 dir = normalize(vec3(dot(vec3(M0x, M0y, M0z), v), dot(vec3(M1x, M1y, M1z), v), dot(vec3(M2x, M2y, M2z), v)));
    if (dir.y <= 0.02) {
        fragColor = vec4(0.0);
        return;
    }
    // Slab entry and exit along the ray, capped so the horizon stays cheap.
    float t0 = YBot / dir.y;
    float t1 = min(YTop / dir.y, 600.0);
    if (t0 >= t1) {
        fragColor = vec4(0.0);
        return;
    }
    const int STEPS = 12;
    float dt = (t1 - t0) / float(STEPS);
    vec3 sun = normalize(vec3(SunX, SunY, SunZ));
    float sunUp = clamp(sun.y * 3.0, 0.0, 1.0);
    vec3 sunTint = vec3(1.0, 0.96, 0.88) * sunUp;
    vec3 ambient = vec3(0.58, 0.66, 0.8);
    // A per-pixel offset hides the layer steps.
    float jitter = hash(gl_FragCoord.xy);
    vec3 L = vec3(0.0);
    float T = 1.0;
    for (int i = 0; i < STEPS; i++) {
        float t = t0 + (float(i) + jitter) * dt;
        vec3 p = dir * t;
        float dn = density(p);
        if (dn > 0.01) {
            // Three samples toward the sun tell how much cloud stands between this point and the light.
            float ls = density(p + sun * (dt * 1.5))
                     + density(p + sun * (dt * 3.0))
                     + density(p + sun * (dt * 4.5));
            float lit = exp(-ls * 1.5);
            vec3 radiance = ambient * 0.9 + sunTint * lit;
            float absorb = exp(-dn * dt * 0.6);
            L += T * radiance * (1.0 - absorb);
            T *= absorb;
            if (T < 0.04) {
                break;
            }
        }
    }
    // Premultiplied: rgb is light added, alpha is how much of the sky is hidden.
    fragColor = vec4(L, 1.0 - T);
}
