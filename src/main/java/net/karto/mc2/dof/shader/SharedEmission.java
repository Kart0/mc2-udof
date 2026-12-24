package net.karto.mc2.dof.shader;

//? >=1.21.11 {

import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.karto.mc2.dof.DepthOfFieldMod;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * What glows in this frame, drawn by MC2 - Vanilla Atmosphere when it is installed: with it the
 * bokeh knows the real lights instead of guessing them by brightness.
 *
 * <p>Vanilla Atmosphere is only on Fabric for now. On NeoForge it would only have to send the same
 * object under the same key: see NeoforgePlatform.receiveSharedObjects.
 *
 * <p>Vanilla Atmosphere (its class EmissionShare) offers a {@code Supplier<GpuTextureView[]>}.
 * It gives null when there is nothing to look at (its bloom is off, or a shader pack is in
 * use), else [0] entities, items, particles and translucent terrain at full size, and [1] the
 * opaque terrain at half size, or null when nothing in it glows.
 */
final class SharedEmission {

    private static final String KEY = "mc2_vatmosphere:emission_textures";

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
            DepthOfFieldMod.LOGGER.warn("Could not read the lights of Vanilla Atmosphere, finding them by brightness", e);
            return NONE;
        }
        return terrain == null ? WITHOUT_TERRAIN : WITH_TERRAIN;
    }

    private static boolean usable(@Nullable GpuTextureView view) {
        return view != null && !view.isClosed();
    }

    //? >=26.2 && <26.3 {
    /*// The placeholder is not read by the shader while there is no texture
    static GpuTextureView emissionOr(GpuTextureView placeholder) {
        return usable(emission) ? emission : placeholder;
    }

    static GpuTextureView terrainOr(GpuTextureView placeholder) {
        return usable(terrain) ? terrain : placeholder;
    }
    *///?} else {
    /** Swaps the placeholder inputs of the effect for the shared textures. Safe to call every frame. */
    static void attach(List<PostPass.Input> inputs) {
        inputs.replaceAll(input -> switch (input.samplerName()) {
            case "Emission", "TerrainEmission" -> input instanceof Input ? input : new Input(input);
            default -> input;
        });
    }

    /** Falls back to the placeholder, which the shader does not read, while there is no texture. */
    private record Input(PostPass.Input placeholder) implements PostPass.Input {

        @Override
        public void addToPass(FramePass pass, Map<Identifier, ResourceHandle<RenderTarget>> targets) {
            placeholder.addToPass(pass, targets);
        }

        @Override
        public void cleanup(Map<Identifier, ResourceHandle<RenderTarget>> targets) {
            placeholder.cleanup(targets);
        }

        @Override
        public GpuTextureView texture(Map<Identifier, ResourceHandle<RenderTarget>> targets) {
            GpuTextureView view = samplerName().equals("Emission") ? emission : terrain;
            return view != null ? view : placeholder.texture(targets);
        }

        @Override
        public String samplerName() {
            return placeholder.samplerName();
        }

        @Override
        public boolean bilinear() {
            return placeholder.bilinear();
        }
    }
    //?}
}
//?}
