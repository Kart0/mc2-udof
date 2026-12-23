#version 330

// Near blur, step 3: guesses what is behind the edges of near objects from the
// background next to them, so that those edges can become see-through.

#moj_import <dof:dof_mask.glsl>
#moj_import <dof:dof_shape.glsl>

uniform sampler2D DiffuseSampler; // the finished image, still without the near layer
uniform sampler2D NearSampler;    // from dof_near_prefilter

in  vec2 texCoord;
out vec4 fragColor;

const int   RINGS  = 4;
const float RADIUS = 27.0; // a bit wider than the near blur, to always reach the background

void main() {
    fragColor = vec4(texture(DiffuseSampler, texCoord).rgb, 1.0);
    if (nearBlur < 0.002 || nearPresence(texture(NearSampler, texCoord).a) <= 0.0) return;

    vec2  scale = nearBlur * RADIUS * blurIntensity * max(viewHeight / 1080.0, 1.0) / vec2(viewWidth, viewHeight);
    // Where there is no background around, the pixel keeps its own color
    vec4  sum   = fragColor * 0.0001;
    for (int side = 0; side < 6; side++) {
        vec2 from = corner(side);
        vec2 to   = corner(side + 1);
        for (int ring = 1; ring <= RINGS; ring++)
        for (int i = 0; i < ring; i++) {
            vec2  uv     = texCoord + outline(from, to, float(i) / float(ring), false) * scale * float(ring) / float(RINGS);
            float weight = (1.0 - nearPresence(texture(NearSampler, uv).a)) / float(ring);
            sum += vec4(texture(DiffuseSampler, uv).rgb, 1.0) * weight;
        }
    }
    fragColor = vec4(sum.rgb / sum.a, 1.0);
}
