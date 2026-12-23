package net.karto.mc2.dof;

import net.karto.mc2.dof.config.DofConfigManager;
import net.karto.mc2.dof.platform.Platform;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

//? fabric {
import net.karto.mc2.dof.platform.fabric.FabricPlatform;
//?}
//? neoforge {
/*import net.karto.mc2.dof.platform.neoforge.NeoforgePlatform;
*///?}
//? forge {
/*import net.karto.mc2.dof.platform.forge.ForgePlatform;
*///?}

/**
 * Shared entry point. Everything that needs a loader's own API lives in {@code platform/<loader>}.
 */
public class DepthOfFieldMod {

	public static final String MOD_ID = /*$ mod_id*/ "dof";
	public static final String MOD_VERSION = /*$ mod_version*/ "2.0.0";
	public static final String MOD_FRIENDLY_NAME = /*$ mod_name*/ "MC2 - Universal Depth of Field";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final Platform PLATFORM = createPlatformInstance();

	public static void onInitializeClient() {
		LOGGER.info("Initializing {} {} on {}", MOD_FRIENDLY_NAME, MOD_VERSION, xplat().loader());
		DofConfigManager.loadConfig();
	}

	public static Platform xplat() {
		return PLATFORM;
	}

	private static Platform createPlatformInstance() {
		//? fabric {
		return new FabricPlatform();
		//?}
		//? neoforge {
		/*return new NeoforgePlatform();
		*///?}
		//? forge {
		/*return new ForgePlatform();
		*///?}
	}

	public static Identifier id(String path) {
		return id(MOD_ID, path);
	}

	public static Identifier id(String namespace, String path) {
		//? >=1.21 {
		return Identifier.fromNamespaceAndPath(namespace, path);
		//?} else {
		/*return new Identifier(namespace, path);
		*///?}
	}
}
