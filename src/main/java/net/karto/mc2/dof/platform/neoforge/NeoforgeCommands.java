package net.karto.mc2.dof.platform.neoforge;

//? neoforge {

/*import net.karto.mc2.dof.screen.DofConfigScreen;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

import static net.minecraft.commands.Commands.literal;

/^* {@code /udof config} opens the config screen. ^/
public class NeoforgeCommands {

	public static void register(RegisterClientCommandsEvent event) {
		event.getDispatcher().register(literal("udof").then(literal("config").executes(context -> {
			// Scheduled, so the chat screen closing does not take the config screen with it.
			Minecraft client = Minecraft.getInstance();
			//? >=1.21.11 {
			client.schedule(() -> client.gui.setScreen(new DofConfigScreen(null)));
			//?} else {
			//client.tell(() -> client.gui.setScreen(new DofConfigScreen(null)));
			//?}
			return 1;
		})));
	}
}
*///?}
