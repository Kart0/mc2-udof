#version 330

// Near blur, step 1: keeps only what stands in front of the focus, at half size.
// Alpha is how blurred it is, 0 to 1.

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;

in  vec2 texCoord;
out vec4 fragColor;

const vec2 CORNERS[4] = vec2[](vec2(-0.5, -0.5), vec2(0.5, -0.5), vec2(-0.5, 0.5), vec2(0.5, 0.5));

void main() {
    fragColor = vec4(0.0);
    if (nearBlur < 0.002) return;

    vec2  texel   = 1.0 / vec2(textureSize(DiffuseSampler, 0));
    vec3  color   = vec3(0.0);
    vec3  all     = vec3(0.0);
    float total   = 0.0;
    float highest = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2  uv   = texCoord + CORNERS[i] * texel;
        float near = nearAt(texture(MainDepthSampler, uv).r);
        vec3  tap  = texture(DiffuseSampler, uv).rgb;
        color  += tap * near;
        all    += tap;
        total  += near;
        highest = max(highest, near);
    }
    // The next steps read between pixels: the ones without anything near keep their color, not black
    fragColor = total > 0.0 ? vec4(color / total, highest) : vec4(all * 0.25, 0.0);
}
