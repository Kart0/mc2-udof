#version 330

// Real bokeh in three passes:
//   0: finds the lights; alpha carries how much of a light each pixel is
//   1: gathers the scene over a disc or a hexagon, giving more weight to the
//      lights; alpha carries how blurred each pixel is
//   2: fills the gaps left between the samples of the previous pass

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;
uniform sampler2D EmissionSampler;
uniform sampler2D TerrainEmissionSampler;

layout(std140) uniform DofParamsUniforms {
    float viewWidth;
    float viewHeight;
    float hitDistance;
    float blurAmount;
    float cinematicBlur;
    float cinematicRefDist;
    int   passIndex;
    float nearPlane;
    float farPlane;
    int   bokehRings;
    float blurIntensity;
    float nearBlur;
    float nearSharp;
    int   bokehShape;
    float lightStrength; // 1 in the dark, 0 in daylight
    int   emissionMode;  // 0 find lights by brightness, 1 use Emission, 2 and TerrainEmission
};

in  vec2 texCoord;
out vec4 fragColor;

const float PI = 3.14159265;

const float MAX_RADIUS   = 21.0; // pixels on a 1080p screen, at full blur
const float LIGHT_BOOST  = 16.0; // extra weight of a light over a normal pixel
const int   FILL_RINGS   = 2;
const float HEXAGON_SCALE = 1.1; // same area as the circle

float linearDepth(float rawDepth) {
    if (rawDepth <= 0.0001) return 500.0;
    return (nearPlane * farPlane) / (farPlane - rawDepth * (farPlane - nearPlane));
}

// Same focus rules as dof_gaussian
float blurAt(float rawDepth) {
    float dist = linearDepth(rawDepth);
    float diff = dist - hitDistance;

    float mask = smoothstep(2.0, 5.0, diff);

    float cinematic = cinematicBlur * smoothstep(6.0, 9.5, dist - cinematicRefDist);
    float near = (1.0 - smoothstep(nearSharp * 0.4, nearSharp, dist)) * nearBlur;
    // The focus and the cinematic background take turns: one fades out while the other comes in
    return min(mask * blurAmount + cinematic + near, 1.0);
}

float radiusOf(float blur) {
    return blur * MAX_RADIUS * blurIntensity * (viewHeight / 1080.0);
}

float highest(vec3 color) {
    return max(color.r, max(color.g, color.b));
}

// The real lights, as drawn by Vanilla Atmosphere
float emittedLight(vec3 color) {
    float emission = highest(texture(EmissionSampler, texCoord).rgb);
    if (emissionMode == 2) {
        emission = max(emission, highest(texture(TerrainEmissionSampler, texCoord).rgb));
    }
    // The terrain comes at half size: the dark pixels around a light are left out
    return smoothstep(0.05, 0.5, emission) * smoothstep(0.2, 0.6, highest(color));
}

// How much a pixel looks like a light. The screen has no real light values, so
// strong colors (fire, lava, lanterns) count fully and plain white only a little.
float guessedLight(vec3 color, float rawDepth) {
    if (rawDepth >= 1.0) return 0.0; // sky
    float high       = highest(color);
    float low        = min(color.r, min(color.g, color.b));
    float saturation = (high - low) / max(high, 0.001);
    float colored = smoothstep(0.75, 0.95, high) * smoothstep(0.25, 0.60, saturation);
    float white   = smoothstep(0.95, 1.00, low) * 0.3;
    return max(colored, white) * lightStrength;
}

// Samples go in rings that follow the outline of the shape, 6 more in each ring,
// so they are evenly spread and the last ring draws a clean edge. A ring has six
// sides: they are straight in the hexagon and bent into arcs in the circle.
vec2 corner(int side) {
    float angle = float(side) * PI / 3.0;
    return vec2(cos(angle), sin(angle));
}

// A point of the outline, for a shape of radius 1
vec2 outline(vec2 from, vec2 to, float along) {
    vec2 point = mix(from, to, along);
    return bokehShape == 0 ? normalize(point) : point * HEXAGON_SCALE;
}

vec4 gather(vec4 center, float blur) {
    vec2  texelSize = 1.0 / vec2(viewWidth, viewHeight);
    float radius    = radiusOf(blur);
    float weight    = 1.0 + LIGHT_BOOST * center.a;
    vec3  color     = center.rgb * weight;
    float total     = weight;

    for (int side = 0; side < 6; side++) {
        vec2 from = corner(side);
        vec2 to   = corner(side + 1);
        for (int ring = 1; ring <= bokehRings; ring++)
        for (int i = 0; i < ring; i++) {
            float dist  = radius * float(ring) / float(bokehRings);
            vec2  uv    = texCoord + outline(from, to, float(i) / float(ring)) * dist * texelSize;
            float depth = texture(MainDepthSampler, uv).r;
            // Only what is blurred enough to reach this pixel: the focused subject leaves no halo
            float reach = clamp(radiusOf(blurAt(depth)) - dist + 1.0, 0.0, 1.0);
            if (reach <= 0.0) continue;

            vec4 tap = texture(DiffuseSampler, uv);
            weight = reach * (1.0 + LIGHT_BOOST * tap.a);
            color += tap.rgb * weight;
            total += weight;
        }
    }

    // Below a pixel or so of radius the blur fades into the sharp image
    return vec4(mix(center.rgb, color / total, clamp(radius / 1.5, 0.0, 1.0)), blur);
}

vec3 fill(vec4 center) {
    vec2  texelSize = 1.0 / vec2(viewWidth, viewHeight);
    // A small copy of the shape, as wide as the gap between two samples
    float radius    = 0.6 * radiusOf(center.a) / float(bokehRings);
    if (radius < 0.5) return center.rgb;

    vec3  color = center.rgb;
    float total = 1.0;
    for (int side = 0; side < 6; side++) {
        vec2 from = corner(side);
        vec2 to   = corner(side + 1);
        for (int ring = 1; ring <= FILL_RINGS; ring++)
        for (int i = 0; i < ring; i++) {
            float dist   = radius * float(ring) / float(FILL_RINGS);
            vec2  uv     = texCoord + outline(from, to, float(i) / float(ring)) * dist * texelSize;
            vec4  tap    = texture(DiffuseSampler, uv);
            float weight = clamp(radiusOf(tap.a) - dist, 0.0, 1.0);
            color += tap.rgb * weight;
            total += weight;
        }
    }
    return color / total;
}

void main() {
    vec4 center = texture(DiffuseSampler, texCoord);

    if (passIndex == 0) {
        float light = emissionMode > 0
                ? emittedLight(center.rgb)
                : guessedLight(center.rgb, texture(MainDepthSampler, texCoord).r);
        fragColor = vec4(center.rgb, light);
        return;
    }

    if (passIndex == 2) {
        fragColor = vec4(center.a < 0.002 ? center.rgb : fill(center), 1.0);
        return;
    }

    float blur = blurAt(texture(MainDepthSampler, texCoord).r);
    fragColor = blur < 0.002 ? vec4(center.rgb, 0.0) : gather(center, blur);
}
