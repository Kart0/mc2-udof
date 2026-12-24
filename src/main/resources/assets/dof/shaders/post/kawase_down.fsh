#version 330

// Dual Kawase, way down: each step halves the image.

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler;

in  vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 o = spread() / vec2(textureSize(DiffuseSampler, 0));
    vec4 sum = texture(DiffuseSampler, texCoord) * 4.0;
    sum += texture(DiffuseSampler, texCoord + vec2(-o.x, -o.y));
    sum += texture(DiffuseSampler, texCoord + vec2( o.x, -o.y));
    sum += texture(DiffuseSampler, texCoord + vec2(-o.x,  o.y));
    sum += texture(DiffuseSampler, texCoord + vec2( o.x,  o.y));
    fragColor = sum / 8.0;
}
