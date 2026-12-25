package net.karto.mc2.dof.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.config.DofConfig;
import net.karto.mc2.dof.config.DofConfigManager;
import net.karto.mc2.dof.screen.DofConfigScreen;
import net.karto.mc2.dof.shader.DofShaderManager;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.List;

/** The mod's keys and what they do. Each loader registers {@link #ALL} and calls {@link #tick} every client tick. */
public class DofKeyMappings {

	// Its name is key.category.dof.general in the language files
	//? >=1.21.11 {
	public static final KeyMapping.Category CATEGORY =
			//? neoforge {
			//new KeyMapping.Category(DepthOfFieldMod.id("general"));
			//?} else {
			KeyMapping.Category.register(DepthOfFieldMod.id("general"));
			//?}
	//?} else {
	//private static final String CATEGORY = "key.category." + DepthOfFieldMod.MOD_ID + ".general";
	//?}

	public static final KeyMapping TOGGLE = unbound("key.mc2dof.toggle");
	public static final KeyMapping OPEN_CONFIG = unbound("key.mc2dof.open_config");
	public static final KeyMapping FOCUS_MODE = unbound("key.mc2dof.focus_mode");

	public static final List<KeyMapping> ALL = List.of(TOGGLE, OPEN_CONFIG, FOCUS_MODE);

	private static KeyMapping unbound(String name) {
		return new KeyMapping(name, InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY);
	}

	public static void tick(Minecraft client) {
		if (TOGGLE.consumeClick()) {
			DofConfig config = DofConfigManager.getConfig();
			config.enabled = !config.enabled;
			DofConfigManager.saveConfig();
			if (!config.enabled) DofShaderManager.invalidate();
		}
		if (OPEN_CONFIG.consumeClick() && client.gui.screen() == null) {
			client.gui.setScreen(new DofConfigScreen(null));
		}
		if (FOCUS_MODE.consumeClick()) {
			DofConfig config = DofConfigManager.getConfig();
			config.cursorFocus = !config.cursorFocus;
			DofConfigManager.saveConfig();
		}
	}
}
