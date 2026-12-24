#version 330

// What is closer than the focus, a quarter of the size of the screen. In the same trip it finds what
// is behind, to put it under the soft edges. BOKEH: shaped like the lens, with LIGHTS if they are known

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:ring.glsl>

uniform sampler2D NearSampler; // from prefilter.fsh: the colors, and how near in alpha
#ifdef LIGHTS
uniform sampler2D LightsSampler;
#endif

in  vec2 texCoord;
layout(location = 0) out vec4 nearColor; // multiplied by its alpha
layout(location = 1) out vec4 behind;

const int   RINGS       = 3;
const float RADIUS      = 21.0;
const float LIGHT_BOOST = 16.0; // same as bokeh.fsh, only for the color
const float LIGHT_COVER = 0.4;  // a light covers little more than the rest, or its edge would turn hard

// How much of what is at one point gets to another, so many rings away
float arriving(float near, float away) {
#ifdef BOKEH // the same over all the shape
    float reach = near * float(RINGS), whole = floor(reach);
    return clamp(reach - away + 1.0, 0.0, 1.0)
            / (1.0 + 3.0 * whole * (whole + 1.0) + 6.0 * (whole + 1.0) * (reach - whole));
#else // less towards the edge
    float reach = near * float(RINGS) + 1.0, whole = floor(reach);
    return clamp(1.0 - away / reach, 0.0, 1.0)
            / (1.0 + whole * (whole + 1.0) * (3.0 - (2.0 * whole + 1.0) / reach));
#endif
}

void main() {
#ifdef BOKEH
    bool  hexagon = bokehShape == 1;
    float radius  = RADIUS * (viewHeight / 1080.0);
#else
    bool  hexagon = false;
    float radius  = RADIUS;
#endif
    vec2  size  = nearBlur * radius * blurIntensity / vec2(viewWidth, viewHeight);
    vec4  sum   = vec4(0.0), back = vec4(0.0);
    float cover = 0.0;
    vec2  from  = vec2(1.0, 0.0);
    for (int side = 0; side < 6; side++) {
        vec2 to = nextCorner(from);
        for (int ring = side == 0 ? 0 : 1; ring <= RINGS; ring++) { // the center only once
            int points = max(ring, 1);
            for (int i = 0; i < points; i++) {
                vec2  uv  = texCoord + outline(from, to, float(i) / float(points), hexagon)
                        * size * float(ring) / float(RINGS);
                vec4  tap = texture(NearSampler, uv);
                float presence = nearPresence(tap.a);
                float weight   = arriving(tap.a, float(ring)) * presence;
                float light    = 0.0;
#ifdef LIGHTS
                light = texture(LightsSampler, uv).r;
#endif
                cover += weight * (1.0 + LIGHT_COVER * light);
                sum   += vec4(tap.rgb, 1.0) * weight * (1.0 + LIGHT_BOOST * light);
                back  += vec4(tap.rgb, 1.0) * (1.0 - presence) / float(points);
            }
        }
        from = to;
    }
    nearColor = sum.a  > 0.0 ? vec4(sum.rgb / sum.a, 1.0) * min(cover * 1.1, 1.0) : vec4(0.0);
    behind    = back.a > 0.0 ? vec4(back.rgb / back.a, 1.0) : vec4(0.0);
}
