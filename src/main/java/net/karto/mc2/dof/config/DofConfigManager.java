package net.karto.mc2.dof.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.karto.mc2.dof.DepthOfFieldMod;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class DofConfigManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static DofConfig config;

    public static DofConfig getConfig() {
        if (config == null) loadConfig();
        return config;
    }

    public static void loadConfig() {
        config = new DofConfig();
        File file = getConfigFile();
        if (!file.exists()) { saveConfig(); return; }
        try {
            JsonObject json = GSON.fromJson(
                    FileUtils.readFileToString(file, StandardCharsets.UTF_8),
                    JsonObject.class);
            if (json == null) {
                saveConfig();
                return;
            }

            if (json.has("enabled"))
                config.enabled = json.get("enabled").getAsBoolean();
            if (json.has("showFocusRect"))
                config.showFocusRect = json.get("showFocusRect").getAsBoolean();
            if (json.has("cursorFocus"))
                config.cursorFocus = json.get("cursorFocus").getAsBoolean();
            if (json.has("quality")) {
                try {
                    config.quality = DofConfig.DofQuality.valueOf(
                            json.get("quality").getAsString());
                } catch (Exception ignored) {
                }
            }
            if (json.has("focusWidth")) {
                float v = json.get("focusWidth").getAsFloat();
                if (v >= 0.05f && v <= 1.0f) config.focusWidth = v;
            }
            if (json.has("focusHeight")) {
                float v = json.get("focusHeight").getAsFloat();
                if (v >= 0.05f && v <= 1.0f) config.focusHeight = v;
            }
            if (json.has("bokehSamples")) {
                config.bokehSamples = Math.clamp(json.get("bokehSamples").getAsInt(),
                        DofConfig.BOKEH_MIN, DofConfig.BOKEH_MAX);
            }
            if (json.has("bokehShape")) {
                try {
                    config.bokehShape = DofConfig.BokehShape.valueOf(
                            json.get("bokehShape").getAsString());
                } catch (Exception ignored) {
                }
            }
            if (json.has("kawaseIterations")) {
                config.kawaseIterations = Math.clamp(json.get("kawaseIterations").getAsInt(),
                        DofConfig.KAWASE_MIN, DofConfig.KAWASE_MAX);
            }
            if (json.has("gaussianSamples")) {
                config.gaussianSamples = Math.clamp(json.get("gaussianSamples").getAsInt(),
                        DofConfig.GAUSSIAN_MIN, DofConfig.GAUSSIAN_MAX);
            }
            if (json.has("nearBlurMode")) {
                try { config.nearBlurMode = DofConfig.NearBlurMode.valueOf(
                        json.get("nearBlurMode").getAsString()); }
                catch (Exception ignored) {}
            }
            if (json.has("focusSpeedMultiplier")) {
                float v = json.get("focusSpeedMultiplier").getAsFloat();
                if (v >= 0.1f && v <= 4.0f)
                    config.focusSpeedMultiplier = v;
            }
            if (json.has("blurIntensity")) {
                float v = json.get("blurIntensity").getAsFloat();
                if (v >= 0.5f && v <= 1.5f) config.blurIntensity = v;
            }
            if (json.has("cinematicBackground"))
                config.cinematicBackground = json.get("cinematicBackground").getAsBoolean();
        } catch (Exception e) {
            config = new DofConfig();
            saveConfig();
        }
    }

    public static void saveConfig() {
        try {
            FileUtils.write(getConfigFile(), GSON.toJson(config),
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("[MC2-DoF] Failed to save config", e);
        }
    }

    private static File getConfigFile() {
        return DepthOfFieldMod.xplat().configDir()
                .resolve("mc2_dof.json").toFile();
    }
}