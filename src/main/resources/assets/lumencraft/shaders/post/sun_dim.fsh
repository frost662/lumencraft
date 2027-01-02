#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform SunDim {
    float SunX;
    float SunY;
    float Amount;
    float Aspect;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Pulls down the brightness of open sky around the sun, so the disc and its haze stop blinding.
// Depth is left alone, so the god rays that follow are not changed.
void main() {
    vec4 base = texture(InSampler, texCoord);
    if (texture(DepthSampler, texCoord).r > 0.0) {
        fragColor = base;
        return;
    }
    vec2 d = (texCoord - vec2(SunX, SunY)) * vec2(Aspect, 1.0);
    float w = 1.0 - smoothstep(0.02, 0.35, length(d));
    fragColor = vec4(base.rgb * (1.0 - Amount * w), base.a);
}
