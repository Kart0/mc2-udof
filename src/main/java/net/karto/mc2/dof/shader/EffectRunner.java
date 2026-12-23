package net.karto.mc2.dof.shader;

//? >=1.21.11 {

import com.mojang.blaze3d.buffers.GpuBuffer;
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
        PostChain chain = loadChain(client, effect);
        if (chain == null) return;

        RenderTarget main = client.getMainRenderTarget();
        SmallTargets.fit(chain, main.width, main.height);
        int emissionMode = sharedLights ? SharedEmission.update(main) : SharedEmission.NO_LIGHTS;

        List<PostPass> passes = ((PostChainAccessor) chain).getPasses();
        ManagedUniformBuffer[] buffers = buffersOf(effect, passes.size());
        for (int i = 0; i < passes.size(); i++) {
            PostPassAccessor pass = (PostPassAccessor) passes.get(i);
            Map<String, GpuBuffer> uniforms = pass.getCustomUniforms();
            if (!uniforms.containsKey(UBO_NAME)) continue; // the final copy to the screen
            SharedEmission.attach(pass.getInputs());
            GpuBuffer buffer = buffers[i].get(chain, uniforms);
            try (GpuBuffer.MappedView view = RenderSystem.getDevice()
                    .createCommandEncoder().mapBuffer(buffer, false, true)) {
                values.write(view.data(), main.width, main.height, i,
                        client.gameRenderer.getDepthFar(), emissionMode);
            } catch (RuntimeException e) {
                if (buffers[i].resetIfClosed(e)) return;
                throw e;
            }
        }
        chain.process(main, ((GameRendererAccessor) client.gameRenderer).getResourcePool());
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
/*import net.minecraft.resources.ResourceLocation;

/^* Nothing is drawn here yet: the effects of this version come next. ^/
final class EffectRunner {

    private EffectRunner() {
    }

    static void run(ResourceLocation effect, EffectValues values, boolean sharedLights) {
    }

    static void reset() {
    }
}
*///?}
