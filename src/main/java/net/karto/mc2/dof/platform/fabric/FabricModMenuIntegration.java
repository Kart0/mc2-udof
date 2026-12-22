package net.karto.mc2.dof.platform.fabric;

//? fabric {

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.kikugie.fletching_table.annotation.fabric.Entrypoint;
import net.karto.mc2.dof.screen.DofConfigScreen;

/** Mod Menu's settings button. Mod Menu is optional: without it this class is never loaded. */
@Entrypoint("modmenu")
public class FabricModMenuIntegration implements ModMenuApi {

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return DofConfigScreen::new;
	}
}
//?}
