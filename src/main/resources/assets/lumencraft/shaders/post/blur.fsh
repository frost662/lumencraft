#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Spreads the bright parts. It runs on the small image, so it is cheap.
void main() {
    vec3 glow = vec3(0.0);
    float total = 0.0;
    for (int i = 0; i < 24; i++) {
        float f = (float(i) + 0.5) / 24.0;
        float angle = float(i) * 2.39996;
        vec2 offset = vec2(cos(angle) * InSize.y / InSize.x, sin(angle)) * sqrt(f) * 0.035;
        float weight = 1.0 - 0.8 * f;
        glow += texture(InSampler, texCoord + offset).rgb * weight;
        total += weight;
    }
    fragColor = vec4(glow / total, 1.0);
}
