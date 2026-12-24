#version 330

// Puts the blurred layers over the screen, which is blended and never read: where everything is
// sharp nothing gets written. FAR: with KAWASE, or with SHARE, how fast the blur replaces the sharp image

#moj_import <dof:dof_mask.glsl>

uniform sampler2D MainDepthSampler;
#ifdef FAR
uniform sampler2D BlurredSampler;
#endif
#ifdef KAWASE
uniform sampler2D SoftSampler; // a little blurred, for the way from sharp to blurred
#endif
#ifdef NEAR
uniform sampler2D NearSampler;
uniform sampler2D BehindSampler;
#endif

in  vec2 texCoord;
out vec4 fragColor; // multiplied by its alpha: how much of the screen it covers

vec4 farLayer(float blur) {
    vec4 layer = vec4(0.0);
#ifdef FAR
    if (blur < 0.001) return layer;
    float little  = clamp(blur * 4.0, 0.0, 1.0);
    vec4  blurred = texture(BlurredSampler, texCoord);
#ifdef KAWASE
    vec4  soft  = texture(SoftSampler, texCoord);
    float share = smoothstep(0.0, 0.6, blur);
    layer = soft / max(soft.a, 0.004) * little;
#else
    float share = min(blur * float(SHARE), 1.0);
#endif
    if (blurred.a > 0.004) layer = mix(layer, blurred / blurred.a, share);

    // Without this the sky shows bands: 8 bits are few for such smooth colors
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    layer.rgb += (noise - 0.5) / 255.0 * little;
#endif
    return layer;
}

void main() {
#if defined(NEAR) && !defined(FAR)
    if (texture(NearSampler, texCoord).a == 0.0) discard;
#endif
    float depth = texture(MainDepthSampler, texCoord).r;
    fragColor = farLayer(blurAt(depth));
#ifdef NEAR
    // Under a near thing goes what is behind it, or its sharp image would show through its soft edge
    float presence = nearPresence(nearAt(depth));
    if (presence > 0.0) {
        vec4 behind = textureLod(BehindSampler, texCoord, 0.0);
        if (behind.a > 0.004) fragColor = mix(fragColor, behind / behind.a, presence);
    }
    vec4 near = texture(NearSampler, texCoord);
    fragColor = fragColor * (1.0 - near.a) + near;
#endif
    if (fragColor.a == 0.0) discard;
}
