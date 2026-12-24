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

float withLight(float scene, vec2 uv) {
    if (lightStrength <= 0.0 && emissionMode <= 0) return scene; // in daylight there are none
    return scene + LIGHT_BOOST * texture(LightsSampler, uv).r;
}

void main() {
    vec4 center = texture(DiffuseSampler, texCoord);
    fragColor = center;
    if (center.a < 0.002) return;

    float largest = RADIUS * blurIntensity * (viewHeight / 1080.0);
    float radius  = center.a * largest;
    vec4  sum     = vec4(center.rgb, 1.0) * withLight(sceneWeight(0.0), texCoord);
    vec2  from    = vec2(1.0, 0.0);
    for (int side = 0; side < 6; side++) {
        vec2 to = nextCorner(from);
        for (int ring = 1; ring <= samples; ring++) {
            float fromCenter = float(ring) / float(samples);
            float dist       = fromCenter * radius;
            float scene      = sceneWeight(fromCenter);
            for (int i = 0; i < ring; i++) {
                vec2  uv  = texCoord + outline(from, to, float(i) / float(ring), bokehShape == 1)
                        * dist / vec2(viewWidth, viewHeight);
                vec4  tap = texture(DiffuseSampler, uv);
                // Something less blurred does not reach this pixel, and something sharp never does
                float reach = tap.a < 0.002 ? 0.0 : clamp(tap.a * largest - dist + 1.0, 0.0, 1.0);
                if (reach > 0.0) sum += vec4(tap.rgb, 1.0) * reach * withLight(scene, uv);
            }
        }
        from = to;
    }
    fragColor.rgb = sum.rgb / sum.a;
}
