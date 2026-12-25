package net.karto.mc2.dof.shader;

import net.karto.mc2.dof.config.DofConfig.DofQuality;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One step of an effect: a shader of {@code shaders/post/} that reads some textures and writes others.
 * The names ending in {@code _N} have the size of the screen halved N times.
 *
 * <p>The screen and its depth are read once, by the prefilter, and everything else works on small
 * textures. The composite blends the result over the screen: no copies of it are needed.
 */
final class EffectPass {

    static final String SCREEN = "screen", DEPTH = "depth", EMISSION = "emission", TERRAIN_EMISSION = "terrain";

    final String shader;
    final Map<String, Integer> defines = new LinkedHashMap<>();
    /** Texture of each sampler. */
    final Map<String, String> inputs = new LinkedHashMap<>();
    /** With the word that asks the shader for each texture, defined as its position. Alone it needs none. */
    final Map<String, String> outputs = new LinkedHashMap<>();

    private EffectPass(String shader) {
        this.shader = shader;
    }

    static int halvings(String texture) {
        return texture.charAt(texture.length() - 1) - '0';
    }

    String firstOutput() {
        return outputs.keySet().iterator().next();
    }

    /** Two with the same key can share their shader. */
    String key() {
        return shader + defines + inputs.keySet();
    }

    /** The last one: it blends with the finished image instead of filling a texture. */
    boolean isOverTheScreen() {
        return outputs.containsKey(SCREEN);
    }

    /**
     * The same with only one texture for each pass. Reading the screen again for each one costs more, but
     * the Vulkan driver of Intel closes the game when a pass opens several right after drawing the world.
     */
    static List<EffectPass> onePerTexture(List<EffectPass> passes) {
        List<EffectPass> result = new ArrayList<>();
        for (EffectPass pass : passes) {
            if (pass.outputs.size() == 1) result.add(pass);
            else pass.outputs.forEach((texture, word) -> {
                EffectPass one = pass(pass.shader).write(texture, word);
                pass.defines.forEach((name, value) -> {
                    if (!pass.outputs.containsValue(name)) one.define(name, value);
                });
                one.inputs.putAll(pass.inputs);
                result.add(one);
            });
        }
        return result;
    }

    /** What the world gets: the background always, and what is near only if something blurs it. */
    static List<EffectPass> world(DofQuality style, boolean near) {
        boolean kawase = style == DofQuality.PERFORMANCE, bokeh = style == DofQuality.QUALITY;

        EffectPass prefilter = prefilter().write("far_1", "FAR");
        if (!kawase) prefilter.define("BLUR_IN_ALPHA", 1);
        if (bokeh) prefilter.write("lights_1", "LIGHTS")
                .read("Emission", EMISSION).read("TerrainEmission", TERRAIN_EMISSION);
        if (near) prefilter.write("near_1", "NEAR");

        List<EffectPass> passes = new ArrayList<>(List.of(prefilter));
        passes.addAll(switch (style) {
            case PERFORMANCE -> List.of(
                    pass("kawase_down").read("Diffuse", "far_1").write("down_2"),
                    pass("kawase_down").read("Diffuse", "down_2").write("down_3"),
                    pass("kawase_up").define("MIX", 1).read("Diffuse", "down_3").read("Level", "down_2").write("up_2"),
                    pass("kawase_up").read("Diffuse", "up_2").write("blurred_1"));
            case BALANCED -> List.of(
                    pass("gaussian").read("Diffuse", "far_1").write("swap_1"),
                    pass("gaussian").define("LAST", 1).read("Diffuse", "swap_1").write("blurred_1"));
            case QUALITY -> List.of(
                    pass("bokeh").read("Diffuse", "far_1").read("Lights", "lights_1").write("swap_1"),
                    pass("bokeh_fill").read("Diffuse", "swap_1").write("blurred_1"));
        });
        if (near) passes.add(near(bokeh, bokeh));

        EffectPass composite = composite(near).define("FAR", 1).read("Blurred", "blurred_1");
        if (kawase) composite.define("KAWASE", 1).read("Soft", "far_1");
        else composite.define("SHARE", bokeh ? 10 : 5);
        passes.add(composite);
        return passes;
    }

    /** What the hand gets, drawn by the game over the finished world. */
    static List<EffectPass> hand(DofQuality style) {
        return List.of(
                prefilter().write("near_1", "NEAR"),
                near(style == DofQuality.QUALITY, false),
                composite(true));
    }

    private static EffectPass prefilter() {
        return pass("prefilter").read("Diffuse", SCREEN).read("MainDepth", DEPTH);
    }

    private static EffectPass near(boolean bokeh, boolean lights) {
        EffectPass pass = pass("near").read("Near", "near_1")
                .write("nearblur_2", "FRONT").write("behind_2", "BEHIND");
        if (bokeh) pass.define("BOKEH", 1);
        if (lights) pass.define("LIGHTS", 1).read("Lights", "lights_1");
        return pass;
    }

    private static EffectPass composite(boolean near) {
        EffectPass pass = pass("composite").read("MainDepth", DEPTH).write(SCREEN);
        if (near) pass.define("NEAR", 1).read("Near", "nearblur_2").read("Behind", "behind_2");
        return pass;
    }

    private static EffectPass pass(String shader) {
        return new EffectPass(shader);
    }

    private EffectPass define(String name, int value) {
        defines.put(name, value);
        return this;
    }

    private EffectPass read(String sampler, String texture) {
        inputs.put(sampler + "Sampler", texture);
        return this;
    }

    private EffectPass write(String texture) {
        outputs.put(texture, "");
        return this;
    }

    private EffectPass write(String texture, String word) {
        define(word, outputs.size());
        outputs.put(texture, word);
        return this;
    }
}
