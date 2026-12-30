#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D RaysSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Screen blend: brightens without ever clipping.
void main() {
    vec3 color = texture(InSampler, texCoord).rgb;
    vec3 rays = clamp(texture(RaysSampler, texCoord).rgb, 0.0, 1.0);
    fragColor = vec4(1.0 - (1.0 - color) * (1.0 - rays), 1.0);
}
