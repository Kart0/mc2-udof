package net.karto.mc2.dof.shader;

import org.joml.Matrix4fc;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * What an effect has to blur and how much, the same on every version of the game: DofShaderManager
 * decides these values and {@link EffectRunner} draws with them.
 */
record EffectValues(
        float focusDistance,
        float farBlur,
        float cinematicBlur,
        float cinematicRefDistance,
        int samples,
        float blurIntensity,
        float nearBlur,
        float nearSharp,
        int bokehShape,
        float lightStrength,
        float focusMargin,
        float handNear
) {
    /** 18 values of 4 bytes, in blocks of 16. */
    static final int SIZE = 80;

    private static final float NEAR_PLANE = 0.05f; // the one of GameRenderer.getProjectionMatrix

    /** How far the camera sees, whatever its field of view: with a shader pack, Iris moves it further away. */
    static float farPlane(Matrix4fc projection) {
        return projection.m32() / (projection.m22() + 1.0f);
    }

    /** For the hand's own effect, where everything with depth is the hand. */
    EffectValues withNear(float blur, float sharp) {
        return new EffectValues(focusDistance, farBlur, cinematicBlur, cinematicRefDistance, samples,
                blurIntensity, blur, sharp, bokehShape, lightStrength, focusMargin, 1.0f);
    }

    /** In the order of DofParamsUniforms, in the shaders. */
    void write(ByteBuffer buffer, int viewWidth, int viewHeight, int passIndex, float farPlane, int emissionMode) {
        buffer.order(ByteOrder.nativeOrder())
                .putFloat(viewWidth)
                .putFloat(viewHeight)
                .putFloat(focusDistance)
                .putFloat(farBlur)
                .putFloat(cinematicBlur)
                .putFloat(cinematicRefDistance)
                .putInt(passIndex)
                .putFloat(NEAR_PLANE)
                .putFloat(farPlane)
                .putInt(samples)
                .putFloat(blurIntensity)
                .putFloat(nearBlur)
                .putFloat(nearSharp)
                .putInt(bokehShape)
                .putFloat(lightStrength)
                .putInt(emissionMode)
                .putFloat(focusMargin)
                .putFloat(handNear);
    }
}
