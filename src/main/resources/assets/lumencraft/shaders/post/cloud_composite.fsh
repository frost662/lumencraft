#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D CloudsSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 base = texture(InSampler, texCoord);
    if (texture(DepthSampler, texCoord).r > 0.0) {
        fragColor = base;
        return;
    }
    // The cloud layer is rendered at lower resolution; the linear filter makes its edges soft.
    vec4 c = texture(CloudsSampler, texCoord);
    fragColor = vec4(base.rgb * (1.0 - c.a) + c.rgb, base.a);
}
