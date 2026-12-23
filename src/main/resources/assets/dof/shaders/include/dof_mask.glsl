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
};

float linearDepth(float rawDepth) {
    if (rawDepth <= 0.0001) return 500.0;
    return (nearPlane * farPlane) / (farPlane - rawDepth * (farPlane - nearPlane));
}

// How out of focus a pixel is, 0 to 1. Same rules as the other styles.
float blurAt(float rawDepth) {
    float dist = linearDepth(rawDepth);
    float diff = dist - hitDistance;
    if (nearBlur > 0.5) diff = abs(diff);
    float focus = clamp(diff / 2.0, 0.0, 1.0) * blurAmount;
    float cinematic = smoothstep(6.0, 9.5, dist - cinematicRefDist) * cinematicBlur;
    return min(focus + cinematic, 1.0); // one fades out while the other comes in
}

float strongestBlur() {
    return min(blurAmount + cinematicBlur, 1.0);
}

// Spacing of the Dual Kawase samples. Above 100% intensity they also move apart.
float spread() {
    return strongestBlur() * (1.0 + max(blurIntensity - 1.0, 0.0) * 0.5);
}
