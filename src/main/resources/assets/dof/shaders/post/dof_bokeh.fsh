#version 330

// Real bokeh in two passes:
//   0: gathers the scene over a disc or a hexagon, giving more weight to lights
//   1: fills the gaps left between the samples of the first pass
// Between the passes, alpha carries how blurred each pixel is.

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;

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
    int   bokehSamples;
    float blurIntensity;
    float nearBlur;
    int   bokehShape;
    float lightStrength; // 1 in the dark, 0 in daylight
};

in  vec2 texCoord;
out vec4 fragColor;

const float GOLDEN_ANGLE = 2.39996323;
const float PI           = 3.14159265;

const float MAX_RADIUS   = 42.0; // pixels on a 1080p screen, at full blur
const float LIGHT_BOOST  = 16.0; // extra weight of a light over a normal pixel
const int   FILL_SAMPLES = 16;

float linearDepth(float rawDepth) {
    if (rawDepth <= 0.0001) return 500.0;
    return (nearPlane * farPlane) / (farPlane - rawDepth * (farPlane - nearPlane));
}

// Same focus rules as dof_gaussian
float blurAt(float rawDepth) {
    float dist = linearDepth(rawDepth);
    float diff = dist - hitDistance;

    float mask = clamp(diff / 2.0, 0.0, 1.0);
    if (nearBlur > 0.5) mask = max(mask, clamp(-diff / 2.0, 0.0, 1.0));

    float cinematic = cinematicBlur * smoothstep(3.0, 6.5, dist - cinematicRefDist);
    return max(mask * blurAmount, cinematic);
}

float radiusOf(float blur) {
    return blur * MAX_RADIUS * blurIntensity * (viewHeight / 1080.0);
}

// How much a pixel looks like a light. The screen has no real light values, so
// strong colors (fire, lava, lanterns) count fully and plain white only a little.
float lightness(vec3 color, float rawDepth) {
    if (rawDepth >= 1.0) return 0.0; // sky
    float high       = max(color.r, max(color.g, color.b));
    float low        = min(color.r, min(color.g, color.b));
    float saturation = (high - low) / max(high, 0.001);
    float colored = smoothstep(0.75, 0.95, high) * smoothstep(0.25, 0.60, saturation);
    float white   = smoothstep(0.95, 1.00, low) * 0.3;
    return max(colored, white);
}

// Distance from the center to the edge of the shape, for a shape of radius 1
float shapeEdge(float angle) {
    if (bokehShape == 0) return 1.0;
    return cos(PI / 6.0) / cos(mod(angle, PI / 3.0) - PI / 6.0);
}

vec4 gather(vec4 center, float blur) {
    vec2  texelSize = 1.0 / vec2(viewWidth, viewHeight);
    float radius    = radiusOf(blur);
    vec3  color     = center.rgb;
    float total     = 1.0;

    for (int i = 0; i < bokehSamples; i++) {
        float angle  = float(i) * GOLDEN_ANGLE;
        float dist   = sqrt((float(i) + 0.5) / float(bokehSamples)) * radius;
        vec2  offset = vec2(cos(angle), sin(angle)) * dist * shapeEdge(angle);
        vec2  uv     = texCoord + offset * texelSize;

        float depth = texture(MainDepthSampler, uv).r;
        // Only what is blurred enough to reach this pixel: the focused subject leaves no halo
        float reach = clamp(radiusOf(blurAt(depth)) - dist + 1.0, 0.0, 1.0);
        if (reach <= 0.0) continue;

        vec3  tap    = texture(DiffuseSampler, uv).rgb;
        float weight = reach * (1.0 + LIGHT_BOOST * lightStrength * lightness(tap, depth));
        color += tap * weight;
        total += weight;
    }

    // Below a pixel or so of radius the blur fades into the sharp image
    return vec4(mix(center.rgb, color / total, clamp(radius / 1.5, 0.0, 1.0)), blur);
}

vec3 fill(vec4 center) {
    vec2  texelSize = 1.0 / vec2(viewWidth, viewHeight);
    float radius    = radiusOf(center.a);
    float ring      = 0.6 * radius * sqrt(PI / float(bokehSamples));
    if (ring < 0.5) return center.rgb;

    vec3  color = center.rgb;
    float total = 1.0;
    for (int i = 0; i < FILL_SAMPLES; i++) {
        float angle  = float(i) * GOLDEN_ANGLE;
        float dist   = sqrt((float(i) + 0.5) / float(FILL_SAMPLES)) * ring;
        vec4  tap    = texture(DiffuseSampler, texCoord + vec2(cos(angle), sin(angle)) * dist * texelSize);
        float weight = clamp(radiusOf(tap.a) - dist, 0.0, 1.0);
        color += tap.rgb * weight;
        total += weight;
    }
    return color / total;
}

void main() {
    vec4 center = texture(DiffuseSampler, texCoord);

    if (passIndex == 1) {
        fragColor = vec4(center.a < 0.002 ? center.rgb : fill(center), 1.0);
        return;
    }

    float blur = blurAt(texture(MainDepthSampler, texCoord).r);
    fragColor = blur < 0.002 ? vec4(center.rgb, 0.0) : gather(center, blur);
}
