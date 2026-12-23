#version 330

// Last step of the Dual Kawase: goes from the sharp image to the half size one
// and then to the blurred one, so a growing blur never looks like two images.

#moj_import <dof:dof_mask.glsl>

uniform sampler2D DiffuseSampler;
uniform sampler2D MainDepthSampler;
uniform sampler2D SoftSampler;
uniform sampler2D BlurredSampler;

in  vec2 texCoord;
out vec4 fragColor;

vec3 unweighted(vec4 color, vec3 fallback) {
    return color.a > 0.004 ? color.rgb / color.a : fallback;
}

void main() {
    vec3  sharp = texture(DiffuseSampler, texCoord).rgb;
    float blur  = blurAt(texture(MainDepthSampler, texCoord).r);
    if (blur < 0.001) {
        fragColor = vec4(sharp, 1.0);
        return;
    }

    vec3 soft    = unweighted(texture(SoftSampler, texCoord), sharp);
    vec3 blurred = unweighted(texture(BlurredSampler, texCoord), soft);
    vec3 color   = mix(sharp, soft, clamp(blur * 4.0, 0.0, 1.0));
    color = mix(color, blurred, smoothstep(0.0, 0.6, blur));

    // The small textures only have 8 bits: a little noise hides the bands in the sky
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    color += (noise - 0.5) / 255.0 * clamp(blur * 4.0, 0.0, 1.0);
    fragColor = vec4(color, 1.0);
}
