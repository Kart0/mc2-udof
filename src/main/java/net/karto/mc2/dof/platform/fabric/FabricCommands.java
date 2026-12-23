package net.karto.mc2.dof.platform.fabric;

//? fabric {

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.karto.mc2.dof.screen.DofConfigScreen;
import net.minecraft.client.Minecraft;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** {@code /udof config} opens the config screen. */
public class FabricCommands {

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
				dispatcher.register(literal("udof").then(literal("config").executes(context -> {
					// Scheduled, so the chat screen closing does not take the config screen with it.
					Minecraft client = Minecraft.getInstance();
					//? >=1.21.11 {
					client.schedule(() -> client.setScreen(new DofConfigScreen(null)));
					//?} else {
					/*client.tell(() -> client.setScreen(new DofConfigScreen(null)));
					*///?}
					return 1;
				}))));
	}
}
//?}
