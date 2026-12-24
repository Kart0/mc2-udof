#version 330
#extension GL_ARB_texture_gather : enable

// Half the size of the screen, and the only pass that reads all of it: what is behind the focus and
// what is in front go to their own textures, so neither stains the other when they get blurred.
// FAR, LIGHTS and NEAR ask for each texture; NEAR says which one it is

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;

in  vec2 texCoord;

#ifdef FAR
layout(location = 0) out vec4 farColor;
#endif
#ifdef LIGHTS
uniform sampler2D EmissionSampler;
uniform sampler2D TerrainEmissionSampler;
layout(location = 1) out vec4 lights;
#endif
#ifdef NEAR
layout(location = NEAR) out vec4 nearColor;
#endif

// The four pixels of the screen, in the order of textureGather
const vec2 PIXELS[4] = vec2[](vec2(-0.5, 0.5), vec2(0.5, 0.5), vec2(0.5, -0.5), vec2(-0.5, -0.5));

float highest(vec3 color) {
    return max(color.r, max(color.g, color.b));
}

#ifdef LIGHTS
float lightOf(vec3 color, float rawDepth) {
    float high = highest(color);
    if (emissionMode > 0) {
        float emission = highest(texture(EmissionSampler, texCoord).rgb);
        if (emissionMode == 2) emission = max(emission, highest(texture(TerrainEmissionSampler, texCoord).rgb));
        return smoothstep(0.05, 0.5, emission) * smoothstep(0.2, 0.6, high);
    }
    if (rawDepth == skyDepth) return 0.0;
    float low        = min(color.r, min(color.g, color.b));
    float saturation = (high - low) / max(high, 0.001);
    float colored = smoothstep(0.75, 0.95, high) * smoothstep(0.25, 0.60, saturation);
    float white   = smoothstep(0.95, 1.00, low) * 0.3;
    return max(colored, white) * lightStrength;
}
#endif

void main() {
    vec4  depth = textureGather(MainDepthSampler, texCoord);
    vec4  blurs = vec4(0.0), far = vec4(0.0), near = vec4(0.0);
    vec3  color = vec3(0.0), farSum = vec3(0.0), nearSum = vec3(0.0);
    float light = 0.0;
    for (int i = 0; i < 4; i++) {
        vec3 pixel = texture(DiffuseSampler, texCoord + PIXELS[i] / vec2(viewWidth, viewHeight)).rgb;
        color += pixel * 0.25;
#ifdef FAR
        blurs[i] = blurAt(depth[i]);
        far[i]   = clamp(blurs[i] / max(strongestBlur(), 0.0001) * 4.0, 0.0, 1.0);
        farSum  += pixel * far[i];
#endif
#ifdef LIGHTS
        light += lightOf(pixel, depth[i]) * 0.25;
#endif
#ifdef NEAR
        near[i]  = nearAt(depth[i]);
        nearSum += pixel * near[i];
#endif
    }

#ifdef FAR
    float farTotal = dot(far, vec4(1.0));
    // With nothing there both layers keep the color, or black would leak into their edges
#ifdef BLUR_IN_ALPHA
    farColor = farTotal > 0.0 ? vec4(farSum / farTotal, dot(blurs, far) / farTotal) : vec4(color, 0.0);
#else
    farColor = vec4(farSum, farTotal) * 0.25; // multiplied by how much of it is behind
#endif
#endif
#ifdef LIGHTS
    lights = vec4(light);
#endif
#ifdef NEAR
    float nearTotal = dot(near, vec4(1.0));
    nearColor = nearTotal > 0.0
            ? vec4(nearSum / nearTotal, max(max(near.x, near.y), max(near.z, near.w)))
            : vec4(color, 0.0);
#endif
}
