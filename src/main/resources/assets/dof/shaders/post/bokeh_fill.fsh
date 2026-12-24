#version 330

// Fills the gaps between the points of bokeh.fsh

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:ring.glsl>

uniform sampler2D DiffuseSampler; // with how blurred each pixel is in alpha

in  vec2 texCoord;
out vec4 fragColor;

const float RADIUS = 21.0; // same as bokeh.fsh

void main() {
    vec4 center = texture(DiffuseSampler, texCoord);
    fragColor = vec4(0.0);
    if (center.a < 0.002) return;

    float largest = RADIUS * blurIntensity * (viewHeight / 1080.0);
    float radius  = 0.6 * center.a * largest / float(samples);
    vec4  sum     = vec4(center.rgb, 1.0);
    vec2  from    = vec2(1.0, 0.0);
    for (int side = 0; side < 6; side++) {
        vec2 to = nextCorner(from);
        for (int i = 0; i < 3; i++) { // one halfway and two at the edge
            vec2 offset = i == 0 ? from * 0.5 : outline(from, to, float(i - 1) * 0.5, bokehShape == 1);
            vec4 tap    = texture(DiffuseSampler, texCoord + offset * radius / vec2(viewWidth, viewHeight));
            sum += vec4(tap.rgb, 1.0) * clamp(tap.a * largest - length(offset) * radius, 0.0, 1.0);
        }
        from = to;
    }
    fragColor = vec4(sum.rgb / sum.a, 1.0);
}
