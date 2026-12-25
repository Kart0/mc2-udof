package net.karto.mc2.dof.platform.fabric;

//? fabric {

import dev.kikugie.fletching_table.annotation.fabric.Entrypoint;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//? >=1.21.11 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//?} else {
//import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//?}
import net.karto.mc2.dof.DepthOfFieldMod;
import net.karto.mc2.dof.hud.FocusRectOverlay;
import net.karto.mc2.dof.input.DofKeyMappings;

@Entrypoint("client")
public class FabricClientEntrypoint implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		DepthOfFieldMod.onInitializeClient();
		DofKeyMappings.ALL.forEach(KeyMappingHelper::registerKeyMapping);
		ClientTickEvents.START_CLIENT_TICK.register(DofKeyMappings::tick);
		FabricCommands.register();
		//? >=1.21.11 {
		HudElementRegistry.addLast(DepthOfFieldMod.id("focus_rect"),
				graphics -> FocusRectOverlay.render(graphics));
		//?} else {
		//HudRenderCallback.EVENT.register(graphics -> FocusRectOverlay.render(graphics));
		//?}
	}

}
//?}
