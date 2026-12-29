#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Shrinks the screen and keeps only the bright parts.
void main() {
    vec2 quarter = 0.25 / OutSize;
    vec3 glow = vec3(0.0);
    for (int i = 0; i < 4; i++) {
        vec2 offset = vec2((i & 1) == 0 ? -1.0 : 1.0, (i & 2) == 0 ? -1.0 : 1.0) * quarter;
        vec3 s = texture(InSampler, texCoord + offset).rgb;
        glow += s * smoothstep(0.6, 1.0, dot(s, vec3(0.2126, 0.7152, 0.0722)));
    }
    fragColor = vec4(glow * 0.25, 1.0);
}
