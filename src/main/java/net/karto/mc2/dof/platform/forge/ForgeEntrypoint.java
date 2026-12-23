package net.karto.mc2.dof.platform.forge;

//? forge {

/*import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.hud.FocusRectOverlay;
import net.karto.mc2.dof.input.DofKeyMappings;
import net.karto.mc2.dof.screen.DofConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.InterModProcessEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

// Never loaded on a dedicated server: mods.toml says clientSideOnly
@Mod(DepthOfFieldMod.MOD_ID)
public class ForgeEntrypoint {

	public ForgeEntrypoint() {
		DepthOfFieldMod.onInitializeClient();

		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
		modBus.addListener((RegisterKeyMappingsEvent event) -> DofKeyMappings.ALL.forEach(event::register));
		modBus.addListener((RegisterGuiOverlaysEvent event) -> event.registerAboveAll(
				"focus_rect", (gui, graphics, partialTick, width, height) -> FocusRectOverlay.render(graphics)));
		modBus.addListener((InterModProcessEvent event) -> ForgePlatform.receiveSharedObjects());

		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			// It comes at both ends of the tick
			if (event.phase == TickEvent.Phase.START) DofKeyMappings.tick(Minecraft.getInstance());
		});
		MinecraftForge.EVENT_BUS.addListener(ForgeCommands::register);

		// The settings button of Forge's own mod list
		ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory((client, parent) -> new DofConfigScreen(parent)));
	}
}
*///?}
