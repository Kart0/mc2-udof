#version 330

// Near blur, step 2, for the Bokeh: spreads what is near over what is behind it
// with the shape of the lens. Alpha is how much it covers.

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:dof_shape.glsl>

uniform sampler2D DiffuseSampler;
uniform sampler2D LightsSampler; // the first pass of dof_bokeh: lights in alpha

in  vec2 texCoord;
out vec4 fragColor;

const float RADIUS      = 21.0; // same as dof_bokeh
const float LIGHT_BOOST = 16.0; // same as dof_bokeh, only for the color
const float LIGHT_COVER = 0.4;  // a light covers little more than the rest, or its edge would turn hard

// Weight that a sample of a given reach adds up to over all the rings
float totalWeight(float reach) {
    float m = floor(reach);
    return 1.0 + 3.0 * m * (m + 1.0) + 6.0 * (m + 1.0) * (reach - m);
}

void main() {
    fragColor = vec4(0.0);
    if (nearBlur < 0.002) return;

    int   rings = samples;
    vec2  scale = nearBlur * RADIUS * blurIntensity * (viewHeight / 1080.0) / vec2(viewWidth, viewHeight);
    vec4  sum   = vec4(0.0);
    float cover = 0.0;
    for (int side = 0; side < 6; side++) {
        vec2 from = corner(side);
        vec2 to   = corner(side + 1);
        for (int ring = 0; ring <= rings; ring++)
        for (int i = 0; i < max(ring, 1); i++) {
            if (ring == 0 && side > 0) continue;
            vec2  offset = ring == 0 ? vec2(0.0) : outline(from, to, float(i) / float(ring), bokehShape == 1);
            vec2  uv     = texCoord + offset * scale * float(ring) / float(rings);
            vec4  tap    = texture(DiffuseSampler, uv);
            float reach  = tap.a * float(rings);
            float weight = clamp(reach - float(ring) + 1.0, 0.0, 1.0) / totalWeight(reach)
                    * nearPresence(tap.a);
            if (weight <= 0.0) continue;
            float light  = emissionMode < 0 ? 0.0 : texture(LightsSampler, uv).a; // none for the hand
            cover  += weight * (1.0 + LIGHT_COVER * light);
            weight *= 1.0 + LIGHT_BOOST * light;
            sum += vec4(tap.rgb, 1.0) * weight;
        }
    }
    // At the edge of the object half the samples cover, so it fades to both sides of it.
    // The small extra keeps the inside solid where the blur changes with the distance.
    if (sum.a > 0.0) fragColor = vec4(sum.rgb / sum.a, min(cover * 1.1, 1.0));
}
