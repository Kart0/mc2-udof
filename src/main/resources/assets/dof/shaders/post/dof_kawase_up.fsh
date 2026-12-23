#version 330

// Dual Kawase, way up: each step doubles the image and smooths it.

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:dof_kawase_up.glsl>

uniform sampler2D DiffuseSampler;

in  vec2 texCoord;
out vec4 fragColor;

void main() {
    fragColor = upsample(DiffuseSampler, texCoord);
}
