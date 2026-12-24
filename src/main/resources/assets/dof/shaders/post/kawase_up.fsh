#version 330

// Back to twice the size. MIX: with little intensity it stays closer to the level before

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler;
#ifdef MIX
uniform sampler2D LevelSampler;
#endif

in  vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 o = 0.5774 * spread() / vec2(textureSize(DiffuseSampler, 0));
    fragColor = 0.25 * (texture(DiffuseSampler, texCoord + vec2(-o.x, -o.y))
                      + texture(DiffuseSampler, texCoord + vec2( o.x, -o.y))
                      + texture(DiffuseSampler, texCoord + vec2(-o.x,  o.y))
                      + texture(DiffuseSampler, texCoord + vec2( o.x,  o.y)));
#ifdef MIX
    fragColor = mix(texture(LevelSampler, texCoord), fragColor, clamp(blurIntensity - 0.5, 0.0, 1.0));
#endif
}
