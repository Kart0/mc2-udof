package net.karto.mc2.dof.shader;

import org.joml.Matrix4fc;

/**
 * How the game stored the depth of the image. The distance in blocks of a pixel is
 * {@code scale / (depth + offset)}, and it is the sky where the depth is {@code sky}.
 *
 * <p>It all comes from the projection the world was drawn with, so it is right for any render
 * distance (with a shader pack, Iris moves the far plane) and for both directions: 0 near and 1
 * far, or the other way around.
 */
record DepthRange(float scale, float offset, float sky) {

    /** @param zeroToOne whether the projection already gives the stored depth, instead of -1 to 1 */
    static DepthRange of(Matrix4fc projection, boolean zeroToOne) {
        float scale  = projection.m32();
        float offset = projection.m22();
        float sky    = offset > 0.0f ? 0.0f : 1.0f;
        return zeroToOne
                ? new DepthRange(scale, offset, sky)
                : new DepthRange(scale / 2.0f, (offset - 1.0f) / 2.0f, sky);
    }
}
