#version 330

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;

layout(std140) uniform DofParamsUniforms {
    float viewWidth;
    float viewHeight;
    float hitDistance;
    float blurAmount;
    float projA;
    float projB;
    int   passIndex;
    float hitSizeX;
    float hitSizeY;
    int   gaussianSamples;
    float blurIntensity;
    float nearBlur;
};

in  vec2 texCoord;
out vec4 fragColor;

const float GOLDEN_ANGLE = 2.39996323;

float linearDepth(float rawDepth) {
    if (rawDepth <= 0.0001) return 500.0;
    float near = 0.05;
    float far  = 256.0;
    return (near * far) / (far - rawDepth * (far - near));
}

float computeCoC(float pixelDist, float centerDist) {
    if (pixelDist > 200.0 || centerDist > 200.0) return 0.0;
    float diff = pixelDist - centerDist;
    float blurMask = 0.0;
    if (diff > 2.0) {
        blurMask = 1.0;
    } else if (diff > 0.0) {
        blurMask = diff / 2.0;
    }
    return blurMask * blurAmount;
}

vec3 bokehBlur(vec2 uv, float cocRadius, float centerDist) {
    vec2  texelSize   = vec2(1.0 / viewWidth, 1.0 / viewHeight);
    float radius      = cocRadius * 15.0 * blurIntensity;
    int   samples     = max(gaussianSamples, 1);
    vec3  accumColor  = vec3(0.0);
    float accumWeight = 0.0;

    for (int i = 0; i < samples; i++) {
        float angle = float(i) * GOLDEN_ANGLE;
        float r     = sqrt(float(i) + 0.5) / sqrt(float(samples));
        vec2  dir   = vec2(cos(angle), sin(angle)) * r;

        vec2  sampleUV   = uv + dir * texelSize * radius;
        float sampleRaw  = texture(MainDepthSampler, sampleUV).r;
        float sampleDist = linearDepth(sampleRaw);
        float sampleCoc  = computeCoC(sampleDist, centerDist);
        float weight     = sampleCoc * sampleCoc + 0.001;

        accumColor  += texture(DiffuseSampler, sampleUV).rgb * weight;
        accumWeight += weight;
    }

    return accumColor / max(accumWeight, 0.001);
}

void main() {
    float rawDepth   = texture(MainDepthSampler, texCoord).r;
    float pixelDist  = linearDepth(rawDepth);
    float centerRaw  = texture(MainDepthSampler, vec2(0.5, 0.5)).r;
    float centerDist = linearDepth(centerRaw);

    float coc    = computeCoC(pixelDist, centerDist);
    vec3  sharp  = texture(DiffuseSampler, texCoord).rgb;
    vec3  blurred = (coc > 0.001) ? bokehBlur(texCoord, coc, centerDist) : sharp;

    fragColor = vec4(mix(sharp, blurred, coc), 1.0);
}