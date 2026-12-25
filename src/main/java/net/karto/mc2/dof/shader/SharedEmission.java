package net.karto.mc2.dof.shader;

//? >=1.21.11 {

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.karto.mc2.dof.DepthOfFieldMod;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * What glows in this frame, drawn by MC2 - Luminous Atmosphere when it is installed: with it the
 * bokeh knows the real lights instead of guessing them by brightness.
 *
 * <p>Luminous Atmosphere is only on Fabric for now. On NeoForge it would only have to send the same
 * object under the same key: see NeoforgePlatform.receiveSharedObjects.
 *
 * <p>Luminous Atmosphere (its class EmissionShare) offers a {@code Supplier<GpuTextureView[]>}.
 * It gives null when there is nothing to look at (its bloom is off, or a shader pack is in
 * use), else [0] entities, items, particles and translucent terrain at full size, and [1] the
 * opaque terrain at half size, or null when nothing in it glows.
 */
final class SharedEmission {

    private static final String KEY = "mc2_latmosphere:emission_textures";

    /** Values of the shader's emissionMode. */
    static final int NONE = 0, WITHOUT_TERRAIN = 1, WITH_TERRAIN = 2;

    /** For the hand: its effect has no pass that finds the lights. */
    static final int NO_LIGHTS = -1;

    private static @Nullable GpuTextureView emission;
    private static @Nullable GpuTextureView terrain;
    private static boolean failed;

    private SharedEmission() {
    }

    /** Asks for this frame's textures: they change when the window is resized. */
    static int update(RenderTarget mainTarget) {
        emission = null;
        terrain  = null;
        if (failed) return NONE;
        try {
            if (!(DepthOfFieldMod.xplat().sharedObject(KEY) instanceof Supplier<?> supplier)
                    || !(supplier.get() instanceof GpuTextureView[] views)
                    || views.length < 2 || !usable(views[0])
                    || views[0].getWidth(0) != mainTarget.width
                    || views[0].getHeight(0) != mainTarget.height) {
                return NONE;
            }
            emission = views[0];
            if (usable(views[1])) terrain = views[1];
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            DepthOfFieldMod.LOGGER.warn("Could not read the lights of Luminous Atmosphere, finding them by brightness", e);
            return NONE;
        }
        return terrain == null ? WITHOUT_TERRAIN : WITH_TERRAIN;
    }

    private static boolean usable(@Nullable GpuTextureView view) {
        return view != null && !view.isClosed();
    }

    // The placeholder is not read by the shader while there is no texture
    static GpuTextureView emissionOr(GpuTextureView placeholder) {
        return usable(emission) ? emission : placeholder;
    }

    static GpuTextureView terrainOr(GpuTextureView placeholder) {
        return usable(terrain) ? terrain : placeholder;
    }
}
//?} else {
/*import com.mojang.blaze3d.pipeline.RenderTarget;

/^* MC2 - Luminous Atmosphere is not on these versions: the lights are found by brightness. ^/
final class SharedEmission {

    static final int NO_LIGHTS = -1;

    private SharedEmission() {
    }

    static int update(RenderTarget mainTarget) {
        return 0;
    }
}
*///?}
