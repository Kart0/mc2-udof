package net.karto.mc2.dof.shader;

//? >=1.21.11 {

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//? >=26.3 {
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
//?} else {
/*import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
*///?}
//? >=26.4 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
//?} elif >=26.3 {
//import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//?} else {
//import com.mojang.blaze3d.pipeline.RenderPipeline;
//?}
//? >=26.2 && <26.3 {
/*import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.RenderPassDescriptor;
*///?}
//? >=26.1 && <26.3 {
//import com.mojang.blaze3d.pipeline.ColorTargetState;
//?}
//? >=26.2 {
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
//?} else {
/*import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.renderer.RenderPipelines;
*///?}
//? neoforge && <26.1 {
//import net.neoforged.neoforge.client.blaze3d.validation.ValidationGpuTexture;
//?}
import net.karto.mc2.dof.DepthOfFieldMod;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
//? >=26.1 {
import java.util.Optional;
//?}
//? <26.2 {
//import java.util.OptionalInt;
//?}

/**
 * Draws the passes of an effect one after another, straight over the finished image.
 *
 * <p>The game's own post effects clear, copy and create textures again on every frame, and that cost
 * more than the blur itself.
 */
final class Effect {

    private static final String UBO_NAME = "DofParamsUniforms";
    //? >=26.4 {
    private static final String SCREEN_VERTEX_SHADER = "core/screentriangle";
    //?} else {
    //private static final String SCREEN_VERTEX_SHADER = "core/screenquad";
    //?}

    // The colors of the effect come multiplied by their alpha
    private static final BlendFunction OVER_THE_SCREEN = BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA;

    // Shared by all the effects: only one runs at a time, and they have many passes in common
    private static final Map<String, RenderTarget> TEXTURES = new HashMap<>();
    private static final Map<String, RenderPipeline> PIPELINES = new HashMap<>();

    private final List<EffectPass> passes;
    private final List<RenderPipeline> pipelines = new ArrayList<>();
    // The graphics card can still be reading the values of the last frame, so three buffers take turns
    private final MappableRingBuffer values = new MappableRingBuffer(() -> "MC2-DoF values",
            GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, EffectValues.SIZE);

    Effect(List<EffectPass> passes) {
        //? >=26.2 {
        DeviceInfo card = RenderSystem.getDevice().getDeviceInfo();
        if (card.backendName().equals("Vulkan") && card.vendorName().equalsIgnoreCase("Intel"))
            passes = EffectPass.onePerTexture(passes);
        //?}
        this.passes = passes;
    }

    boolean isLoaded() {
        return pipelines.size() == passes.size();
    }

    /** Loads one shader, or none if everything is ready: then it returns true. */
    boolean loadNext() {
        while (!isLoaded()) {
            EffectPass pass = passes.get(pipelines.size());
            RenderPipeline pipeline = PIPELINES.get(pass.key());
            boolean isNew = pipeline == null;
            if (isNew) PIPELINES.put(pass.key(), pipeline = load(pass));
            pipelines.add(pipeline);
            if (isNew) return false;
        }
        return true;
    }

    private static RenderPipeline load(EffectPass pass) {
        RenderPipeline pipeline = createPipeline(pass.shader + "_" + PIPELINES.size(), pass);
        //? >=26.4 {
        if (RenderSystem.getCompiledPipelineNullable(pipeline, layoutOf(pass).subpass(0)) == null)
        //?} elif >=26.3 {
        //if (RenderSystem.getCompiledPipelineNullable(pipeline) == null)
        //?} else {
        //if (!RenderSystem.getDevice().precompilePipeline(pipeline).isValid())
        //?}
            throw new IllegalStateException("Could not compile the shader " + pass.shader + " " + pass.defines);
        return pipeline;
    }

    private static RenderPipeline createPipeline(String name, EffectPass pass) {
        //? >=26.2 {
        BindGroupLayout.Builder layout = BindGroupLayout.builder().withUniform(UBO_NAME, UniformType.UNIFORM_BUFFER);
        //? >=26.3 {
        for (String sampler : pass.inputs.keySet()) layout.withUniform(sampler, UniformType.COMBINED_IMAGE_SAMPLER);
        //?} else {
        //pass.inputs.keySet().forEach(layout::withSampler);
        //?}
        RenderPipeline.Builder pipeline = RenderPipeline.builder()
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withBindGroupLayout(layout.build());
        for (int i = 0; i < pass.outputs.size(); i++)
            pipeline.withColorTargetState(i, pass.isOverTheScreen() ? overTheScreen() : overTheOldImage());
        //?} else {
        /*RenderPipeline.Builder pipeline = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
                .withUniform(UBO_NAME, UniformType.UNIFORM_BUFFER);
        pass.inputs.keySet().forEach(pipeline::withSampler);
        if (pass.isOverTheScreen())
            //? >=26.1 {
            pipeline.withColorTargetState(overTheScreen());
            //?} else {
            //pipeline.withBlend(OVER_THE_SCREEN).withColorWrite(true, false);
            //?}
        *///?}
        pass.defines.forEach(pipeline::withShaderDefine);
        return pipeline
                .withLocation(DepthOfFieldMod.id(name))
                .withVertexShader(Identifier.withDefaultNamespace(SCREEN_VERTEX_SHADER))
                .withFragmentShader(DepthOfFieldMod.id("post/" + pass.shader))
                .build();
    }

    //? >=26.3 {
    /**
     * What a pass writes takes the place of the last frame. On OpenGL that is asked for as one more blending:
     * a program drawing over the game, like a recorder, can leave the blending on for every texture, and the
     * game only looks after the first one. The others would pile up the old frames and leave trails.
     */
    private static ColorTargetState overTheOldImage() {
        return RenderSystem.getDevice().getDeviceInfo().backendName().equals("OpenGL")
                ? new ColorTargetState(new BlendFunction(BlendFactor.ONE, BlendFactor.ZERO))
                : ColorTargetState.DEFAULT;
    }
    //?} elif >=26.2 {
    /*private static ColorTargetState overTheOldImage() {
        return ColorTargetState.DEFAULT;
    }
    *///?}

    //? >=26.1 {
    private static ColorTargetState overTheScreen() {
        return new ColorTargetState(Optional.of(OVER_THE_SCREEN),
                //? >=26.2 && <26.4
                //GpuFormat.RGBA8_UNORM,
                ColorTargetState.WRITE_COLOR);
    }
    //?}

    void draw(RenderTarget main, EffectValues effectValues, DepthRange depth, int emissionMode) {
        GpuBuffer buffer = values.currentBuffer();
        //? >=26.2 {
        try (GpuBufferSlice.MappedView view = buffer.map(false, true)) {
        //?} else {
        //try (GpuBuffer.MappedView view = RenderSystem.getDevice().createCommandEncoder().mapBuffer(buffer, false, true)) {
        //?}
            effectValues.write(view.data(), main.width, main.height, depth, emissionMode);
        }
        for (int i = 0; i < passes.size(); i++) drawPass(passes.get(i), pipelines.get(i), buffer, main);
        values.rotate();
    }

    private static void drawPass(EffectPass pass, RenderPipeline pipeline, GpuBuffer buffer, RenderTarget main) {
        try (RenderPass renderPass = begin(pass, main)) {
            //? >=26.4 {
            renderPass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, renderPass.activeSubpass()));
            //?} elif >=26.3 {
            //renderPass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            //?} else {
            //renderPass.setPipeline(pipeline);
            //?}
            renderPass.setUniform(UBO_NAME, buffer);
            pass.inputs.forEach((sampler, input) -> {
                GpuTextureView texture = texture(input, main);
                GpuSampler reading = RenderSystem.getSamplerCache().getClampToEdge(
                        input.equals(EffectPass.DEPTH) ? FilterMode.NEAREST : FilterMode.LINEAR);
                //? >=26.3 {
                renderPass.setUniform(sampler, texture, reading);
                //?} else {
                //renderPass.bindTexture(sampler, texture, reading);
                //?}
            });
            //? >=26.2 {
            renderPass.draw(3, 1, 0, 0);
            //?} else {
            /*// The game can only write to one texture at a time here, but OpenGL can do more
            int[] others = pass.outputs.keySet().stream().skip(1).mapToInt(output -> glId(texture(output, main))).toArray();
            ExtraOutputs.attach(others);
            renderPass.draw(0, 3);
            ExtraOutputs.detach(others);
            *///?}
        }
    }

    //? >=26.4 {
    private static RenderPassLayout layoutOf(EffectPass pass) {
        return RenderPassLayout.simple("MC2-DoF " + pass.shader, GpuFormat.RGBA8_UNORM, pass.outputs.size());
    }

    private static RenderPass begin(EffectPass pass, RenderTarget main) {
        var outputs = RenderPassDescriptor.builder(layoutOf(pass));
        for (String output : pass.outputs.keySet()) {
            if (pass.isOverTheScreen()) outputs.withAttachment(texture(output, main));
            else outputs.withAttachmentDontLoad(texture(output, main));
        }
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(outputs.build());
    }
    //?} elif >=26.2 {
    /*private static RenderPass begin(EffectPass pass, RenderTarget main) {
        //? >=26.3 {
        var outputs = RenderPassDescriptor.builder(() -> "MC2-DoF " + pass.shader);
        for (String output : pass.outputs.keySet()) outputs.withColorAttachment(texture(output, main));
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(outputs.build());
        //?} else {
        /^var outputs = RenderPassDescriptor.create(() -> "MC2-DoF " + pass.shader);
        for (String output : pass.outputs.keySet()) outputs.withColorAttachment(texture(output, main));
        GpuTextureView size = texture(pass.firstOutput(), main);
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                outputs.withRenderArea(new RenderPass.RenderArea(0, 0, size.getWidth(0), size.getHeight(0))));
        ^///?}
    }
    *///?} else {
    /*private static RenderPass begin(EffectPass pass, RenderTarget main) {
        return RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "MC2-DoF " + pass.shader, texture(pass.firstOutput(), main), OptionalInt.empty());
    }

    private static int glId(GpuTextureView view) {
        GpuTexture texture = view.texture();
        //? neoforge && <26.1 {
        /^// NeoForge can wrap the textures to check how they are used, and does it in a development environment
        if (texture instanceof ValidationGpuTexture wrapper) texture = wrapper.getRealTexture();
        ^///?}
        return ((GlTexture) texture).glId();
    }
    *///?}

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
                        //? >=26.3 {
                        new TextureTarget("MC2-DoF " + key, width, height, GpuFormat.RGBA8_UNORM, null));
                        //?} elif >=26.2 {
                        //new TextureTarget("MC2-DoF " + key, width, height, false, GpuFormat.RGBA8_UNORM));
                        //?} else {
                        //new TextureTarget("MC2-DoF " + key, width, height, false));
                        //?}
                if (texture.width != width || texture.height != height) texture.resize(width, height);
                yield texture.getColorTextureView();
            }
        };
    }

    static void closeShared() {
        TEXTURES.values().forEach(RenderTarget::destroyBuffers);
        TEXTURES.clear();
    }
}
//?} else {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import net.karto.mc2.dof.DepthOfFieldMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/^* The same for the versions of the game where drawing is still plain OpenGL. ^/
final class Effect {

    private static final String UBO_NAME = "DofParamsUniforms";
    private static final int UBO_BINDING = 20; // the game has none, and other mods start at 0

    private static final Pattern IMPORT = Pattern.compile("#moj_import <([^>]+)>");

    // One triangle that covers the screen
    private static final String VERTEX_SHADER = """
            #version 150
            out vec2 texCoord;
            void main() {
                vec2 uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
                gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
                texCoord = uv;
            }
            """;

    // Shared by all the effects: only one runs at a time, and they have many passes in common
    private static final Map<String, RenderTarget> TEXTURES = new HashMap<>();
    private static final Map<String, Integer> PROGRAMS = new HashMap<>();

    private final List<EffectPass> passes;
    private final List<Integer> programs = new ArrayList<>();
    private final int vertexArray = GlStateManager._glGenVertexArrays();
    private final int uniformBuffer = GlStateManager._glGenBuffers();
    private final ByteBuffer uniforms = BufferUtils.createByteBuffer(EffectValues.SIZE);

    Effect(List<EffectPass> passes) {
        this.passes = passes;
    }

    boolean isLoaded() {
        return programs.size() == passes.size();
    }

    /^* Loads one shader, or none if everything is ready: then it returns true. ^/
    boolean loadNext() {
        while (!isLoaded()) {
            EffectPass pass = passes.get(programs.size());
            Integer program = PROGRAMS.get(pass.key());
            boolean isNew = program == null;
            if (isNew) PROGRAMS.put(pass.key(), program = createProgram(pass));
            programs.add(program);
            if (isNew) return false;
        }
        return true;
    }

    // ── Drawing ───────────────────────────────────────────────────────────

    void draw(RenderTarget main, EffectValues values, DepthRange depth, int emissionMode) {
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int activeTexture = GlStateManager._getActiveTexture();
        int mainFilter = main.filterMode;

        main.setFilterMode(GL11.GL_LINEAR); // with an odd size, a small pixel falls between those of the screen
        BufferUploader.reset(); // the game would think its own vertex array is still in use
        GlStateManager._disableDepthTest();
        // The colors of the effect come multiplied by their alpha, and the one of the screen stays as it is
        GlStateManager._blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._glBindVertexArray(vertexArray);
        uniforms.clear();
        values.write(uniforms, main.width, main.height, depth, emissionMode);
        uniforms.clear();
        GlStateManager._glBindBuffer(GL31.GL_UNIFORM_BUFFER, uniformBuffer);
        GlStateManager._glBufferData(GL31.GL_UNIFORM_BUFFER, uniforms, GL15.GL_STREAM_DRAW);
        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, UBO_BINDING, uniformBuffer);

        for (int i = 0; i < passes.size(); i++) drawPass(passes.get(i), programs.get(i), main);

        GlStateManager._glUseProgram(0);
        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, UBO_BINDING, 0);
        GlStateManager._glBindBuffer(GL31.GL_UNIFORM_BUFFER, 0);
        GlStateManager._glBindVertexArray(0);
        main.setFilterMode(mainFilter);
        GlStateManager._activeTexture(activeTexture);
        RenderSystem.defaultBlendFunc();
        if (blend) GlStateManager._enableBlend(); else GlStateManager._disableBlend();
        if (depthTest) GlStateManager._enableDepthTest();
        main.bindWrite(true);
    }

    private static void drawPass(EffectPass pass, int program, RenderTarget main) {
        // Before the bindings below: a texture is created here the first time, and that leaves it unbound
        int[] inputs = pass.inputs.values().stream().mapToInt(input -> input.equals(EffectPass.DEPTH)
                ? main.getDepthTextureId() : target(input, main).getColorTextureId()).toArray();
        int[] others = pass.outputs.keySet().stream().skip(1)
                .mapToInt(output -> target(output, main).getColorTextureId()).toArray();

        if (pass.isOverTheScreen()) GlStateManager._enableBlend(); else GlStateManager._disableBlend();
        target(pass.firstOutput(), main).bindWrite(true);
        ExtraOutputs.attach(others);
        GlStateManager._glUseProgram(program);
        for (int unit = 0; unit < inputs.length; unit++) bindTexture(unit, inputs[unit]);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        for (int unit = 0; unit < inputs.length; unit++) bindTexture(unit, 0);
        ExtraOutputs.detach(others);
    }

    private static void bindTexture(int unit, int texture) {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        GlStateManager._bindTexture(texture);
    }

    private static RenderTarget target(String name, RenderTarget main) {
        return switch (name) {
            // Nobody shares the lights on these versions: the shader asks for their textures but never reads them
            case EffectPass.SCREEN, EffectPass.EMISSION, EffectPass.TERRAIN_EMISSION -> main;
            default -> {
                int width  = Math.max(1, main.width  >> EffectPass.halvings(name));
                int height = Math.max(1, main.height >> EffectPass.halvings(name));
                RenderTarget target = TEXTURES.computeIfAbsent(name, key -> {
                    RenderTarget created = new TextureTarget(width, height, false, Minecraft.ON_OSX);
                    created.setFilterMode(GL11.GL_LINEAR);
                    return created;
                });
                if (target.width != width || target.height != height) {
                    target.resize(width, height, Minecraft.ON_OSX);
                    target.setFilterMode(GL11.GL_LINEAR);
                }
                yield target;
            }
        };
    }

    // ── Shaders ───────────────────────────────────────────────────────────

    private static int createProgram(EffectPass pass) {
        int vertex = compile(GL20.GL_VERTEX_SHADER, VERTEX_SHADER, "the vertex shader");
        int fragment = 0;
        int program = 0;
        try {
            fragment = compile(GL20.GL_FRAGMENT_SHADER, sourceOf(pass), pass.shader + " " + pass.defines);
            program = GlStateManager.glCreateProgram();
            GlStateManager.glAttachShader(program, vertex);
            GlStateManager.glAttachShader(program, fragment);
            GlStateManager.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                String log = GL20.glGetProgramInfoLog(program);
                GlStateManager.glDeleteProgram(program);
                throw new IllegalStateException("Could not link " + pass.shader + ": " + log);
            }
        } finally {
            GlStateManager.glDeleteShader(vertex);
            if (fragment != 0) GlStateManager.glDeleteShader(fragment);
        }

        GlStateManager._glUseProgram(program);
        int unit = 0;
        for (String sampler : pass.inputs.keySet()) {
            int location = GlStateManager._glGetUniformLocation(program, sampler);
            if (location >= 0) GlStateManager._glUniform1i(location, unit);
            unit++;
        }
        GlStateManager._glUseProgram(0);
        int block = GL31.glGetUniformBlockIndex(program, UBO_NAME);
        if (block != GL31.GL_INVALID_INDEX) GL31.glUniformBlockBinding(program, block, UBO_BINDING);
        return program;
    }

    /^* The game here opens OpenGL 3.2, one step below what the shaders say they need. ^/
    private static String sourceOf(EffectPass pass) {
        StringBuilder header = new StringBuilder("#version 150\n#extension GL_ARB_explicit_attrib_location : require\n");
        pass.defines.forEach((name, value) -> header.append("#define ").append(name).append(' ').append(value).append('\n'));

        Matcher imports = IMPORT.matcher(read(DepthOfFieldMod.id("shaders/post/" + pass.shader + ".fsh"))
                .replace("#version 330\n", header));
        StringBuilder result = new StringBuilder();
        while (imports.find()) {
            Identifier id = Identifier.tryParse(imports.group(1));
            imports.appendReplacement(result, Matcher.quoteReplacement(
                    read(id.withPath("shaders/include/" + id.getPath()))));
        }
        return imports.appendTail(result).toString();
    }

    private static String read(Identifier file) {
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            StringBuilder text = new StringBuilder();
            char[] part = new char[4096];
            for (int length; (length = reader.read(part)) >= 0; ) text.append(part, 0, length);
            return text.toString().replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int compile(int type, String source, String name) {
        int shader = GlStateManager.glCreateShader(type);
        GlStateManager.glShaderSource(shader, List.of(source));
        GlStateManager.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) != 0) return shader;
        String log = GL20.glGetShaderInfoLog(shader);
        GlStateManager.glDeleteShader(shader);
        throw new IllegalStateException("Could not compile " + name + ": " + log);
    }

    void close() {
        GlStateManager._glDeleteBuffers(uniformBuffer);
        GlStateManager._glDeleteVertexArrays(vertexArray);
    }

    static void closeShared() {
        PROGRAMS.values().forEach(GlStateManager::glDeleteProgram);
        PROGRAMS.clear();
        TEXTURES.values().forEach(RenderTarget::destroyBuffers);
        TEXTURES.clear();
    }
}
*///?}
