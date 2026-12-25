package net.karto.mc2.dof.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.karto.mc2.dof.DepthOfFieldMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;
import net.minecraft.util.Mth;

public class DofConfigManager {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static DofConfig config;

	public static DofConfig getConfig() {
		if (config == null) loadConfig();
		return config;
	}

	public static void loadConfig() {
		config = new DofConfig();
		Path file = configFile();
		if (!Files.exists(file)) {
			saveConfig();
			return;
		}

		String text;
		try {
			text = Files.readString(file);
		} catch (IOException e) {
			// The file may be fine and only out of reach right now: use the defaults, leave it alone.
			DepthOfFieldMod.LOGGER.warn("Could not read {}, using the default settings", file, e);
			return;
		}

		JsonObject json;
		try {
			json = JsonParser.parseString(text).getAsJsonObject();
		} catch (JsonParseException | IllegalStateException e) {
			DepthOfFieldMod.LOGGER.warn("{} is not valid JSON, using the default settings", file, e);
			if (backUp(file)) saveConfig();
			return;
		}

		read(json, "enabled", v -> config.enabled = bool(v));
		read(json, "showFocusRect", v -> config.showFocusRect = bool(v));
		read(json, "cursorFocus", v -> config.cursorFocus = bool(v));
		read(json, "cinematicBackground", v -> config.cinematicBackground = bool(v));
		read(json, "infiniteFocus", v -> config.infiniteFocus = bool(v));
		read(json, "quality", v -> config.quality = DofConfig.DofQuality.valueOf(v.getAsString()));
		read(json, "bokehShape", v -> config.bokehShape = DofConfig.BokehShape.valueOf(v.getAsString()));
		read(json, "nearBlurMode", v -> config.nearBlurMode = nearBlurMode(v.getAsString()));
		read(json, "focusWidth", v -> config.focusWidth = inRange(v, 0.05f, 1.0f));
		read(json, "focusHeight", v -> config.focusHeight = inRange(v, 0.05f, 1.0f));
		read(json, "focusSpeedMultiplier", v -> config.focusSpeedMultiplier = inRange(v, 0.1f, 4.0f));
		read(json, "blurIntensity", v -> config.blurIntensity = inRange(v, 0.5f, 1.5f));
		read(json, "gaussianSamples", v -> config.gaussianSamples =
				Math.clamp(v.getAsInt(), DofConfig.GAUSSIAN_MIN, DofConfig.GAUSSIAN_MAX));
		read(json, "bokehSamples", v -> config.bokehSamples =
				Math.clamp(v.getAsInt(), DofConfig.BOKEH_MIN, DofConfig.BOKEH_MAX));
	}

	/** Reads one setting. A bad value only costs that setting, which keeps its default. */
	private static void read(JsonObject json, String name, Consumer<JsonElement> setter) {
		JsonElement value = json.get(name);
		if (value == null) return;
		try {
			setter.accept(value);
		} catch (RuntimeException e) {
			DepthOfFieldMod.LOGGER.warn("Ignoring the setting {} = {}: {}", name, value, e.getMessage());
		}
	}

	private static DofConfig.NearBlurMode nearBlurMode(String name) {
		return switch (name) {
			// It used to be only on or off, and on never included the player.
			case "ON" -> DofConfig.NearBlurMode.WORLD;
			case "WORLD_AND_HAND" -> DofConfig.NearBlurMode.WORLD_AND_PLAYER;
			default -> DofConfig.NearBlurMode.valueOf(name);
		};
	}

	private static boolean bool(JsonElement value) {
		// getAsBoolean would quietly read any other text as false.
		if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) return value.getAsBoolean();
		throw new IllegalArgumentException("expected true or false");
	}

	private static float inRange(JsonElement value, float min, float max) {
		float number = value.getAsFloat();
		if (number >= min && number <= max) return number;
		throw new IllegalArgumentException("expected a number from " + min + " to " + max);
	}

	private static boolean backUp(Path file) {
		Path backup = file.resolveSibling(file.getFileName() + ".bak");
		try {
			Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
			DepthOfFieldMod.LOGGER.warn("Kept a copy of the unreadable settings in {}", backup);
			return true;
		} catch (IOException e) {
			DepthOfFieldMod.LOGGER.warn("Could not back up {}, leaving it as it is", file, e);
			return false;
		}
	}

	/** Never fails: settings that cannot be written still apply until the game closes. */
	public static void saveConfig() {
		Path file = configFile();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(config));
		} catch (IOException e) {
			DepthOfFieldMod.LOGGER.error("Could not save the settings to {}", file, e);
		}
	}

	private static Path configFile() {
		return DepthOfFieldMod.xplat().configDir().resolve("mc2_dof.json");
	}
}
