package net.karto.mc2.dof.shader;

//? <1.21.11 {

/*import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferUploader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/^*
 * An effect of {@code post_effect/} for the versions of the game that cannot read those files.
 *
 * <p>It runs the same files and shaders as the newer versions: passes that go from one texture to
 * another, starting from the color and depth the game has already drawn.
 ^/
final class LegacyEffect implements AutoCloseable {

    /^* Reads a file of the resource packs. ^/
    interface Files {
        String read(ResourceLocation file) throws IOException;
    }

    private record Input(String target, boolean depth) {
    }

    /^* @param smooth the targets this pass reads between pixels, not only at their centers ^/
    private record Pass(int program, List<Input> inputs, Set<String> smooth, String output) {
        boolean isCopy() {
            return program == 0;
        }
    }

    private static final String MAIN = "minecraft:main";
    private static final String COPY = "minecraft:post/blit";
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

    private final List<Pass> passes = new ArrayList<>();
    private final int vertexArray;
    private final int uniformBuffer;
    private final int uniformStride;
    private final ByteBuffer uniforms;

    LegacyEffect(ResourceLocation id, Files files) throws IOException {
        try {
            JsonObject json = JsonParser.parseString(
                    files.read(id.withPath("post_effect/" + id.getPath() + ".json"))).getAsJsonObject();
            for (JsonElement pass : GsonHelper.getAsJsonArray(json, "passes"))
                passes.add(readPass(pass.getAsJsonObject(), files));
        } catch (IOException | RuntimeException e) {
            deletePrograms();
            throw e;
        }
        // The values of every pass go in one buffer, each at the distance the driver asks for
        int alignment = Math.max(1, GL11.glGetInteger(GL31.GL_UNIFORM_BUFFER_OFFSET_ALIGNMENT));
        uniformStride = (EffectValues.SIZE + alignment - 1) / alignment * alignment;
        uniforms = BufferUtils.createByteBuffer(uniformStride * passes.size());
        uniformBuffer = GlStateManager._glGenBuffers();
        vertexArray = GlStateManager._glGenVertexArrays();
    }

    private static Pass readPass(JsonObject json, Files files) throws IOException {
        String shader = GsonHelper.getAsString(json, "fragment_shader");
        JsonArray inputsJson = GsonHelper.getAsJsonArray(json, "inputs");
        List<Input> inputs = new ArrayList<>();
        List<String> samplers = new ArrayList<>();
        Set<String> smooth = new HashSet<>();
        for (JsonElement element : inputsJson) {
            JsonObject input = element.getAsJsonObject();
            String target = GsonHelper.getAsString(input, "target");
            inputs.add(new Input(target, GsonHelper.getAsBoolean(input, "use_depth_buffer", false)));
            samplers.add(GsonHelper.getAsString(input, "sampler_name") + "Sampler");
            if (GsonHelper.getAsBoolean(input, "bilinear", false)) smooth.add(target);
        }
        int program = shader.equals(COPY) ? 0 : createProgram(shader, samplers, files);
        return new Pass(program, inputs, smooth, GsonHelper.getAsString(json, "output"));
    }

    // ── Drawing ───────────────────────────────────────────────────────────

    void draw(RenderTarget main, EffectTargets targets, EffectValues values, float farPlane, int emissionMode) {
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int activeTexture = GlStateManager._getActiveTexture();
        int mainFilter = main.filterMode;

        BufferUploader.reset(); // the game would think its own vertex array is still in use
        GlStateManager._disableDepthTest();
        GlStateManager._disableBlend();
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._glBindVertexArray(vertexArray);
        uploadUniforms(main, values, farPlane, emissionMode);

        for (int i = 0; i < passes.size(); i++) {
            Pass pass = passes.get(i);
            RenderTarget output = target(pass.output(), main, targets);
            if (pass.isCopy()) copy(target(pass.inputs().get(0).target(), main, targets), output);
            else drawPass(pass, i, output, main, targets);
        }

        GlStateManager._glUseProgram(0);
        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, UBO_BINDING, 0);
        GlStateManager._glBindBuffer(GL31.GL_UNIFORM_BUFFER, 0);
        GlStateManager._glBindVertexArray(0);
        main.setFilterMode(mainFilter);
        GlStateManager._activeTexture(activeTexture);
        if (blend) GlStateManager._enableBlend();
        if (depthTest) GlStateManager._enableDepthTest();
        main.bindWrite(true);
    }

    private void uploadUniforms(RenderTarget main, EffectValues values, float farPlane, int emissionMode) {
        uniforms.clear();
        for (int i = 0; i < passes.size(); i++) {
            uniforms.position(i * uniformStride);
            values.write(uniforms, main.width, main.height, i, farPlane, emissionMode);
        }
        uniforms.clear();
        GlStateManager._glBindBuffer(GL31.GL_UNIFORM_BUFFER, uniformBuffer);
        GlStateManager._glBufferData(GL31.GL_UNIFORM_BUFFER, uniforms, GL15.GL_STREAM_DRAW);
    }

    private void drawPass(Pass pass, int index, RenderTarget output, RenderTarget main, EffectTargets targets) {
        List<Input> inputs = pass.inputs();
        // Apart from the binding below, because changing it leaves the texture unbound
        for (Input input : inputs) {
            if (!input.depth()) target(input.target(), main, targets).setFilterMode(
                    pass.smooth().contains(input.target()) ? GL11.GL_LINEAR : GL11.GL_NEAREST);
        }
        output.bindWrite(true);
        GlStateManager._glUseProgram(pass.program());
        for (int unit = 0; unit < inputs.size(); unit++) {
            RenderTarget source = target(inputs.get(unit).target(), main, targets);
            bindTexture(unit, inputs.get(unit).depth()
                    ? source.getDepthTextureId() : source.getColorTextureId());
        }
        GL30.glBindBufferRange(GL31.GL_UNIFORM_BUFFER, UBO_BINDING, uniformBuffer,
                (long) index * uniformStride, EffectValues.SIZE);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        for (int unit = 0; unit < inputs.size(); unit++) bindTexture(unit, 0);
    }

    private static void bindTexture(int unit, int texture) {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        GlStateManager._bindTexture(texture);
    }

    private static void copy(RenderTarget from, RenderTarget to) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
    }

    private static RenderTarget target(String name, RenderTarget main, EffectTargets targets) {
        return name.equals(MAIN) ? main : targets.get(name, main.width, main.height);
    }

    // ── Shaders ───────────────────────────────────────────────────────────

    private static int createProgram(String shader, List<String> samplers, Files files) throws IOException {
        ResourceLocation id = ResourceLocation.tryParse(shader);
        String source = files.read(id.withPath("shaders/" + id.getPath() + ".fsh"));
        int vertex = compile(GL20.GL_VERTEX_SHADER, VERTEX_SHADER, "the vertex shader");
        int fragment = 0;
        int program = 0;
        try {
            fragment = compile(GL20.GL_FRAGMENT_SHADER, forThisVersion(source, files), shader);
            program = GlStateManager.glCreateProgram();
            GlStateManager.glAttachShader(program, vertex);
            GlStateManager.glAttachShader(program, fragment);
            GlStateManager.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                String log = GL20.glGetProgramInfoLog(program);
                GlStateManager.glDeleteProgram(program);
                throw new IOException("Could not link " + shader + ": " + log);
            }
        } finally {
            GlStateManager.glDeleteShader(vertex);
            if (fragment != 0) GlStateManager.glDeleteShader(fragment);
        }

        GlStateManager._glUseProgram(program);
        for (int unit = 0; unit < samplers.size(); unit++) {
            int location = GlStateManager._glGetUniformLocation(program, samplers.get(unit));
            if (location >= 0) GlStateManager._glUniform1i(location, unit);
        }
        GlStateManager._glUseProgram(0);
        int block = GL31.glGetUniformBlockIndex(program, UBO_NAME);
        if (block != GL31.GL_INVALID_INDEX) GL31.glUniformBlockBinding(program, block, UBO_BINDING);
        return program;
    }

    /^* The game here opens OpenGL 3.2, one step below what the shaders say they need. ^/
    private static String forThisVersion(String source, Files files) throws IOException {
        Matcher imports = IMPORT.matcher(source.replace("#version 330", "#version 150"));
        StringBuilder result = new StringBuilder();
        while (imports.find()) {
            ResourceLocation id = ResourceLocation.tryParse(imports.group(1));
            imports.appendReplacement(result, Matcher.quoteReplacement(
                    files.read(id.withPath("shaders/include/" + id.getPath()))));
        }
        return imports.appendTail(result).toString();
    }

    private static int compile(int type, String source, String name) throws IOException {
        int shader = GlStateManager.glCreateShader(type);
        GlStateManager.glShaderSource(shader, List.of(source));
        GlStateManager.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) != 0) return shader;
        String log = GL20.glGetShaderInfoLog(shader);
        GlStateManager.glDeleteShader(shader);
        throw new IOException("Could not compile " + name + ": " + log);
    }

    private void deletePrograms() {
        for (Pass pass : passes) if (!pass.isCopy()) GlStateManager.glDeleteProgram(pass.program());
        passes.clear();
    }

    @Override
    public void close() {
        deletePrograms();
        GlStateManager._glDeleteBuffers(uniformBuffer);
        GlStateManager._glDeleteVertexArrays(vertexArray);
    }
}
*///?}
