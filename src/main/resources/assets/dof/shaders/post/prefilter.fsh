#version 330
#extension GL_ARB_texture_gather : enable

// Half the size of the screen, and the only pass that reads all of it: what is behind the focus and
// what is in front go to their own textures, so neither stains the other when they get blurred.
// FAR, LIGHTS and NEAR ask for each texture and say which one it is

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;

in  vec2 texCoord;

#ifdef FAR
layout(location = FAR) out vec4 farColor;
#endif
#ifdef LIGHTS
uniform sampler2D EmissionSampler;
uniform sampler2D TerrainEmissionSampler;
layout(location = LIGHTS) out vec4 lights;
#endif
#ifdef NEAR
layout(location = NEAR) out vec4 nearColor;
#endif

float highest(vec3 color) {
    return max(color.r, max(color.g, color.b));
}

#ifdef LIGHTS
float lightOf(vec3 color, float rawDepth, float emission) {
    float high = highest(color);
    if (emissionMode > 0) return emission * smoothstep(0.2, 0.6, high);
    if (rawDepth == skyDepth) return 0.0;
    float low        = min(color.r, min(color.g, color.b));
    float saturation = (high - low) / max(high, 0.001);
    float colored = smoothstep(0.75, 0.95, high) * smoothstep(0.25, 0.60, saturation);
    float white   = smoothstep(0.95, 1.00, low) * 0.3;
    return max(colored, white) * lightStrength;
}
#endif

// The four pixels of the screen one by one, in the order of textureGather: no loops and no writing to
// a vector by index, because Intel's OpenGL driver loses those values without any error
void main() {
    vec2 size = vec2(viewWidth, viewHeight);
    vec2 uvA = texCoord + vec2(-0.5,  0.5) / size, uvB = texCoord + vec2( 0.5,  0.5) / size;
    vec2 uvC = texCoord + vec2( 0.5, -0.5) / size, uvD = texCoord + vec2(-0.5, -0.5) / size;
    vec3 a = texture(DiffuseSampler, uvA).rgb, b = texture(DiffuseSampler, uvB).rgb;
    vec3 c = texture(DiffuseSampler, uvC).rgb, d = texture(DiffuseSampler, uvD).rgb;
    vec3 color = (a + b + c + d) * 0.25;
#ifdef GL_ARB_texture_gather // the four in one read
    vec4 depth = textureGather(MainDepthSampler, texCoord);
#else
    vec4 depth = vec4(texture(MainDepthSampler, uvA).r, texture(MainDepthSampler, uvB).r,
                      texture(MainDepthSampler, uvC).r, texture(MainDepthSampler, uvD).r);
#endif

    // With nothing there both layers keep the color, or black would leak into their edges
#ifdef FAR
    vec4  blurs    = vec4(blurAt(depth.x), blurAt(depth.y), blurAt(depth.z), blurAt(depth.w));
    vec4  far      = clamp(blurs / max(strongestBlur(), 0.0001) * 4.0, 0.0, 1.0);
    vec3  farSum   = a * far.x + b * far.y + c * far.z + d * far.w;
    float farTotal = dot(far, vec4(1.0));
#ifdef BLUR_IN_ALPHA
    farColor = farTotal > 0.0 ? vec4(farSum / farTotal, dot(blurs, far) / farTotal) : vec4(color, 0.0);
#else
    farColor = vec4(farSum, farTotal) * 0.25; // multiplied by how much of it is behind
#endif
#endif
#ifdef LIGHTS
    float emission = 0.0;
    if (emissionMode > 0) emission = highest(texture(EmissionSampler, texCoord).rgb);
    if (emissionMode == 2) emission = max(emission, highest(texture(TerrainEmissionSampler, texCoord).rgb));
    emission = smoothstep(0.05, 0.5, emission);
    lights = vec4((lightOf(a, depth.x, emission) + lightOf(b, depth.y, emission)
            + lightOf(c, depth.z, emission) + lightOf(d, depth.w, emission)) * 0.25);
#endif
#ifdef NEAR
    vec4  near      = vec4(nearAt(depth.x), nearAt(depth.y), nearAt(depth.z), nearAt(depth.w));
    vec3  nearSum   = a * near.x + b * near.y + c * near.z + d * near.w;
    float nearTotal = dot(near, vec4(1.0));
    nearColor = nearTotal > 0.0
            ? vec4(nearSum / nearTotal, max(max(near.x, near.y), max(near.z, near.w)))
            : vec4(color, 0.0);
#endif
}
