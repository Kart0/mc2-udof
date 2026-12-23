#version 330

// Near blur, last step: puts the near layer over the finished image.

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;
uniform sampler2D NearSampler;
uniform sampler2D FillSampler;

in  vec2 texCoord;
out vec4 fragColor;

// The near layer is half size. Its color only counts where it covers something.
vec4 nearLayer() {
    vec2 texel = 0.5 / vec2(textureSize(NearSampler, 0));
    vec4 sum   = vec4(0.0);
    for (int i = 0; i < 4; i++) {
        vec4 tap = texture(NearSampler, texCoord + vec2(i % 2 == 0 ? -1 : 1, i < 2 ? -1 : 1) * texel);
        sum += vec4(tap.rgb * tap.a, tap.a);
    }
    return sum * 0.25;
}

void main() {
    fragColor = texture(DiffuseSampler, texCoord);
    if (nearBlur < 0.002) return;
    // The sharp near object is swapped for what is behind it before its blurred copy goes on top
    float presence = nearPresence(nearAt(texture(MainDepthSampler, texCoord).r));
    fragColor.rgb = mix(fragColor.rgb, texture(FillSampler, texCoord).rgb, presence);
    vec4 near = nearLayer();
    fragColor.rgb = fragColor.rgb * (1.0 - near.a) + near.rgb;
}
