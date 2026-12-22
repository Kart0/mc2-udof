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

float linearDepth(float rawDepth) {
    if (rawDepth <= 0.0001) return 500.0;
    float near = 0.05;
    float far  = 256.0;
    return (near * far) / (far - rawDepth * (far - near));
}

float computeCoC(float pixelDist, float centerDist) {
    float diff = pixelDist - centerDist;
    if (diff > 2.0) return blurAmount;
    if (diff > 0.0) return (diff / 2.0) * blurAmount;
    return 0.0;
}

vec3 kawaseDown(vec2 uv, float offset) {
    vec2 ts  = vec2(1.0 / viewWidth, 1.0 / viewHeight);
    vec3 sum = texture(DiffuseSampler, uv).rgb * 4.0;
    sum += texture(DiffuseSampler, uv + vec2( offset,  offset) * ts).rgb;
    sum += texture(DiffuseSampler, uv + vec2(-offset,  offset) * ts).rgb;
    sum += texture(DiffuseSampler, uv + vec2( offset, -offset) * ts).rgb;
    sum += texture(DiffuseSampler, uv + vec2(-offset, -offset) * ts).rgb;
    return sum / 8.0;
}

vec3 kawaseUp(vec2 uv, float offset) {
    vec2 ts  = vec2(1.0 / viewWidth, 1.0 / viewHeight);
    vec3 sum = vec3(0.0);
    sum += texture(DiffuseSampler, uv + vec2( offset,  0.0)    * ts).rgb;
    sum += texture(DiffuseSampler, uv + vec2(-offset,  0.0)    * ts).rgb;
    sum += texture(DiffuseSampler, uv + vec2( 0.0,     offset) * ts).rgb;
    sum += texture(DiffuseSampler, uv + vec2( 0.0,    -offset) * ts).rgb;
    sum += texture(DiffuseSampler, uv + vec2( offset,  offset) * ts).rgb * 2.0;
    sum += texture(DiffuseSampler, uv + vec2(-offset,  offset) * ts).rgb * 2.0;
    sum += texture(DiffuseSampler, uv + vec2( offset, -offset) * ts).rgb * 2.0;
    sum += texture(DiffuseSampler, uv + vec2(-offset, -offset) * ts).rgb * 2.0;
    return sum / 12.0;
}

void main() {
    float rawDepth   = texture(MainDepthSampler, texCoord).r;
    float pixelDist  = linearDepth(rawDepth);
    float centerRaw  = texture(MainDepthSampler, vec2(0.5, 0.5)).r;
    float centerDist = linearDepth(centerRaw);

    float coc    = computeCoC(pixelDist, centerDist);
    float offset = pow(2.0, float(passIndex / 2)) * coc * 5.0 * blurIntensity;

    // En GLSL 330, bool desde comparación requiere este patrón
    int isDown  = int(passIndex % 2 == 0);
    // isFinal: último pass = cuando passIndex es impar y es el último
    // Kawase siempre termina en un pass up (impar), simplificamos:
    // el pass final es el de mayor índice que sea impar
    // Como no tenemos _pad1, usamos kawaseIterations * 2 - 1
    int totalPasses = kawaseIterations * 2;
    int isFinal = int(passIndex >= totalPasses - 1);

    vec3 result = (isDown == 1)
    ? kawaseDown(texCoord, offset)
    : kawaseUp(texCoord, offset);

    if (isFinal == 1) {
        vec3 sharp = texture(DiffuseSampler, texCoord).rgb;
        fragColor  = vec4(mix(sharp, result, coc), 1.0);
    } else {
        fragColor = vec4(result, 1.0);
    }
}