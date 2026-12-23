layout(std140) uniform DofParamsUniforms {
    float viewWidth;
    float viewHeight;
    float hitDistance;
    float blurAmount;
    float cinematicBlur;
    float cinematicRefDist;
    int   passIndex;
    float depthScale;    // turn the depth into blocks, see linearDepth
    float depthOffset;
    int   samples;
    float blurIntensity;
    float nearBlur;
    float nearSharp;
    int   bokehShape;
    float lightStrength;
    int   emissionMode;
    float focusMargin;
    float handNear;
    float skyDepth;      // depth of the sky: 1, or 0 where the game stores it reversed
};

float linearDepth(float rawDepth) {
    if (abs(rawDepth - skyDepth) >= 0.9999) return 500.0;
    return depthScale / (rawDepth + depthOffset);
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
    // Shader packs draw the hand with the world, flattened against the camera: nothing else is this
    // close (0.11 blocks). handNear is 1 without them.
    if (handNear < 1.0 && abs(rawDepth - skyDepth) > 0.437) return handNear;
    return 1.0 - smoothstep(nearSharp * 0.4, nearSharp, linearDepth(rawDepth));
}

// How much of a barely blurred pixel replaces the sharp one.
float nearPresence(float near) {
    return clamp(near * nearBlur * 8.0, 0.0, 1.0);
}
