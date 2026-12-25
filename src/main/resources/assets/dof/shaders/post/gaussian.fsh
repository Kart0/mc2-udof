#version 330

// Runs twice: half of the samples each time, and the second one smooths the dots of the first.
// They come in crosses of four, so only one of each four has to be worked out

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler; // with how blurred each pixel is in alpha

in  vec2 texCoord;
out vec4 fragColor;

const float RADIUS = 13.5;
const mat2  GOLDEN_ANGLE = mat2(-0.7373688, 0.6754903, -0.6754903, -0.7373688);

vec4 pointAt(vec2 offset) {
    vec4 tap = textureLod(DiffuseSampler, texCoord + offset, 0.0);
    return vec4(tap.rgb, 1.0) * min(tap.a * 8.0, 1.0);
}

void main() {
    vec4 center = textureLod(DiffuseSampler, texCoord, 0.0);
#ifdef LAST // between the crosses of the first
    fragColor  = vec4(0.0);
    vec2  turn = vec2(0.9238795, 0.3826834);
    float middle = 0.75;
#else
    fragColor  = center;
    vec2  turn = vec2(1.0, 0.0);
    float middle = 0.25;
#endif
    if (center.a < 0.002) return;

    vec2 size  = center.a * RADIUS * blurIntensity / vec2(viewWidth, viewHeight);
    vec4 sum   = vec4(center.rgb, 1.0) * 0.5;
    int  count = samples / 8;
    for (int i = 0; i < count; i++) {
        float area = (float(i) + middle) / float(count); // the square of the distance
        vec2  p    = turn * sqrt(area);
        vec2  q    = vec2(-p.y, p.x) * size;
        p *= size;
        sum += (pointAt(p) + pointAt(-p) + pointAt(q) + pointAt(-q)) * exp(-area * 2.0);
        turn = GOLDEN_ANGLE * turn;
    }
    // From half strength on nothing sharp is left: mixing in more of it looked weaker than Dual Kawase
    fragColor = vec4(mix(center.rgb, sum.rgb / sum.a, min(center.a * 2.0, 1.0)), center.a);
#ifdef LAST
    fragColor.a = 1.0;
#endif
}
