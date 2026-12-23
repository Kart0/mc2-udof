#version 330

// Near blur, step 2, for the Gaussian and the Dual Kawase: spreads what is near over
// what is behind it, softly. Alpha is how much it covers.

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:dof_shape.glsl>

uniform sampler2D DiffuseSampler;

in  vec2 texCoord;
out vec4 fragColor;

const int   RINGS  = 4;
const float RADIUS = 21.0; // as wide as the two passes of dof_gaussian

// Weight that a sample of a given reach adds up to over all the rings
float totalWeight(float reach) {
    float m = floor(reach);
    return 1.0 + 3.0 * m * (m + 1.0) - m * (m + 1.0) * (2.0 * m + 1.0) / reach;
}

void main() {
    fragColor = vec4(0.0);
    if (nearBlur < 0.002) return;

    vec2  scale = nearBlur * RADIUS * blurIntensity / vec2(viewWidth, viewHeight);
    vec4  sum   = vec4(0.0);
    for (int side = 0; side < 6; side++) {
        vec2 from = corner(side);
        vec2 to   = corner(side + 1);
        for (int ring = 0; ring <= RINGS; ring++)
        for (int i = 0; i < max(ring, 1); i++) {
            if (ring == 0 && side > 0) continue;
            vec2  offset = ring == 0 ? vec2(0.0) : outline(from, to, float(i) / float(ring), false);
            vec4  tap    = texture(DiffuseSampler, texCoord + offset * scale * float(ring) / float(RINGS));
            float reach  = tap.a * float(RINGS) + 1.0;
            float weight = clamp(1.0 - float(ring) / reach, 0.0, 1.0) / totalWeight(reach)
                    * nearPresence(tap.a);
            sum += vec4(tap.rgb, 1.0) * weight;
        }
    }
    // At the edge of the object half the samples cover, so it fades to both sides of it.
    // The small extra keeps the inside solid where the blur changes with the distance.
    if (sum.a > 0.0) fragColor = vec4(sum.rgb / sum.a, min(sum.a * 1.1, 1.0));
}
