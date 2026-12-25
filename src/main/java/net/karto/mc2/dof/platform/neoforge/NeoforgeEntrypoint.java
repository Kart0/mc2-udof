package net.karto.mc2.dof.platform.neoforge;

//? neoforge {

/*import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.hud.FocusRectOverlay;
import net.karto.mc2.dof.input.DofKeyMappings;
import net.karto.mc2.dof.screen.DofConfigScreen;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = DepthOfFieldMod.MOD_ID, dist = Dist.CLIENT)
public class NeoforgeEntrypoint {

	public NeoforgeEntrypoint(IEventBus modBus, ModContainer container) {
		DepthOfFieldMod.onInitializeClient();

		modBus.addListener((RegisterKeyMappingsEvent event) -> {
			//? >=1.21.11
			event.registerCategory(DofKeyMappings.CATEGORY);
			DofKeyMappings.ALL.forEach(event::register);
		});
		modBus.addListener((RegisterGuiLayersEvent event) -> event.registerAboveAll(
				DepthOfFieldMod.id("focus_rect"), (graphics, tickCounter) -> FocusRectOverlay.render(graphics)));
		modBus.addListener((InterModProcessEvent event) -> NeoforgePlatform.receiveSharedObjects());

		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> DofKeyMappings.tick(Minecraft.getInstance()));
		NeoForge.EVENT_BUS.addListener(NeoforgeCommands::register);

		// The settings button of NeoForge's own mod list
		container.registerExtensionPoint(IConfigScreenFactory.class,
				(IConfigScreenFactory) (mod, parent) -> new DofConfigScreen(parent));
	}
}
*///?}
