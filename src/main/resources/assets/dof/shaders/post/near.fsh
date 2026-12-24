#version 330

// What is closer than the focus, a quarter of the size of the screen, and what is BEHIND it, to put it
// under the soft edges. FRONT and BEHIND ask for each texture and say which one it is.
// BOKEH: shaped like the lens, with LIGHTS if they are known

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:ring.glsl>

uniform sampler2D NearSampler; // from prefilter.fsh: the colors, and how near in alpha
#ifdef LIGHTS
uniform sampler2D LightsSampler;
#endif

in  vec2 texCoord;
#ifdef FRONT
layout(location = FRONT) out vec4 nearColor; // multiplied by its alpha
#endif
#ifdef BEHIND
layout(location = BEHIND) out vec4 behind;
#endif

const float RADIUS      = 21.0;
const float LIGHT_BOOST = 16.0; // same as bokeh.fsh, only for the color
const float LIGHT_COVER = 0.4;  // a light covers little more than the rest, or its edge would turn hard

// How much of what is at one point gets to another, so many rings away
float arriving(float near, float away, float rings) {
#ifdef BOKEH // the same over all the shape
    float reach = near * rings, whole = floor(reach);
    return clamp(reach - away + 1.0, 0.0, 1.0)
            / (1.0 + 3.0 * whole * (whole + 1.0) + 6.0 * (whole + 1.0) * (reach - whole));
#else // less towards the edge
    float reach = near * rings + 1.0, whole = floor(reach);
    return clamp(1.0 - away / reach, 0.0, 1.0)
            / (1.0 + whole * (whole + 1.0) * (3.0 - (2.0 * whole + 1.0) / reach));
#endif
}

vec4  sum = vec4(0.0), back = vec4(0.0);
float cover = 0.0;

void addPoint(vec2 uv, float ring, float rings, float share) {
    vec4  tap      = textureLod(NearSampler, uv, 0.0);
    float presence = nearPresence(tap.a);
    float weight   = arriving(tap.a, ring, rings) * presence;
    float light    = 0.0;
#ifdef LIGHTS
    light = textureLod(LightsSampler, uv, 0.0).r;
#endif
    cover += weight * (1.0 + LIGHT_COVER * light);
    sum   += vec4(tap.rgb, 1.0) * weight * (1.0 + LIGHT_BOOST * light);
    back  += vec4(tap.rgb, 1.0) * (1.0 - presence) * share;
}

void main() {
#ifndef FRONT // it only shows under something near
    behind = vec4(0.0);
    if (texture(NearSampler, texCoord).a == 0.0) return;
#endif
#ifdef BOKEH
    bool  hexagon = bokehShape == 1;
    float radius  = RADIUS * (viewHeight / 1080.0);
#else
    bool  hexagon = false;
    float radius  = RADIUS;
#endif
    radius *= nearBlur * blurIntensity;
    float rings = radius > 15.0 ? 3.0 : 2.0; // it is small: more of them only show at the highest intensities
    vec2  size  = radius / vec2(viewWidth, viewHeight);
    addPoint(texCoord, 0.0, rings, 1.0);
    for (float ring = 1.0; ring <= rings; ring++) {
        for (float i = 0.0; i < ring; i++) {
            vec2 offset = outline(i / ring, hexagon) * ring / rings;
            for (int turn = 0; turn < 3; turn++) {
                addPoint(texCoord + offset * size, ring, rings, 1.0 / ring);
                addPoint(texCoord - offset * size, ring, rings, 1.0 / ring);
                offset = turned(offset);
            }
        }
    }
#ifdef FRONT
    nearColor = sum.a > 0.0 ? vec4(sum.rgb / sum.a, 1.0) * min(cover * 1.1, 1.0) : vec4(0.0);
#endif
#ifdef BEHIND
    behind = back.a > 0.0 ? vec4(back.rgb / back.a, 1.0) : vec4(0.0);
#endif
}
