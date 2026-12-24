#version 330

// Each light becomes the shape of the lens: rings of points around every pixel

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:ring.glsl>

uniform sampler2D DiffuseSampler; // with how blurred each pixel is in alpha
uniform sampler2D LightsSampler;

in  vec2 texCoord;
out vec4 fragColor;

const float RADIUS        = 21.0; // pixels on a 1080p screen, at full blur
const float LIGHT_BOOST   = 16.0; // extra weight of a light over a normal pixel
const float SCENE_FALLOFF = 3.5;  // the scene fades towards the edge of the shape: as blurred as Gaussian

float sceneWeight(float fromCenter) {
    return exp(-SCENE_FALLOFF * fromCenter * fromCenter) * SCENE_FALLOFF / (1.0 - exp(-SCENE_FALLOFF));
}

float lights, largest;

vec4 pointAt(vec2 offset, float dist, float scene) {
    vec2  uv  = texCoord + offset / vec2(viewWidth, viewHeight);
    vec4  tap = textureLod(DiffuseSampler, uv, 0.0);
    // Something less blurred does not reach this pixel, and something sharp never does
    float reach = tap.a < 0.002 ? 0.0 : clamp(tap.a * largest - dist + 1.0, 0.0, 1.0);
    if (lights > 0.0) scene += lights * textureLod(LightsSampler, uv, 0.0).r;
    return vec4(tap.rgb, 1.0) * reach * scene;
}

void main() {
    vec4 center = textureLod(DiffuseSampler, texCoord, 0.0);
    fragColor = center;
    if (center.a < 0.002) return;

    lights  = lightStrength > 0.0 || emissionMode > 0 ? LIGHT_BOOST : 0.0; // in daylight there are none
    largest = RADIUS * blurIntensity * (viewHeight / 1080.0);
    float radius = center.a * largest;
    int   rings  = ringsFor(strongestBlur() * largest);
    vec4  sum    = vec4(center.rgb, 1.0) * (sceneWeight(0.0) + lights * textureLod(LightsSampler, texCoord, 0.0).r);
    for (int ring = 1; ring <= rings; ring++) {
        float fromCenter = float(ring) / float(rings);
        float dist       = fromCenter * radius;
        float scene      = sceneWeight(fromCenter);
        for (int i = 0; i < ring; i++) {
            vec2 offset = outline(float(i) / float(ring), bokehShape == 1) * dist;
            for (int turn = 0; turn < 3; turn++) {
                sum += pointAt(offset, dist, scene) + pointAt(-offset, dist, scene);
                offset = turned(offset);
            }
        }
    }
    fragColor.rgb = sum.rgb / sum.a;
}
