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
};

float linearDepth(float rawDepth) {
    if (rawDepth <= 0.0001) return 500.0;
    return (nearPlane * farPlane) / (farPlane - rawDepth * (farPlane - nearPlane));
}

// How out of focus a pixel is, 0 to 1. Same rules as the other styles.
float blurAt(float rawDepth) {
    float dist = linearDepth(rawDepth);
    float diff = dist - hitDistance;
    float focus = smoothstep(2.0, 5.0, diff) * blurAmount;
    float cinematic = smoothstep(6.0, 9.5, dist - cinematicRefDist) * cinematicBlur;
    float near = (1.0 - smoothstep(nearSharp * 0.4, nearSharp, dist)) * nearBlur;
    // The focus and the cinematic background take turns: one fades out while the other comes in
    return min(focus + cinematic + near, 1.0);
}

float strongestBlur() {
    return max(min(blurAmount + cinematicBlur, 1.0), nearBlur);
}

// Spacing of the Dual Kawase samples. Above 100% intensity they also move apart.
float spread() {
    return strongestBlur() * (1.0 + max(blurIntensity - 1.0, 0.0) * 0.5);
}
