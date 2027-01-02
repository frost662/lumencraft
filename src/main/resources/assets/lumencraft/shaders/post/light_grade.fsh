#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform LightGrade {
    float Day;
    float Amount;
    float Pad0;
    float Pad1;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Bright lighting grade, last in the frame. Day: brighter, warmer, cleaner sun light.
// Night: cooler moonlight with lifted shadows, so the scene stays readable.
void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));

    // Lift the shadows, leaving highlights alone.
    float shadowWeight = 1.0 - smoothstep(0.0, 0.6, luma);
    c += Amount * shadowWeight * mix(vec3(0.045, 0.05, 0.075), vec3(0.035, 0.03, 0.02), Day);

    // Exposure: a little more light by day.
    c *= 1.0 + Amount * mix(0.07, 0.16, Day);

    // Colour of the light: warm sun by day, cool moon by night.
    vec3 tint = mix(vec3(0.92, 0.97, 1.12), vec3(1.05, 1.02, 0.95), Day);
    c *= mix(vec3(1.0), tint, Amount);

    // Gentle S-curve for punch, then a touch of vibrance.
    c = mix(c, c * c * (3.0 - 2.0 * c), 0.3 * Amount);
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(l), c, 1.0 + 0.18 * Amount);

    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
