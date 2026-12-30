#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ShaftSettings {
    float SunX;
    float SunY;
    float Strength;
    float Pad0;
    float Red;
    float Green;
    float Blue;
    float Pad1;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Walks toward the sun, gathering open sky around it. Blocks in the way leave dark streaks.
void main() {
    vec2 sun = vec2(SunX, SunY);
    vec2 aspect = vec2(OutSize.x / OutSize.y, 1.0);
    vec2 stride = (sun - texCoord) / 32.0;
    // A different start per pixel hides the steps between samples.
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec2 p = texCoord + stride * jitter;
    float light = 0.0;
    float weight = 1.0;
    float total = 0.0;
    for (int i = 0; i < 32; i++) {
        if (p.x > 0.0 && p.x < 1.0 && p.y > 0.0 && p.y < 1.0 && texture(DepthSampler, p).r <= 0.0) {
            float near = max(0.0, 1.0 - length((p - sun) * aspect) / 0.55);
            light += near * near * weight;
        }
        total += weight;
        weight *= 0.965;
        p += stride;
    }
    float glow = light / total * Strength * 1.8;
    fragColor = vec4(vec3(Red, Green, Blue) * glow, 1.0);
}
