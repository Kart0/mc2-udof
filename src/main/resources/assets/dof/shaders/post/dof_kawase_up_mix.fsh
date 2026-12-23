#version 330

// Dual Kawase, first step up. How much of the smallest texture comes in sets the
// width of the blur: none at 50% intensity, half at 100% and all of it at 150%.

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:dof_kawase_up.glsl>

uniform sampler2D DiffuseSampler;
uniform sampler2D LevelSampler;

in  vec2 texCoord;
out vec4 fragColor;

void main() {
    fragColor = mix(texture(LevelSampler, texCoord), upsample(DiffuseSampler, texCoord),
            clamp(blurIntensity - 0.5, 0.0, 1.0));
}
