package net.karto.mc2.dof.shader;

//? >=26.2 && <26.3 {

/*import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.BlendFactor;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderPassDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.karto.mc2.dof.DepthOfFieldMod;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/^*
 * Draws a list of passes over the finished image, with the game's drawing engine but not with its post
 * effects: those clear every texture, with a depth nobody uses, and copy the whole screen at the end.
 ^/
final class Effect {

    private static final String UBO_NAME = "DofParamsUniforms";

    // The colors of the effect come multiplied by their alpha
    private static final ColorTargetState OVER_THE_SCREEN = new ColorTargetState(
            Optional.of(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA)),
            GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_COLOR);

    // Shared by all the effects: only one runs at a time
    private static final Map<String, RenderTarget> TEXTURES = new HashMap<>();

    private final List<EffectPass> passes;
    private final List<RenderPipeline> pipelines = new ArrayList<>();
    // The graphics card can still be reading the values of the last frame, so three buffers take turns
    private final MappableRingBuffer values = new MappableRingBuffer(() -> "MC2-DoF values",
            GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, EffectValues.SIZE);

    Effect(String name, List<EffectPass> passes) {
        this.passes = passes;
        for (EffectPass pass : passes) {
            RenderPipeline pipeline = createPipeline(name + "/" + pipelines.size(), pass);
            if (!RenderSystem.getDevice().precompilePipeline(pipeline).isValid())
                throw new IllegalStateException("Could not compile the shader " + pass.shader + " " + pass.defines);
            pipelines.add(pipeline);
        }
    }

    private static RenderPipeline createPipeline(String name, EffectPass pass) {
        BindGroupLayout.Builder layout = BindGroupLayout.builder().withUniform(UBO_NAME, UniformType.UNIFORM_BUFFER);
        pass.inputs.keySet().forEach(layout::withSampler);
        RenderPipeline.Builder pipeline = RenderPipeline.builder()
                .withLocation(DepthOfFieldMod.id(name))
                .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
                .withFragmentShader(DepthOfFieldMod.id("post/" + pass.shader))
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withBindGroupLayout(layout.build());
        pass.defines.forEach(pipeline::withShaderDefine);
        for (int i = 0; i < pass.outputs.size(); i++) pipeline.withColorTargetState(i,
                pass.outputs.get(i).equals(EffectPass.SCREEN) ? OVER_THE_SCREEN : ColorTargetState.DEFAULT);
        return pipeline.build();
    }

    void draw(RenderTarget main, EffectValues effectValues, DepthRange depth, int emissionMode) {
        GpuBuffer buffer = values.currentBuffer();
        try (GpuBufferSlice.MappedView view = buffer.map(false, true)) {
            effectValues.write(view.data(), main.width, main.height, 0, depth, emissionMode);
        }
        for (int i = 0; i < passes.size(); i++) drawPass(passes.get(i), pipelines.get(i), buffer, main);
        values.rotate();
    }

    private static void drawPass(EffectPass pass, RenderPipeline pipeline, GpuBuffer buffer, RenderTarget main) {
        RenderPassDescriptor outputs = RenderPassDescriptor.create(() -> "MC2-DoF " + pass.shader);
        for (String output : pass.outputs) outputs.withColorAttachment(texture(output, main));
        GpuTextureView size = texture(pass.outputs.get(0), main);
        outputs.withRenderArea(new RenderPass.RenderArea(0, 0, size.getWidth(0), size.getHeight(0)));

        try (RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(outputs)) {
            renderPass.setPipeline(pipeline);
            renderPass.setUniform(UBO_NAME, buffer);
            pass.inputs.forEach((sampler, input) -> renderPass.bindTexture(sampler, texture(input, main),
                    RenderSystem.getSamplerCache().getClampToEdge(
                            input.equals(EffectPass.DEPTH) ? FilterMode.NEAREST : FilterMode.LINEAR)));
            renderPass.draw(3, 1, 0, 0);
        }
    }

    private static GpuTextureView texture(String name, RenderTarget main) {
        return switch (name) {
            case EffectPass.SCREEN -> main.getColorTextureView();
            case EffectPass.DEPTH -> main.getDepthTextureView();
            case EffectPass.EMISSION -> SharedEmission.emissionOr(main.getColorTextureView());
            case EffectPass.TERRAIN_EMISSION -> SharedEmission.terrainOr(main.getColorTextureView());
            default -> {
                int width  = Math.max(1, main.width  >> EffectPass.halvings(name));
                int height = Math.max(1, main.height >> EffectPass.halvings(name));
                RenderTarget texture = TEXTURES.computeIfAbsent(name, key ->
                        new TextureTarget("MC2-DoF " + key, width, height, false, GpuFormat.RGBA8_UNORM));
                if (texture.width != width || texture.height != height) texture.resize(width, height);
                yield texture.getColorTextureView();
            }
        };
    }

    static void closeTextures() {
        TEXTURES.values().forEach(RenderTarget::destroyBuffers);
        TEXTURES.clear();
    }
}
*///?}
