// Doubles the size of a texture and smooths it. Needs dof_mask.glsl.
vec4 upsample(sampler2D source, vec2 uv) {
    vec2 o = 0.5 * spread() / vec2(textureSize(source, 0));
    vec4 sum = texture(source, uv + vec2(-2.0 * o.x, 0.0));
    sum += texture(source, uv + vec2(2.0 * o.x, 0.0));
    sum += texture(source, uv + vec2(0.0, -2.0 * o.y));
    sum += texture(source, uv + vec2(0.0,  2.0 * o.y));
    sum += texture(source, uv + vec2(-o.x, -o.y)) * 2.0;
    sum += texture(source, uv + vec2( o.x, -o.y)) * 2.0;
    sum += texture(source, uv + vec2(-o.x,  o.y)) * 2.0;
    sum += texture(source, uv + vec2( o.x,  o.y)) * 2.0;
    return sum / 12.0;
}
