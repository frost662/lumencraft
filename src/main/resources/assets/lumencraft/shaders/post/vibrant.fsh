#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform LumenSettings {
    float Saturation;
    float Exposure;
    float Haze;
    float Bloom;
    float Lift;
    float Warmth;
    float Contrast;
    float Vignette;
    float WarmTint;
    float CoolTint;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

void main() {
    vec2 oneTexel = 1.0 / InSize;
    vec3 color = texture(InSampler, texCoord).rgb;

    // Soft bloom: gather bright pixels on a spiral around this one.
    if (Bloom > 0.0) {
        float radius = InSize.y * 0.035;
        vec3 glow = vec3(0.0);
        float total = 0.0;
        for (int i = 1; i <= 24; i++) {
            float f = float(i) / 24.0;
            float angle = float(i) * 2.39996;
            vec2 offset = vec2(cos(angle), sin(angle)) * sqrt(f) * radius;
            vec3 s = texture(InSampler, texCoord + offset * oneTexel).rgb;
            float weight = 1.0 - 0.8 * f;
            glow += s * smoothstep(0.6, 1.0, dot(s, LUMA)) * weight;
            total += weight;
        }
        glow /= total;
        // Screen blend, so bright areas never clip harshly.
        color = 1.0 - (1.0 - color) * (1.0 - clamp(glow * Bloom, 0.0, 1.0));
    }

    // Exposure that rolls off toward white instead of clipping.
    color = 1.0 - pow(1.0 - clamp(color, 0.0, 1.0), vec3(Exposure * Exposure));

    // Open up dark areas so trees and hillsides are not solid black.
    color = pow(color, vec3(1.0 / (1.0 + 0.6 * Lift)));

    // Vibrance: dull colors gain the most, already strong ones (water, sunsets) barely change.
    float spread = max(color.r, max(color.g, color.b)) - min(color.r, min(color.g, color.b));
    float amount = Saturation > 1.0 ? 1.0 + (Saturation - 1.0) * 1.6 * (1.0 - spread) : Saturation;
    float gray = dot(color, LUMA);
    color = clamp(mix(vec3(gray), color, amount), 0.0, 1.0);

    // Warm sunlight on the brighter parts.
    float light = dot(color, LUMA);
    color *= mix(vec3(1.0), vec3(1.12, 1.03, 0.90), Warmth * smoothstep(0.15, 0.75, light));
    color = clamp(color, 0.0, 1.0);

    // Dreamy haze: pastel highlights and slightly milky shadows.
    vec3 pastel = 1.0 - (1.0 - color) * (1.0 - Haze * vec3(0.22, 0.13, 0.20));
    color = mix(color, pastel, smoothstep(0.2, 0.9, light));
    color = color * (1.0 - 0.07 * Haze) + 0.07 * Haze * vec3(0.85, 0.75, 0.95);

    color = (color - 0.5) * Contrast + 0.5;
    color = mix(color, vec3(1.0, 0.55, 0.13), WarmTint * 0.16);
    color = mix(color, vec3(0.13, 0.38, 1.0), CoolTint * 0.16);
    float edge = clamp((length(texCoord * 2.0 - 1.0) - 0.55) / 0.85, 0.0, 1.0);
    color *= 1.0 - 0.9 * Vignette * pow(edge, 1.6);

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
