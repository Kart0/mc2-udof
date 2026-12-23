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
    int   samples;
    float blurIntensity;
    float nearBlur;
    float nearSharp;
    int   bokehShape;
    float lightStrength;
    int   emissionMode;
    float focusMargin;
};

float linearDepth(float rawDepth) {
    if (rawDepth <= 0.0001) return 500.0;
    return (nearPlane * farPlane) / (farPlane - rawDepth * (farPlane - nearPlane));
}

// How out of focus a pixel is, 0 to 1, leaving out the near blur. Same rules as the other styles.
float blurAt(float rawDepth) {
    float dist = linearDepth(rawDepth);
    float diff = dist - hitDistance;
    float focus = smoothstep(2.0 * focusMargin, 5.0 * focusMargin, diff) * blurAmount;
    float cinematic = smoothstep(6.0, 9.5, dist - cinematicRefDist) * cinematicBlur;
    // The focus and the cinematic background take turns: one fades out while the other comes in
    return min(focus + cinematic, 1.0);
}

float strongestBlur() {
    return min(blurAmount + cinematicBlur, 1.0);
}

// Spacing of the Dual Kawase samples. Above 100% intensity they also move apart.
float spread() {
    return strongestBlur() * (1.0 + max(blurIntensity - 1.0, 0.0) * 0.5);
}

// How blurred a pixel is for standing in front of the focus: 0 from nearSharp on, 1 at 40% of it.
float nearAt(float rawDepth) {
    return 1.0 - smoothstep(nearSharp * 0.4, nearSharp, linearDepth(rawDepth));
}

// How much of a barely blurred pixel replaces the sharp one.
float nearPresence(float near) {
    return clamp(near * nearBlur * 8.0, 0.0, 1.0);
}
