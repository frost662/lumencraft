#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D ShadowDepthSampler;

layout(std140) uniform SunShadow {
    float P00;
    float P11;
    float PA;
    float PB;
    float Mode;
    float VR0;
    float VR1;
    float VR2;
    float VR3;
    float VR4;
    float VR5;
    float VR6;
    float VR7;
    float VR8;
    float LP0;
    float LP1;
    float LP2;
    float LP3;
    float LP4;
    float LP5;
    float LP6;
    float LP7;
    float LP8;
    float LP9;
    float LP10;
    float LP11;
    float LP12;
    float LP13;
    float LP14;
    float LP15;
    float Strength;
    float Bias;
    float TexelUV;
    float Pad;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

// Same depth-to-view mapping as the screen shadow and reflection passes.
vec3 viewAt(vec2 uv, float d) {
    float zn = Mode > 0.5 ? d : d * 2.0 - 1.0;
    float z = -PB / (zn + PA);
    vec2 ndc = uv * 2.0 - 1.0;
    return vec3(ndc.x * (-z) / P00, ndc.y * (-z) / P11, z);
}

// Each on-screen surface is rebuilt in world space, projected into the sun's depth map, and compared.
// Where the map holds something nearer the sun, the surface is in shadow. A 3x3 filter softens the edge.
void main() {
    vec4 base = texture(InSampler, texCoord);
    float d = texture(DepthSampler, texCoord).r;
    if (d <= 0.0 || Strength <= 0.0) {
        fragColor = base;
        return;
    }
    vec3 view = viewAt(texCoord, d);
    mat3 rot = mat3(VR0, VR1, VR2, VR3, VR4, VR5, VR6, VR7, VR8);
    vec3 rel = transpose(rot) * view;
    mat4 lp = mat4(LP0, LP1, LP2, LP3, LP4, LP5, LP6, LP7, LP8, LP9, LP10, LP11, LP12, LP13, LP14, LP15);
    vec3 ndc = (lp * vec4(rel, 1.0)).xyz;
    vec2 suv = ndc.xy * 0.5 + 0.5;
    if (any(lessThan(suv, vec2(0.0))) || any(greaterThan(suv, vec2(1.0)))) {
        fragColor = base;
        return;
    }
    float here = Mode > 0.5 ? ndc.z : ndc.z * 0.5 + 0.5;
    float lit = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            float occluder = texture(ShadowDepthSampler, suv + vec2(float(x), float(y)) * TexelUV).r;
            lit += (occluder <= here + Bias) ? 1.0 : 0.0;
        }
    }
    float sunlit = lit / 9.0;
    fragColor = vec4(base.rgb * (1.0 - Strength * (1.0 - sunlit)), base.a);
}
