package net.karto.mc2.dof.platform.forge;

//? forge {

/*import net.karto.mc2.dof.screen.DofConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;

import static net.minecraft.commands.Commands.literal;

/^* {@code /udof config} opens the config screen. ^/
public class ForgeCommands {

	public static void register(RegisterClientCommandsEvent event) {
		event.getDispatcher().register(literal("udof").then(literal("config").executes(context -> {
			// Scheduled, so the chat screen closing does not take the config screen with it.
			Minecraft client = Minecraft.getInstance();
			client.tell(() -> client.gui.setScreen(new DofConfigScreen(null)));
			return 1;
		})));
	}
}
*///?}
