#version 330

// Fills the gaps between the points of bokeh.fsh

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:ring.glsl>

uniform sampler2D DiffuseSampler; // with how blurred each pixel is in alpha

in  vec2 texCoord;
out vec4 fragColor;

const float RADIUS = 21.0; // same as bokeh.fsh

float largest;

vec4 pointAt(vec2 offset, float dist) {
    vec4 tap = textureLod(DiffuseSampler, texCoord + offset / vec2(viewWidth, viewHeight), 0.0);
    return vec4(tap.rgb, 1.0) * clamp(tap.a * largest - dist, 0.0, 1.0);
}

void main() {
    vec4 center = textureLod(DiffuseSampler, texCoord, 0.0);
    fragColor = vec4(0.0);
    if (center.a < 0.002) return;

    largest = RADIUS * blurIntensity * (viewHeight / 1080.0);
    float radius = 0.6 * center.a * largest / float(ringsFor(strongestBlur() * largest));
    vec4  sum    = vec4(center.rgb, 1.0);
    for (int i = 0; i < 3; i++) { // one halfway and two at the edge
        vec2  offset = (i == 0 ? vec2(0.5, 0.0) : outline(float(i - 1) * 0.5, bokehShape == 1)) * radius;
        float dist   = length(offset);
        for (int turn = 0; turn < 3; turn++) {
            sum += pointAt(offset, dist) + pointAt(-offset, dist);
            offset = turned(offset);
        }
    }
    fragColor = vec4(sum.rgb / sum.a, 1.0);
}
