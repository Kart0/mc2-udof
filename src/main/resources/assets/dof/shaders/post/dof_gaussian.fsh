#version 330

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
    int   gaussianSamples;
    float blurIntensity;
    float nearBlur;
};

in  vec2 texCoord;
out vec4 fragColor;

float linearDepth(float rawDepth) {
    if (rawDepth <= 0.0001) return 500.0;
    return (nearPlane * farPlane) / (farPlane - rawDepth * (farPlane - nearPlane));
}

vec3 circularGaussianBlur(vec2 uv, float radius) {
    vec2  texelSize   = vec2(1.0 / viewWidth, 1.0 / viewHeight);
    const float GOLDEN_ANGLE = 2.39996323;

    vec3  result      = vec3(0.0);
    float totalWeight = 0.0;

    for (int i = 0; i < gaussianSamples; i++) {
        float angle = float(i) * GOLDEN_ANGLE;
        float r     = sqrt(float(i) + 0.5) / sqrt(float(gaussianSamples));
        vec2  offset = vec2(cos(angle), sin(angle)) * r * radius * texelSize;
        float weight = exp(-r * r * 2.0);
        result      += texture(DiffuseSampler, uv + offset).rgb * weight;
        totalWeight += weight;
    }

    result      += texture(DiffuseSampler, uv).rgb * 0.5;
    totalWeight += 0.5;

    return result / totalWeight;
}

void main() {
    float rawDepth  = texture(MainDepthSampler, texCoord).r;
    float pixelDist = linearDepth(rawDepth);

    float diff = pixelDist - hitDistance;

    float blurMask = 0.0;
    if (diff > 2.0) {
        blurMask = 1.0;
    } else if (diff > 0.0) {
        blurMask = diff / 2.0;
    }

    if (nearBlur > 0.5 && diff < 0.0) {
        float frontDiff = -diff;
        float frontMask;
        if (frontDiff > 2.0) {
            frontMask = 1.0;
        } else {
            frontMask = frontDiff / 2.0;
        }
        blurMask = max(blurMask, frontMask);
    }

    float normalBlur = blurMask * blurAmount;

    // Cinematic Background — blur base constante para el fondo en 3ra persona,
    // independiente de si hay un objetivo enfocado o no
    float cinematicContribution = 0.0;
    if (cinematicBlur > 0.001) {
        float cineDiff = pixelDist - cinematicRefDist;
        if (cineDiff > 0.0) {
            float cineFade = smoothstep(6.0, 9.5, cineDiff); //el primer x.x es el inicio y el segundo x.x es el final
            cinematicContribution = cinematicBlur * cineFade;
        }
    }

    float finalBlur = min(normalBlur + cinematicContribution, 1.0); // uno se apaga mientras entra el otro

    if (finalBlur < 0.001) {
        fragColor = texture(DiffuseSampler, texCoord);
        return;
    }

    float blurRadius = finalBlur * 13.5 * blurIntensity;
    vec3  sharp      = texture(DiffuseSampler, texCoord).rgb;
    vec3  blurred    = circularGaussianBlur(texCoord, blurRadius);

    fragColor = vec4(mix(sharp, blurred, finalBlur), 1.0);
}
