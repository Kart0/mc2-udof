package net.karto.mc2.dof.platform;

import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

public interface Platform {
	boolean isModLoaded(String modId);

	ModLoader loader();

	String mcVersion();

	Path configDir();

	/** Something another mod offers under this name, or null: Fabric's object share, (Neo)Forge's mod messages. */
	@Nullable Object sharedObject(String key);

	boolean isDevelopmentEnvironment();

	default boolean isDebug() {
		return isDevelopmentEnvironment();
	}

	enum ModLoader {
		FABRIC, NEOFORGE, FORGE, QUILT
	}
}
