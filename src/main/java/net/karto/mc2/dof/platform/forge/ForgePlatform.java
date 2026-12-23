package net.karto.mc2.dof.platform.forge;

//? forge {

/*import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.platform.Platform;
import net.minecraft.SharedConstants;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ForgePlatform implements Platform {

	private static final Map<String, Object> SHARED = new ConcurrentHashMap<>();

	/^*
	 * Forge has no object share, so other mods send theirs as a message while the game loads. From
	 * InterModEnqueueEvent: {@code InterModComms.sendTo("dof", key, () -> object)}, with the same key and
	 * object they would put in Fabric's share.
	 ^/
	static void receiveSharedObjects() {
		InterModComms.getMessages(DepthOfFieldMod.MOD_ID).forEach(message -> {
			Object shared = message.messageSupplier().get();
			if (shared != null) SHARED.put(message.method(), shared);
		});
	}

	@Override
	public boolean isModLoaded(String modId) {
		return ModList.get().isLoaded(modId);
	}

	@Override
	public ModLoader loader() {
		return ModLoader.FORGE;
	}

	@Override
	public String mcVersion() {
		return SharedConstants.getCurrentVersion().getName();
	}

	@Override
	public Path configDir() {
		return FMLPaths.CONFIGDIR.get();
	}

	@Override
	public @Nullable Object sharedObject(String key) {
		return SHARED.get(key);
	}

	@Override
	public boolean isDevelopmentEnvironment() {
		return !FMLEnvironment.production;
	}
}
*///?}
