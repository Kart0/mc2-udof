package net.karto.mc2.dof.platform.fabric;

//? fabric {

import dev.kikugie.fletching_table.annotation.fabric.Entrypoint;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.hud.FocusRectOverlay;
import net.karto.mc2.dof.input.DofKeyMappings;

@Entrypoint("client")
public class FabricClientEntrypoint implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		DepthOfFieldMod.onInitializeClient();
		DofKeyMappings.ALL.forEach(KeyBindingHelper::registerKeyBinding);
		ClientTickEvents.START_CLIENT_TICK.register(DofKeyMappings::tick);
		FabricCommands.register();
		HudElementRegistry.addLast(DepthOfFieldMod.id("focus_rect"),
				(graphics, tickCounter) -> FocusRectOverlay.render(graphics));
	}

}
//?}
