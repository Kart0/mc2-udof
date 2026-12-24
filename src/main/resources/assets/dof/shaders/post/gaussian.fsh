#version 330

// Runs twice: half of the samples each time, and the second one smooths the dots of the first

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler; // with how blurred each pixel is in alpha

in  vec2 texCoord;
out vec4 fragColor;

const float RADIUS = 13.5;
const mat2  GOLDEN_ANGLE = mat2(-0.7373688, 0.6754903, -0.6754903, -0.7373688);

void main() {
    vec4 center = texture(DiffuseSampler, texCoord);
#ifdef LAST
    fragColor = vec4(0.0);
#else
    fragColor = center;
#endif
    if (center.a < 0.002) return;

    vec2 size  = center.a * RADIUS * blurIntensity / vec2(viewWidth, viewHeight);
    vec2 turn  = vec2(1.0, 0.0);
    vec4 sum   = vec4(center.rgb, 1.0) * 0.5;
    int  count = samples / 2;
    for (int i = 0; i < count; i++) {
        float area   = (float(i) + 0.5) / float(count); // the square of the distance
        vec4  tap    = texture(DiffuseSampler, texCoord + turn * sqrt(area) * size);
        float weight = exp(-area * 2.0) * min(tap.a * 8.0, 1.0);
        sum += vec4(tap.rgb, 1.0) * weight;
        turn = GOLDEN_ANGLE * turn;
    }
    fragColor = vec4(mix(center.rgb, sum.rgb / sum.a, center.a), center.a);
#ifdef LAST
    fragColor.a = 1.0;
#endif
}
