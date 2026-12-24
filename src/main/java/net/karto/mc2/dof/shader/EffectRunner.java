package net.karto.mc2.dof.shader;

//? >=1.21.11 {

import com.mojang.blaze3d.buffers.GpuBuffer;
//? >=26.2 {
/*import com.mojang.blaze3d.buffers.GpuBufferSlice;
*///?}
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.mixin.GameRendererAccessor;
import net.karto.mc2.dof.mixin.PostChainAccessor;
import net.karto.mc2.dof.mixin.PostPassAccessor;
import net.karto.mc2.dof.mixin.ShaderManagerAccessor;
import net.karto.mc2.dof.util.ManagedUniformBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Draws the effects of {@code post_effect/} over the finished image, with the game's own post effects.
 * Everything that depends on how a version of the game draws is here and in the classes it uses.
 */
final class EffectRunner {

    private static final String UBO_NAME = "DofParamsUniforms";

    // Each effect has its own: the world's and the hand's run in the same frame
    private static final Map<Identifier, ManagedUniformBuffer[]> BUFFERS = new HashMap<>();
    private static final Set<Identifier> LOAD_ERROR_LOGGED = new HashSet<>();

    private EffectRunner() {
    }

    /** @param sharedLights whether the effect uses the lights of Vanilla Atmosphere, when it is installed */
    static void run(Identifier effect, EffectValues values, boolean sharedLights) {
        Minecraft client = Minecraft.getInstance();
        RenderTarget main = client.getMainRenderTarget();
        draw(client, effect, values, main, sharedLights ? SharedEmission.update(main) : SharedEmission.NO_LIGHTS);
    }

    /** Right after the game draws the hand, when the only depth there is the hand's. */
    static void runOnHand(Identifier effect, EffectValues values) {
        Minecraft client = Minecraft.getInstance();
        RenderTarget main = client.getMainRenderTarget();
        //? >=26.3 {
        /*// With a post effect of the game active, the depth of the hand goes apart and the main one keeps the world's
        if (!client.gameRenderer.getAppliedPostEffects().isEmpty())
            main = HandTarget.of(main, ((GameRendererAccessor) client.gameRenderer).getHandTarget());
        *///?}
        draw(client, effect, values, main, SharedEmission.NO_LIGHTS);
    }

    private static void draw(Minecraft client, Identifier effect, EffectValues values, RenderTarget main, int emissionMode) {
        PostChain chain = loadChain(client, effect);
        if (chain == null) return;

        SmallTargets.fit(chain, main.width, main.height);
        //? >=26.2 {
        /*DepthRange depth = DepthRange.of(client.gameRenderer.getGameRenderState()
                .levelRenderState.cameraRenderState.projectionMatrix,
                RenderSystem.getDevice().getDeviceInfo().isZZeroToOne());
        *///?} elif >=26.1 {
        /*DepthRange depth = DepthRange.of(client.gameRenderer.getGameRenderState()
                .levelRenderState.cameraRenderState.projectionMatrix, false);
        *///?} else {
        DepthRange depth = DepthRange.of(client.gameRenderer.getProjectionMatrix(70), false);
        //?}

        List<PostPass> passes = ((PostChainAccessor) chain).getPasses();
        ManagedUniformBuffer[] buffers = buffersOf(effect, passes.size());
        for (int i = 0; i < passes.size(); i++) {
            PostPassAccessor pass = (PostPassAccessor) passes.get(i);
            Map<String, GpuBuffer> uniforms = pass.getCustomUniforms();
            if (!uniforms.containsKey(UBO_NAME)) continue; // the final copy to the screen
            SharedEmission.attach(pass.getInputs());
            GpuBuffer buffer = buffers[i].get(chain, uniforms);
            //? >=26.2 {
            /*try (GpuBufferSlice.MappedView view = buffer.map(false, true)) {
            *///?} else {
            try (GpuBuffer.MappedView view = RenderSystem.getDevice()
                    .createCommandEncoder().mapBuffer(buffer, false, true)) {
            //?}
                values.write(view.data(), main.width, main.height, i, depth, emissionMode);
            } catch (RuntimeException e) {
                if (buffers[i].resetIfClosed(e)) return;
                throw e;
            }
        }
        chain.process(main, ((GameRendererAccessor) client.gameRenderer).getResourcePool());
        //? >=26.2 {
        /*for (ManagedUniformBuffer buffer : buffers) buffer.rotate();
        *///?}
    }

    static void reset() {
        for (ManagedUniformBuffer[] buffers : BUFFERS.values())
            for (ManagedUniformBuffer buffer : buffers) buffer.reset();
        LOAD_ERROR_LOGGED.clear();
    }

    private static ManagedUniformBuffer[] buffersOf(Identifier effect, int passes) {
        ManagedUniformBuffer[] buffers = BUFFERS.get(effect);
        if (buffers != null && buffers.length == passes) return buffers;

        // The first time, or a resource pack brought the effect with other passes
        if (buffers != null) for (ManagedUniformBuffer buffer : buffers) buffer.reset();
        buffers = new ManagedUniformBuffer[passes];
        for (int i = 0; i < passes; i++)
            buffers[i] = new ManagedUniformBuffer(UBO_NAME, EffectValues.SIZE);
        BUFFERS.put(effect, buffers);
        return buffers;
    }

    private static PostChain loadChain(Minecraft client, Identifier effect) {
        try {
            ShaderManager.CompilationCache cache =
                    ((ShaderManagerAccessor) client.getShaderManager()).getCompilationCache();
            if (cache == null) return null;
            PostChain chain = cache.getOrLoadPostChain(effect, LevelTargetBundle.MAIN_TARGETS);
            LOAD_ERROR_LOGGED.remove(effect);
            return chain;
        } catch (Exception e) {
            if (LOAD_ERROR_LOGGED.add(effect))
                DepthOfFieldMod.LOGGER.error("Failed to load the shader {}", effect, e);
            return null;
        }
    }
}
//?} else {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import net.karto.mc2.dof.DepthOfFieldMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/^*
 * Draws the effects of {@code post_effect/} over the finished image. The game's own post effects are
 * too old here to read those files, so {@link LegacyEffect} does it.
 ^/
final class EffectRunner {

    // Values of the shader's emissionMode. Vanilla Atmosphere is not on this version
    private static final int LIGHTS_BY_BRIGHTNESS = 0;
    private static final int NO_LIGHTS = -1;

    // With a null for each effect that failed, so it is not tried again until the packs reload
    private static final Map<ResourceLocation, LegacyEffect> EFFECTS = new HashMap<>();
    private static final EffectTargets TARGETS = new EffectTargets();

    private EffectRunner() {
    }

    static void run(ResourceLocation id, EffectValues values, boolean sharedLights) {
        if (!EFFECTS.containsKey(id)) EFFECTS.put(id, load(id));
        LegacyEffect effect = EFFECTS.get(id);
        if (effect == null) return;

        Minecraft client = Minecraft.getInstance();
        RenderTarget main = client.getMainRenderTarget();
        effect.draw(main, TARGETS, values, DepthRange.of(client.gameRenderer.getProjectionMatrix(70), false),
                sharedLights ? LIGHTS_BY_BRIGHTNESS : NO_LIGHTS);
    }

    static void runOnHand(ResourceLocation id, EffectValues values) {
        run(id, values, false);
    }

    static void reset() {
        for (LegacyEffect effect : EFFECTS.values()) if (effect != null) effect.close();
        EFFECTS.clear();
        TARGETS.close();
    }

    private static LegacyEffect load(ResourceLocation id) {
        try {
            return new LegacyEffect(id, EffectRunner::read);
        } catch (IOException | RuntimeException e) {
            DepthOfFieldMod.LOGGER.error("Failed to load the shader {}", id, e);
            return null;
        }
    }

    private static String read(ResourceLocation file) throws IOException {
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            StringBuilder text = new StringBuilder();
            char[] part = new char[4096];
            for (int length; (length = reader.read(part)) >= 0; ) text.append(part, 0, length);
            return text.toString();
        }
    }
}
*///?}
