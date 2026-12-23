#version 330

// First step of the Dual Kawase: halves the image keeping only what is out of
// focus, so sharp objects do not leak their color into the background.
// The color is multiplied by its weight, which goes in alpha.

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;

in  vec2 texCoord;
out vec4 fragColor;

const vec2 CORNERS[4] = vec2[](vec2(-0.5, -0.5), vec2(0.5, -0.5), vec2(-0.5, 0.5), vec2(0.5, 0.5));

void main() {
    vec2  texel     = 1.0 / vec2(textureSize(DiffuseSampler, 0));
    float strongest = max(strongestBlur(), 0.0001);
    vec4  sum       = vec4(0.0);
    for (int i = 0; i < 4; i++) {
        vec2  uv     = texCoord + CORNERS[i] * texel;
        float weight = clamp(blurAt(texture(MainDepthSampler, uv).r) / strongest * 4.0, 0.0, 1.0);
        sum += vec4(texture(DiffuseSampler, uv).rgb * weight, weight);
    }
    fragColor = sum * 0.25;
}
