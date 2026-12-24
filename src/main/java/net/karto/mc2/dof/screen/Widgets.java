package net.karto.mc2.dof.screen;

import net.minecraft.client.gui.components.AbstractWidget;

final class Widgets {

	private Widgets() {
	}

	/** From 26.4 the field is no longer public. */
	static void show(AbstractWidget widget, boolean visible) {
		//? >=26.4 {
		/*widget.setVisible(visible);
		*///?} else {
		widget.visible = visible;
		//?}
	}
}
